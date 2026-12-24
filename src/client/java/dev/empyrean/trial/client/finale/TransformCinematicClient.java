package dev.empyrean.trial.client.finale;

import static dev.empyrean.trial.client.finale.IntroCinematicClient.GLOW;
import static dev.empyrean.trial.client.finale.IntroCinematicClient.CLOUD_PUFF;
import static dev.empyrean.trial.client.finale.IntroCinematicClient.UP;

import dev.empyrean.trial.TransformScript;
import dev.empyrean.trial.client.ascension.AscensionClient;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.client.fx.BlockBox;
import dev.empyrean.trial.client.fx.BlockBox.Skin;
import net.minecraft.util.Identifier;
import org.joml.Vector3d;

final class TransformCinematicClient {
    private TransformCinematicClient() {}

    private static Identifier ga(String path) { return Identifier.of("gospel_ascension", "textures/" + path + ".png"); }
    private static final Identifier RING = ga("creation_ring"), FLASH = ga("creation_flash"), SPARK = ga("creation_spark"),
        PORTAL = ga("creation_portal");

    private static final Skin[] PLATES = {
        Skin.of("gospel_ascension", "transform_plate/normal", 32, 32, 12, 16, 2),
        Skin.of("gospel_ascension", "transform_plate/fire", 32, 32, 12, 16, 2),
        Skin.of("gospel_ascension", "transform_plate/water", 32, 32, 12, 16, 2),
        Skin.of("gospel_ascension", "transform_plate/grass", 32, 32, 12, 16, 2)};
    private static final Skin LEAF = Skin.volume("gospel_ascension", "transform_fx/leaf_volume"),
        TIME = Skin.volume("gospel_ascension", "transform_fx/time_volume"),
        RIFT = Skin.volume("gospel_ascension", "transform_fx/rift_volume");
    private static final int VIOLET = 0x8a5cff, GOLD = 0xffcf72;

    static void begin(int scene) {}

    static void end(int scene) {
        if (scene == TransformScript.ORIGIN) AscensionClient.clearChallenges();
    }

    static void render(int scene, double lane, double ledge, double t) {
        if (scene == TransformScript.GOSPEL) gospel(lane, t);
        else if (scene == TransformScript.ORIGIN) origin(lane, ledge, t);
    }

    private static void gospel(double lane, double t) {
        Point core = TransformScript.core(lane, t), boss = TransformScript.gospelBoss(lane, t);
        Point floor = new Point(lane, TransformScript.FLOOR, TransformScript.BOSS_Z);
        shatter(core, t - TransformScript.G_SHATTER);
        double power = TransformScript.gospelBeam(t);
        if (power > .005) IntroCinematicClient.beam(floor, core, t, t - TransformScript.G_BEAM_AT, power);
        int fused = 0;
        for (int i = 0; i < 4; i++) {
            if (t >= TransformScript.plateFused(i)) fused++;
            plate(lane, i, t);
            fusion(core, i, t - TransformScript.plateFused(i));
        }

        double held = fused / 4d * (1 - ease((t - TransformScript.G_MORPH) / .6));
        if (held > .01) {
            IntroCinematicClient.billboard(core, 3.2 + 1.6 * held, 3.2 + 1.6 * held, GLOW, GOLD, .45 * held);
            IntroCinematicClient.billboard(core, 1.4, 1.4, GLOW, 0xfffbe8, .6 * held);
        }

        double engulf = TransformScript.engulf(t);
        if (engulf > .01) {
            double pulse = .92 + .08 * Math.sin(t * 6.3);
            IntroCinematicClient.billboard(core, 6 + 15 * engulf, 6 + 15 * engulf, GLOW, 0xffe6b0, .75 * engulf * pulse);
            IntroCinematicClient.billboard(core, 3 + 8 * engulf, 3 + 8 * engulf, GLOW, 0xffffff, .9 * engulf);
            IntroCinematicClient.axial(core.add(0, 18, 0), floor.add(0, -1, 0), 2.2 * engulf, IntroCinematicClient.SHAFT, 0xfff6dc, .8 * engulf);
            for (int k = 0; k < 18; k++) {
                double ph = (t * .45 + IntroCinematicClient.noise(k, 2)) % 1, a = k * 2.399 + t * 1.6;
                double r = 10.5 * (1 - ph);
                Point at = core.add(r * Math.cos(a), (IntroCinematicClient.noise(k, 3) - .5) * 4 * (1 - ph), r * Math.sin(a));
                IntroCinematicClient.billboard(at, .22, .22, GLOW, TransformScript.PLATE_TINTS[k % 4], engulf * Math.sin(ph * Math.PI));
            }
        }

        double since = t - TransformScript.G_MORPH;
        if (since > -.25 && since < 1.6) {
            double flash = since < 0 ? ease((since + .25) / .25) : 1 - ease(since / .9);
            IntroCinematicClient.billboard(core, 26, 26, GLOW, 0xffffff, flash);
            IntroCinematicClient.billboard(core, 9, 9, FLASH, 0xfff6e0, flash);
            if (since > 0) {
                double r = 2 + 57 * ease(since / 1.6);
                IntroCinematicClient.flat(floor.add(0, .05, 0), r, r, RING, 0xffe0a0, .7 * (1 - since / 1.6));
            }
        }
        halo(lane, t);

        double land = t - TransformScript.G_LAND;
        if (land > 0 && land < 1.8) {
            double r = 1.5 + 11 * ease(land / 1.8);
            IntroCinematicClient.flat(floor.add(0, .05, 0), r, r, RING, GOLD, .75 * (1 - land / 1.8));
            IntroCinematicClient.flat(floor.add(0, .04, 0), r * .6, r * .6, GLOW, 0xffe9b0, .5 * (1 - land / 1.8));
        }
    }

    private static void shatter(Point core, double since) {
        if (since < 0 || since > 2.2) return;
        double flash = 1 - ease(since / .7);
        IntroCinematicClient.billboard(core, 7, 7, GLOW, 0xadd983, .9 * flash);
        IntroCinematicClient.billboard(core, 3, 3, FLASH, 0xf4ffe8, flash);
        for (int k = 0; k < 14; k++) {
            double a = k * 2.399, up = .6 + 1.4 * IntroCinematicClient.noise(k, 21), speed = 3 + 3 * IntroCinematicClient.noise(k, 22);
            Point v = new Point(Math.cos(a) * speed, up * 3, Math.sin(a) * speed);
            Point at = core.add(v.scale(since)).add(0, -4.9 * since * since, 0);
            double size = .18 + .22 * IntroCinematicClient.noise(k, 23);
            box(at, size * 1.4, size, size * .5, a + since * 6, since * 4 + k, LEAF, 0xffffff, 1 - ease((since - 1.2) / 1));
        }
    }

    private static void plate(double lane, int i, double t) {
        Point at = TransformScript.plate(lane, i, t);
        if (at == null) return;
        double appear = ease((t - TransformScript.plateFrom(i)) / .5);
        Point core = TransformScript.core(lane, t);
        Point out = at.subtract(core);
        double yaw = Math.atan2(out.x(), out.z());
        int tint = TransformScript.PLATE_TINTS[i];
        for (int k = 1; k <= 6; k++) {
            Point back = TransformScript.plate(lane, i, t - k * .05);
            if (back != null) IntroCinematicClient.billboard(back, .9 - k * .1, .9 - k * .1, GLOW, tint, appear * .5 * (1 - k / 7d));
        }
        IntroCinematicClient.billboard(at, 2.6, 2.6, GLOW, tint, .55 * appear);
        box(at, 1.55, 2.06, .26, yaw, .25 * Math.sin(t * 1.7 + i), PLATES[i], 0xffffff, appear);
    }

    private static void fusion(Point core, int i, double since) {
        if (since < 0 || since > 1.2) return;
        int tint = TransformScript.PLATE_TINTS[i];
        double fade = 1 - ease(since / 1.2);
        IntroCinematicClient.billboard(core, 3 + 5 * ease(since / .5), 3 + 5 * ease(since / .5), GLOW, tint, .9 * fade);
        IntroCinematicClient.billboard(core, 2.2, 2.2, FLASH, 0xffffff, fade * (1 - ease(since / .35)));
        double r = 1 + 7 * ease(since / 1.2);
        facing(core, r, r, RING, tint, .85 * fade, since * 1.4);
    }

    private static void halo(double lane, double t) {
        double k = TransformScript.halo(t);
        if (k < .01) return;
        Point at = TransformScript.gospelFace(lane, t).add(0, .55, .75);
        double breathe = .94 + .06 * Math.sin(t * 1.3);
        Point n = new Point(0, 0, -1);
        plane(at, n, 2.9 * breathe, RING, GOLD, .85 * k, t * .35);
        plane(at, n, 2.2 * breathe, RING, 0xfff3d0, .6 * k, -t * .5);
        IntroCinematicClient.billboard(at, 3.6, 3.6, GLOW, 0xffd98a, .35 * k);
    }

    private static void origin(double lane, double ledge, double t) {
        Point spot = TransformScript.gospelSpot(lane);

        double v = TransformScript.voidSky(t) * (1 - ease((t - TransformScript.O_END + 2) / 2));
        if (v > .01) for (int k = 0; k < 40; k++) {
            double ph = (t * (.07 + .04 * IntroCinematicClient.noise(k, 31)) + IntroCinematicClient.noise(k, 32)) % 1;
            Point at = spot.add((IntroCinematicClient.noise(k, 33) - .5) * 30, ph * 12, (IntroCinematicClient.noise(k, 34) - .5) * 30 - 2);
            IntroCinematicClient.billboard(at, .2, .2, GLOW, k % 5 == 0 ? GOLD : VIOLET, v * .8 * Math.sin(ph * Math.PI));
        }
        double call = t - TransformScript.O_CALL_AT;
        ripple(lane, t, call - TransformScript.DRAGON_CALL[0]);
        tear(lane, t, call - TransformScript.DRAGON_CALL[1]);
        distortion(lane, t, call - TransformScript.DRAGON_CALL[2]);

        double absorbed = call - TransformScript.DRAGON_ABSORBED;
        Point heart = spot.add(0, 3.4, 0);
        if (absorbed > -.3 && absorbed < 1.8) {
            double flash = absorbed < 0 ? ease((absorbed + .3) / .3) : 1 - ease(absorbed / 1.2);
            IntroCinematicClient.billboard(heart, 22, 22, GLOW, 0xf3e6ff, .95 * flash);
            IntroCinematicClient.billboard(heart, 8, 8, FLASH, 0xffffff, flash);
            if (absorbed > 0) {
                double r = 2 + 34 * ease(absorbed / 1.8);
                IntroCinematicClient.flat(spot.add(0, .05, 0), r, r, RING, VIOLET, .8 * (1 - absorbed / 1.8));
            }
        }

        double release = t - TransformScript.O_RELEASE;
        if (release > 0 && release < 1.4) {
            double k = Math.sin(Math.min(1, release / 1.4) * Math.PI);
            IntroCinematicClient.billboard(spot.add(0, 2, 0), 6, 9, GLOW, 0xffe9c4, .8 * k);
            IntroCinematicClient.axial(spot, spot.add(0, 30, 0), 1.6 * k, IntroCinematicClient.SHAFT, 0xfff2dc, .7 * k);
        }

        double rise = t - TransformScript.O_SUMMON;
        if (rise > -.6 && rise < 10) {
            double well = ease((rise + .6) / 1.2) * (1 - ease((rise - 6) / 3));
            Point abyss = new Point(lane, TransformScript.FLOOR - 6, ledge + 14);
            IntroCinematicClient.billboard(abyss, 72, 54, GLOW, VIOLET, .55 * well);
            IntroCinematicClient.billboard(abyss.add(0, 4, 0), 22, 16, GLOW, 0xd9c2ff, .4 * well);
            var giant = TransformScript.arrival(lane, ledge, Math.max(0, rise) * 20);
            for (int k = 0; k < 54; k++) {
                double ph = (t * (.5 + .3 * IntroCinematicClient.noise(k, 41)) + IntroCinematicClient.noise(k, 42)) % 1;
                Point at = giant.root().add((IntroCinematicClient.noise(k, 43) - .5) * 24 * giant.scale(),
                    -16 + 49 * ph, 10 + (IntroCinematicClient.noise(k, 44) - .5) * 20);
                if (at.y() < TransformScript.FLOOR - 8) continue;
                IntroCinematicClient.billboard(at, .25, .4, GLOW, k % 3 == 0 ? VIOLET : GOLD, well * Math.sin(ph * Math.PI));
            }
        }
    }

    private static void ripple(double lane, double t, double age) {
        if (age < -1 || age > 4) return;
        Point portal = TransformScript.dragon(lane, 0, t - age - 1e-3).add(0, 3.4, 0);
        double fade = ease((age + 1) / .6) * (1 - ease((age - 3) / 1));
        for (int k = 0; k < 4; k++) {
            double a = age + 1 - k * .55;
            if (a < 0) continue;
            double ph = (a % 2.2) / 2.2, r = 2 + 9 * ease(ph);
            facing(portal, r, r, RING, 0x78beff, .8 * fade * (1 - ph), a * .3);
        }
        for (int k = 0; k < 10; k++) {
            double a = k * Math.TAU / 10 + 1.6 * (1 - Math.exp(-Math.max(0, age + 1) * .8));
            Point at = portal.add(Math.cos(a) * 4.2, Math.sin(a * 2 + k) * 1.4, Math.sin(a) * 4.2);
            box(at, .3, .55, .16, a, k, TIME, 0xffffff, .85 * fade);
        }
    }

    private static void tear(double lane, double t, double age) {
        if (age < -1 || age > 4) return;
        Point base = TransformScript.dragon(lane, 1, t - age - 1e-3).add(0, .2, 0);
        double open = ease((age + 1) / .7) * (1 - ease((age - 2.8) / 1.2));
        for (int k = 0; k < 9; k++) {
            double y = k * .85, jag = (k % 2 == 0 ? 1 : -1) * (.35 + .3 * IntroCinematicClient.noise(k, 51));
            Point at = base.add(0, y + .4, jag * .3);
            double w = (.5 + .6 * Math.sin((k + 1) / 10d * Math.PI)) * open;
            box(at, .25, .9, w * 2.2, Math.PI / 2, jag * .6, RIFT, 0xffffff, .9 * open);
            box(at, .3, .8, w * .7, Math.PI / 2, jag * .6, RIFT, 0xffffff, open);
        }
        IntroCinematicClient.billboard(base.add(0, 3.8, 0), 5 * open, 9 * open, GLOW, 0xf0a6ff, .55 * open);
    }

    private static void distortion(double lane, double t, double age) {
        if (age < -1 || age > 4.4) return;
        Point at = TransformScript.dragon(lane, 2, t);
        double k = ease((age + 1) / .8) * (1 - ease((age - 3.2) / 1.2));
        for (int i = 0; i < 16; i++) {
            double a = i * Math.TAU / 16 + t * (.6 + .2 * IntroCinematicClient.noise(i, 61));
            double r = 3.2 + 1.2 * Math.sin(t * 1.3 + i);
            Point p = at.add(Math.cos(a) * r, 1.5 + 1.6 * Math.sin(a * 2 + t), Math.sin(a) * r);
            IntroCinematicClient.billboard(p, 3.4, 2.6, CLOUD_PUFF, 0x2a1636, .55 * k);
        }
        double warp = 1 + .12 * Math.sin(t * 7);
        facing(at.add(0, 2, 0), 9 * warp, 9 / warp, RING, 0xffba75, .55 * k, -t * .8);
        facing(at.add(0, 2, 0), 6 / warp, 6 * warp, RING, 0x5a2a7a, .7 * k, t * 1.1);
    }

    private static double ease(double x) { return FlightPath.ease(x); }

    private static void box(Point at, double w, double h, double d, double yaw, double roll, Skin skin, int tint, double alpha) {
        if (alpha < .012) return;
        Point fx = new Point(Math.cos(yaw), 0, -Math.sin(yaw)), fz = new Point(Math.sin(yaw), 0, Math.cos(yaw));
        Point x = fx.scale(Math.cos(roll)).add(UP.scale(Math.sin(roll))), y = UP.scale(Math.cos(roll)).subtract(fx.scale(Math.sin(roll)));
        var ctx = IntroCinematicClient.ctx;
        BlockBox.draw(ctx.consumers(), ctx.matrixStack().peek().getPositionMatrix(), v(IntroCinematicClient.camera), skin,
            v(at), v(x), v(y), v(fz), w, h, d, tint, alpha);
    }

    private static Vector3d v(Point p) { return new Vector3d(p.x(), p.y(), p.z()); }

    private static void facing(Point p, double w, double h, Identifier texture, int tint, double alpha, double spin) {
        plane(p, IntroCinematicClient.camera.subtract(p).norm(), w, h, texture, tint, alpha, spin);
    }

    private static void plane(Point p, Point normal, double size, Identifier texture, int tint, double alpha, double spin) {
        plane(p, normal, size, size, texture, tint, alpha, spin);
    }

    private static void plane(Point p, Point normal, double w, double h, Identifier texture, int tint, double alpha, double spin) {
        Point right = Math.abs(normal.y()) > .95 ? new Point(1, 0, 0) : normal.cross(UP).norm();
        Point up = right.cross(normal).norm();
        Point r = right.scale(Math.cos(spin)).add(up.scale(Math.sin(spin))), u = up.scale(Math.cos(spin)).subtract(right.scale(Math.sin(spin)));
        IntroCinematicClient.quad(p.subtract(u.scale(h / 2)), p.add(u.scale(h / 2)), r, w, texture, tint, alpha);
    }
}
