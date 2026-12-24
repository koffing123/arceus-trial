package dev.empyrean.trial.finale;

import dev.empyrean.trial.finale.FlightPath.Point;

public final class CourtPlates {
    private CourtPlates() {}

    public static final double SIZE = 1.0, WIDTH = 8.4 / 16 * SIZE, LENGTH = 12.5 / 16 * SIZE, LIFT = .02;
    static final Point UP = new Point(0, 1, 0);

    static final double[][] REST = {

        {7.5 - LENGTH * Math.cos(Math.toRadians(58)), -2.12, 0, 58, 8, -2},

        {-1.9, 7.5 - LENGTH * Math.cos(Math.toRadians(64)), 90, 64, -2, 8},

        {9.96, -8.45, 203, 0, Double.NaN, Double.NaN},

        {-8.1, 9.8, -38, 0, Double.NaN, Double.NaN},
    };
    public static final int COUNT = REST.length;

    public static final double FIRST = 1.3, STAGGER = .35, FALL = .6, DROP = 5;

    public record Plate(Point centre, Point width, Point length, Point normal) {
        public Point[] corners() {
            Point a = width.scale(WIDTH / 2), b = length.scale(LENGTH / 2);
            return new Point[]{centre.add(a).add(b), centre.add(a).subtract(b), centre.subtract(a).add(b), centre.subtract(a).subtract(b)};
        }
    }

    static Point dir(double degrees) {
        double a = Math.toRadians(degrees);
        return new Point(Math.cos(a), 0, Math.sin(a));
    }

    static Plate laid(int i, double lean) {
        double[] r = REST[i];
        Point h = dir(r[2]), u = h.cross(UP).norm();
        double a = Math.toRadians(lean);
        Point v = h.scale(Math.cos(a)).add(UP.scale(Math.sin(a)));
        Point n = u.cross(v).norm();
        Point hinge = new Point(r[0], 1, r[1]);
        Point centre = hinge.add(v.scale(LENGTH / 2)).add(UP.scale(LIFT));
        return new Plate(centre, u, v, n);
    }

    public static Plate rest(int i) { return laid(i, REST[i][3]); }

    public static int[] block(int i) {
        return Double.isNaN(REST[i][4]) ? null : new int[]{(int)REST[i][4], (int)REST[i][5]};
    }

    public static Plate at(int i, double t) {
        double start = FIRST + STAGGER * i, s = t - start;
        if (s < 0) return null;
        Plate rest = rest(i);
        if (s >= FALL) {

            double k = s - FALL;
            double rock = 7 * Math.exp(-7 * k) * Math.abs(Math.sin(15 * k));
            return rock < .05 ? rest : laid(i, REST[i][3] + rock);
        }

        double u = s / FALL;
        double tumble = 2.3 * Math.pow(1 - u, 2.5) * (1 + 1.5 * u);
        Point axis = rest.width.add(rest.length.scale(.45 * (i % 2 == 0 ? 1 : -1))).norm();
        return new Plate(rest.centre.add(0, DROP * (1 - u * u), 0),
            rotate(rest.width, axis, tumble), rotate(rest.length, axis, tumble), rotate(rest.normal, axis, tumble));
    }

    static Point rotate(Point v, Point k, double a) {
        double c = Math.cos(a), s = Math.sin(a), d = k.x() * v.x() + k.y() * v.y() + k.z() * v.z();
        return v.scale(c).add(k.cross(v).scale(s)).add(k.scale(d * (1 - c)));
    }
}
