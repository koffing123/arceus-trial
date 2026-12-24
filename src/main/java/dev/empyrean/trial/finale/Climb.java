package dev.empyrean.trial.finale;

import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class Climb {
    private Climb() {}

    public static final double TURN = .4, BRACE = 1.45, REACH = 1.7, ARRIVE = 2.0, GRAB = 2.2,
        PULL1 = 2.75, PULL2 = 3.3, CHEST_UP = 3.85, SEATED = 4.6, LIFT = 5.0;

    public static final double D_ARRIVE = 2.4, D_RELEASE = 2.8, D_EDGE = 3.5, D_HANG = 4.0, D_LOW = 4.5,
        D_LAND = 4.85, D_END = 5.6, D_LEAVE = 6.0;

    public static final double SEAT_HEIGHT = 3.0;

    public static final double HALF_WIDTH = .49, DEPTH = 1.09;

    public static final double CHEST = .32;

    public static final double SEAT_FORWARD = 3.851, SEAT_UP = 2.316;

    static final double HANG = 2.05, CHEST_HIGH = 1.05;

    static final Point UP = new Point(0, 1, 0);

    public record Limbs(double rightArm, double leftArm, double spread, double rightLeg, double leftLeg, double head, double lean) {}

    public record Pose(Point root, Point up, Point front, Limbs limbs, double ride, double planted) {
        public Point side() { return up.cross(front).norm(); }
    }

    public record Seat(Point at, Point along, Point normal) {}

    public static Pose hold(Seat s) {
        Point along = s.along().norm(), normal = s.normal().norm();
        Point side = normal.cross(along).norm();
        normal = along.cross(side).norm();
        Point up = along.scale(.978148).add(normal.scale(.207912));
        Point front = along.scale(.207912).subtract(normal.scale(.978148));
        Point root = s.at().subtract(front.scale(.52)).subtract(up.scale(1.5594));
        return new Pose(root, up, front, MANTLE_LIMBS, 1, 1);
    }

    static Point across(Seat s, Point toward) {
        Point side = s.normal().cross(s.along()).norm();
        Point d = toward.subtract(s.at());
        return side.x() * d.x() + side.y() * d.y() + side.z() * d.z() >= 0 ? side : side.scale(-1);
    }

    static Point flank(Seat s, Point a, double drop) {
        return s.at().add(a.scale(HALF_WIDTH + CHEST)).add(0, -drop, 0);
    }

    static double smooth(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * u * (u * (6 * u - 15) + 10);
    }

    static double bump(double u) {
        if (u <= 0 || u >= 1) return 0;
        double s = Math.sin(Math.PI * u);
        return s * s;
    }

    static double[] curve(double[][] keys, double t) {
        int n = keys[0].length - 1;
        double[] out = new double[n];
        if (t <= keys[0][0]) { System.arraycopy(keys[0], 1, out, 0, n); return out; }
        int last = keys.length - 1;
        if (t >= keys[last][0]) { System.arraycopy(keys[last], 1, out, 0, n); return out; }
        int i = 0;
        while (keys[i + 1][0] < t) i++;
        double[] p0 = keys[Math.max(0, i - 1)], p1 = keys[i], p2 = keys[i + 1], p3 = keys[Math.min(last, i + 2)];
        double s = (t - p1[0]) / (p2[0] - p1[0]);
        for (int k = 1; k <= n; k++) {
            double a = p0[k], b = p1[k], c = p2[k], d = p3[k];
            out[k - 1] = .5 * (2 * b + (-a + c) * s + (2 * a - 5 * b + 4 * c - d) * s * s + (-a + 3 * b - 3 * c + d) * s * s * s);
        }
        return out;
    }

    static Limbs limbs(double[][] keys, double t) {
        double[] v = curve(keys, t);
        return new Limbs(v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
    }

    static Point[] turn(Point up, Point front, Point up2, Point front2, double w) {
        w = Math.max(0, Math.min(1, w));
        w = w * w * (3 - 2 * w);
        Point u = arc(up, up2, w);
        Point f = arc(front, front2, w);
        f = f.subtract(u.scale(dot(u, f))).norm();
        return new Point[]{u, f};
    }

    static double dot(Point a, Point b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }

    static Point arc(Point a, Point b, double w) {
        a = a.norm(); b = b.norm();
        double c = Math.max(-1, Math.min(1, dot(a, b))), angle = Math.acos(c);
        if (angle < 1e-6) return b;
        if (Math.PI - angle < 1e-3) return a.mix(b, w).norm();
        double s = Math.sin(angle);
        return a.scale(Math.sin((1 - w) * angle) / s).add(b.scale(Math.sin(w * angle) / s)).norm();
    }

    static Point[] facing(Point a, double lean) {
        Point f = new Point(-a.x(), 0, -a.z()).norm();
        return new Point[]{UP.scale(Math.cos(lean)).add(f.scale(Math.sin(lean))), f.scale(Math.cos(lean)).subtract(UP.scale(Math.sin(lean)))};
    }

    static Point bezier(Point a, Point b, Point c, double u) {
        return a.scale((1 - u) * (1 - u)).add(b.scale(2 * u * (1 - u))).add(c.scale(u * u));
    }

    static final double[][] MOUNT_KEYS = {
        {0.0, 0, 0, 0, 0, 0, -.15, 0},
        {1.2, .05, .05, .02, 0, 0, -.55, 0},
        {BRACE, .25, .25, .1, 0, 0, -.5, 0},
        {REACH, .3, .3, .1, -.1, 0, -.5, .05},
        {2.05, -2.85, -2.75, .12, 0, 0, -.7, .06},
        {GRAB, -2.9, -2.9, .08, .05, -.05, -.6, .08},
        {2.45, -3.05, -2.55, .06, -.7, -.2, -.6, .08},
        {PULL1, -2.9, -2.3, .06, -.4, -.1, -.5, .1},
        {3.0, -2.45, -3.05, .06, -.15, -.75, -.5, .1},
        {PULL2, -2.6, -2.85, .06, -.1, -.45, -.45, .1},
        {3.6, -1.7, -1.8, .25, -.9, .1, -.3, .15},
        {CHEST_UP, -1.2, -1.3, .35, -1.1, .15, -.2, .2},
        {4.2, -.5, -.6, .3, -1.4, .3, 0, .2},
        {SEATED, -.5, -.6, .3, -.6, .2, 0, .2},
    };
    static final Limbs MANTLE_LIMBS = new Limbs(-.5, -.6, .3, -.6, .2, 0, .2);

    public static Point mountHeading() { return new Point(-10, 0, -18.5).norm(); }

    public static Point mountRight() { return mountHeading().cross(UP).norm(); }

    public static Point mountSeat(Point ground) {
        return ground.add(0, SEAT_HEIGHT, 0).subtract(mountRight().scale(HALF_WIDTH + CHEST));
    }

    public static Point hoverRoot(Point ground) {
        return mountSeat(ground).subtract(mountHeading().scale(SEAT_FORWARD)).subtract(UP.scale(SEAT_UP));
    }

    public static Point mountRoot(Point ground, double t) {
        Point hover = hoverRoot(ground), h = mountHeading();
        if (t < ARRIVE) {
            double s = Math.max(0, t / ARRIVE), u = 1 - (1 - s) * (1 - s);
            Point[] p = swoop(ground, hover, h);
            return cubic(p, u);
        }
        return hover.add(0, .1 * bump((t - ARRIVE) / (LIFT - ARRIVE)), 0);
    }

    public static Point mountForward(Point ground, double t) {
        Point hover = hoverRoot(ground), h = mountHeading();
        if (t >= ARRIVE) return h;
        double s = Math.max(0, t / ARRIVE), u = 1 - (1 - s) * (1 - s);
        Point[] p = swoop(ground, hover, h);
        Point d = p[1].subtract(p[0]).scale(3 * (1 - u) * (1 - u)).add(p[2].subtract(p[1]).scale(6 * (1 - u) * u))
            .add(p[3].subtract(p[2]).scale(3 * u * u));
        return d.length() < 1e-6 ? h : d.norm();
    }

    private static Point[] swoop(Point ground, Point hover, Point h) {
        Point high = ground.add(18, 24, 36), mid = ground.add(10, 8, 17);
        return new Point[]{high, high.mix(mid, .8), hover.subtract(h.scale(7)), hover};
    }

    private static Point cubic(Point[] p, double u) {
        double a = (1 - u) * (1 - u) * (1 - u), b = 3 * (1 - u) * (1 - u) * u, c = 3 * (1 - u) * u * u, d = u * u * u;
        return p[0].scale(a).add(p[1].scale(b)).add(p[2].scale(c)).add(p[3].scale(d));
    }

    public static Pose mount(double t, Point ground, Seat s) {
        Pose grip = hold(s);
        if (t >= SEATED) {
            double planted = smooth((t - 4.3) / .5);
            return new Pose(grip.root(), grip.up(), grip.front(), MANTLE_LIMBS, 1, planted);
        }
        Point a = across(s, ground);
        Limbs limbs = limbs(MOUNT_KEYS, t);
        Point[] face = facing(a, curve(MOUNT_KEYS, t)[6] * .5);
        if (t < GRAB) {

            Point[] start = {UP, new Point(0, 0, -1)};
            Point[] b = turn(start[0], start[1], face[0], face[1], (t - TURN) / (REACH - TURN));
            double y = -.12 * bump((t - (BRACE - .15)) / (REACH + .1 - BRACE)) + .06 * smooth((t - REACH) / (GRAB - REACH));
            return new Pose(ground.add(0, y, 0), b[0], b[1], limbs, 0, 0);
        }
        Point tiptoe = ground.add(0, .06, 0);
        Point hang = flank(s, a, HANG), chest = flank(s, a, CHEST_HIGH);
        if (t < CHEST_UP) {

            Point from, to;
            double u;
            if (t < PULL1) { from = tiptoe; to = tiptoe.mix(hang, .5); u = (t - GRAB) / (PULL1 - GRAB); }
            else if (t < PULL2) { from = tiptoe.mix(hang, .5); to = hang; u = (t - PULL1) / (PULL2 - PULL1); }
            else { from = hang; to = chest; u = (t - PULL2) / (CHEST_UP - PULL2); }
            return new Pose(from.mix(to, smooth(u)), face[0], face[1], limbs, 0, 0);
        }

        double u = (t - CHEST_UP) / (SEATED - CHEST_UP), w = smooth(u);
        Point apex = s.at().add(a.scale(HALF_WIDTH * .6)).add(0, .2, 0);
        Point root = bezier(chest, apex, grip.root(), w);
        Point[] b = turn(face[0], face[1], grip.up(), grip.front(), u);
        double ride = smooth((t - 4.15) / (SEATED - 4.15));
        return new Pose(root, b[0], b[1], limbs, ride, smooth((t - 4.3) / .5));
    }

    public static Shot mountCamera(double t, Point ground, Point ray) {
        Shot wide = new Shot(ground.add(11, 5, 14), ray.mix(ground, .3).add(0, 1, 0));
        Point seat = mountSeat(ground), r = mountRight(), h = mountHeading();
        double p = smooth((t - GRAB) / (SEATED - GRAB));

        Point climber = mount(Math.min(t, SEATED), ground, new Seat(seat, h, UP)).root().add(0, 1.1, 0);
        Point eye = ground.add(r.scale(8.6)).subtract(h.scale(1.5)).add(0, 3.3 + 2.2 * p, 0);
        Point target = climber.mix(seat.add(0, .4, 0), .25);
        return wide.mix(new Shot(eye, target), smooth((t - 1.0) / 1.0));
    }

    static final double[][] DISMOUNT_KEYS = {
        {D_RELEASE, -.5, -.6, .3, -.6, .2, 0, .2},
        {3.2, -.6, -.5, .3, -1.3, .2, -.1, .2},
        {D_EDGE, -1.25, -1.3, .35, -.8, .1, -.2, .2},
        {3.75, -2.0, -1.9, .2, -.3, -.1, -.3, .12},
        {D_HANG, -2.9, -2.85, .08, -.1, .05, -.45, .08},
        {4.25, -2.55, -2.95, .08, -.35, 0, -.4, .08},
        {D_LOW, -2.6, -2.6, .1, -.1, -.2, -.35, .06},
        {4.7, -1.6, -1.5, .35, -.35, -.3, -.2, 0},
        {D_LAND, -.5, -.4, .4, -.5, -.45, -.1, .15},
        {5.15, -.2, -.15, .15, -.3, -.25, 0, .12},
        {D_END, 0, 0, 0, 0, 0, 0, 0},
    };

    public static Point landing(Point crater) { return crater.add(0, 1, -11); }

    public static Point setdownHeading() { return new Point(0, 0, 1); }

    public static Point setdownSide() { return new Point(1, 0, 0); }

    public static Point setdownSeat(Point crater) {
        return landing(crater).add(0, SEAT_HEIGHT, 0).subtract(setdownSide().scale(HALF_WIDTH + CHEST));
    }

    static Point setdownHover(Point crater) {
        return setdownSeat(crater).subtract(setdownHeading().scale(SEAT_FORWARD)).subtract(UP.scale(SEAT_UP));
    }

    public static Point setdownRoot(Point crater, double t) {
        Point hover = setdownHover(crater), h = setdownHeading();
        if (t < D_ARRIVE) {
            double s = Math.max(0, t / D_ARRIVE), u = 1 - (1 - s) * (1 - s);
            return cubic(arrival(crater, hover, h), u);
        }
        if (t < D_LEAVE) return hover.add(0, .1 * bump((t - D_ARRIVE) / (D_LEAVE - D_ARRIVE)), 0);
        Point over = crater.add(0, 20, 8), away = crater.add(-10, 80, 95);
        double u = Math.min(1, (t - D_LEAVE) / 4.5);
        u = u * u * (3 - 2 * u);
        return hover.mix(over, u).mix(over.mix(away, u), u);
    }

    public static Point setdownForward(Point crater, double t) {
        Point h = setdownHeading();
        if (t < D_ARRIVE) {
            double s = Math.max(0, t / D_ARRIVE), u = 1 - (1 - s) * (1 - s);
            Point[] p = arrival(crater, setdownHover(crater), h);
            Point d = p[1].subtract(p[0]).scale(3 * (1 - u) * (1 - u)).add(p[2].subtract(p[1]).scale(6 * (1 - u) * u))
                .add(p[3].subtract(p[2]).scale(3 * u * u));
            return d.length() < 1e-6 ? h : d.norm();
        }
        if (t < D_LEAVE) return h;

        Point d = setdownRoot(crater, t + .05).subtract(setdownRoot(crater, t - .05));
        Point v = d.length() < 1e-4 ? h : d.norm();
        return h.mix(v, smooth((t - D_LEAVE) / .8)).norm();
    }

    private static Point[] arrival(Point crater, Point hover, Point h) {
        Point in = landing(crater).add(-28, 26, -46);
        return new Point[]{in, in.add(14, -12, 18), hover.subtract(h.scale(8)), hover};
    }

    public static Pose dismount(double t, Point ground, Seat s, Point facing) {
        Pose grip = hold(s);
        if (t < D_RELEASE) return new Pose(grip.root(), grip.up(), grip.front(), MANTLE_LIMBS, 1, 1);
        Point a = across(s, ground);
        Limbs limbs = limbs(DISMOUNT_KEYS, t);
        Point[] face = facing(a, curve(DISMOUNT_KEYS, t)[6] * .5);
        Point hang = flank(s, a, HANG), chest = flank(s, a, CHEST_HIGH), low = flank(s, a, HANG + .55);
        if (t < D_EDGE) {
            double u = (t - D_RELEASE) / (D_EDGE - D_RELEASE), w = smooth(u);
            Point apex = s.at().add(a.scale(HALF_WIDTH * .6)).add(0, .2, 0);
            Point[] b = turn(grip.up(), grip.front(), face[0], face[1], u);
            double ride = 1 - smooth((t - 2.85) / .45);
            return new Pose(bezier(grip.root(), apex, chest, w), b[0], b[1], limbs, ride, 1 - smooth((t - D_RELEASE) / .25));
        }
        if (t < D_LOW) {
            Point from = t < D_HANG ? chest : hang, to = t < D_HANG ? hang : low;
            double u = t < D_HANG ? (t - D_EDGE) / (D_HANG - D_EDGE) : (t - D_HANG) / (D_LOW - D_HANG);
            return new Pose(from.mix(to, smooth(u)), face[0], face[1], limbs, 0, 0);
        }
        Point f = new Point(facing.x(), 0, facing.z()).norm();
        Point[] stand = turn(face[0], face[1], UP, f, (t - D_LAND) / (5.5 - D_LAND));
        if (t < D_LAND) {

            double u = (t - D_LOW) / (D_LAND - D_LOW);
            Point at = low.mix(ground, smooth(u));
            at = new Point(at.x(), low.y() + (ground.y() - low.y()) * u * u, at.z());
            return new Pose(at, stand[0], stand[1], limbs, 0, 0);
        }
        double dip = .28 * bump((t - D_LAND) / .45);
        return new Pose(ground.add(0, -dip, 0), stand[0], stand[1], limbs, 0, 0);
    }

    public static Shot courtShot(Point crater, Point ray, double t) {
        Point land = landing(crater);
        Point eye = land.add(11, 5, -9).add(0, 2 * FlightPath.ease((t - 3.8) / 3), 0);
        Point target = ray.mix(crater.add(0, 3, 0), .35 + .4 * FlightPath.ease((t - 5) / 2.5));
        Shot opening = new Shot(eye, target);
        double close = smooth((t - 1.8) / .8) * (1 - smooth((t - 5.5) / 1.0));
        if (close <= 0) return opening;
        double p = smooth((t - D_RELEASE) / (D_LAND - D_RELEASE));
        Point seat = setdownSeat(crater);

        Shot near = new Shot(land.add(7.0, 6.0 - 3.0 * p, -3.5), seat.add(0, .8, 0).mix(land.add(0, 1.0, 0), .2 + .7 * p));
        return opening.mix(near, close);
    }
}
