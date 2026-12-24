package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Climb;
import dev.empyrean.trial.finale.DiveRam;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import dev.empyrean.trial.finale.SolarBattle;

final class EscapeChoreography {
    private EscapeChoreography() {}

    static final int LEFT = EscapeClient.LEFT, RIGHT = EscapeClient.RIGHT, UP = EscapeClient.UP, DOWN = EscapeClient.DOWN;
    static final Point UPWARD = new Point(0, 1, 0);

    static final Point PICKUP_SPOT = new Point(.5, SolarBattle.Y + .05, 41);

    static final Point HOVER = new Point(.5, SolarBattle.Y + 2, SolarBattle.FOE_Z);
    static final Point GOD = new Point(.5, 266, 12);

    static final double CHEST = 10, MUZZLE = 13;

    static final double PICKUP = 6.4, GRAB = Climb.GRAB, LIFT = Climb.LIFT;

    static final double SPEED = 17;

    static final double R_END = 27, R_GROW = 13, R_TIME = 14;

    static final double LEAN = .4;

    record Pose(Point at, Point forward, double bank) {}

    static Point chest(Point feet) { return feet.add(0, CHEST, 0); }

    static double radius(double c) { return R_END + R_GROW * Math.exp(-Math.max(0, c) / R_TIME); }

    static double angle(double c) {
        double a = R_END, b = R_GROW, k = 1 / R_TIME;
        return Math.PI / 2 + SPEED / a * (c + R_TIME * Math.log((a + b * Math.exp(-k * c)) / (a + b)));
    }

    static double height(double c) { return 8 * Math.sin(c * .23) + 3 * Math.sin(c * .61 + 1); }

    static Point god(double t) {
        Point drift = new Point(1.5 * Math.sin(t * .37), 1.2 * Math.sin(t * .61), 1.5 * Math.cos(t * .29));
        return HOVER.mix(GOD, FlightPath.ease((t - .8) / (PICKUP - .8))).add(drift.scale(FlightPath.ease(t / PICKUP)));
    }

    static Point orbit(double c) {
        double r = radius(c), a = angle(c);
        return chest(GOD).add(r * Math.cos(a), height(c), r * Math.sin(a));
    }

    private static Point velocity(java.util.function.DoubleFunction<Point> path, double t) {
        return path.apply(t + .025).subtract(path.apply(t - .025)).scale(20);
    }

    static double smooth(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * u * (u * (6 * u - 15) + 10);
    }

    private static double bump(double u) {
        if (u <= 0 || u >= 1) return 0;
        double s = Math.sin(Math.PI * u);
        return s * s;
    }

    static double envelope(double m) {
        if (m <= 0 || m >= EscapeClient.MANEUVER_TIME) return 0;
        return -.12 * bump(m / .5) + smooth((m - .25) / 1.0) - smooth((m - 1.45) / 1.0)
            - .05 * bump((m - 2.0) / .6);
    }

    static Point maneuver(int dir, double m, Point forward, Point out) {
        if (dir < 0 || m < 0 || m >= EscapeClient.MANEUVER_TIME) return new Point(0, 0, 0);
        double e = envelope(m);
        Point left = UPWARD.cross(forward).norm();
        return switch (dir) {

            case LEFT -> left.scale(2.3 * e).add(UPWARD.scale(.9 * e * Math.sin(Math.PI * smooth(m / 2.2))));

            case RIGHT -> out.scale(5 * e).add(UPWARD.scale(.6 * e));

            case UP -> UPWARD.scale(4.5 * e).add(out.scale(.8 * e));

            default -> UPWARD.scale(-4.5 * e).add(out.scale(.8 * e));
        };
    }

    static double maneuverRoll(int dir, double m, double towardOut) {
        if (dir < 0 || m < 0 || m >= EscapeClient.MANEUVER_TIME) return 0;
        return switch (dir) {

            case LEFT -> -1.5 * envelope(m);
            case RIGHT -> Math.signum(towardOut) * .55 * envelope(m);
            default -> 0;
        };
    }

    static Point shove(double h, Point forward) {
        if (h < 0 || h >= 1.8) return new Point(0, 0, 0);
        double s = smooth(h / .35) * (1 - smooth((h - .45) / 1.35));
        return forward.scale(-1.2 * s).add(0, -.8 * s, 0);
    }

    static Point carrier(double t, int dir, double m, double h) {
        return carrier(t, dir, m, -1, 0, h);
    }

    static Point carrier(double t, int dir, double m, int dir2, double m2, double h) {

        if (t < LIFT) return Climb.mountRoot(PICKUP_SPOT, t);
        if (t < PICKUP) {

            double d = PICKUP - LIFT, s = (t - LIFT) / d;
            Point p0 = Climb.mountRoot(PICKUP_SPOT, LIFT), p1 = orbit(0);
            Point m0 = Climb.mountHeading().scale(6 * d), m1 = velocity(EscapeChoreography::orbit, 0).scale(d);
            double s2 = s * s, s3 = s2 * s;
            return p0.scale(2 * s3 - 3 * s2 + 1).add(m0.scale(s3 - 2 * s2 + s)).add(p1.scale(-2 * s3 + 3 * s2)).add(m1.scale(s3 - s2));
        }
        double c = t - PICKUP;
        Point at = orbit(c);
        Point forward = velocity(EscapeChoreography::orbit, c).norm();
        Point out = at.subtract(chest(GOD)).add(0, -height(c), 0).norm();
        return at.add(maneuver(dir, m, forward, out)).add(maneuver(dir2, m2, forward, out)).add(shove(h, forward));
    }

    static Pose carrierPose(double t, int dir, double m, double h) {
        return carrierPose(t, dir, m, -1, 0, h);
    }

    static Pose carrierPose(double t, int dir, double m, int dir2, double m2, double h) {
        Point at = carrier(t, dir, m, dir2, m2, h);
        Point forward;
        if (t < LIFT) forward = Climb.mountForward(PICKUP_SPOT, t);
        else {
            forward = carrier(t + .04, dir, m + .04, dir2, m2 + .04, h + .04)
                .subtract(carrier(t - .04, dir, m - .04, dir2, m2 - .04, h - .04)).norm();

            if (t < PICKUP) forward = Climb.mountHeading().mix(forward, smooth((t - LIFT) / .5)).norm();
        }
        Point god = chest(god(t));
        Point right = forward.cross(UPWARD).norm();
        Point toGod = god.subtract(at);
        double inward = toGod.norm().x() * right.x() + toGod.norm().z() * right.z();

        double side = Math.max(-1, Math.min(1, inward / .3));
        double lean = (t < PICKUP ? FlightPath.ease((t - LIFT) / (PICKUP - LIFT)) : 1) * LEAN * side;
        return new Pose(at, forward, lean + maneuverRoll(dir, m, -inward) + maneuverRoll(dir2, m2, -inward));
    }

    record Start(Point ray, Point forward, Point god) {
        static Start fallback() {
            return new Start(orbit(0), velocity(EscapeChoreography::orbit, 0).norm(), GOD);
        }

        DiveRam.Start dive() { return new DiveRam.Start(ray, forward, god); }
    }

    static final double CLIMB = DiveRam.CLIMB, HANG = DiveRam.HANG, IMPACT = DiveRam.IMPACT, FREEZE = DiveRam.FREEZE;

    static float yaw(Point d) { return (float)Math.toDegrees(Math.atan2(-d.x(), d.z())); }

    static float pitch(Point d) { return (float)Math.atan2(d.y(), Math.hypot(d.x(), d.z())); }

    static Point setdown(Point crater, double t) { return Climb.setdownRoot(crater, t); }

    static Point setdownForward(Point crater, double t) { return Climb.setdownForward(crater, t); }

    static final double AIM_MIN = Math.toRadians(12), AIM_MAX = Math.toRadians(30);

    static double aim(dev.empyrean.trial.finale.EscapeScript.Kind kind) {
        return switch (kind) {
            case TELEGRAPH, FINAL_CHARGE, DIALOGUE -> 1;
            case ESTABLISH, BARRAGE -> .5;
            case SETPIECE -> .35;
            default -> 0;
        };
    }

    static double dot(Point a, Point b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }

    static final double CLEAR = 21;

    static Point clear(Point eye, Point godFeet) {
        double y = Math.max(godFeet.y() + 2, Math.min(godFeet.y() + 22, eye.y()));
        Point core = new Point(godFeet.x(), y, godFeet.z());
        Point d = eye.subtract(core);
        double r = d.length();
        if (r >= CLEAR) return eye;
        Point dir = r < 1e-3 ? UPWARD : d.scale(1 / r);
        return core.add(dir.scale(CLEAR));
    }

    static Point flat(Point d) {
        Point p = new Point(d.x(), 0, d.z());
        return p.length() < 1e-4 ? new Point(0, 0, 1) : p.norm();
    }

    static Shot courtShot(Point crater, Point ray, double t) { return Climb.courtShot(crater, ray, t); }

    static Shot dialogueShot(Point crater) {
        return new Shot(crater.add(10, 8, -19), crater.add(0, 2.5, -1));
    }
}
