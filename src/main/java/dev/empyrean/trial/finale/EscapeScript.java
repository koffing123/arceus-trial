package dev.empyrean.trial.finale;

import java.util.ArrayList;
import java.util.List;

public final class EscapeScript {
    public enum Kind {

        SNATCH,

        LAUNCH,

        ESTABLISH,

        TELEGRAPH,

        QTE,

        SETPIECE,

        BARRAGE,

        DIALOGUE,

        ROAR,

        FINAL_CHARGE,

        OUTRO
    }

    public record Beat(Kind kind, double start, double length, int qte, int line) {
        public double end() { return start + length; }
    }

    public static final double SLOW = .22, EASE_IN = .3;

    public static final double SNATCH_END = Climb.LIFT, LAUNCH_END = Climb.LIFT + 2.0;

    public static final double RESTART_AT = LAUNCH_END;

    public static final String[] LINES = {
        "story.empyrean_trial.you_cannot_outrun_the_sky",
        "story.empyrean_trial.then_burn_with_the_sun",
        "story.empyrean_trial.every_heaven_answers_to_me"
    };

    public final int count;
    public final double pacing;
    public final List<Beat> beats;
    private final double[] qteAt;

    public final double end;

    private EscapeScript(int count, double pacing, List<Beat> beats, double[] qteAt, double end) {
        this.count = count;
        this.pacing = pacing;
        this.beats = List.copyOf(beats);
        this.qteAt = qteAt;
        this.end = end;
    }

    public static EscapeScript build(int count, double pacing) {
        count = Math.max(1, count);
        pacing = Math.max(.5, Math.min(2, pacing));
        var beats = new ArrayList<Beat>();
        double[] qte = new double[count];
        beats.add(new Beat(Kind.SNATCH, 0, SNATCH_END, -1, -1));
        beats.add(new Beat(Kind.LAUNCH, SNATCH_END, LAUNCH_END - SNATCH_END, -1, -1));
        double t = LAUNCH_END;
        t = add(beats, Kind.ESTABLISH, t, 3.8 * pacing, -1, -1);
        int line = 0;
        for (int i = 0; i < count; i++) {
            boolean last = i == count - 1;
            if (last && count > 1) {
                t = add(beats, Kind.DIALOGUE, t, 2.2 * pacing, -1, 1);
                t = add(beats, Kind.FINAL_CHARGE, t, 4.0 * pacing, -1, -1);
            } else if (last) {
                t = add(beats, Kind.FINAL_CHARGE, t, 4.0 * pacing, -1, -1);
            } else {
                t = add(beats, Kind.TELEGRAPH, t, 1.6 * pacing, -1, -1);
            }
            qte[i] = t;
            t = add(beats, Kind.QTE, t, (last ? 2.0 : 1.4) * pacing, i, -1);
            if (last) break;

            if (i == count - 2 && i > 0) continue;
            if (i % 2 == 0) {
                t = add(beats, Kind.SETPIECE, t, 4.4 * pacing, -1, -1);
                t = add(beats, Kind.BARRAGE, t, 1.8 * pacing, -1, -1);
            } else {

                t = add(beats, Kind.DIALOGUE, t, 2.4 * pacing, -1, line == 0 ? 0 : 2);
                line ^= 1;
                t = add(beats, Kind.ROAR, t, 1.6 * pacing, -1, -1);
            }
        }
        t = add(beats, Kind.OUTRO, t, 1.4 * pacing, -1, -1);
        return new EscapeScript(count, pacing, beats, qte, t);
    }

    private static double add(List<Beat> beats, Kind kind, double t, double length, int qte, int line) {
        beats.add(new Beat(kind, t, length, qte, line));
        return t + length;
    }

    public double opensAt(int index) { return qteAt[Math.max(0, Math.min(count - 1, index))]; }

    public Beat at(double b) {
        for (int i = beats.size() - 1; i >= 0; i--) if (b >= beats.get(i).start()) return beats.get(i);
        return beats.get(0);
    }

    public Beat before(Beat beat) {
        int i = beats.indexOf(beat);
        return i > 0 ? beats.get(i - 1) : null;
    }

    public static double rate(double open, double slow) {
        if (open <= 0) return 1;
        double u = Math.min(1, open / EASE_IN);
        u = u * u * (3 - 2 * u);
        return 1 - (1 - slow) * u;
    }

    public static double storyDuring(double open, double slow) {
        if (open <= 0) return 0;
        double u = Math.min(open, EASE_IN) / EASE_IN;

        double eased = EASE_IN * (u - (1 - slow) * (u * u * u - u * u * u * u / 2));
        return eased + Math.max(0, open - EASE_IN) * slow;
    }
}
