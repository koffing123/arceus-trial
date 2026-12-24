package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.IntroScript;
import dev.empyrean.trial.TransformScript;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.client.CinematicDialogue;
import dev.empyrean.trial.client.HudSprites;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class IntroCinematicClient {
    private IntroCinematicClient() {}

    private static final double MARGIN = .6;
    private static final int SKIP_TICKS = 20;
    private static boolean active, skipSent, sampling;
    private static int hold, bossId = -1;
    private static double ageTicks, drift, speed = 1;
    private static double lane, ledge;
    private static int scene;

    private static double push;
    private static int pushShot;
    private static long pushAt;

    private static final List<Point> GEMS = new ArrayList<>();
    private static final String[] SPOKES = {"arch_upper_left", "arch_bottom_left", "arch_upper_right", "arch_bottom_right"};

    private record Box(Point centre, Point a, Point b, Point c) {}
    private static final List<Box> BODY = new ArrayList<>();

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Intro.ID, (p, c) -> c.client().execute(() -> receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(IntroCinematicClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(IntroCinematicClient::stop));
        WorldRenderEvents.AFTER_ENTITIES.register(IntroCinematicClient::light);
    }

    private static void receive(TrialPackets.Intro packet) {
        if (packet.state() == TrialPackets.Intro.START) {
            boolean same = active && lane == packet.lane() && scene == packet.scene();

            if (same && bossId != packet.boss()) { bossId = packet.boss(); BODY.clear(); }
            ledge = packet.ledge();

            if (same) {
                double error = packet.age() - ageTicks;
                drift = Math.abs(error) > 2 ? error : 0;
                return;
            }
            if (active) stop();
            active = true;
            ageTicks = packet.age();
            drift = 0;
            speed = 1;
            pushAt = 0;
            lane = packet.lane();
            scene = packet.scene();
            bossId = packet.boss();
            TransformCinematicClient.begin(scene);
            skipSent = false;
            hold = 0;
            BODY.clear();
        } else stop();
    }

    private static void stop() {
        if (active) TransformCinematicClient.end(scene);
        active = false;
        sampling = false;
        bossId = -1;
        BODY.clear();
        GEMS.clear();
    }

    public static boolean active() { return active && TrialClient.inRealm(); }

    static int scene() { return scene; }
    static double lane() { return lane; }
    static double ledge() { return ledge; }
    static double now(float delta) { return time(delta); }

    private static double time(float delta) { return (ageTicks + delta * speed) / 20d; }

    public static double challengeTime(int owner, float delta) {
        return active() && scene == TransformScript.ORIGIN && owner == bossId
            ? time(delta) - TransformScript.O_CALL_AT : Double.NaN;
    }

    private static void tick(MinecraftClient client) {
        if (client.isPaused()) return;
        if (!active) return;
        ageTicks += speed;
        double step = Math.clamp(drift * .12, -.12, .12);
        speed = 1 + step;
        drift -= step;

        if (!TrialClient.inRealm() || client.player == null || time(0) > TransformScript.end(scene) + 6) { stop(); return; }
        pin(client);
        boolean sneak = client.options.sneakKey.isPressed() && client.currentScreen == null;
        hold = sneak ? hold + 1 : Math.max(0, hold - 2);
        if (hold >= SKIP_TICKS && !skipSent && ClientPlayNetworking.canSend(TrialPackets.IntroSkip.ID)) {
            skipSent = true;
            ClientPlayNetworking.send(new TrialPackets.IntroSkip((int)ageTicks));
            CinematicDialogue.clear();
        }
    }

    private static void pin(MinecraftClient client) {
        if (bossId < 0 || client.world == null) return;
        var boss = client.world.getEntityById(bossId);
        if (boss == null) return;
        double t = time(0);
        if (t < 0 || t > TransformScript.end(scene)) return;

        if (scene == TransformScript.ORIGIN && t < TransformScript.O_SUMMON + .05) return;
        Point now = TransformScript.boss(scene, lane, ledge, t), next = TransformScript.boss(scene, lane, ledge, time(1));
        boss.prevX = boss.lastRenderX = now.x();
        boss.prevY = boss.lastRenderY = now.y();
        boss.prevZ = boss.lastRenderZ = now.z();
        boss.setPosition(next.x(), next.y(), next.z());
        boss.setVelocity(0, 0, 0);
    }

    static Shot shot(float delta) {
        if (!active()) return null;
        double t = time(delta);
        var shot = TransformScript.shot(scene, lane, ledge, t);
        sampling = true;
        return clear(shot, TransformScript.shotAt(scene, t));
    }

    private static final double RELEASE = 1.6;

    private static Shot clear(Shot shot, int shotNo) {
        var target = shot.target();
        var back = shot.eye().subtract(target);
        double reach = back.length();
        long now = System.nanoTime();
        double dt = pushShot == shotNo && pushAt != 0 ? Math.min(.25, (now - pushAt) / 1e9) : 1e9;
        pushAt = now;
        pushShot = shotNo;
        if (reach < 1e-3) return shot;
        var dir = back.scale(1 / reach);
        double need = BODY.isEmpty() ? 0 : required(target, dir, reach) - reach;
        push = Math.max(need, push - RELEASE * dt);
        if (dt > 1e8) push = need;
        return push < 1e-4 ? shot : new Shot(target.add(dir.scale(reach + push)), target);
    }

    private static double required(Point target, Point dir, double reach) {
        double d = reach;
        for (int pass = 0; pass < 8; pass++) {
            double next = d;
            for (var box : BODY) {
                double exit = exit(box, target, dir, d);
                if (exit > next) next = exit;
            }
            if (next <= d) break;
            d = next;
        }
        return Math.min(d, reach + 8);
    }

    private static double exit(Box box, Point target, Point dir, double d) {
        Point[] h = {box.a, box.b, box.c};
        double lo = Double.NEGATIVE_INFINITY, hi = Double.POSITIVE_INFINITY;
        var o = target.subtract(box.centre);
        for (int k = 0; k < 3; k++) {
            double len = h[k].length();
            Point axis;
            if (len > 1e-6) axis = h[k].scale(1 / len);
            else {

                var n = h[(k + 1) % 3].cross(h[(k + 2) % 3]);
                if (n.length() < 1e-9) return -1;
                axis = n.norm();
                len = 0;
            }
            double half = len + MARGIN;
            double oa = dot(o, axis), da = dot(dir, axis);
            if (Math.abs(da) < 1e-9) {
                if (Math.abs(oa) > half) return -1;
                continue;
            }
            double s0 = (-half - oa) / da, s1 = (half - oa) / da;
            lo = Math.max(lo, Math.min(s0, s1));
            hi = Math.min(hi, Math.max(s0, s1));
        }
        return lo <= d && d < hi ? hi + 1e-3 : -1;
    }

    static double dot(Point a, Point b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }

    public static void capture(com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext context,
                               com.cobblemon.mod.common.client.render.models.blockbench.PosableModel model, MatrixStack matrices) {
        if (!sampling) return;
        var entity = context == null ? null : context.getEntity();

        if (entity != null ? entity.getId() != bossId : !model.getRelevantPartsByName().containsKey("arch_upper_left")) return;
        sampling = false;
        Object part = model.getRootPart();
        if (!(part instanceof net.minecraft.client.model.ModelPart root)) return;
        var cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        BODY.clear();
        GEMS.clear();
        Point[] tip = new Point[SPOKES.length];
        double[] reach = new double[SPOKES.length];
        var mid = new org.joml.Vector3f();
        var axis = new org.joml.Vector3f();
        double t0 = time(0);
        var root0 = TransformScript.boss(scene, lane, ledge, t0);
        double far = TransformScript.reach(scene, t0);
        root.forEachCuboid(matrices, (entry, path, index, cuboid) -> {
            var m = entry.getPositionMatrix();
            m.transformPosition((cuboid.minX + cuboid.maxX) / 32f, (cuboid.minY + cuboid.maxY) / 32f, (cuboid.minZ + cuboid.maxZ) / 32f, mid);
            var centre = new Point(mid.x + cam.x, mid.y + cam.y, mid.z + cam.z);
            if (centre.subtract(root0).length() > far) return;
            Point[] half = new Point[3];
            float[] h = {(cuboid.maxX - cuboid.minX) / 32f, (cuboid.maxY - cuboid.minY) / 32f, (cuboid.maxZ - cuboid.minZ) / 32f};
            double size = 0;
            for (int k = 0; k < 3; k++) {
                m.transformDirection(k == 0 ? h[0] : 0, k == 1 ? h[1] : 0, k == 2 ? h[2] : 0, axis);
                half[k] = new Point(axis.x, axis.y, axis.z);
                size = Math.max(size, half[k].length());
            }
            if (size < 1e-3) return;
            BODY.add(new Box(centre, half[0], half[1], half[2]));

            for (int k = 0; k < SPOKES.length; k++) {
                if (!path.endsWith(SPOKES[k])) continue;
                double r = centre.subtract(root0.add(0, 6.0, 0)).length();
                if (tip[k] == null || r > reach[k]) { tip[k] = centre; reach[k] = r; }
            }
        });
        for (var p : tip) if (p != null) GEMS.add(p);
    }

    static final Identifier SHAFT = dev.empyrean.trial.finale.Finale.id("textures/vfx/godray_shaft.png"),
        GLOW = dev.empyrean.trial.finale.Finale.id("textures/vfx/glow.png"),
        CLOUD_RIM = dev.empyrean.trial.finale.Finale.id("textures/vfx/cloud_rim.png"),
        CLOUD_PUFF = dev.empyrean.trial.finale.Finale.id("textures/vfx/cloud_puff.png");
    private static final int FULL_LIGHT = 15728880;

    private static final Point BREAK = new Point(-8, 46, 30);
    static final Point UP = new Point(0, 1, 0);

    static WorldRenderContext ctx;
    static Point camera;

    private static void light(WorldRenderContext context) {
        if (!active() || context.matrixStack() == null || context.consumers() == null) return;
        double t = time(context.tickCounter().getTickDelta(false));
        if (scene != TransformScript.INTRO) {
            ctx = context;
            var c = context.camera().getPos();
            camera = new Point(c.x, c.y, c.z);
            try { TransformCinematicClient.render(scene, lane, ledge, t); } finally { ctx = null; }
            return;
        }
        double power = IntroScript.beam(t);
        double gems = FlightPath.ease((t - IntroScript.RISE_AT + .4) / 1.4) * (1 - FlightPath.ease((t - IntroScript.LAND_AT - .3) / 1.6));
        if (power < .005 && gems < .005) return;
        ctx = context;
        var c = context.camera().getPos();
        camera = new Point(c.x, c.y, c.z);
        try {
            if (power > .005) beam(IntroScript.ground(lane, t), IntroScript.boss(lane, t).add(0, 6.0, 0), t, t - IntroScript.BEAM_AT, power);
            if (gems > .005) gems(t, gems);
        } finally {
            ctx = null;
        }
    }

    static void beam(Point floor, Point body, double t, double since, double power) {
        Point source = floor.add(BREAK);
        Point axis = body.subtract(source).norm();
        Point east = axis.cross(UP).norm(), north = east.cross(axis).norm();
        double breathe = .9 + .06 * Math.sin(t * .8) + .04 * Math.sin(t * 2.1 + 1);
        double strike = FlightPath.clamp(since / .55);
        double spread = FlightPath.ease((since - .3) / 1.6);

        billboard(source.add(axis.scale(-5)), 70, 70, GLOW, 0xffcf72, .55 * power * breathe);
        billboard(source.add(axis.scale(-2)), 36, 36, GLOW, 0xffe6b0, .7 * power * breathe);
        billboard(source, 18, 18, GLOW, 0xfffaf0, .9 * power * breathe);
        for (int i = 0; i < 14; i++) {
            double a = i * Math.TAU / 14 + .21 * Math.sin(i * 3.1) + t * .015;
            double r = (12 + 4 * noise(i, 1)) * (.75 + .25 * spread);
            Point at = source.add(east.scale(r * Math.cos(a))).add(north.scale(r * Math.sin(a)));
            double size = 12 + 7 * noise(i, 3);
            billboard(at, size * 1.5, size, CLOUD_RIM, 0xffe8c4, .8 * power);
        }
        for (int i = 0; i < 16; i++) {
            double a = i * Math.TAU / 16 + .3 * noise(i, 4) + t * .01;
            double r = (24 + 9 * noise(i, 5)) * (.8 + .2 * spread);
            Point at = source.add(east.scale(r * Math.cos(a))).add(north.scale(r * Math.sin(a))).add(axis.scale(-2 - 3 * noise(i, 6)));

            if (at.y() < source.y() - 3) continue;
            double size = 18 + 9 * noise(i, 7);
            billboard(at, size * 1.6, size, CLOUD_PUFF, 0x8a8c96, .6 * power);
        }

        Point coreEnd = floor.add(0, .2, 0), coreDeep = coreEnd.add(axis.scale(24));
        double reachFloor = coreEnd.subtract(source).length() / coreDeep.subtract(source).length();
        Point head = source.mix(coreDeep, strike);

        Point coreFrom = source.mix(coreEnd, .02);
        axial(coreFrom, head, 9.0, SHAFT, 0xffc760, .42 * power * breathe * (.4 + .6 * spread));
        axial(coreFrom, head, 4.2, SHAFT, 0xffdf9a, .7 * power * breathe);
        axial(coreFrom, head, 1.5, SHAFT, 0xfffdf6, .95 * power);
        if (strike < reachFloor) billboard(head, 4, 4, GLOW, 0xfffaf0, .9 * power);
        double landed = since - .55 * reachFloor;
        if (landed >= 0 && landed < 1.1)
            billboard(coreEnd.add(0, .6, 0), 9, 5, GLOW, 0xfff2d0, .8 * power * (1 - landed / 1.1));

        double[][] rays = {{0, 0, 5.5, .34}, {-3.8, 1.6, 2.8, .3}, {3.4, -1.2, 2.0, .28}, {-1.4, -4.0, 3.8, .22},
            {5.8, 3.2, 1.4, .25}, {-6.6, -1.6, 2.2, .2}, {1.8, 5.6, 1.2, .24}};
        for (int i = 0; i < rays.length; i++) {
            double[] r = rays[i];
            double pulse = .75 + .25 * Math.sin(t * (.4 + .11 * i) + i * 1.7);
            Point land = floor.add(r[0], 0, r[1] * .8);
            Point top = source.add(east.scale(r[0] * 1.6)).add(north.scale(r[1] * 1.3));
            axial(top.mix(land, .04), land.add(axis.scale(22)), r[2], SHAFT, 0xffcf72, 2.1 * r[3] * pulse * breathe * power * spread);
        }

        flat(floor.add(0, .03, 0), 8.5, 10.5, GLOW, 0xffbe4a, .75 * power * spread);
        flat(floor.add(0, .04, 0), 3.6, 4.6, GLOW, 0xffe9b0, .8 * power * spread);
        billboard(body.add(0, .6, 0), 13, 10, GLOW, 0xffc768, .38 * power * spread * breathe);

        for (int i = 0; i < 64; i++) {
            double phase = (t * (.04 + .025 * noise(i, 8)) + noise(i, 9)) % 1;
            double along = .3 + .7 * phase;
            Point at = source.mix(body, along).add(east.scale(7 * (noise(i, 10) - .5) * (1.3 - along * .7)))
                .add(north.scale(4 * (noise(i, 11) - .5)));
            at = at.add(.7 * Math.sin(t * .4 + i), .4 * Math.sin(t * .3 + i * 1.3), .7 * Math.cos(t * .35 + i * .7));
            double twinkle = .55 + .45 * Math.sin(t * (1.3 + noise(i, 12)) + i);
            double size = .18 + .2 * noise(i, 13);
            billboard(at, size, size, GLOW, 0xffe2a0, Math.sin(phase * Math.PI) * twinkle * .85 * power * spread);
        }
    }

    private static void gems(double t, double amount) {
        int k = 0;
        for (var gem : GEMS) {
            double pulse = .75 + .25 * Math.sin(t * 3.1 + k * 1.57);
            var toward = camera.subtract(gem).norm().scale(.3);
            billboard(gem.add(toward), 2.2 * pulse, 2.2 * pulse, GLOW, 0xffe08a, .45 * amount);
            billboard(gem.add(toward), 1.0, 1.0, GLOW, 0x7dffa4, .9 * amount * pulse);
            billboard(gem.add(toward.scale(1.2)), .45, .45, GLOW, 0xf2fff4, .9 * amount);
            k++;
        }
    }

    static double noise(int i, int salt) {
        double v = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
        return v - Math.floor(v);
    }

    static void billboard(Point at, double width, double height, Identifier texture, int tint, double alpha) {
        Point facing = camera.subtract(at).norm();
        Point right = facing.cross(UP).norm(), up = right.cross(facing).norm();
        quad(at.subtract(right.scale(width / 2)), at.add(right.scale(width / 2)), up, height, texture, tint, alpha);
    }

    static void axial(Point a, Point b, double width, Identifier texture, int tint, double alpha) {
        Point side = b.subtract(a).cross(camera.subtract(a.mix(b, .5)));
        if (side.length() < 1e-4) return;
        quad(a, b, side.norm(), width, texture, tint, alpha);
    }

    static void flat(Point at, double width, double depth, Identifier texture, int tint, double alpha) {
        quad(at.add(0, 0, -depth / 2), at.add(0, 0, depth / 2), new Point(1, 0, 0), width, texture, tint, alpha);
    }

    static void quad(Point a, Point b, Point side, double width, Identifier texture, int tint, double alpha) {
        if (alpha < .012) return;
        Point plus = side.scale(width / 2);
        VertexConsumer buffer = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(texture));
        var matrix = ctx.matrixStack().peek().getPositionMatrix();
        int al = (int)(FlightPath.clamp(alpha) * 255);

        Point normal = b.subtract(a).cross(plus);
        boolean flip = dot(normal, camera.subtract(a)) > 0;
        Point p0 = a.add(plus), p1 = a.subtract(plus), p2 = b.subtract(plus), p3 = b.add(plus);
        if (flip) {
            vertex(buffer, matrix, p3, 1, 0, tint, al);
            vertex(buffer, matrix, p2, 1, 1, tint, al);
            vertex(buffer, matrix, p1, 0, 1, tint, al);
            vertex(buffer, matrix, p0, 0, 0, tint, al);
        } else {
            vertex(buffer, matrix, p0, 0, 0, tint, al);
            vertex(buffer, matrix, p1, 0, 1, tint, al);
            vertex(buffer, matrix, p2, 1, 1, tint, al);
            vertex(buffer, matrix, p3, 1, 0, tint, al);
        }
    }

    private static void vertex(VertexConsumer buffer, org.joml.Matrix4f matrix, Point p, float u, float v, int col, int alpha) {
        buffer.vertex(matrix, (float)(p.x() - camera.x()), (float)(p.y() - camera.y()), (float)(p.z() - camera.z()))
            .color(col >> 16 & 255, col >> 8 & 255, col & 255, alpha)
            .texture(u, v).overlay(655360).light(FULL_LIGHT).normal(0, 1, 0);
    }

    public static boolean frame(DrawContext draw, float delta) {
        if (!active()) return false;
        var client = MinecraftClient.getInstance();
        int width = draw.getScaledWindowWidth(), height = draw.getScaledWindowHeight(), bar = CinematicDialogue.bar(height);
        CinematicDialogue.bars(draw, width, height, bar);
        CinematicDialogue.drawTimed(draw, bar - 48, 0);
        double t = time(delta);
        double show = FlightPath.ease((t - 1.5) / .6);
        if (show > .02 && !skipSent) {

            var font = client.textRenderer;
            var key = client.options.sneakKey.getBoundKeyLocalizedText();
            var hint = Text.translatable("hud.empyrean_trial.intro_skip_hold");
            float alpha = (float)(show * (hold > 0 ? .95 : .6));
            int keyW = HudSprites.keyWidth(font, key), hintW = font.getWidth(hint);
            int x = width - 8 - hintW - 5 - keyW, y = height - bar + Math.max(1, (bar - 13) / 2);
            float progress = hold > 0 ? (float)Math.min(1, (hold + delta) / SKIP_TICKS) : 0;
            HudSprites.begin();
            try {
                HudSprites.key(draw, font, x, y, key, progress, alpha);
            } finally {
                HudSprites.end();
            }
            draw.drawTextWithShadow(font, hint, x + keyW + 5, y + 3, Math.max(8, (int)(alpha * 255)) << 24 | 0xffffff);
        }
        return true;
    }
}
