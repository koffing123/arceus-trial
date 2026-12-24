package dev.empyrean.trial.client.fx;

public final class RibbonTrail {

    public interface Sink {
        void segment(double ax, double ay, double az, double bx, double by, double bz, double width, double alpha);
    }

    private final int capacity;
    private final double life, width, minStep;
    private final double[] x, y, z, time, strength;
    private final long[] serial;
    private long next;
    private int head = -1, count;

    public RibbonTrail(int capacity, double life, double width, double minStep) {
        this.capacity = capacity;
        this.life = life;
        this.width = width;
        this.minStep = minStep;
        x = new double[capacity]; y = new double[capacity]; z = new double[capacity];
        time = new double[capacity]; strength = new double[capacity]; serial = new long[capacity];
    }

    public void clear() { head = -1; count = 0; }

    public void push(double px, double py, double pz, double t, double s) {
        if (count > 0) {
            double dt = t - time[head];
            double dx = px - x[head], dy = py - y[head], dz = pz - z[head];
            double d2 = dx * dx + dy * dy + dz * dz;
            if (dt < -1e-6 || d2 > 40 * 40) clear();
            else if (count > 1 && d2 < minStep * minStep) {

                x[head] = px; y[head] = py; z[head] = pz; time[head] = t; strength[head] = s;
                return;
            }
        }
        head = (head + 1) % capacity;
        x[head] = px; y[head] = py; z[head] = pz; time[head] = t; strength[head] = Math.max(0, Math.min(1, s));
        serial[head] = next++;
        if (count < capacity) count++;
    }

    public void draw(double now, Sink sink) {
        if (count < 2) return;
        int i = head;
        for (int n = 0; n < count - 1; n++) {
            int j = (i - 1 + capacity) % capacity;
            double age = (now - time[j]) / life;
            if (age >= 1) break;
            double ageHead = Math.max(0, (now - time[i]) / life);
            double s = .5 * (strength[i] + strength[j]);
            if (s > .01) {
                double taper = 1 - Math.max(age, ageHead);
                double fade = taper * taper;
                double band = serial[j] % 3 == 0 ? 1 : .72;
                double alpha = s * fade * band;
                if (alpha > .015) sink.segment(x[i], y[i], z[i], x[j], y[j], z[j], width * (.25 + .75 * taper) * s, alpha);
            }
            i = j;
        }
    }
}
