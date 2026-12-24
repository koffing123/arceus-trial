package dev.empyrean.trial.finale;

import dev.empyrean.trial.finale.FlightPath.Point;

public final class DiveRam {
    private DiveRam() {}

    public static final double CLIMB = 1.4, HANG = 1.75, IMPACT = 2.2, FREEZE = .12, STORM = 3.2, END = 6;

    public static final double RAY_SIZE = 1.58, GOD_SIZE = 2.7;

    public static final double CHEST = 10;

    public static final double SPEED = 17;

    public static final Point SNOUT = new Point(0, 15, -141), TARGET = new Point(13, 85.3, -13);

    public static final double POSE_YAW = 52;

    public static final Point GOD_PIVOT = new Point(8, 72, 0);

    public static double STRIKE_DOWN = 35, STRIKE_SIDE = 0;

    public static double TILT_BRACE = -3, TILT_PEAK = 9, TILT_HOLD = 5;

    public static double PRESS = -.6, PRESS_HIT = .4;

    private static final Point UP = new Point(0, 1, 0);

    public record Basis(Point forward, Point up) {
        public Point side() { return forward.cross(up); }

        public Point model(Point px, double size, double sx, double sy, double sz) {
            double k = size / 16;
            return side().scale(px.x() * sx * k).add(up.scale(px.y() * sy * k)).add(forward.scale(-px.z() * sz * k));
        }

        public Point model(Point px, double size) { return model(px, size, 1, 1, 1); }

        Point local(Point d) { return new Point(dot(d, side()), dot(d, up), dot(d, forward)); }

        Point world(Point l) { return side().scale(l.x()).add(up.scale(l.y())).add(forward.scale(l.z())); }

        static Basis of(Point forward, Point upHint) {
            Point f = forward.norm();
            Point u = upHint.subtract(f.scale(dot(upHint, f)));
            if (u.length() < 1e-4) u = Math.abs(f.y()) < .9 ? UP.subtract(f.scale(f.y())) : new Point(1, 0, 0);
            return new Basis(f, u.norm());
        }
    }

    public record Start(Point ray, Point forward, Point god) {}

    public record Frame(Point godFeet, Basis god, Point ray, Basis rayBasis, double sx, double sy, double sz,
                        double[] bend, double[] sway, Point look, Point contact, boolean locked, double wake,
                        double flash, double fall) {}

    public static Point chest(Point feet) { return feet.add(0, CHEST, 0); }

    public static Point away(Start start) {
        Point d = start.ray().subtract(chest(start.god()));
        Point flat = new Point(d.x(), 0, d.z());
        return flat.length() < 1e-3 ? new Point(0, 0, 1) : flat.norm();
    }

    static Point side(Point away) { return away.cross(UP).norm(); }

    public static double tilt(double s) {
        if (s < HANG) return 0;
        if (s < IMPACT) return TILT_BRACE * FlightPath.ease((s - HANG) / (IMPACT - HANG));
        double h = s - IMPACT - FREEZE;
        if (h <= 0) return TILT_BRACE;

        double drive = FlightPath.ease(h / .22);
        double settle = FlightPath.ease((h - .22) / .6);
        double base = TILT_BRACE + (TILT_PEAK - TILT_BRACE) * drive + (TILT_HOLD - TILT_PEAK) * settle;
        return base + 1.6 * Math.sin(1.9 * (h - .8)) * FlightPath.ease((h - .6) / .8);
    }

    static double roll(double s) {
        double h = s - IMPACT - FREEZE;
        return h <= 0 ? 0 : .10 * Math.sin(1.3 * h) * FlightPath.ease(h / .6);
    }

    static Basis godBasis(Point facing, double tiltDeg, double roll) {
        double a = Math.toRadians(tiltDeg);
        Point f = facing.scale(Math.cos(a)).add(UP.scale(Math.sin(a)));
        Point u = UP.scale(Math.cos(a)).subtract(facing.scale(Math.sin(a)));
        Point s = f.cross(u);
        u = u.scale(Math.cos(roll)).add(s.scale(Math.sin(roll)));
        return new Basis(f.norm(), u.norm());
    }

    static Basis hangBasis(Point down) { return Basis.of(down, UP); }

    static double fallTime(double s) { return Math.max(0, s - IMPACT - FREEZE); }

    static Point strike(Point away) {
        double d = Math.toRadians(STRIKE_DOWN), y = Math.toRadians(STRIKE_SIDE);
        Point side = side(away);
        Point flat = away.scale(-Math.cos(y)).add(side.scale(Math.sin(y)));
        return flat.scale(Math.cos(d)).add(UP.scale(-Math.sin(d))).norm();
    }

    static Point dorsal(Point strike) {
        Point u = UP.subtract(strike.scale(strike.y()));
        return u.norm();
    }

    public static Frame frame(Start start, double s) {
        Point gc = chest(start.god()), away = away(start);
        Point apex = gc.add(away.scale(16)).add(0, 24, 0);
        Point top = apex.add(0, 1.4, 0).add(away.scale(.8));
        Point side = side(away);
        double[] bend = new double[14], sway = new double[14];
        Point godFeet0 = start.god();

        Point facing = turn(away, -POSE_YAW * FlightPath.ease(s / HANG));
        Basis godUpright = godBasis(facing, 0, 0);

        if (s < CLIMB) {

            double u = s / CLIMB;
            Point m0 = start.forward().scale(SPEED * CLIMB), m1 = new Point(0, 3, 0).add(away.scale(-2));
            Point at = hermite(start.ray(), m0, apex, m1, u);
            Point next = hermite(start.ray(), m0, apex, m1, Math.min(1, u + .02));
            Point forward = next.subtract(at);
            forward = forward.length() < 1e-4 ? UP : forward.norm();

            forward = forward.mix(gc.subtract(at).norm(), FlightPath.ease((u - .55) / .45)).norm();
            return new Frame(godFeet0, godUpright, at, Basis.of(forward, UP), 1, 1, 1,
                bend, sway, gc.subtract(at).norm(), null, false, 0, 0, 0);
        }

        Point down = gc.subtract(apex).norm();
        if (s < HANG) {

            double u = FlightPath.ease((s - CLIMB) / (HANG - CLIMB));
            Point at = apex.add(0, 1.4 * u, 0).add(away.scale(.8 * u));
            for (int i = 0; i < 14; i++) bend[i] = .10 * u * Math.sin(i * .55);

            return new Frame(godFeet0, godUpright, at, hangBasis(down), 1, 1, 1, bend, sway,
                gc.subtract(at).norm(), null, false, 0, 0, 0);
        }

        double h = s - IMPACT;
        double sFrozen = h >= 0 && h < FREEZE ? IMPACT : s;
        double f = fallTime(sFrozen);
        Basis god = godBasis(facing, tilt(sFrozen), roll(sFrozen));
        Point strike = strike(away);
        Point pivot0 = godFeet0.add(godUpright.model(GOD_PIVOT, GOD_SIZE));
        double shove = 2.6 * FlightPath.ease(f / .45) + 1.4 * f;
        double drop = 9 * f * f + 14 * f + 1.1 * FlightPath.ease(f / .25);
        Point pivot = pivot0.add(strike.scale(shove)).add(0, -drop, 0);
        Point godFeet = pivot.subtract(god.model(GOD_PIVOT, GOD_SIZE));
        Point target = godFeet.add(god.model(TARGET, GOD_SIZE));

        Basis godAtImpact = godBasis(facing, tilt(IMPACT), 0);
        Point fL = godAtImpact.local(strike), uL = godAtImpact.local(dorsal(strike));
        Basis rayLocked = Basis.of(god.world(fL), god.world(uL));

        if (s < IMPACT) {

            double u = Math.pow((s - HANG) / (IMPACT - HANG), 2.4);
            Basis hang = hangBasis(down);
            Point snout0 = top.add(hang.model(SNOUT, RAY_SIZE));
            Point snout = snout0.mix(target.add(strike.scale(PRESS)), u).add(side.scale(1.6 * Math.sin(Math.PI * u)));
            Basis basis = Basis.of(down.mix(rayLocked.forward(), FlightPath.ease(u * 1.25)).norm(),
                hang.up().mix(rayLocked.up(), FlightPath.ease(u * 1.25)));
            Point root = snout.subtract(basis.model(SNOUT, RAY_SIZE));

            for (int i = 0; i < 14; i++) bend[i] = .10 * (1 - u) * Math.sin(i * .55);
            return new Frame(godFeet, god, root, basis, 1, 1, 1, bend, sway,
                target.subtract(snout).norm(), target, u > .9, 0, 0, 0);
        }

        double pulse = h < FREEZE ? 1 : squash(h - FREEZE);
        double sz = 1 - .10 * pulse, sxy = 1 + .05 * pulse;
        double press = PRESS + PRESS_HIT * Math.max(0, pulse);
        Point snout = target.add(rayLocked.forward().scale(press));
        Point root = snout.subtract(rayLocked.model(SNOUT, RAY_SIZE, sxy, sxy, sz));

        double settle = FlightPath.ease(f / .5);
        double t = sFrozen - IMPACT;
        for (int i = 0; i < 14; i++) {
            double shape = i < 3 ? -.16 : i < 7 ? .17 : i < 10 ? .02 : -.10;
            double wave = (.05 + .07 * i / 13.0) * Math.sin(5.2 * t - .55 * i) * FlightPath.ease(f / .7);
            double kink = i < 4 ? -.12 * pulse : 0;
            bend[i] = shape * settle + wave + kink;
            sway[i] = (.03 + .05 * i / 13.0) * Math.sin(3.1 * t - .45 * i + 1) * settle;
        }
        double wake = FlightPath.ease(f / .6);
        double flash = h < FREEZE ? 1 : Math.max(0, 1 - (h - FREEZE) / .35);
        return new Frame(godFeet, god, root, rayLocked, sxy, sxy, sz, bend, sway, null, target, true, wake, flash, f);
    }

    public static FlightPath.Shot camera(Start start, Frame frame, double s) {
        Point gc = chest(start.god()), away = away(start);
        Point side = side(away);
        if (s < IMPACT) {
            Point a = gc.add(side.scale(50)).add(away.scale(10)).add(0, 8, 0);
            Point b = gc.add(side.scale(34)).add(away.scale(-4)).add(0, -7, 0);
            double u = FlightPath.ease((s - 1.2) / .55);
            Point snout = frame.ray().add(frame.rayBasis().model(SNOUT, RAY_SIZE));
            Point target = snout.mix(gc, .45 + .1 * u);
            return new FlightPath.Shot(a.mix(b, u), target);
        }
        Point contact = frame.contact();
        Point body = contact.subtract(frame.rayBasis().forward().scale(11));
        Point centre = contact.mix(body, CAM_MIX).add(0, -1.5, 0);

        double turn = Math.toRadians(CAM_TURN - 12 * FlightPath.ease((s - IMPACT) / 3.4));
        Point around = side.scale(CAM_SIDE * Math.cos(turn)).add(away.scale(Math.sin(turn)));
        Point eye = centre.add(around.scale(CAM_DIST)).add(0, CAM_LIFT, 0);
        return new FlightPath.Shot(eye, centre);
    }

    public static double CAM_TURN = 40, CAM_SIDE = -1, CAM_DIST = 44, CAM_LIFT = 9, CAM_MIX = .85;

    static double squash(double x) {
        if (x <= 0) return 1;
        return Math.exp(-9 * x) * Math.cos(8.5 * x) * (1 - FlightPath.ease((x - .45) / .2));
    }

    static Point hermite(Point a, Point av, Point b, Point bv, double u) {
        double u2 = u * u, u3 = u2 * u;
        return a.scale(2 * u3 - 3 * u2 + 1).add(av.scale(u3 - 2 * u2 + u)).add(b.scale(-2 * u3 + 3 * u2)).add(bv.scale(u3 - u2));
    }

    static Point turn(Point d, double degrees) {
        double a = Math.toRadians(degrees);
        return d.scale(Math.cos(a)).add(d.cross(UP).scale(Math.sin(a))).norm();
    }

    static Point flat(Point d) {
        Point p = new Point(d.x(), 0, d.z());
        return p.length() < 1e-4 ? new Point(0, 0, 1) : p.norm();
    }

    static double dot(Point a, Point b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }
}
