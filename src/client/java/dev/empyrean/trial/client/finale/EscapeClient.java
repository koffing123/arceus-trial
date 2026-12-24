package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.client.HudSprites;
import dev.empyrean.trial.client.fx.CameraShake;
import dev.empyrean.trial.finale.EscapePackets;
import dev.empyrean.trial.finale.EscapeScript;
import dev.empyrean.trial.finale.EscapeScript.Beat;
import dev.empyrean.trial.finale.EscapeScript.Kind;
import dev.empyrean.trial.finale.FlightPath;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

final class EscapeClient {
    static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3;
    private static final String[] KEYS = {"A", "D", "W", "S"};

    static final String[] MANEUVER = {"roll", "bank_away", "climb_over", "dive_under"};

    static final double MANEUVER_TIME = 2.6;

    private static int ticks;

    static EscapeScript script = EscapeScript.build(4, 1);
    private static double slow = EscapeScript.SLOW;
    private static double storyBase, beatStart, offset;
    private static int baseTick, openTick = -1, attempt;
    private static double lastBeat;

    private static int prompt = -1, direction, window, openedTick;
    private static boolean sent;
    private static boolean[] held = new boolean[5];
    private static int dodgeDirection = -1, earlierDirection = -1;
    private static double dodgeAt = -1000, earlierAt = -1000, hitAt = -1000, restartAt = -1000;

    private static int verdictTick = -1000;
    private static boolean verdictDodged;
    private static int beamIndex = -1;
    private static double beamFiredAt = -1000;
    private static boolean beamHit;
    private static int shots;

    record ScriptBeam(double at, double aside, double lift) {}
    private static final List<ScriptBeam> scriptBeams = new ArrayList<>();

    private static final List<Double> breaks = new ArrayList<>();
    private static double burstAt = -1000, roarAt = -1000;

    private static final java.util.Set<String> rayCues = new java.util.LinkedHashSet<>(), godCues = new java.util.LinkedHashSet<>();

    private EscapeClient() {}

    static void reset() {
        prompt = -1;
        sent = false;
        dodgeDirection = earlierDirection = -1;
        dodgeAt = earlierAt = hitAt = restartAt = beamFiredAt = burstAt = roarAt = -1000;
        verdictTick = -1000;
        beamIndex = -1;
        shots = 0;
        storyBase = beatStart = offset = 0;
        baseTick = ticks;
        openTick = -1;
        attempt = 0;
        lastBeat = 0;
        scriptBeams.clear();
        breaks.clear();
        rayCues.clear();
        godCues.clear();
        EscapeAudio.stop(MinecraftClient.getInstance());
    }

    private static double story(double tickTime) {
        double real = (tickTime - baseTick) / 20d;
        double base = storyBase + (openTick >= 0 ? EscapeScript.storyDuring(real, slow) : real);
        return base + offset;
    }

    static double clock(float delta) { return Math.max(0, story(ticks + delta)); }

    static double beat(float delta) { return clock(delta) - beatStart; }

    static Beat beatAt(float delta) { return script.at(beat(delta)); }

    static double timeScale(float delta) {
        if (openTick < 0) return 1;
        return EscapeScript.rate((ticks + delta - openTick) / 20d, slow);
    }

    static double slowAmount(float delta) {
        return slow >= 1 ? 0 : (1 - timeScale(delta)) / (1 - slow);
    }

    static void sync(EscapePackets.Sync sync) {
        if (sync.count() != script.count || Math.abs(sync.pacingPct() / 100d - script.pacing) > 1e-3)
            script = EscapeScript.build(sync.count(), sync.pacingPct() / 100d);
        slow = Math.max(.05, Math.min(1, sync.slowPct() / 100d));
        double shown = story(ticks);
        if (sync.openFor() >= 0) {
            openTick = ticks - sync.openFor();
            baseTick = openTick;
            storyBase = sync.storyMs() / 1000d - EscapeScript.storyDuring(sync.openFor() / 20d, slow);
        } else {
            openTick = -1;
            baseTick = ticks;
            storyBase = sync.storyMs() / 1000d;
        }
        offset = 0;

        double drift = shown - story(ticks);
        if (Math.abs(drift) < .6 && shown > 0) offset = drift;
        double newStart = sync.beatStartMs() / 1000d;
        if (Math.abs(newStart - beatStart) > 1e-3) {
            beatStart = newStart;
            lastBeat = beat(0);
        }
        attempt = sync.attempt();
    }

    static java.util.Set<String> takeRayCues() { var out = java.util.Set.copyOf(rayCues); rayCues.clear(); return out; }

    static java.util.Set<String> takeGodCues() { var out = java.util.Set.copyOf(godCues); godCues.clear(); return out; }

    static void receive(EscapePackets.Cue cue) {
        double now = clock(0);
        switch (cue.result()) {
            case EscapePackets.Cue.PROMPT -> {
                prompt = cue.index();
                direction = cue.direction();
                window = Math.max(1, cue.window());
                openedTick = ticks;
                attempt = cue.attempt();
                sent = false;
                if (openTick < 0) {
                    storyBase = story(ticks) - offset;
                    baseTick = openTick = ticks;
                }
                EscapeAudio.play(EscapeAudio.SLOW_IN, .32f, .7f);
                EscapeAudio.play(EscapeAudio.HEARTBEAT, 1f, .8f);
            }
            case EscapePackets.Cue.DODGED -> {

                pushManeuver(cue.direction(), now);
                if (dodgeDirection >= 0 && dodgeDirection < MANEUVER.length) rayCues.add(MANEUVER[dodgeDirection]);
                verdict(true);
                fire(cue.index(), false, now);
                EscapeAudio.play(EscapeAudio.WHOOSH, 1f, 1.15f);
            }
            case EscapePackets.Cue.HIT, EscapePackets.Cue.RESTART -> {
                hitAt = now;
                if (cue.result() == EscapePackets.Cue.RESTART) restartAt = now;
                rayCues.add("hit");
                verdict(false);
                fire(cue.index(), true, now);
                EscapeAudio.play(EscapeAudio.HIT, .55f, 1.3f);
            }
            default -> {}
        }
    }

    private static void verdict(boolean dodged) {
        verdictTick = ticks;
        verdictDodged = dodged;

        if (openTick >= 0) {
            storyBase = story(ticks) - offset;
            baseTick = ticks;
            openTick = -1;
        }
    }

    private static void pushManeuver(int dir, double now) {
        earlierDirection = dodgeDirection;
        earlierAt = dodgeAt;
        dodgeDirection = dir;
        dodgeAt = now;
    }

    private static void fire(int index, boolean hit, double now) {
        if (index == prompt) prompt = -1;
        beamIndex = index;
        beamFiredAt = now;
        beamHit = hit;
        godCues.add("escape_fire");
        shots++;
        EscapeAudio.play(EscapeAudio.BEAM, .55f, 1f);
    }

    static int beamsFired() { return shots; }

    static void tick(MinecraftClient client) {
        ticks++;
        offset *= .8;
        if (Math.abs(offset) < 1e-4) offset = 0;
        scriptEvents();
        if (openTick >= 0 && (ticks - openTick) % 12 == 6) EscapeAudio.play(EscapeAudio.HEARTBEAT, .9f, .75f);
        EscapeAudio.tick(client, timeScale(0), burst(0));
        var options = client.options;
        var keys = new net.minecraft.client.option.KeyBinding[]{options.leftKey, options.rightKey, options.forwardKey, options.backKey, options.jumpKey};
        boolean[] down = new boolean[keys.length];
        int pressed = -1;
        for (int i = 0; i < keys.length; i++) {
            down[i] = keys[i].isPressed();

            boolean fresh = keys[i].wasPressed() || down[i] && !held[i];
            if (fresh && pressed < 0) pressed = i == 4 ? UP : i == 2 ? UP : i == 3 ? DOWN : i;
        }
        held = down;
        if (prompt < 0 || sent || client.currentScreen != null) return;
        if (pressed < 0) return;
        sent = true;
        ClientPlayNetworking.send(new EscapePackets.Input(prompt, pressed));
    }

    private static void scriptEvents() {
        double b = beat(0), was = lastBeat;
        if (b <= was) return;
        lastBeat = b;
        double now = clock(0);
        for (Beat beat : script.beats) {
            double l0 = was - beat.start(), l1 = b - beat.start();
            if (l1 < 0 || l0 >= beat.length()) continue;
            switch (beat.kind()) {
                case LAUNCH -> {
                    if (crossed(l0, l1, 0)) { burstAt = now; EscapeAudio.play(EscapeAudio.WHOOSH, .9f, .8f); rayCues.add("surge"); }
                }
                case ESTABLISH -> {
                    if (crossed(l0, l1, .4)) godCues.add("cry");
                    if (crossed(l0, l1, 1.7)) {

                        scriptBeams.add(new ScriptBeam(now, 8, 3));
                        godCues.add("escape_fire");
                        EscapeAudio.play(EscapeAudio.BEAM, .6f, .85f);
                    }
                    if (crossed(l0, l1, 1.95)) { pushManeuver(RIGHT, now); rayCues.add(MANEUVER[RIGHT]); }
                }
                case TELEGRAPH -> {
                    if (crossed(l0, l1, 0)) EscapeAudio.play(EscapeAudio.CHARGE, .55f, .8f);
                }
                case SETPIECE -> {
                    if (crossed(l0, l1, 0)) { rayCues.add("surge"); burstAt = now; }
                    for (double at : new double[]{.9, 2.0, 3.1})
                        if (crossed(l0, l1, at)) { breaks.add(now); EscapeAudio.play(EscapeAudio.BREAK, 1f, .6f); }
                }
                case BARRAGE -> {
                    double[][] volley = {{.1, -5, 1}, {.5, 6, -2}, {.85, -3, 3.5}};
                    for (double[] shot : volley)
                        if (crossed(l0, l1, shot[0])) {
                            scriptBeams.add(new ScriptBeam(now, shot[1], shot[2]));
                            godCues.add("escape_fire");
                            EscapeAudio.play(EscapeAudio.BEAM, .4f, 1.15f);
                        }
                    if (crossed(l0, l1, .05)) { pushManeuver(RIGHT, now); rayCues.add(MANEUVER[RIGHT]); }
                    if (crossed(l0, l1, .75)) { pushManeuver(UP, now); rayCues.add(MANEUVER[UP]); }
                }
                case DIALOGUE -> {
                    if (crossed(l0, l1, .1)) { godCues.add("cry"); EscapeAudio.play(EscapeAudio.CRY, .35f, 1.4f); }
                }
                case ROAR -> {
                    if (crossed(l0, l1, .15)) { roarAt = now; rayCues.add("surge"); EscapeAudio.play(EscapeAudio.ROAR, .7f, .8f); }
                }
                case FINAL_CHARGE -> {
                    if (crossed(l0, l1, 0)) EscapeAudio.play(EscapeAudio.BIG_CHARGE, .8f, .5f);
                    if (crossed(l0, l1, beat.length() - 1.6)) EscapeAudio.play(EscapeAudio.CHARGE, .7f, .6f);
                }
                default -> {}
            }
        }
        scriptBeams.removeIf(s -> now - s.at() > 2);
        breaks.removeIf(at -> now - at > 4);
    }

    private static boolean crossed(double l0, double l1, double at) { return l0 < at && l1 >= at; }

    static List<ScriptBeam> scriptBeams() { return scriptBeams; }

    static List<Double> breaks() { return breaks; }

    static int maneuver(float delta) {
        return dodgeDirection >= 0 && maneuverTime(delta) < MANEUVER_TIME ? dodgeDirection : -1;
    }

    static double maneuverTime(float delta) { return clock(delta) - dodgeAt; }

    static int earlierManeuver(float delta) {
        return earlierDirection >= 0 && earlierTime(delta) < MANEUVER_TIME ? earlierDirection : -1;
    }

    static double earlierTime(float delta) { return clock(delta) - earlierAt; }

    static double sinceHit(float delta) { return clock(delta) - hitAt; }

    private static double shakeFreq = 6;

    static double shake(float delta) {
        double now = clock(delta), s = 0;
        shakeFreq = 6;
        double h = CameraShake.sample("escape_hit", now - hitAt);
        if (h > s) { s = h; shakeFreq = CameraShake.frequency("escape_hit", now - hitAt); }
        double r = CameraShake.sample("escape_roar", now - roarAt);
        if (r > s) { s = r; shakeFreq = CameraShake.frequency("escape_roar", now - roarAt); }
        double g = CameraShake.sample("escape_grab", now);
        if (g > s) { s = g; shakeFreq = CameraShake.frequency("escape_grab", now); }
        for (var beam : scriptBeams) {
            if (Math.abs(beam.aside()) <= 6) continue;
            double a = CameraShake.sample("escape_near_miss", now - beam.at());
            if (a > s) { s = a; shakeFreq = CameraShake.frequency("escape_near_miss", now - beam.at()); }
        }
        return s;
    }

    static double shakeFrequency() { return shakeFreq; }

    static double burst(float delta) {
        double s = 0;
        double l = clock(delta) - burstAt;
        if (l >= 0 && l < 1.6) s = Math.max(s, Math.min(1, l / .15) * (1 - FlightPath.ease(l / 1.6)));
        double v = (ticks + delta - verdictTick) / 20d;
        if (verdictDodged && v >= 0 && v < .9) s = Math.max(s, (1 - FlightPath.ease(v / .9)));
        return s;
    }

    static double charge(float delta) {
        double b = beat(delta);
        Beat beat = script.at(b);
        double l = b - beat.start();
        return switch (beat.kind()) {
            case TELEGRAPH -> .85 * FlightPath.ease(l / beat.length());
            case FINAL_CHARGE -> FlightPath.ease(l / beat.length());

            case QTE -> beamFiredAt >= beatStart + beat.start() - 1e-6 ? 0 : 1;
            default -> 0;
        };
    }

    static boolean finalCharge(float delta) {
        Beat beat = beatAt(delta);
        return beat.kind() == Kind.FINAL_CHARGE || beat.kind() == Kind.QTE && beat.qte() == script.count - 1 && prompt >= 0;
    }

    static double beamAge(float delta) {
        double t = clock(delta) - beamFiredAt;
        return t < 0 || t > .9 ? -1 : t;
    }

    static boolean beamHit() { return beamHit; }

    static boolean finalBeam() { return beamIndex == script.count - 1; }

    static boolean restarting(float delta) {
        double t = clock(delta) - restartAt;
        return t >= 0 && t < 2;
    }

    static void drawHud(DrawContext draw, int width, int height, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        double slowing = slowAmount(delta);
        if (slowing > .01) vignette(draw, width, height, slowing);
        double v = (ticks + delta - verdictTick) / 20d;
        if (!verdictDodged && v >= 0 && v < .5) {
            int alpha = (int)((1 - FlightPath.ease(v / .5)) * 90);
            draw.fill(0, 0, width, height, alpha << 24 | 0xff4a2a);
        }
        if (verdictDodged && v >= 0 && v < .25) {
            int alpha = (int)((1 - FlightPath.ease(v / .25)) * 70);
            draw.fill(0, 0, width, height, alpha << 24 | 0xf4f8ff);
        }
        double burst = burst(delta);
        if (burst > .02) FinaleWindStreaks.plunge(draw, width, height, clock(delta) * .6, .75 * burst);
        subtitle(draw, width, height, delta);
        if (restarting(delta)) {
            var text = Text.translatable("escape.empyrean_trial.rayquaza_wheels_back_again");
            draw.drawCenteredTextWithShadow(font, text, width / 2, height / 2 - 40, 0xffe7a8);
        }
        if (v >= 0 && v < .8)
            big(draw, Text.translatable(verdictDodged ? "escape.empyrean_trial.dodged" : "escape.empyrean_trial.hit"), width / 2, height / 2 - 46, 1.6f,
                verdictDodged ? 0xb6f1ff : 0xff9a7a, 1 - FlightPath.ease((v - .5) / .3));
        if (prompt < 0) return;
        double remaining = 1 - FlightPath.clamp((ticks + delta - openedTick) / window);

        float scale = (float)(1 + 1.4 * FlightPath.ease(slowing));
        var matrices = draw.getMatrices();
        matrices.push();
        matrices.translate(width / 2f, height * .62f, 0);
        matrices.scale(scale, scale, 1);

        int lit = (int)Math.ceil(remaining * 12);
        int ring = remaining > .35 ? 0xffd46b : 0xff6b4a;
        HudSprites.begin();
        try {
            for (int i = 0; i < 12; i++) {
                double a = i * 2 * Math.PI / 12 - Math.PI / 2;
                int x = (int)Math.round(Math.cos(a) * 16) - 2, y = (int)Math.round(Math.sin(a) * 16) - 2;
                if (i < lit) HudSprites.tint(ring);
                draw.drawGuiTexture(i < lit ? HudSprites.PIP_ON : HudSprites.PIP_OFF, x, y, 5, 4);
                HudSprites.untint();
            }
            var key = Text.literal(KEYS[direction]);
            matrices.push();
            matrices.scale(1.5f, 1.5f, 1);
            HudSprites.key(draw, font, -HudSprites.keyWidth(font, key) / 2, -7, key, 0);
            matrices.pop();
        } finally {
            HudSprites.end();
        }
        matrices.pop();
    }

    private static void vignette(DrawContext draw, int width, int height, double amount) {
        int tint = (int)(amount * 96);
        draw.fill(0, 0, width, height, tint << 24 | 0x2a3038);
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            double u = (i + 1d) / steps;
            int alpha = (int)(amount * 30 * (1 - u) * (1 - u) * 2.2);
            if (alpha <= 0) continue;
            int inX = (int)(width * .22 * u), inY = (int)(height * .22 * u);
            int c = alpha << 24 | 0x05070c;
            draw.fill(0, 0, width, inY, c);
            draw.fill(0, height - inY, width, height, c);
            draw.fill(0, inY, inX, height - inY, c);
            draw.fill(width - inX, inY, width, height - inY, c);
        }
    }

    private static void subtitle(DrawContext draw, int width, int height, float delta) {
        double b = beat(delta);
        Beat beat = script.at(b);
        if (beat.line() < 0 || beat.line() >= EscapeScript.LINES.length) return;
        double l = b - beat.start();
        double a = Math.min(FlightPath.ease(l / .3), 1 - FlightPath.ease((l - beat.length() + .35) / .35));
        if (a <= .02) return;

        dev.empyrean.trial.client.CinematicDialogue.line(draw, width, height, dev.empyrean.trial.client.CinematicDialogue.bar(height),
            dev.empyrean.trial.client.CinematicDialogue.EMPYREAN, EscapeScript.LINES[beat.line()], a);
    }

    private static void big(DrawContext draw, Text text, int x, int y, float scale, int colour, double alpha) {
        if (alpha <= .02) return;
        var matrices = draw.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1);
        draw.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 0, 0,
            Math.max(8, (int)(alpha * 255)) << 24 | colour);
        matrices.pop();
    }
}
