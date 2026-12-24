package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Finale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

final class EscapeAudio {
    private static final Identifier WIND = Finale.id("flight_wind");
    static final Identifier BEAM = Finale.id("cosmic_beam");
    static final Identifier WHOOSH = mc("entity.breeze.wind_burst");
    static final Identifier HEARTBEAT = mc("entity.warden.heartbeat");
    static final Identifier SLOW_IN = mc("entity.warden.sonic_charge");
    static final Identifier ROAR = mc("entity.ender_dragon.growl");
    static final Identifier HIT = mc("entity.generic.explode");
    static final Identifier CHARGE = mc("block.beacon.activate");
    static final Identifier BIG_CHARGE = mc("block.respawn_anchor.charge");
    static final Identifier CRY = mc("entity.elder_guardian.curse");
    static final Identifier BREAK = mc("block.amethyst_cluster.break");
    static final Identifier GRAB = mc("entity.horse.saddle");
    static final Identifier LAND = mc("entity.player.big_fall");

    private static final List<SoundInstance> SOUNDS = new ArrayList<>();
    private static Bed bed;

    private EscapeAudio() {}

    private static Identifier mc(String path) { return Identifier.of("minecraft", path); }

    static void tick(MinecraftClient client, double timeScale, double speed) {
        if (bed == null || bed.isDone()) {
            bed = new Bed();
            client.getSoundManager().play(bed);
        }
        double slow = 1 - timeScale;
        bed.targetVolume = (float)(.34 + .14 * speed - .18 * slow);
        bed.targetPitch = (float)(1 + .12 * speed - .45 * slow);
    }

    static void play(Identifier id, float volume, float pitch) {
        var client = MinecraftClient.getInstance();
        var sound = new PositionedSoundInstance(id, SoundCategory.PLAYERS, volume, pitch, SoundInstance.createRandom(),
            false, 0, SoundInstance.AttenuationType.NONE, 0, 0, 0, true);
        SOUNDS.add(sound);
        if (SOUNDS.size() > 24) SOUNDS.remove(0);
        client.getSoundManager().play(sound);
    }

    static void stop(MinecraftClient client) {
        for (var sound : SOUNDS) client.getSoundManager().stop(sound);
        SOUNDS.clear();
        if (bed != null) { client.getSoundManager().stop(bed); bed = null; }
    }

    private static final class Bed extends MovingSoundInstance {
        float targetVolume = .3f, targetPitch = 1;

        Bed() {
            super(SoundEvent.of(WIND), SoundCategory.AMBIENT, SoundInstance.createRandom());
            repeat = true;
            relative = true;
            attenuationType = SoundInstance.AttenuationType.NONE;
            volume = .02f;
            pitch = 1;
        }

        @Override public void tick() {
            volume += (targetVolume - volume) * .3f;
            pitch += (targetPitch - pitch) * .35f;
        }
    }
}
