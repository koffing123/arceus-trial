package dev.empyrean.trial.finale;

import dev.empyrean.trial.EmpyreanConfig;

final class EscapeSequence {

    static final int DIVE = (int)Math.round(DiveRam.END * 20);
    static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3;

    enum Stage { CHASE, DIVE, DONE }
    enum Result { NONE, DODGED, HIT, RESTART }

    private final long seed;
    private final int misses, grace, firstWindow, lastWindow;
    final double slow;
    final EscapeScript script;
    Stage stage = Stage.CHASE;

    int ticks;

    int diveTicks;

    private double storyBase;
    private int baseTick;

    double beatStart;
    private int prompt = -1, opened = -1, missed;
    private boolean answered = true;
    private int attempt;

    EscapeSequence(long seed) {
        var config = EmpyreanConfig.get();
        this.seed = seed;
        misses = config.qteMissesAllowed;
        grace = config.qteGraceTicks;
        firstWindow = config.qteWindowTicks;
        lastWindow = config.qteMinWindowTicks;
        slow = config.qteSlowMotion;
        script = EscapeScript.build(config.qteCount, config.escapePacing);
    }

    int count() { return script.count; }
    int prompt() { return prompt; }
    int attempt() { return attempt; }
    boolean open() { return prompt >= 0 && !answered; }

    int openFor() { return open() ? ticks - opened : -1; }

    double story() {
        double real = (ticks - baseTick) / 20d;
        return storyBase + (open() ? EscapeScript.storyDuring(real, slow) : real);
    }

    double beat() { return story() - beatStart; }

    private void rebase() {
        storyBase = story();
        baseTick = ticks;
    }

    int window(int index) {
        int count = script.count;
        int base = count <= 1 ? firstWindow
            : Math.round(firstWindow + (lastWindow - firstWindow) * index / (float)(count - 1));

        return base + Math.min(attempt, 5) * 4;
    }

    int direction(int index) {
        long x = seed * 31 + attempt * 1_000_003L + index * 7919L;
        x ^= x >>> 33; x *= 0xff51afd7ed558ccdL; x ^= x >>> 33;
        return (int)Math.floorMod(x, 4);
    }

    int tick() {
        if (stage == Stage.DIVE) {
            if (++diveTicks >= DIVE) stage = Stage.DONE;
            return Integer.MIN_VALUE;
        }
        if (stage != Stage.CHASE) return Integer.MIN_VALUE;
        ticks++;
        if (open() && ticks > opened + window(prompt) + grace) {
            rebase();
            answered = true;
            return miss();
        }
        int next = prompt + 1;

        if (next < script.count && !open() && beat() >= script.opensAt(next)) {
            rebase();
            prompt = next;
            opened = ticks;
            answered = false;
            return prompt;
        }
        if (prompt == script.count - 1 && answered && beat() >= script.end) {
            stage = Stage.DIVE;
            diveTicks = 0;
        }
        return Integer.MIN_VALUE;
    }

    Result input(int index, int direction) {
        if (stage != Stage.CHASE || index != prompt || answered) return Result.NONE;
        if (ticks < opened || ticks > opened + window(prompt) + grace) return Result.NONE;
        rebase();
        answered = true;
        if (direction == direction(prompt)) return Result.DODGED;
        return Result.values()[-1 - miss()];
    }

    private int miss() {
        if (++missed >= misses) {
            missed = 0;
            prompt = -1;
            beatStart = story() - EscapeScript.RESTART_AT;
            attempt++;
            return -1 - Result.RESTART.ordinal();
        }
        return -1 - Result.HIT.ordinal();
    }

    static int encode(Result result) { return -1 - result.ordinal(); }

    static Result decode(int signal) { return Result.values()[-1 - signal]; }
}
