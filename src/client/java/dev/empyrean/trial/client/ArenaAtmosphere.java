package dev.empyrean.trial.client;

import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ArenaAtmosphere {
    private static final Identifier RAY = TrialMod.id("textures/environment/atmo_ray.png");
    private static final Identifier GLOW = TrialMod.id("textures/environment/atmo_glow.png");
    private static final Identifier PETAL = TrialMod.id("textures/environment/atmo_petal.png");
    private static final Identifier VOXEL = TrialMod.id("textures/environment/atmo_voxel.png");
    private static final Identifier ROCK = TrialMod.id("textures/environment/atmo_rock.png");
    private static final int LIGHT = 0xf000f0, NO_OVERLAY = 655360;
    private static final double FLOOR = ArenaLayout.ARENA_Y + 1, MID_Z = ArenaLayout.MID;

    private record Look(float[] ray, float rays, float[] cloud, int mote, float[] moteColor, int motes, float wind) {}
    private static final int DUST = 0, EMBER = 1, DROP = 2, STAR = 3, LEAF = 4;
    private static final Look DUSK = new Look(c(1f, .82f, .52f), 1f, c(1f, .94f, .9f), DUST, c(1f, .86f, .52f), 70, .55f),
        FIRE = new Look(c(1f, .56f, .3f), .85f, c(1f, .76f, .64f), EMBER, c(1f, .55f, .2f), 90, .7f),
        WATER = new Look(c(.72f, .88f, 1f), .45f, c(.72f, .8f, .92f), DROP, c(.72f, .88f, 1f), 70, 1.1f),
        GRASS = new Look(c(.96f, 1f, .7f), .9f, c(.93f, 1f, .9f), LEAF, c(1f, 1f, 1f), 46, .8f),
        NIGHT = new Look(c(.55f, .62f, 1f), .28f, c(.42f, .42f, .62f), STAR, c(.82f, .86f, 1f), 60, .35f),
        STORM = new Look(c(.78f, .62f, 1f), .2f, c(.46f, .41f, .56f), DUST, c(.62f, .57f, .68f), 80, 1.5f);

    private static float[] c(float r, float g, float b) { return new float[]{r, g, b}; }

    private static final float[] ray = {1, .82f, .52f}, cloud = {1, .94f, .9f}, moteColor = {1, .86f, .52f};
    private static float rays, strength, lastStrength, wind = .55f, windAngle;

    private static double seaX, seaZ, lastSeaX, lastSeaZ;
    private static int moteKind = DUST, moteTarget;
    private static double windX, windZ, drift;

    private static final int MOTES = 110;
    private static final double[] mx = new double[MOTES], my = new double[MOTES], mz = new double[MOTES];
    private static final double[] px = new double[MOTES], py = new double[MOTES], pz = new double[MOTES];
    private static final float[] lastSpin = new float[MOTES];
    private static final int[] age = new int[MOTES], life = new int[MOTES], kind = new int[MOTES];
    private static final float[] size = new float[MOTES], spin = new float[MOTES];
    private static final java.util.Random RANDOM = new java.util.Random();

    private ArenaAtmosphere() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ArenaAtmosphere::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(ArenaAtmosphere::render);
    }

    public static float strength() { return strength; }

    public static float strength(float partial) { return MathHelper.lerp(partial, lastStrength, strength); }

    private static Look look() {
        if (OriginCosmos.strength(0) > .5f) return STORM;
        if (TrialClient.gospelNightActive()) return NIGHT;
        var field = TrialClient.plateField();
        if (field == null) return DUSK;
        return switch (field.packet().kind()) {
            case TrialPackets.Field.FIRE -> FIRE;
            case TrialPackets.Field.WATER -> WATER;
            case TrialPackets.Field.GRASS -> GRASS;
            default -> DUSK;
        };
    }

    private static void tick(MinecraftClient client) {
        if (client.isPaused()) return;
        boolean on = client.world != null && client.player != null && TrialClient.inRealm() && !TrialClient.introActive();
        lastStrength = strength;
        lastSeaX = seaX;
        lastSeaZ = seaZ;
        strength = MathHelper.clamp(strength + (on ? .025f : -.05f), 0, 1);
        if (!on && strength <= 0) {
            for (int i = 0; i < MOTES; i++) life[i] = 0;
            return;
        }
        if (client.world == null || client.player == null) return;
        var target = look();
        ease(ray, target.ray());
        ease(cloud, target.cloud());
        ease(moteColor, target.moteColor());
        rays += (target.rays() - rays) * .03f;
        wind += (target.wind() - wind) * .02f;
        moteKind = target.mote();
        moteTarget = client.options.getGraphicsMode().getValue() == GraphicsMode.FAST ? target.motes() / 2 : target.motes();
        double t = client.world.getTime();
        windAngle = (float)(.7 + .45 * Math.sin(t / 1300.0));
        windX = Math.cos(windAngle) * wind * .05;
        windZ = Math.sin(windAngle) * wind * .05;
        drift += wind * .05;
        seaX += windX * .8;
        seaZ += windZ * .8;
        moveMotes(client);
    }

    private static void ease(float[] now, float[] to) {
        for (int k = 0; k < 3; k++) now[k] += (to[k] - now[k]) * .03f;
    }

    private static void moveMotes(MinecraftClient client) {
        var cam = client.gameRenderer.getCamera().getPos();
        int alive = 0;
        for (int i = 0; i < MOTES; i++) if (age[i] < life[i]) alive++;
        for (int i = 0; i < MOTES; i++) {
            if (age[i] >= life[i]) {
                if (alive >= moteTarget * strength || RANDOM.nextFloat() > .35f) continue;
                spawn(i, cam.x, cam.y, cam.z);
                alive++;
                continue;
            }
            age[i]++;
            px[i] = mx[i]; py[i] = my[i]; pz[i] = mz[i];
            lastSpin[i] = spin[i];
            double sway = Math.sin((age[i] + i * 17) * .07);
            switch (kind[i]) {
                case EMBER -> { my[i] += .035 + .01 * sway; mx[i] += windX * 1.4 + .008 * sway; mz[i] += windZ * 1.4; }
                case DROP -> { my[i] -= .01; mx[i] += windX * 2; mz[i] += windZ * 2; }
                case LEAF -> { my[i] -= .02 + .012 * sway; mx[i] += windX * 2.2 + .03 * sway; mz[i] += windZ * 2.2 + .02 * Math.cos((age[i] + i) * .05); spin[i] += .09f; }
                case STAR -> { mx[i] += windX * .3; mz[i] += windZ * .3; }
                default -> { my[i] += .004 * sway; mx[i] += windX + .006 * sway; mz[i] += windZ; }
            }
            double dx = mx[i] - cam.x, dy = my[i] - cam.y, dz = mz[i] - cam.z;
            if (dx * dx + dy * dy + dz * dz > 24 * 24) life[i] = 0;
        }
    }

    private static void spawn(int i, double cx, double cy, double cz) {
        double a = RANDOM.nextDouble() * Math.PI * 2, r = 2 + Math.sqrt(RANDOM.nextDouble()) * 16;
        mx[i] = cx + Math.cos(a) * r;
        mz[i] = cz + Math.sin(a) * r;
        my[i] = cy - 3 + RANDOM.nextDouble() * (moteKind == EMBER ? 6 : moteKind == LEAF ? 12 : 9);
        if (moteKind == EMBER) my[i] = Math.max(my[i], FLOOR) - 2;
        px[i] = mx[i]; py[i] = my[i]; pz[i] = mz[i];
        lastSpin[i] = spin[i];
        age[i] = 0;
        life[i] = 80 + RANDOM.nextInt(moteKind == LEAF ? 220 : 160);
        kind[i] = moteKind;
        size[i] = switch (moteKind) {
            case EMBER -> .07f + RANDOM.nextFloat() * .07f;
            case LEAF -> .14f + RANDOM.nextFloat() * .08f;
            case STAR -> .06f + RANDOM.nextFloat() * .06f;
            case DROP -> .05f + RANDOM.nextFloat() * .04f;
            default -> .045f + RANDOM.nextFloat() * .05f;
        };
        spin[i] = lastSpin[i] = RANDOM.nextFloat() * 6.28f;
    }

    private static float shown = 0;

    private static void render(WorldRenderContext context) {
        if (Math.max(strength, lastStrength) <= .001f || context.consumers() == null || !TrialClient.inRealm()) return;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        float partial = context.tickCounter().getTickDelta(false);
        shown = MathHelper.lerp(partial, lastStrength, strength);
        var cam = context.camera().getPos();

        var stack = context.matrixStack();
        Matrix4f base = stack != null ? new Matrix4f(stack.peek().getPositionMatrix()) : new Matrix4f();
        float delta = context.tickCounter().getTickDelta(false);
        double t = client.world.getTime() + delta;
        double lane = ArenaLayout.laneCenter(cam.x);
        double far = Math.clamp(client.options.getClampedViewDistance() * 16 * .75, 90, 200);

        float[] fog = com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor();

        ruins(context, base, cam, lane, far, t);
        var voxels = context.consumers().getBuffer(RenderLayer.getEntityTranslucent(VOXEL));
        banks(voxels, base, cam, lane, far, t, fog);
        cloudSea(voxels, base, cam, lane, far, t, partial, fog);
        shafts(context, base, cam, lane, t);
        motes(context, base, cam, delta, context.camera().getRotation());
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, Vector3f c2, Vector3f d,
                             float u0, float v0, float u1, float v1, float r, float g, float bl, float alpha,
                             float nx, float ny, float nz) {
        int R = (int)(MathHelper.clamp(r, 0, 1) * 255), G = (int)(MathHelper.clamp(g, 0, 1) * 255),
            B = (int)(MathHelper.clamp(bl, 0, 1) * 255), A = (int)(MathHelper.clamp(alpha, 0, 1) * 255);
        out.vertex(m, a.x, a.y, a.z).color(R, G, B, A).texture(u0, v0).overlay(NO_OVERLAY).light(LIGHT).normal(nx, ny, nz);
        out.vertex(m, b.x, b.y, b.z).color(R, G, B, A).texture(u0, v1).overlay(NO_OVERLAY).light(LIGHT).normal(nx, ny, nz);
        out.vertex(m, c2.x, c2.y, c2.z).color(R, G, B, A).texture(u1, v1).overlay(NO_OVERLAY).light(LIGHT).normal(nx, ny, nz);
        out.vertex(m, d.x, d.y, d.z).color(R, G, B, A).texture(u1, v0).overlay(NO_OVERLAY).light(LIGHT).normal(nx, ny, nz);
    }

    private static Vector3f rel(double x, double y, double z, net.minecraft.util.math.Vec3d cam) {
        return new Vector3f((float)(x - cam.x), (float)(y - cam.y), (float)(z - cam.z));
    }

    private static double pull(double x, double y, double z, net.minecraft.util.math.Vec3d cam, double far, double[] at) {
        double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double s = d > far ? far / d : 1;
        at[0] = cam.x + dx * s;
        at[1] = cam.y + dy * s;
        at[2] = cam.z + dz * s;
        return s;
    }

    private static void shafts(WorldRenderContext context, Matrix4f m, net.minecraft.util.math.Vec3d cam, double lane, double t) {
        float power = rays * shown;
        if (power < .02f) return;
        var out = context.consumers().getBuffer(RenderLayer.getEyes(RAY));
        double dx = .55, dy = -.68, dz = -.48, n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= n; dy /= n; dz /= n;
        double[][] spots = {{-14, 0, 18, 7}, {6, 0, 32, 11}, {22, 0, 6, 6}, {-27, 0, -4, 9}, {-8, -26, 74, 14},
            {34, -34, -22, 12}, {-44, -30, 42, 16}, {12, 0, 58, 8}};
        for (int i = 0; i < spots.length; i++) {
            double[] s = spots[i];
            double tx = lane + s[0], ty = FLOOR + s[1], tz = MID_Z + s[2], w = s[3];
            double sx = tx - dx * 120, sy = ty - dy * 120, sz = tz - dz * 120;
            double ex = tx + dx * 26, ey = ty + dy * 26, ez = tz + dz * 26;

            double mxp = (sx + ex) / 2 - cam.x, myp = (sy + ey) / 2 - cam.y, mzp = (sz + ez) / 2 - cam.z;
            double px = dy * mzp - dz * myp, py = dz * mxp - dx * mzp, pz = dx * myp - dy * mxp;
            double pl = Math.sqrt(px * px + py * py + pz * pz);
            if (pl < 1e-4) continue;

            double along = (cam.x - tx) * dx + (cam.y - ty) * dy + (cam.z - tz) * dz;
            double ox = cam.x - (tx + dx * along), oy = cam.y - (ty + dy * along), oz = cam.z - (tz + dz * along);
            double near = MathHelper.clamp((Math.sqrt(ox * ox + oy * oy + oz * oz) - w * .6) / (w * 2), .12, 1);
            double breathe = .55 + .45 * Math.sin(t / (380 + 70 * i) + i * 1.7);
            float k = (float)(power * near * breathe * .5);

            float[][] sheets = {{1.75f, .3f}, {1f, .55f}, {.45f, .5f}};
            for (float[] sheet : sheets) {
                float hw = -(float)(w / 2 / pl) * sheet[0];
                float top = hw * .7f, foot = hw * 1.2f, kk = k * sheet[1];
                var a = rel(sx + px * top, sy + py * top, sz + pz * top, cam);
                var b = rel(ex + px * foot, ey + py * foot, ez + pz * foot, cam);
                var c2 = rel(ex - px * foot, ey - py * foot, ez - pz * foot, cam);
                var d = rel(sx - px * top, sy - py * top, sz - pz * top, cam);
                quad(out, m, a, b, c2, d, 0, 0, 1, 1, ray[0] * kk, ray[1] * kk, ray[2] * kk, 1, 0, 1, 0);
            }
        }
    }

    private record Layer(double drop, double cell, double thick, double speed, float deep) {}
    private static final Layer[] SEA = {new Layer(50, 16, 5, .55, 1f), new Layer(39, 12, 4, .75, .5f), new Layer(29, 9, 3, 1, 0f)};

    private static float hash(int x, int z, int k) {
        int h = x * 73856093 ^ z * 19349663 ^ k * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xffff) / 65535f;
    }

    private static float noise(double x, double z, int k) {
        int x0 = (int)Math.floor(x), z0 = (int)Math.floor(z);
        float fx = (float)(x - x0), fz = (float)(z - z0);
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = MathHelper.lerp(fx, hash(x0, z0, k), hash(x0 + 1, z0, k));
        float b = MathHelper.lerp(fx, hash(x0, z0 + 1, k), hash(x0 + 1, z0 + 1, k));
        return MathHelper.lerp(fz, a, b);
    }

    private static boolean seaCell(int ix, int iz, int layer) {
        float n = noise(ix / 3.2, iz / 3.2, layer * 7 + 1) * .72f + noise(ix / 1.3, iz / 1.3, layer * 7 + 2) * .28f;
        return n > (layer == 0 ? .38f : .45f);
    }

    private static int[] heights = new int[0];
    private static float[] opacity = new float[0];

    private static void cloudSea(VertexConsumer out, Matrix4f m, net.minecraft.util.math.Vec3d cam, double lane, double far,
                                 double t, float partial, float[] fog) {
        double radius = Math.max(96, far * 1.1);
        double driftX = MathHelper.lerp(partial, lastSeaX, seaX), driftZ = MathHelper.lerp(partial, lastSeaZ, seaZ);
        for (int l = 0; l < SEA.length; l++) {
            Layer layer = SEA[l];
            double cell = layer.cell(), bottom = FLOOR - layer.drop() + .8 * Math.sin(t / 140.0 + l * 2.1);
            double top = bottom + layer.thick();

            float layerAlpha = shown * (float)MathHelper.clamp((cam.y - bottom + 10) / 9, 0, 1);
            if (layerAlpha <= .01f) continue;

            float hazeMix = .3f + .25f * layer.deep(), dark = .97f - .17f * layer.deep();
            float r = MathHelper.lerp(hazeMix, cloud[0], fog[0]) * dark, g = MathHelper.lerp(hazeMix, cloud[1], fog[1]) * dark,
                b = MathHelper.lerp(hazeMix, cloud[2], fog[2]) * dark;
            double ox = driftX * layer.speed(), oz = driftZ * layer.speed();
            int i0 = (int)Math.floor((cam.x - radius - ox) / cell), i1 = (int)Math.ceil((cam.x + radius - ox) / cell);
            int k0 = (int)Math.floor((cam.z - radius - oz) / cell), k1 = (int)Math.ceil((cam.z + radius - oz) / cell);
            int stride = k1 - k0 + 3, count = stride * (i1 - i0 + 3);
            if (count > heights.length) {
                heights = new int[count];
                opacity = new float[count];
            }
            int index = 0;
            for (int ix = i0-1; ix <= i1+1; ix++) for (int iz = k0-1; iz <= k1+1; iz++, index++) {
                float fade = fade((ix+.5)*cell+ox, (iz+.5)*cell+oz, cam, radius, lane);
                opacity[index] = Math.min(1, fade * 1.4f) * .86f * layerAlpha;
                heights[index] = opacity[index] < .02f ? -1 : heap(ix, iz, l);
            }
            double step = layer.thick() * .6;
            for (int ix = i0; ix <= i1; ix++) for (int iz = k0; iz <= k1; iz++) {
                int n = (ix-i0+1)*stride + iz-k0+1;
                if (heights[n] < 0) continue;
                double x0 = ix * cell + ox, z0 = iz * cell + oz;
                cloudBlock(out, m, cam, x0, bottom, z0, x0 + cell, top + heights[n] * step, z0 + cell, r, g, b,
                    opacity[n], side(n, n-stride, top, step), side(n, n+stride, top, step),
                    side(n, n-1, top, step), side(n, n+1, top, step));
            }
        }
    }

    private static int heap(int ix, int iz, int l) {
        if (!seaCell(ix, iz, l)) return -1;
        float core = noise(ix / 3.2, iz / 3.2, l * 7 + 1);
        return (core > .66f ? 2 : core > .55f ? 1 : 0) + (hash(ix, iz, l + 40) > .8f ? 1 : 0);
    }

    private static double side(int own, int neighbour, double top, double step) {
        int h = heights[neighbour];
        if (h < 0) return Double.NaN;

        double covered = Math.min(1, opacity[neighbour] / opacity[own]);
        return top + step * (Math.min(h, heights[own]) * covered - (1-covered) / .6);
    }

    private static void cloudBlock(VertexConsumer out, Matrix4f m, net.minecraft.util.math.Vec3d cam,
                                   double x0, double y0, double z0, double x1, double y1, double z1,
                                   float r, float g, float b, float a, double west, double east, double north, double south) {
        float X0 = (float)(x0 - cam.x), X1 = (float)(x1 - cam.x), Y0 = (float)(y0 - cam.y), Y1 = (float)(y1 - cam.y),
            Z0 = (float)(z0 - cam.z), Z1 = (float)(z1 - cam.z);

        float yw = low(west, y0, cam), ye = low(east, y0, cam), yn = low(north, y0, cam), ys = low(south, y0, cam);
        if (Y1 < 0) quad(out, m, v(X0, Y1, Z0), v(X0, Y1, Z1), v(X1, Y1, Z1), v(X1, Y1, Z0), 0, 0, 1, 1, r, g, b, a, 0, 1, 0);
        if (Y0 > 0) quad(out, m, v(X0, Y0, Z1), v(X0, Y0, Z0), v(X1, Y0, Z0), v(X1, Y0, Z1), 0, 0, 1, 1, r * .7f, g * .7f, b * .72f, a, 0, -1, 0);
        if (yw < Y1 && X0 > 0) quad(out, m, v(X0, Y1, Z0), v(X0, yw, Z0), v(X0, yw, Z1), v(X0, Y1, Z1), 0, 0, 1, 1, r * .9f, g * .9f, b * .91f, a, -1, 0, 0);
        if (ye < Y1 && X1 < 0) quad(out, m, v(X1, Y1, Z1), v(X1, ye, Z1), v(X1, ye, Z0), v(X1, Y1, Z0), 0, 0, 1, 1, r * .9f, g * .9f, b * .91f, a, 1, 0, 0);
        if (yn < Y1 && Z0 > 0) quad(out, m, v(X1, Y1, Z0), v(X1, yn, Z0), v(X0, yn, Z0), v(X0, Y1, Z0), 0, 0, 1, 1, r * .8f, g * .8f, b * .83f, a, 0, 0, -1);
        if (ys < Y1 && Z1 < 0) quad(out, m, v(X0, Y1, Z1), v(X0, ys, Z1), v(X1, ys, Z1), v(X1, Y1, Z1), 0, 0, 1, 1, r * .8f, g * .8f, b * .83f, a, 0, 0, 1);
    }

    private static float low(double neighbour, double bottom, net.minecraft.util.math.Vec3d cam) {
        return (float)((Double.isNaN(neighbour) ? bottom : neighbour) - cam.y);
    }

    private static float fade(double x, double z, net.minecraft.util.math.Vec3d cam, double radius, double lane) {
        double r = Math.hypot(x - cam.x, z - cam.z) / radius;
        float out = (float)MathHelper.clamp((1 - r) / .45, 0, 1);
        double ex = Math.max(0, Math.abs(x - lane) - ArenaLayout.HALF_WIDTH - 2);
        double ez = Math.max(0, Math.max(ArenaLayout.ENTRY_Z - 10 - z, z - ArenaLayout.BACK - 3));
        float clear = (float)MathHelper.clamp(Math.hypot(ex, ez) / 14, 0, 1);
        return out * clear;
    }

    private static void heap(VertexConsumer out, Matrix4f m, net.minecraft.util.math.Vec3d cam, double cx, double cy, double cz,
                             double tx, double tz, int across, int deep, double cell, double height, int seed,
                             float r, float g, float b, float a, float flat) {
        int[][] hs = new int[across + 2][deep + 2];
        double step = cell * .5;
        for (int i = 0; i < across; i++) for (int j = 0; j < deep; j++) {
            double u = (i + .5) / across * 2 - 1, w = (j + .5) / deep * 2 - 1;
            double dome = Math.max(0, 1 - u * u * .9 - w * w * .7);
            double lump = noise(i / 2.2, j / 2.2, seed) * .7 + hash(i, j, seed + 3) * .3;
            double hh = height * (flat + (1 - flat) * dome) * (.45 + .75 * lump);
            hs[i + 1][j + 1] = Math.max(0, (int)Math.round(hh / step));
        }
        double nx = tz, nz = -tx;
        for (int i = 0; i < across; i++) for (int j = 0; j < deep; j++) {
            int h = hs[i + 1][j + 1];
            if (h == 0) continue;
            double a0 = (i - across / 2.0) * cell, a1 = a0 + cell, d0 = (j - deep / 2.0) * cell, d1 = d0 + cell;
            double top = cy + h * step;

            double px0 = cx + tx * a0 + nx * d0, pz0 = cz + tz * a0 + nz * d0;
            double px1 = cx + tx * a1 + nx * d0, pz1 = cz + tz * a1 + nz * d0;
            double px2 = cx + tx * a1 + nx * d1, pz2 = cz + tz * a1 + nz * d1;
            double px3 = cx + tx * a0 + nx * d1, pz3 = cz + tz * a0 + nz * d1;
            Vector3f b0 = rel(px0, cy, pz0, cam), b1 = rel(px1, cy, pz1, cam), b2 = rel(px2, cy, pz2, cam), b3 = rel(px3, cy, pz3, cam);
            Vector3f t0 = rel(px0, top, pz0, cam), t1 = rel(px1, top, pz1, cam), t2 = rel(px2, top, pz2, cam), t3 = rel(px3, top, pz3, cam);
            if (top < cam.y) quad(out, m, t0, t1, t2, t3, 0, 0, 1, 1, r, g, b, a, 0, 1, 0);
            if (cy > cam.y) quad(out, m, b0, b3, b2, b1, 0, 0, 1, 1, r * .7f, g * .7f, b * .72f, a, 0, -1, 0);

            side(out, m, cam, t0, t1, b0, b1, hs[i + 1][j], h, step, cy, -nx, -nz, r * .86f, g * .86f, b * .88f, a);
            side(out, m, cam, t2, t3, b2, b3, hs[i + 1][j + 2], h, step, cy, nx, nz, r * .86f, g * .86f, b * .88f, a);
            side(out, m, cam, t3, t0, b3, b0, hs[i][j + 1], h, step, cy, -tx, -tz, r * .78f, g * .78f, b * .82f, a);
            side(out, m, cam, t1, t2, b1, b2, hs[i + 2][j + 1], h, step, cy, tx, tz, r * .78f, g * .78f, b * .82f, a);
        }
    }

    private static void side(VertexConsumer out, Matrix4f m, net.minecraft.util.math.Vec3d cam, Vector3f ta, Vector3f tb,
                             Vector3f ba, Vector3f bb, int neighbour, int own, double step, double cy, double ox, double oz,
                             float r, float g, float b, float a) {
        if (neighbour >= own) return;

        double mx2 = (ta.x + tb.x) / 2, mz2 = (ta.z + tb.z) / 2;
        if (mx2 * ox + mz2 * oz >= 0) return;
        float lift = (float)(neighbour * step);
        Vector3f la = new Vector3f(ba).add(0, lift, 0), lb = new Vector3f(bb).add(0, lift, 0);
        quad(out, m, ta, la, lb, tb, 0, 0, 1, 1, r, g, b, a, (float)ox, 0, (float)oz);
    }

    private static void banks(VertexConsumer out, Matrix4f m, net.minecraft.util.math.Vec3d cam, double lane, double far,
                              double t, float[] fog) {
        double[] at = new double[3];
        for (int i = 0; i < 18; i++) {
            boolean haze = i >= 11;
            int k = haze ? i - 11 : i;
            int count = haze ? 7 : 11;
            double az = (k + (haze ? .5 : 0)) * Math.PI * 2 / count + .25 * Math.sin(k * 2.3 + (haze ? 1 : 0)) + t / (haze ? 36000.0 : 24000.0);
            double R = haze ? 340 + 30 * Math.sin(k * 1.7) : 280 + 40 * Math.sin(k * 1.9);
            double x = lane + Math.cos(az) * R, z = MID_Z + Math.sin(az) * R;
            double y = haze ? FLOOR - 62 + 6 * Math.sin(k * 2.9) : FLOOR - 44 + 16 * Math.sin(k * 3.1);
            y += (haze ? 1.2 : 2.5) * Math.sin(t / (260.0 + 37 * k) + k * 1.3);
            double s = pull(x, y, z, cam, far, at);
            double fx = at[0] - cam.x, fz = at[2] - cam.z, fl = Math.hypot(fx, fz);
            if (fl < 1e-3) continue;
            double tx = -fz / fl, tz = fx / fl;
            double sun = Math.max(0, (-Math.cos(az) * .6 + Math.sin(az) * .8));
            float r, g, b, a;
            if (haze) {
                r = MathHelper.lerp(.7f, cloud[0], fog[0]) * .92f;
                g = MathHelper.lerp(.7f, cloud[1], fog[1]) * .92f;
                b = MathHelper.lerp(.7f, cloud[2], fog[2]) * .92f;
                a = .62f * shown;
            } else {
                float glow = (float)(.86 + .18 * sun);
                r = MathHelper.lerp(.18f, cloud[0], fog[0]) * glow * (float)(1 + .08 * sun);
                g = MathHelper.lerp(.18f, cloud[1], fog[1]) * glow;
                b = MathHelper.lerp(.18f, cloud[2], fog[2]) * glow * (float)(1 - .1 * sun);
                a = .95f * shown;
            }
            int across = haze ? 18 : 13, deep = haze ? 5 : 5;
            double cell = (haze ? 15 : 13) * s;
            double height = (haze ? 22 : 60 + 18 * Math.sin(k * 2.7)) * s;
            heap(out, m, cam, at[0], at[1], at[2], tx, tz, across, deep, cell, height, 100 + i * 13, r, g, b, a, haze ? .7f : .15f);
        }
    }

    private static void ruins(WorldRenderContext context, Matrix4f m, net.minecraft.util.math.Vec3d cam, double lane, double far, double t) {
        var out = context.consumers().getBuffer(RenderLayer.getEntityTranslucent(ROCK));
        double[] at = new double[3];
        double[][] isles = {{-150, 10, 120, 9}, {130, -14, 150, 7}, {-120, 28, -40, 6}, {170, 20, 20, 11},
            {40, -22, 230, 8}, {-60, 40, 210, 5}, {95, 34, -70, 6}};

        float hr = .5f + .5f * cloud[0], hg = .5f + .5f * cloud[1], hb = .55f + .45f * cloud[2];
        for (int i = 0; i < isles.length; i++) {
            double[] isle = isles[i];
            double x = lane + isle[0], z = MID_Z + isle[2], y = FLOOR + isle[1] + 1.6 * Math.sin(t / 220.0 + i * 1.3);
            double s = pull(x, y, z, cam, far * 1.05, at);
            double r = isle[3];
            float a = shown;
            var o = new Vector3f((float)(at[0] - cam.x), (float)(at[1] - cam.y), (float)(at[2] - cam.z));
            float k = (float)s;

            box(out, m, o, 0, -2.5f * k, 0, (float)r * k, 2.5f * k, (float)(r * .85) * k, 1, 0, 0, 0, 2, 0, hr * .95f, hg * .95f, hb * .95f, a);
            box(out, m, o, 0, -6f * k, 0, (float)(r * .62) * k, 3.5f * k, (float)(r * .55) * k, 1, 0, 1, 0, 2, 0, hr * .8f, hg * .8f, hb * .85f, a);
            box(out, m, o, 0, -9f * k, 0, (float)(r * .3) * k, 3f * k, (float)(r * .3) * k, 1, 0, 1, 0, 2, 0, hr * .7f, hg * .7f, hb * .78f, a);

            if (i % 3 == 0) {
                float hgt = (float)(r * 2.2);
                box(out, m, o, (float)(r * .2) * k, hgt / 2 * k, 0, .9f * k, hgt / 2 * k, .9f * k, 2, 1, 3, 0, 2, 1, hr, hg, hb, a);
                box(out, m, o, (float)(r * .2) * k, (hgt + .6f) * k, 0, .6f * k, .6f * k, .6f * k, 3, 0, 3, 0, 3, 0, hr, hg, hb, a);
            } else {
                for (int c = 0; c < 3; c++) {
                    float cx = (float)((c - 1) * r * .55), h = (float)(2.5 + ((i * 7 + c * 5) % 5) * 1.3);
                    box(out, m, o, cx * k, h / 2 * k, (float)(r * .2) * k, .55f * k, h / 2 * k, .55f * k, 0, 1, 1, 1, 1, 1, hr, hg, hb, a);
                }
            }
        }
    }

    private static void box(VertexConsumer out, Matrix4f m, Vector3f o, float x, float y, float z, float hx, float hy, float hz,
                            int su, int sv, int tu, int tv, int bu, int bv, float r, float g, float b, float a) {
        float x0 = o.x + x - hx, x1 = o.x + x + hx, y0 = o.y + y - hy, y1 = o.y + y + hy, z0 = o.z + z - hz, z1 = o.z + z + hz;
        float[] side = cell(su, sv), top = cell(tu, tv), bottom = cell(bu, bv);

        quad(out, m, v(x0, y1, z0), v(x0, y1, z1), v(x1, y1, z1), v(x1, y1, z0), top[0], top[1], top[2], top[3], r, g, b, a, 0, 1, 0);
        quad(out, m, v(x0, y0, z1), v(x0, y0, z0), v(x1, y0, z0), v(x1, y0, z1), bottom[0], bottom[1], bottom[2], bottom[3], r * .7f, g * .7f, b * .75f, a, 0, -1, 0);
        float sr = r * .86f, sg = g * .86f, sb = b * .9f;
        quad(out, m, v(x1, y1, z0), v(x1, y0, z0), v(x0, y0, z0), v(x0, y1, z0), side[0], side[1], side[2], side[3], sr, sg, sb, a, 0, 0, -1);
        quad(out, m, v(x0, y1, z1), v(x0, y0, z1), v(x1, y0, z1), v(x1, y1, z1), side[0], side[1], side[2], side[3], sr, sg, sb, a, 0, 0, 1);
        quad(out, m, v(x0, y1, z0), v(x0, y0, z0), v(x0, y0, z1), v(x0, y1, z1), side[0], side[1], side[2], side[3], sr * .92f, sg * .92f, sb * .95f, a, -1, 0, 0);
        quad(out, m, v(x1, y1, z1), v(x1, y0, z1), v(x1, y0, z0), v(x1, y1, z0), side[0], side[1], side[2], side[3], sr * .92f, sg * .92f, sb * .95f, a, 1, 0, 0);
    }

    private static float[] cell(int u, int v) { return new float[]{u * .25f, v * .5f, (u + 1) * .25f, (v + 1) * .5f}; }

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }

    private static void motes(WorldRenderContext context, Matrix4f m, net.minecraft.util.math.Vec3d cam, float delta,
                              org.joml.Quaternionf rotation) {
        VertexConsumer glow = null, petal = null;
        Vector3f right = rotation.transform(new Vector3f(1, 0, 0)), up = rotation.transform(new Vector3f(0, 1, 0));
        double t = MinecraftClient.getInstance().world.getTime() + delta;
        for (int i = 0; i < MOTES; i++) {
            if (age[i] >= life[i]) continue;
            float lived = age[i] + delta;
            float lifeFade = MathHelper.clamp(Math.min(lived / 20f, (life[i] - lived) / 30f), 0, 1) * shown;
            if (lifeFade <= 0) continue;

            var p = rel(MathHelper.lerp(delta, px[i], mx[i]), MathHelper.lerp(delta, py[i], my[i]),
                MathHelper.lerp(delta, pz[i], mz[i]), cam);
            float s = size[i];
            if (kind[i] == LEAF) {
                if (petal == null) petal = context.consumers().getBuffer(RenderLayer.getEntityTranslucent(PETAL));
                float turn = MathHelper.lerp(delta, lastSpin[i], spin[i]);
                float c = (float)Math.cos(turn), sn = (float)Math.sin(turn);
                var rx = new Vector3f(right).mul(c * s).add(new Vector3f(up).mul(sn * s));
                var ry = new Vector3f(up).mul(c * s).sub(new Vector3f(right).mul(sn * s));
                float u0 = (i % 3 == 0) ? .5f : 0;
                quad(petal, m, new Vector3f(p).sub(rx).add(ry), new Vector3f(p).sub(rx).sub(ry), new Vector3f(p).add(rx).sub(ry),
                    new Vector3f(p).add(rx).add(ry), u0, 0, u0 + .5f, 1, 1, 1, 1, lifeFade, 0, 1, 0);
                continue;
            }
            if (glow == null) glow = context.consumers().getBuffer(RenderLayer.getEyes(GLOW));
            float flicker = kind[i] == EMBER ? (float)(.65 + .35 * Math.sin(t * .5 + i * 2.1))
                : kind[i] == STAR ? (float)(.4 + .6 * Math.max(0, Math.sin(t * .12 + i * 1.3))) : 1;
            float k = lifeFade * flicker * (kind[i] == DUST ? .7f : 1);
            var rx = new Vector3f(right).mul(s);
            var ry = new Vector3f(up).mul(s);
            float u0 = kind[i] * .25f;
            quad(glow, m, new Vector3f(p).sub(rx).add(ry), new Vector3f(p).sub(rx).sub(ry), new Vector3f(p).add(rx).sub(ry),
                new Vector3f(p).add(rx).add(ry), u0, 0, u0 + .25f, 1, moteColor[0] * k, moteColor[1] * k, moteColor[2] * k, 1, 0, 1, 0);
        }
    }
}
