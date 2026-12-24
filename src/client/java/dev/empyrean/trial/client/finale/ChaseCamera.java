package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Climb;
import dev.empyrean.trial.finale.EscapeScript;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

final class ChaseCamera {

    static final double BACK = 6.0, UP = 3.3, SIDE = 0;

    static final double LOOK = 22, LOOK_UP = -4.5;
    static final double CAM_LAG = .03, MANEUVER_LAG = .03, FOLLOW = .9;
    static final double ROLL_FOLLOW = .7, LEAN_FOLLOW = .7, PITCH_FOLLOW = .7, MAX_PITCH = .7, POS_FOLLOW = .8;

    static final double SLOW_IN = .8, SLOW_EASE = .3;

    static final double FRAME_LOW = Math.toRadians(15), FRAME_SIDE = Math.toRadians(24);

    static final double TURN_RATE = Math.toRadians(140);
    static final double MARGIN = 1.8, LINE_MARGIN = .6, PUSH_IN = .07, PUSH_OUT = .7;

    static final double LINE_END = .75, LINE_PUSH_MAX = 1.5, RIDER_HEAD = 1.3;

    static final double[] LOOKAHEAD = {0, .1, .2, .3, .4};

    static final double LAUNCH_MARGIN = 2.0;

    static final double TARGET_PUSH = .3;

    static final double FAR = 60;

    static final double MAX_REL_SPEED = 21;

    static final Point UPWARD = new Point(0, 1, 0);

    static final class Body {
        float[] boxes = new float[12 * 256];

        double[] reach = new double[256];
        int count;

        void clear() { count = 0; }

        void add(Point centre, Point a, Point b, Point c) {
            if (count == reach.length) {
                boxes = java.util.Arrays.copyOf(boxes, boxes.length * 2);
                reach = java.util.Arrays.copyOf(reach, reach.length * 2);
            }
            int box = count++, i = box * 12;
            put(i, centre); put(i + 3, a); put(i + 6, b); put(i + 9, c);
            double sum = 0;
            for (int k = i + 3; k < i + 12; k++) sum += Math.abs(boxes[k]);
            reach[box] = sum;
        }

        private void put(int i, Point p) {
            boxes[i] = (float)p.x(); boxes[i + 1] = (float)p.y(); boxes[i + 2] = (float)p.z();
        }
    }

    record Basis(Point forward, Point up, Point right) {
        Point toWorld(double x, double y, double z) {
            return right.scale(x).add(up.scale(y)).add(forward.scale(z));
        }

        Point toLocal(Point d) {
            return new Point(EscapeChoreography.dot(d, right), EscapeChoreography.dot(d, up), EscapeChoreography.dot(d, forward));
        }
    }

    static Basis basis(double yawDeg, double pitch, double bank) {
        double a = Math.toRadians(yawDeg);
        Point flat = new Point(-Math.sin(a), 0, Math.cos(a));

        Point f = flat.scale(Math.cos(pitch)).add(UPWARD.scale(Math.sin(pitch)));
        Point u = UPWARD.scale(Math.cos(pitch)).subtract(flat.scale(Math.sin(pitch)));
        f = rotate(f, flat, bank);
        u = rotate(u, flat, bank);
        return new Basis(f.norm(), u.norm(), f.cross(u).norm());
    }

    static Point rotate(Point v, Point k, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return v.scale(c).add(k.cross(v).scale(s)).add(k.scale(EscapeChoreography.dot(k, v) * (1 - c)));
    }

    static Basis basis(EscapeChoreography.Pose pose) {
        Point f = pose.forward();
        return basis(EscapeChoreography.yaw(f), EscapeChoreography.pitch(f), pose.bank());
    }

    record View(Point eye, Point target, double roll) {
        Shot shot() { return new Shot(eye, target); }
    }

    record Moment(double t, int dir, double m, int dir2, double m2, double h, double slow) {}

    private Point push = new Point(0, 0, 0);
    private double blendTurn = Double.NaN, viewYaw = Double.NaN, viewPitch;
    private double aimSmooth, slowSmooth, lastT = Double.NaN, lastReal = Double.NaN;
    private View last;
    private Point relLast;

    private Point measuredEye, measuredRider, measuredRoot;
    private Basis measuredBasis;
    private Body measuredBody;

    double lastClearance() { return nearest(measuredEye, measuredRoot, measuredBasis, measuredBody).distance; }
    double lastLineClearance() { return lineClearance(measuredEye, measuredRider, measuredRoot, measuredBasis, measuredBody); }

    Point lastPush = new Point(0, 0, 0), lastWant = new Point(0, 0, 0);

    void reset() {
        push = new Point(0, 0, 0);
        aimSmooth = slowSmooth = 0;
        blendTurn = viewYaw = Double.NaN;
        lastT = lastReal = Double.NaN;
        last = null;
        relLast = null;
    }

    View update(Moment now, EscapeScript script, double beatTime, double realNow, Shot from, double blend, Body body) {
        if (last != null && now.t() == lastT) return last;
        double dt = Double.isNaN(lastT) ? 0 : Math.max(0, Math.min(.25, now.t() - lastT));
        double realDt = Double.isNaN(lastReal) ? 1 : Math.max(0, Math.min(.25, realNow - lastReal));
        boolean first = Double.isNaN(lastT) || now.t() < lastT - 1e-6;
        lastT = now.t();
        lastReal = realNow;

        double aim = aim(script, beatTime);
        aimSmooth = first ? aim : aimSmooth + (aim - aimSmooth) * (1 - Math.exp(-realDt / .3));

        slowSmooth = first ? now.slow() : slowSmooth + (now.slow() - slowSmooth) * (1 - Math.exp(-realDt / SLOW_EASE));
        now = new Moment(now.t(), now.dir(), now.m(), now.dir2(), now.m2(), now.h(), slowSmooth);

        double t = now.t();
        Point godFeet = EscapeChoreography.god(t);
        Frame frame = frame(now, godFeet, aimSmooth);
        double u = FlightPath.clamp(blend);
        Point eye = frame.eye, target = frame.target;
        if (from != null && u < 1) {

            Point d0 = from.target().subtract(from.eye()).norm(), d1 = target.subtract(eye).norm();
            double reach = target.subtract(eye).length();
            double yaw0 = Math.atan2(-d0.x(), d0.z()), yaw1 = Math.atan2(-d1.x(), d1.z());
            double turn = wrap(yaw1 - yaw0);
            if (!Double.isNaN(blendTurn)) turn = blendTurn + wrap(turn - blendTurn);
            blendTurn = turn;
            double yaw = yaw0 + turn * u;
            double pitch = Math.asin(clampUnit(d0.y())) * (1 - u) + Math.asin(clampUnit(d1.y())) * u;
            eye = from.eye().mix(eye, u);
            target = eye.add(new Point(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(reach));
        } else blendTurn = Double.NaN;
        eye = EscapeChoreography.clear(eye, godFeet);

        EscapeChoreography.Pose pose = EscapeChoreography.carrierPose(t, now.dir(), now.m(), now.dir2(), now.m2(), now.h());
        Basis b = basis(pose);
        Point rider = frame.seat.add(frame.seatUp.scale(RIDER_HEAD));

        int ahead = u < 1 ? LOOKAHEAD.length : 1;
        Point[] roots = new Point[ahead];
        Basis[] bases = new Basis[ahead];
        for (int k = 0; k < ahead; k++) {
            double a = LOOKAHEAD[k];
            var then = a == 0 ? pose : EscapeChoreography.carrierPose(t + a, now.dir(), now.m() + a, now.dir2(), now.m2() + a, now.h() + a);
            roots[k] = then.at();
            bases[k] = a == 0 ? b : basis(then);
        }

        Basis on = frame.body;
        Point relaxed = push.scale(dt > 0 ? Math.exp(-dt / PUSH_OUT) : 1);
        Point base = eye.add(on.toWorld(relaxed.x(), relaxed.y(), relaxed.z()));
        Point required = clearance(base, rider, roots, bases, body, on.up(), u, MARGIN + LAUNCH_MARGIN * (1 - u));
        Point need = on.toLocal(required);
        push = first ? relaxed.add(need) : relaxed.add(need.scale(1 - Math.exp(-dt / PUSH_IN)));
        Point offset = on.toWorld(push.x(), push.y(), push.z());
        eye = eye.add(offset);
        target = target.add(offset.scale(TARGET_PUSH));
        lastPush = offset;
        lastWant = required;

        Point rel = eye.subtract(frame.seat);
        if (!first && relLast != null && u >= 1 && dt > 0) {
            Point step = rel.subtract(relLast);
            double max = MAX_REL_SPEED * dt, len = step.length();
            if (len > max) {
                rel = relLast.add(step.scale(max / len));
                Point moved = frame.seat.add(rel);
                target = target.add(moved.subtract(eye));
                eye = moved;
            }
        }
        relLast = rel;

        double roll = frame.roll * u;
        if (u > 0) target = frameRider(eye, target, rider, roll, u);

        Point look = target.subtract(eye);
        double reach = look.length();
        Point d = look.norm();
        double yaw = Math.atan2(-d.x(), d.z()), pitch = Math.asin(clampUnit(d.y()));
        if (!first && !Double.isNaN(viewYaw)) {

            double dy = wrap(yaw - viewYaw), dp = pitch - viewPitch;
            double across = Math.hypot(dy * Math.cos(viewPitch), dp), step = TURN_RATE * dt;
            if (across > step) {
                yaw = viewYaw + dy * step / across;
                pitch = viewPitch + dp * step / across;
            }
        }
        viewYaw = yaw;
        viewPitch = pitch;
        target = eye.add(new Point(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(reach));

        measuredEye = eye;
        measuredRider = rider;
        measuredRoot = pose.at();
        measuredBasis = b;
        measuredBody = body;
        last = new View(eye, target, roll);
        return last;
    }

    record Frame(Point eye, Point target, Point seat, Point seatUp, Basis body, Point fwd, Point up, double roll) {}

    static Frame frame(Moment now, Point godFeet, double aim) {
        double t = now.t(), lag = CAM_LAG + MANEUVER_LAG;
        int dir = now.dir(), dir2 = now.dir2();

        double m = lagged(now.m(), lag), m2 = lagged(now.m2(), lag), h = now.h() - lag;
        Point plain = EscapeChoreography.carrier(t - CAM_LAG, -1, 0, -1, 0, -1);
        Point moved = EscapeChoreography.carrier(t - CAM_LAG, dir, m, dir2, m2, h);
        Point root = plain.add(moved.subtract(plain).scale(FOLLOW));

        EscapeChoreography.Pose posed = EscapeChoreography.carrierPose(t - CAM_LAG, dir, m, dir2, m2, h);
        EscapeChoreography.Pose calm = EscapeChoreography.carrierPose(t - CAM_LAG, -1, 0, -1, 0, -1);

        Point pf = posed.forward().norm();
        double yaw = Math.atan2(-pf.x(), pf.z());
        double calmPitch = Math.asin(clampUnit(calm.forward().norm().y()));
        double dodgePitch = Math.asin(clampUnit(pf.y())) - calmPitch;
        double pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, calmPitch + PITCH_FOLLOW * dodgePitch));
        double roll = LEAN_FOLLOW * calm.bank() + ROLL_FOLLOW * (posed.bank() - calm.bank());

        Point fwd = new Point(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Point right0 = fwd.cross(UPWARD).norm(), up0 = right0.cross(fwd).norm();
        Point up = up0.scale(Math.cos(roll)).add(right0.scale(Math.sin(roll)));
        Point right = right0.scale(Math.cos(roll)).subtract(up0.scale(Math.sin(roll)));

        Basis body = basis(posed);
        Point seatUp = body.up();
        Point seat = root.add(body.forward().scale(Climb.SEAT_FORWARD)).add(seatUp.scale(Climb.SEAT_UP));

        Point out = EscapeChoreography.flat(seat.subtract(EscapeChoreography.chest(godFeet))), in = out.scale(-1);
        double s = FlightPath.clamp(now.slow());

        Point lift = rotate(body.up(), body.forward(), -(1 - POS_FOLLOW) * (posed.bank() - calm.bank()));
        Point eye = seat.subtract(body.forward().scale(BACK - SLOW_IN * s)).add(lift.scale(UP)).add(out.scale(SIDE));

        double a = EscapeChoreography.AIM_MIN + (EscapeChoreography.AIM_MAX - EscapeChoreography.AIM_MIN) * FlightPath.clamp(aim);
        Point flatFwd = EscapeChoreography.flat(fwd);
        Point across = in.subtract(flatFwd.scale(EscapeChoreography.dot(in, flatFwd)));
        a *= EscapeChoreography.smooth(across.length() / .35);
        across = across.length() < 1e-4 ? new Point(0, 0, 0) : across.norm();
        Point turned = flatFwd.scale(Math.cos(a)).add(across.scale(Math.sin(a)));
        Point look = turned.scale(Math.hypot(fwd.x(), fwd.z())).add(0, fwd.y(), 0).norm();
        Point target = seat.add(look.scale(LOOK)).add(up.scale(LOOK_UP));
        return new Frame(eye, target, seat, seatUp, body, fwd, up, roll);
    }

    static double lagged(double m, double lag) {
        return m - lag * (1 - Math.max(0, Math.min(1, m / EscapeClient.MANEUVER_TIME)));
    }

    static double wrap(double a) { return Math.atan2(Math.sin(a), Math.cos(a)); }

    static Point frameRider(Point eye, Point target, Point rider, double roll, double u) {
        Point look = target.subtract(eye);
        double reach = look.length();
        Point d = look.norm();
        Point right0 = d.cross(UPWARD).length() < 1e-6 ? new Point(1, 0, 0) : d.cross(UPWARD).norm();
        Point up0 = right0.cross(d).norm();
        Point up = up0.scale(Math.cos(roll)).add(right0.scale(Math.sin(roll)));
        Point right = right0.scale(Math.cos(roll)).subtract(up0.scale(Math.sin(roll)));
        Point r = rider.subtract(eye);
        double z = EscapeChoreography.dot(r, d);
        if (z <= .1) return target;
        double below = Math.atan2(EscapeChoreography.dot(r, up), z);
        double aside = Math.atan2(EscapeChoreography.dot(r, right), z);
        double tilt = below < -FRAME_LOW ? below + FRAME_LOW : 0;
        double turn = Math.abs(aside) > FRAME_SIDE ? aside - Math.signum(aside) * FRAME_SIDE : 0;
        if (tilt == 0 && turn == 0) return target;
        d = rotate(d, right, tilt * u);
        d = rotate(d, up, -turn * u);
        return eye.add(d.norm().scale(reach));
    }

    private static double clampUnit(double v) { return Math.max(-1, Math.min(1, v)); }

    static double aim(EscapeScript script, double b) {
        var beat = script.at(b);
        var kind = beat.kind();
        var before = script.before(beat);
        if (kind == EscapeScript.Kind.QTE && before != null) kind = before.kind();
        double aim = EscapeChoreography.aim(kind);
        if (beat.kind() != EscapeScript.Kind.QTE && before != null) {
            var from = before.kind();
            if (from == EscapeScript.Kind.QTE) {
                var earlier = script.before(before);
                if (earlier != null) from = earlier.kind();
            }
            aim = EscapeChoreography.aim(from) + (aim - EscapeChoreography.aim(from)) * FlightPath.ease((b - beat.start()) / 1.0);
        }
        return aim;
    }

    record Near(double distance, Point point) {}

    static Near nearest(Point p, Point root, Basis b, Body body) {
        if (body == null || body.count == 0) return new Near(Double.POSITIVE_INFINITY, null);
        Point q = b.toLocal(p.subtract(root));
        double best = Double.POSITIVE_INFINITY;
        double bx = 0, by = 0, bz = 0;
        float[] a = body.boxes;
        for (int i = 0; i < body.count; i++) {
            int o = i * 12;
            double cx = a[o], cy = a[o + 1], cz = a[o + 2];
            double dx = q.x() - cx, dy = q.y() - cy, dz = q.z() - cz;

            double reach = body.reach[i];
            double d2 = dx * dx + dy * dy + dz * dz;
            if (best < Double.POSITIVE_INFINITY && d2 > (best + reach) * (best + reach)) continue;

            double px = cx, py = cy, pz = cz;
            for (int k = 0; k < 3; k++) {
                double ax = a[o + 3 + 3 * k], ay = a[o + 4 + 3 * k], az = a[o + 5 + 3 * k];
                double len = Math.sqrt(ax * ax + ay * ay + az * az);
                if (len < 1e-6) continue;
                double proj = (dx * ax + dy * ay + dz * az) / len;
                double c = Math.max(-len, Math.min(len, proj));
                px += ax / len * c; py += ay / len * c; pz += az / len * c;
            }
            double ex = q.x() - px, ey = q.y() - py, ez = q.z() - pz;
            double d = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (d < best) { best = d; bx = px; by = py; bz = pz; }
        }
        return new Near(best, root.add(b.toWorld(bx, by, bz)));
    }

    static double lineClearance(Point eye, Point rider, Point root, Basis b, Body body) {
        double best = Double.POSITIVE_INFINITY;
        for (int k = 1; k <= 8; k++) {
            Point p = eye.mix(rider, .1 + (LINE_END - .1) * (k - 1) / 7.0);
            best = Math.min(best, nearest(p, root, b, body).distance);
        }
        return best;
    }

    static Near nearest(Point p, Point[] roots, Basis[] bases, Body body) {
        Near best = new Near(Double.POSITIVE_INFINITY, null);
        for (int k = 0; k < roots.length; k++) {
            Near n = nearest(p, roots[k], bases[k], body);
            if (n.distance < best.distance) best = n;
        }
        return best;
    }

    static Point clearance(Point eye, Point rider, Point[] roots, Basis[] bases, Body body, Point up, double lineWeight, double margin) {
        if (body == null || body.count == 0) return new Point(0, 0, 0);
        Point p = eye;
        for (int iter = 0; iter < 6; iter++) {
            Near n = nearest(p, roots, bases, body);
            if (n.distance >= margin) break;
            Point away = n.distance < 1e-3 ? up : p.subtract(n.point).norm();

            Point dir = away.add(up.scale(.6)).norm();
            double along = Math.max(.05, EscapeChoreography.dot(dir, away));
            p = p.add(dir.scale((margin - n.distance) / along + .01));
        }
        if (lineWeight > 0) {
            Point start = p;
            for (int iter = 0; iter < 4; iter++) {
                double line = lineClearance(p, rider, roots[0], bases[0], body);
                if (line >= LINE_MARGIN) break;
                p = p.add(up.scale(LINE_MARGIN - line + .05));
            }
            Point lift = p.subtract(start);
            if (lift.length() > LINE_PUSH_MAX) lift = lift.scale(LINE_PUSH_MAX / lift.length());
            p = start.add(lift.scale(lineWeight));
        }
        return p.subtract(eye);
    }
}
