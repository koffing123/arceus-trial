package dev.empyrean.trial;

import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import org.joml.Vector3f;

final class TransformCinematic {
    private TransformCinematic() {}

    private static final ParticleEffect GREEN = new DustParticleEffect(new Vector3f(.68f, .85f, .51f), 1.2f);
    private static final ParticleEffect GOLD = new DustParticleEffect(new Vector3f(1f, .86f, .52f), 1.1f);
    private static final ParticleEffect VIOLET = new DustParticleEffect(new Vector3f(.6f, .4f, 1f), 1.4f);
    private static final float[] PLATE_PITCH = {.9f, 1.06f, 1.2f, 1.34f};

    private static int tick(double t) { return (int)Math.round(t * 20); }

    static void gospel(ServerPlayerEntity player, double lane, int age) {
        var world = player.getServerWorld();
        var core = TransformScript.core(lane, age / 20d);
        if (age == tick(TransformScript.G_SHATTER)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_GLASS_BREAK, core.x(), core.y(), core.z(), 1.6f, .7f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, core.x(), core.y(), core.z(), 1.4f, .8f);
            world.spawnParticles(player, GREEN, true, core.x(), core.y(), core.z(), 40, .6, .6, .6, .25);
            world.spawnParticles(player, ParticleTypes.FLASH, true, core.x(), core.y(), core.z(), 1, 0, 0, 0, 0);
        }
        if (age == tick(TransformScript.G_CRY)) {
            var b = TransformScript.gospelBoss(lane, age / 20d);
            Trials.cinematicSound(player, TrialMod.SOUNDS.get("boss.arceus_cry"), b.x(), b.y() + 4, b.z(), 2.0f, 1.0f);
        }
        for (int i = 0; i < 4; i++) {
            if (age == tick(TransformScript.plateFrom(i))) {
                Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, core.x(), TransformScript.FLOOR, core.z(), 1.2f, PLATE_PITCH[i]);
                var p = TransformScript.plate(lane, i, age / 20d + .05);
                if (p != null) IntroCinematic.ripple(player, p.x(), TransformScript.FLOOR + .05, p.z(), .7);
            }
            if (age == tick(TransformScript.plateFused(i))) {
                Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_POWER_SELECT, core.x(), core.y(), core.z(), 1.5f, PLATE_PITCH[i]);
                Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, core.x(), core.y(), core.z(), 1.1f, PLATE_PITCH[i]);
            }
        }
        if (age == tick(TransformScript.G_BEAM_AT)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_ACTIVATE, core.x(), core.y() + 6, core.z(), 2.4f, .62f);
        }
        if (age == tick(TransformScript.G_LIFT_AT)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, core.x(), core.y(), core.z(), 1.3f, .7f);
            IntroCinematic.ripple(player, lane, TransformScript.FLOOR + .05, TransformScript.BOSS_Z, 1.3);
        }
        if (age == tick(TransformScript.G_ENGULF_AT)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_AMBIENT, core.x(), core.y(), core.z(), 2.0f, .6f);
        }
        if (age == tick(TransformScript.G_MORPH - .1)) {
            Trials.cinematicSound(player, TrialMod.SOUNDS.get("gospel_reveal"), core.x(), core.y(), core.z(), 1f, 1f);
            Trials.cinematicSound(player, SoundEvents.ITEM_TOTEM_USE, core.x(), core.y(), core.z(), .8f, .8f);
        }
        if (age == tick(TransformScript.G_EYES)) {
            var f = TransformScript.gospelFace(lane, age / 20d);
            for (int side = -1; side <= 1; side += 2)
                world.spawnParticles(player, ParticleTypes.END_ROD, true, f.x() + .22 * side, f.y() + .1, f.z() - .45, 1, 0, 0, 0, 0);
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, f.x(), f.y(), f.z(), .8f, 1.6f);
        }
        if (age == tick(TransformScript.G_LAND)) {
            for (int k = 0; k < 4; k++)
                Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_STEP, lane, TransformScript.FLOOR, TransformScript.BOSS_Z, 1.2f, .7f + k * .05f);
            IntroCinematic.ripple(player, lane, TransformScript.FLOOR + .05, TransformScript.BOSS_Z, 1.4);
            for (int k = 0; k < 28; k++) {
                double a = k * Math.TAU / 28;
                world.spawnParticles(player, GOLD, true, lane + Math.cos(a), TransformScript.FLOOR + .1, TransformScript.BOSS_Z + Math.sin(a),
                    0, Math.cos(a), .03, Math.sin(a), .2);
            }
        }
    }

    static void origin(ServerPlayerEntity player, double lane, double ledge, int age) {
        var world = player.getServerWorld();
        var spot = TransformScript.gospelSpot(lane);
        if (age == tick(TransformScript.O_CALL_AT)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_DEACTIVATE, spot.x(), spot.y() + 3, spot.z(), 2.0f, .5f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_END_PORTAL_SPAWN, spot.x(), spot.y() + 3, spot.z(), .6f, .7f);
        }
        if (age == tick(TransformScript.O_CALL_AT + TransformScript.DRAGON_ABSORBED)) {
            Trials.cinematicSound(player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), spot.x(), spot.y() + 3, spot.z(), 1.2f, .55f);
            world.spawnParticles(player, ParticleTypes.FLASH, true, spot.x(), spot.y() + 3.4, spot.z(), 1, 0, 0, 0, 0);
        }
        if (age == tick(TransformScript.O_RELEASE)) {
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, spot.x(), spot.y() + 2, spot.z(), 1.6f, .6f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_DEACTIVATE, spot.x(), spot.y() + 2, spot.z(), 1.6f, .8f);
        }

        for (double at : new double[]{TransformScript.O_SHAKE_AT, TransformScript.O_SHAKE_AT + 1.6, TransformScript.O_SUMMON + .4, TransformScript.O_SUMMON + 2.6})
            if (age == tick(at))
                Trials.cinematicSound(player, TrialMod.SOUNDS.get("arena_impact_earth_rubble"), lane, TransformScript.FLOOR, ledge - 4, 1.1f, .6f);
        if (age == tick(TransformScript.O_SUMMON + .8))
            Trials.cinematicSound(player, SoundEvents.ENTITY_WARDEN_EMERGE, lane, TransformScript.FLOOR - 4, ledge + 4, 2.0f, .55f);
        double rise = age / 20d - TransformScript.O_SUMMON;
        if (rise > 1 && rise < 6 && age % 3 == 0) {

            world.spawnParticles(player, VIOLET, true, lane + (player.getRandom().nextDouble() - .5) * 14, TransformScript.FLOOR + .2, ledge - .6,
                3, .4, .1, .4, .05);
            world.spawnParticles(player, ParticleTypes.ASH, true,
                lane, TransformScript.FLOOR + 2, ledge, 10, 6, 1.5, .5, .02);
        }
        if (age == tick(TransformScript.O_SUMMON + 7.1))
            Trials.cinematicSound(player, TrialMod.SOUNDS.get("boss.arceus_cry"), lane, TransformScript.FLOOR + 8, ledge + 8, 2.6f, .7f);
    }
}
