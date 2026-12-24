package dev.empyrean.trial.finale;

import dev.empyrean.trial.finale.FlightPath.Point;

public final class CourtFlight {
    private CourtFlight() {}

    public static final double JOIN_FROM = 7.4, JOIN_AT = 9.9;

    public static final double RADIUS = 23, HEIGHT = 12, SPEED = 7;

    static final double ENTRY = Math.toRadians(40), TURN = -1;
    static final double OMEGA = SPEED / RADIUS;

    public static Point centre(Point crater) { return crater.add(0, 1 + HEIGHT, 0); }

    static Point circle(Point crater, double t) {
        double s = t - JOIN_AT, a = ENTRY + TURN * OMEGA * s;

        double y = 1.4 * Math.sin(.31 * s) + .6 * Math.sin(.83 * s);
        return centre(crater).add(RADIUS * Math.cos(a), y, RADIUS * Math.sin(a));
    }

    private static Point velocity(java.util.function.DoubleFunction<Point> path, double t) {
        return path.apply(t + .01).subtract(path.apply(t - .01)).scale(50);
    }

    public static Point root(Point crater, double t) {
        if (t < JOIN_FROM) return Climb.setdownRoot(crater, t);
        if (t >= JOIN_AT) return circle(crater, t);

        double d = JOIN_AT - JOIN_FROM, s = (t - JOIN_FROM) / d, s2 = s * s, s3 = s2 * s;
        Point p0 = Climb.setdownRoot(crater, JOIN_FROM), p1 = circle(crater, JOIN_AT);
        Point m0 = velocity(u -> Climb.setdownRoot(crater, u), JOIN_FROM).scale(d);
        Point m1 = velocity(u -> circle(crater, u), JOIN_AT).scale(d);
        return p0.scale(2 * s3 - 3 * s2 + 1).add(m0.scale(s3 - 2 * s2 + s)).add(p1.scale(-2 * s3 + 3 * s2)).add(m1.scale(s3 - s2));
    }

    public static Point forward(Point crater, double t) {
        if (t < Climb.D_LEAVE + .8) return Climb.setdownForward(crater, t);
        Point d = root(crater, t + .05).subtract(root(crater, t - .05));
        Point v = d.length() < 1e-4 ? Climb.setdownForward(crater, t) : d.norm();

        return v;
    }

    public static double onCircle(double t) {
        double u = Math.max(0, Math.min(1, (t - JOIN_FROM) / (JOIN_AT - JOIN_FROM)));
        return u * u * (3 - 2 * u);
    }
}
