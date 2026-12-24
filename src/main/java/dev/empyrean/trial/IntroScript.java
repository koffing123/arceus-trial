package dev.empyrean.trial;

import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class IntroScript {
    private IntroScript() {}

    public static final double FLOOR = ArenaLayout.ARENA_Y + 1;
    public static final double START_Z = 79.5, END_Z = ArenaLayout.BOSS_Z + .5, PLAYER_Z = ArenaLayout.CHALLENGER_Z + .5;

    public static final double DRIFT = 1.0, WALK_Z = END_Z + DRIFT;

    public static final double WALK_AT = 4.2, WALK_TIME = 9.8, ACCEL = 1.8, DECEL = 2.4;

    public static final int CYCLES = 4;

    public static final double PHASE0 = 0.46;
    public static final double[] PLANTS = {0.0, 0.2, 0.5, 0.705};

    public static final double BEAM_AT = 14.3, RISE_AT = 15.0, RISE = 3.4, HOVER = 3.6,
        DESCEND_AT = 22.4, DESCEND = 2.8, LAND_AT = DESCEND_AT + DESCEND, BEAM_FADE = 2.4;

    public static final double CLIP_LENGTH = 22.3;

    public static final double ROAR_AT = 47.7, END = 54.4;

    public record Line(double at, String key) {}
    public static final Line[] LINES = {
        new Line(19.6, "intro_silence"),
        new Line(24.3, "intro_climbed"),
        new Line(30.1, "intro_first"),
        new Line(36.2, "intro_plates"),
        new Line(42.9, "intro_order"),
        new Line(48.3, "intro_worthy"),
    };

    public static final double[] CUTS = {0, 5.2, 9.0, 12.0, 14.6, 19.0, 23.9, 29.8, 35.9, 42.6, 47.6};

    private static final double STEP = .005;
    private static final double[] DISTANCE;
    private static final double SPEED;
    static {
        int n = (int)Math.round(WALK_TIME / STEP);
        double[] d = new double[n + 1];
        for (int i = 1; i <= n; i++) {
            double a = profile((i - 1) * STEP), b = profile(i * STEP);
            d[i] = d[i - 1] + (a + b) * STEP / 2;
        }
        SPEED = (START_Z - WALK_Z) / d[n];
        for (int i = 0; i <= n; i++) d[i] *= SPEED;
        DISTANCE = d;
    }

    static double profile(double t) {
        if (t <= 0 || t >= WALK_TIME) return 0;
        return smooth(t / ACCEL) * smooth((WALK_TIME - t) / DECEL);
    }

    private static double smooth(double x) { double u = FlightPath.clamp(x); return u * u * (3 - 2 * u); }

    public static double cruise() { return SPEED; }

    public static double walked(double w) {
        if (w <= 0) return 0;
        double i = w / STEP;
        int k = (int)Math.floor(i);
        if (k >= DISTANCE.length - 1) return DISTANCE[DISTANCE.length - 1];
        return DISTANCE[k] + (DISTANCE[k + 1] - DISTANCE[k]) * (i - k);
    }

    private static double soft(double x) { double u = FlightPath.clamp(x); return u * u * u * (10 + u * (6 * u - 15)); }

    public static double hover(double t) { return soft((t - RISE_AT) / RISE) * (1 - soft((t - DESCEND_AT) / DESCEND)); }

    public static double height(double t) {
        double bob = .14 * Math.sin((t - RISE_AT - RISE) * Math.TAU / 3.6) * soft((t - RISE_AT - 2.2) / 1.6) * (1 - soft((t - DESCEND_AT + 1.2) / 1.4));
        return HOVER * hover(t) + bob;
    }

    public static double drift(double t) { return DRIFT * soft((t - RISE_AT - .4) / (LAND_AT - RISE_AT - .9)); }

    public static Point boss(double laneX, double t) {
        return new Point(laneX, FLOOR + height(t), START_Z - walked(t - WALK_AT) - drift(t));
    }

    public static Point ground(double laneX, double t) {
        return new Point(laneX, FLOOR, START_Z - walked(t - WALK_AT) - drift(t));
    }

    public static double beam(double t) {
        if (t < BEAM_AT) return 0;
        return FlightPath.clamp((t - BEAM_AT) / .35) * (1 - soft((t - LAND_AT + .2) / BEAM_FADE));
    }

    public static double phase(double t) {
        return PHASE0 + walked(t - WALK_AT) / ((START_Z - WALK_Z) / CYCLES);
    }

    public static Point player(double laneX) { return new Point(laneX, FLOOR, PLAYER_Z); }

    private static final double FACE_UP = 4.75, FACE_AHEAD = 1.75;

    static Point face(double laneX, double t) {

        double lift = .35 * hover(t) + .12 * smooth((t - (WALK_AT + WALK_TIME)) / 1.0) * (1 - smooth((t - LAND_AT) / 2));
        return boss(laneX, t).add(0, 2 * (FACE_UP + lift), -2 * FACE_AHEAD);
    }

    public static int shotAt(double t) {
        int s = 0;
        while (s + 1 < CUTS.length && t >= CUTS[s + 1]) s++;
        return s + 1;
    }

    public static Shot shot(double laneX, double t) {
        int s = shotAt(t);
        double from = CUTS[s - 1], to = s < CUTS.length ? CUTS[s] : END;
        double u = FlightPath.clamp((t - from) / (to - from)), e = FlightPath.ease(u);
        Point b = boss(laneX, t), g = ground(laneX, t), f = face(laneX, t), p = player(laneX);
        Point chest = p.add(0, 1.3, 0);
        return switch (s) {
            case 1 -> new Shot(new Point(laneX + 13.0 - 4.6 * e, FLOOR + 15.4 - 4.5 * e, 13.5 + 5.4 * e),
                p.add(0, 1, 0).mix(b.add(0, 6, 0), .56 + .14 * e));
            case 2 -> new Shot(b.add(6.8 - e, 1, -18.8 + 3.2 * e), f.add(0, -1.4, 0));
            case 3 -> new Shot(b.add(-14.4 + .8 * e, 7.8, -5.6 + 6.8 * u), b.add(0, 7.8, -1.6 + 1.6 * u));
            case 4 -> new Shot(b.add(6.8, 13.4 - .6 * e, 13.2 - .8 * e), chest.mix(b.add(0, 6, 0), .1));

            case 5 -> new Shot(new Point(laneX + 2.3 - .5 * e, FLOOR + .35 + .65 * e, 31.6 + 1.9 * e),
                b.add(0, 6.6 + e, 0));

            case 6 -> new Shot(g.add(-12.4 + 2.6 * e, .6 + .4 * e, -10.8 + 1.2 * e), b.add(0, 6.4, -.8));

            case 7 -> new Shot(g.add(12.0 - 1.2 * e, 2.4 + .6 * e, -13.8 + 2.0 * e), b.add(0, 6.0, -1.0));
            case 8 -> new Shot(f.add(2.3 - 1.6 * e, -.8 + .56 * e, -17.2 + 12.2 * e), f.add(0, -.1 * (1 - e), 0));
            case 9 -> new Shot(b.add(-7.4 + .6 * e, 12.0 - .4 * e, 3.2 - e), chest);
            case 10 -> new Shot(f.add(6.2 - .9 * e, -1.9 + .3 * e, -5.5 + .9 * e), f.add(0, -.1, 0));
            default -> climax(laneX, t, u, b, f);
        };
    }

    private static Shot climax(double laneX, double t, double u, Point b, Point f) {
        double pull = FlightPath.ease((t - (ROAR_AT + 1.2)) / 4.6);
        Point near = f.add(4.4, -3.6, -13.2), wide = new Point(laneX + 10.5, FLOOR + 1.0, 29.5);
        Point eye = near.mix(wide, pull);
        Point aim = f.add(0, .3, 0).mix(b.add(0, 6.6, 0), pull);

        double k = t - (ROAR_AT + .25);
        if (k > 0 && k < 1.2) {
            double amp = .085 * (1 - k / 1.2) * (1 - k / 1.2);
            eye = eye.add(amp * Math.sin(k * 57), amp * .7 * Math.sin(k * 71 + 1.3), amp * .5 * Math.sin(k * 43 + .4));
        }
        return new Shot(eye, aim);
    }

    public static int endTicks() { return (int)Math.ceil(END * 20); }
}
