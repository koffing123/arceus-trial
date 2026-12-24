package dev.empyrean.trial;

import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class TransformScript {
    private TransformScript() {}

    public static final int INTRO = 0, GOSPEL = 1, ORIGIN = 2;

    public static final double FLOOR = IntroScript.FLOOR, BOSS_Z = IntroScript.END_Z, PLAYER_Z = IntroScript.PLAYER_Z;

    public record Line(double at, String key) {}

    private static double soft(double x) { double u = FlightPath.clamp(x); return u * u * u * (10 + u * (6 * u - 15)); }
    private static double smooth(double x) { double u = FlightPath.clamp(x); return u * u * (3 - 2 * u); }

    public static final double G_START_HOVER = 1.65, G_DROP_AT = .35, G_DROP = 1.2;

    public static final double G_SHATTER = .35, G_RECOIL = .3, G_CRY = 2.7;

    public static final double G_PLATES_AT = 3.2, G_PLATE_STAGGER = .45, G_PLATE_RISE = 2.2;

    public static final double G_BEAM_AT = 8.6, G_LIFT_AT = 8.8, G_LIFT = 4.6, G_HIGH = 4.4;

    public static final double[] G_FUSE = {15.0, 16.6, 18.2, 19.8};
    public static final double G_FUSE_TIME = .9;

    public static final double G_ENGULF_AT = 20.9, G_MORPH = 25.0, G_HALO_AT = 25.3, G_EYES = 29.2;

    public static final double G_DESCEND_AT = 31.7, G_DESCEND = 4.6, G_LAND = G_DESCEND_AT + G_DESCEND;
    public static final double G_END = 49.8;
    public static final double[] G_CUTS = {0, 4.6, 9.0, 14.2, 21.8, 28.4, 31.9, 37.8, 42.8};
    public static final Line[] G_LINES = {
        new Line(4.9, "transform_gospel_plates"),
        new Line(32.9, "transform_gospel_true"),
        new Line(38.8, "transform_gospel_alone"),
        new Line(44.2, "transform_gospel_balm"),
    };

    public static final int[] PLATE_TINTS = {0xffeaac, 0xff8052, 0x82dcff, 0xadd983};

    public static double gospelHeight(double t) {
        double drop = G_START_HOVER * (1 - soft((t - G_DROP_AT) / G_DROP));
        double lift = G_HIGH * soft((t - G_LIFT_AT) / G_LIFT) * (1 - soft((t - G_DESCEND_AT) / G_DESCEND));
        double bob = .16 * Math.sin((t - G_LIFT_AT - G_LIFT) * Math.TAU / 4.2)
            * soft((t - G_LIFT_AT - G_LIFT + 1.5) / 1.5) * (1 - soft((t - G_DESCEND_AT + 1) / 1.2));
        return drop + lift + bob;
    }

    public static double gospelAir(double t) {
        return Math.max(1 - soft((t - G_DROP_AT) / G_DROP), soft((t - G_LIFT_AT) / G_LIFT) * (1 - soft((t - G_DESCEND_AT) / G_DESCEND)));
    }

    public static Point gospelBoss(double lane, double t) { return new Point(lane, FLOOR + gospelHeight(t), BOSS_Z); }

    public static Point core(double lane, double t) { return gospelBoss(lane, t).add(0, 6.0 - 4.0 * morphed(t), 1 - .5 * morphed(t)); }

    private static double morphed(double t) { return smooth((t - G_MORPH + .3) / 1.2); }

    public static Point gospelFace(double lane, double t) {
        double m = morphed(t);
        return gospelBoss(lane, t).add(0, 7.0 - 4.5 * m, -.9 + .34 * m);
    }

    private static final double STEP = .005;
    private static final double[] SPIN;
    static {
        int n = (int)Math.ceil(60 / STEP);
        SPIN = new double[n + 1];
        for (int i = 1; i <= n; i++) SPIN[i] = SPIN[i - 1] + STEP * (omega((i - .5) * STEP));
    }

    private static double omega(double t) { return .5 + 1.2 * smooth((t - G_LIFT_AT) / 5) - .6 * smooth((t - 22) / 2); }
    private static double spin(double t) {
        double i = Math.max(0, t) / STEP; int k = (int)Math.floor(i);
        if (k >= SPIN.length - 1) return SPIN[SPIN.length - 1];
        return SPIN[k] + (SPIN[k + 1] - SPIN[k]) * (i - k);
    }

    public static double plateFrom(int i) { return G_PLATES_AT + G_PLATE_STAGGER * i; }
    public static double plateFused(int i) { return G_FUSE[i] + G_FUSE_TIME; }

    public static Point plate(double lane, int i, double t) {
        double from = plateFrom(i);
        if (t < from || t >= plateFused(i)) return null;
        double rise = soft((t - from) / G_PLATE_RISE);
        double radius = 11.2 - 3.4 * smooth((t - G_LIFT_AT) / 5);
        double angle = Math.PI / 4 + i * Math.PI / 2 + spin(t) - spin(from);
        Point c = core(lane, t);
        Point floor = new Point(lane + Math.cos(angle) * radius, FLOOR + .25, BOSS_Z + Math.sin(angle) * radius);
        Point orbit = c.add(Math.cos(angle) * radius, .55 * Math.sin(2 * angle + i), Math.sin(angle) * radius);
        Point at = floor.mix(orbit, rise);
        double k = FlightPath.clamp((t - G_FUSE[i]) / G_FUSE_TIME);
        return k <= 0 ? at : at.mix(c, k * k);
    }

    public static double engulf(double t) { return soft((t - G_ENGULF_AT) / 3.9) * (1 - soft((t - G_MORPH - .1) / 1.6)); }

    public static double halo(double t) { return soft((t - G_HALO_AT) / 1.5); }

    public static double gospelBeam(double t) {
        if (t < G_BEAM_AT) return 0;
        return FlightPath.clamp((t - G_BEAM_AT) / .35) * (1 - soft((t - G_LAND + .4) / 2.6));
    }

    public static Shot gospelShot(double lane, double t) {
        int s = shotAt(G_CUTS, t);
        double from = G_CUTS[s - 1], to = s < G_CUTS.length ? G_CUTS[s] : G_END;
        double u = FlightPath.clamp((t - from) / (to - from)), e = FlightPath.ease(u);
        Point b = gospelBoss(lane, t), g = new Point(lane, FLOOR, BOSS_Z), c = core(lane, t), f = gospelFace(lane, t);
        Point p = IntroScript.player(lane);
        return switch (s) {

            case 1 -> new Shot(g.add(13.6 - 1.4 * e, 5.4 + .6 * e, -18.8 + 2.0 * e), b.add(0, 5.8, 0));

            case 2 -> new Shot(new Point(lane - 3.2 + .8 * e, FLOOR + 2.0 + 1.4 * e, 25.4 + 1.0 * e), b.add(0, 5.2, 0).mix(p.add(0, 1, 0), .26 + .1 * e));

            case 3 -> new Shot(g.add(-14.8 + 2.4 * e, 1.1 + .7 * e, -18.0 + 2.0 * e), b.add(0, 6.4, 0));

            case 4 -> {
                double a = Math.toRadians(-62 + 34 * e);
                yield new Shot(c.add(20.6 * Math.sin(-a), .8 - .3 * e, -20.6 * Math.cos(a)), c.add(0, -.2, 0));
            }

            case 5 -> {
                double a = Math.toRadians(28 - 128 * u);
                double r = 18.6 - 9.6 * smooth((t - G_MORPH) / 3.4);
                yield new Shot(c.add(r * Math.sin(a), 1.0 + .5 * Math.sin(u * Math.PI), -r * Math.cos(a)), c.add(0, .35, 0));
            }

            case 6 -> new Shot(f.add(.55 - .3 * e, .06, -3.7 + .7 * e), f.add(0, -.05, 0));

            case 7 -> new Shot(g.add(-7.6 + 1.2 * e, .9 + .3 * e, -7.6 + 1.4 * e), b.add(0, 1.7, 0));

            case 8 -> new Shot(f.add(1.4 - .6 * e, -.3 + .12 * e, -6.6 + 2.4 * e), f.add(0, -.25, 0));

            default -> new Shot(new Point(lane + 2.0, FLOOR + 2.5, 31.6).mix(new Point(lane + 5.4, FLOOR + 6.2, 26.4), e),
                b.add(0, 1.8, 0).mix(p.add(0, 1, 0), .22).mix(p.add(0, 1, 0).mix(b, .44).add(0, 1, 0), e));
        };
    }

    public static final double O_RECOIL = .3, O_CALL_AT = 3.0;

    public static final double[] DRAGON_CALL = {4.15, 7.88, 11.62};
    public static final double DRAGON_WALK = 2.72, DRAGON_LIGHT = 15.52, DRAGON_ORBIT = 16.80, DRAGON_ABSORBED = 21.02;

    public static final double O_RELEASE = 24.1, O_SUMMON = 25.2;

    public static final double O_SHAKE_AT = 21.5;
    public static final double O_END = 49.4;
    public static final double[] O_CUTS = {0, 3.3, 6.8, 10.53, 14.27, 18.45, 24.4, 31.0, 36.4, 42.0};
    public static final Line[] O_LINES = {
        new Line(3.4, "arceus_creation_call"),
        new Line(18.8, "arceus_creation_union"),
        new Line(30.8, "transform_origin_void"),
        new Line(37.0, "transform_origin_small"),
        new Line(42.5, "arceus_creation_risen"),
    };

    public static final int ARRIVAL = 138;
    public static final double PLATFORM = ArenaLayout.ARENA_Y + 1.025;
    private static final double DEEP = ArenaLayout.ARENA_Y - 29;

    public record Pose(Point root, double yaw, double scale) {}
    public static Pose arrival(double center, double ledge, double ageTicks) {
        double lift = smooth((ageTicks - 9) / 88.0), face = smooth((ageTicks - 45) / 49.0), reach = smooth((ageTicks - 64) / 38.0);
        double grow = .4 + .6 * smooth((ageTicks - 4) / 90.0);
        return new Pose(new Point(center + 3.4 * (1 - face), DEEP + (PLATFORM - DEEP) * lift, ledge + 3.1 * (1 - reach)),
            82 + 98 * face, grow);
    }

    public static Point gospelSpot(double lane) { return new Point(lane, FLOOR, BOSS_Z); }

    public static Point originBoss(double lane, double ledge, double t) {
        if (t < O_SUMMON) return gospelSpot(lane);
        return arrival(lane, ledge, (t - O_SUMMON) * 20).root();
    }

    public static Point giantFace(double lane, double ledge, double t) {
        Pose a = arrival(lane, ledge, Math.max(0, t - O_SUMMON) * 20);
        double k = 2 * a.scale();
        double yaw = Math.toRadians(a.yaw());

        return a.root().add(Math.sin(yaw) * 8.1 * k, 7.4 * k, -Math.cos(yaw) * 8.1 * k);
    }

    public static Point dragon(double lane, int d, double t) {
        double age = t - O_CALL_AT - DRAGON_CALL[d];
        double dir = switch (d) { case 0 -> 0; case 1 -> Math.PI; default -> Math.PI / 2; };
        boolean flying = d == 2;
        Point floor = new Point(lane, FLOOR, BOSS_Z);
        Point entry = floor.add(11.8 * Math.cos(dir), flying ? 8.7 : 0, 11.8 * Math.sin(dir));
        Point spot = floor.add(5.8 * Math.cos(dir), flying ? 3.7 : 0, 5.8 * Math.sin(dir));

        double travel = smooth(age / DRAGON_WALK);
        Point at = entry.mix(spot, travel);
        return flying ? at : at.add(0, 0, -2.5 * (1 - smooth((travel - .52) / .48)));
    }

    public static double voidSky(double t) { return soft((t - .4) / 3.2); }

    public static double tremor(double t) {
        double build = smooth((t - O_SHAKE_AT) / 2.6) * .35;
        double rise = soft((t - O_SUMMON - .4) / 1.2) * (1 - soft((t - O_SUMMON - 5.0) / 1.6));
        double grip = Math.max(0, 1 - Math.abs(t - (O_SUMMON + 106 / 20d)) / .5);
        return Math.min(1, build * (1 - soft((t - O_SUMMON - 5.4) / 1.4)) + .65 * rise + .5 * grip);
    }

    public static Shot originShot(double lane, double ledge, double t) {
        int s = shotAt(O_CUTS, t);
        double from = O_CUTS[s - 1], to = s < O_CUTS.length ? O_CUTS[s] : O_END;
        double u = FlightPath.clamp((t - from) / (to - from)), e = FlightPath.ease(u);
        Point g = gospelSpot(lane), p = IntroScript.player(lane), face = giantFace(lane, ledge, t);
        Shot shot = switch (s) {

            case 1 -> new Shot(g.add(3.2 - .4 * e, 1.4, -6.0 + .7 * e), g.add(0, 1.8, 0));

            case 2 -> new Shot(g.add(-1.8 + .4 * e, .45, -6.6 + 1.0 * e), g.add(0, 2.9 + .3 * e, 0));

            case 3, 4 -> {
                int d = s - 3;
                double side = d == 0 ? 1 : -1;
                Point eye = g.add(side * (1.0 + .50 * e), (d == 0 ? 1.55 : 1.85) + .32 * e, -5.25 - 1.3 * e);
                yield new Shot(eye, dragon(lane, d, t).add(0, d == 0 ? 2.4 : 2.6, 0));
            }

            case 5 -> new Shot(g.add(5.7 - 1.1 * e, 4.4 - 1.1 * e, -8.4 + 1.3 * e),
                dragon(lane, 2, t).add(0, 1.2, 0));

            case 6 -> {
                double a = Math.toRadians(-38 + 60 * e);
                yield new Shot(g.add(12.0 * Math.sin(a), 2.0 + 1.0 * e, -12.0 * Math.cos(a)), g.add(0, 3.4, 0));
            }

            case 7 -> {
                Point ledgeAim = g.add(0, 2.4, 0).mix(new Point(lane, FLOOR + 4, ledge + 2), .4 + .2 * e);
                yield new Shot(new Point(lane - 4.0 + 1.0 * e, FLOOR + 1.1 + .8 * e, 31.2 - .8 * e),
                    ledgeAim.mix(face.add(0, -2, 0), .8 * smooth((t - O_SUMMON - 3.4) / 2.4)));
            }

            case 8 -> new Shot(new Point(lane + 3.6 - .6 * e, FLOOR + .5, 48.0 + 3.2 * e), face.add(0, -1.5, 0));

            case 9 -> new Shot(face.add(3.2 - 1.6 * e, -2.0 + e, -36.0 + 8.0 * e), face.add(0, -.4, 0));

            default -> {

                Point start=face.add(1.6,-1.0,-28);
                Point back=start.mix(new Point(lane+3.8,FLOOR+1.45,20),u*(1.09-.09*u));
                double y=start.y()+(FLOOR+1.45-start.y())*smooth(u/.87);
                yield new Shot(new Point(back.x(),y,back.z()),
                    face.add(0,-.4,0).mix(p.add(0,1,0).mix(face,.36),smooth(u/.8)));
            }
        };
        return shake(shot, t, tremor(t));
    }

    private static Shot shake(Shot shot, double t, double k) {
        if (k < 1e-4) return shot;
        double amp = .07 * k;
        Point d = new Point(amp * (Math.sin(t * 37) + .5 * Math.sin(t * 61 + 1.1)) / 1.5,
            amp * .8 * (Math.sin(t * 43 + .6) + .5 * Math.sin(t * 71)) / 1.5,
            amp * .5 * Math.sin(t * 29 + 2.1));
        return new Shot(shot.eye().add(d), shot.target().add(d.scale(.4)));
    }

    static int shotAt(double[] cuts, double t) {
        int s = 0;
        while (s + 1 < cuts.length && t >= cuts[s + 1]) s++;
        return s + 1;
    }

    public static double end(int scene) { return scene == GOSPEL ? G_END : scene == ORIGIN ? O_END : IntroScript.END; }
    public static int endTicks(int scene) { return (int)Math.ceil(end(scene) * 20); }
    public static Line[] lines(int scene) { return scene == GOSPEL ? G_LINES : O_LINES; }

    public static int shotAt(int scene, double t) {
        return scene == GOSPEL ? shotAt(G_CUTS, t) : scene == ORIGIN ? shotAt(O_CUTS, t) : IntroScript.shotAt(t);
    }

    public static Shot shot(int scene, double lane, double ledge, double t) {
        return scene == GOSPEL ? gospelShot(lane, t) : scene == ORIGIN ? originShot(lane, ledge, t) : IntroScript.shot(lane, t);
    }

    public static Point boss(int scene, double lane, double ledge, double t) {
        return scene == GOSPEL ? gospelBoss(lane, t) : scene == ORIGIN ? originBoss(lane, ledge, t) : IntroScript.boss(lane, t);
    }

    public static double reach(int scene, double t) { return scene == ORIGIN && t >= O_SUMMON ? 96 : 24; }
}
