package dev.empyrean.trial;

import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import org.joml.Vector3f;

final class IntroCinematic {
    private IntroCinematic() {}

    private static final ParticleEffect GOLD = new DustParticleEffect(new Vector3f(1f, .86f, .52f), 1.1f);
    private static final ParticleEffect PEARL = new DustParticleEffect(new Vector3f(1f, .97f, .9f), .8f);

    private static final double[][] HOOVES = {{-.64, -1.67}, {.63, 1.28}, {.64, -1.67}, {-.63, 1.28}};

    static void footfalls(ServerPlayerEntity player, double lane, double t) {
        if (t < IntroScript.WALK_AT || t > IntroScript.WALK_AT + IntroScript.WALK_TIME + .1) return;
        double before = IntroScript.phase(t - .05), now = IntroScript.phase(t);
        if (now <= before) return;
        var root = IntroScript.boss(lane, t);
        for (int i = 0; i < HOOVES.length; i++) {
            double plant = IntroScript.PLANTS[i];
            if (Math.floor(now - plant) == Math.floor(before - plant)) continue;
            double x = root.x() + HOOVES[i][0], y = root.y() + .05, z = root.z() + HOOVES[i][1];
            boolean fore = i % 2 == 0;
            Trials.cinematicSound(player, SoundEvents.ENTITY_IRON_GOLEM_STEP, x, y, z, fore ? 1.5f : 1.2f,
                (fore ? .52f : .6f) + player.getRandom().nextFloat() * .06f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, x, y, z, .35f, 1.5f + player.getRandom().nextFloat() * .2f);
            ripple(player, x, y, z, fore ? .9 : .75);
        }
    }

    static void ripple(ServerPlayerEntity player, double x, double y, double z, double reach) {
        var world = player.getServerWorld();
        for (int k = 0; k < 14; k++) {
            double a = k * Math.TAU / 14;
            world.spawnParticles(player, k % 3 == 0 ? GOLD : PEARL, true, x + Math.cos(a) * .3, y, z + Math.sin(a) * .3,
                0, Math.cos(a), .02, Math.sin(a), reach * .09);
        }
        world.spawnParticles(player, ParticleTypes.END_ROD, true, x, y + .1, z, 2, .25, .02, .25, .012);
    }

    private static void ascension(ServerPlayerEntity player, double lane, int age) {
        var world = player.getServerWorld();
        if (age == tick(IntroScript.BEAM_AT)) {
            var r = IntroScript.boss(lane, IntroScript.BEAM_AT);
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_ACTIVATE, r.x(), r.y() + 6, r.z(), 2.4f, .62f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, r.x(), r.y() + 3, r.z(), 1.4f, .7f);
        }
        if (age == tick(IntroScript.RISE_AT)) {
            var r = IntroScript.ground(lane, IntroScript.RISE_AT);
            Trials.cinematicSound(player, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, r.x(), r.y() + 2, r.z(), 1.3f, .7f);
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_POWER_SELECT, r.x(), r.y() + 2, r.z(), 1.1f, .8f);

            for (double[] h : HOOVES) ripple(player, r.x() + h[0], r.y() + .05, r.z() + h[1], 1.1);
        }
        if (age == tick(IntroScript.LAND_AT - .05)) {
            var r = IntroScript.ground(lane, IntroScript.LAND_AT);
            for (int i = 0; i < HOOVES.length; i++) {
                double x = r.x() + HOOVES[i][0], z = r.z() + HOOVES[i][1];
                Trials.cinematicSound(player, SoundEvents.ENTITY_IRON_GOLEM_STEP, x, r.y(), z, 1.7f, .48f + i * .03f);
                ripple(player, x, r.y() + .05, z, 1.2);
            }
            Trials.cinematicSound(player, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, r.x(), r.y(), r.z(), .6f, 1.1f);
            for (int k = 0; k < 32; k++) {
                double a = k * Math.TAU / 32;
                world.spawnParticles(player, k % 2 == 0 ? GOLD : PEARL, true, r.x() + Math.cos(a) * 1.2, r.y() + .1, r.z() + Math.sin(a) * 1.6,
                    0, Math.cos(a), .03, Math.sin(a), .22);
            }
        }
    }

    private static int tick(double t) { return (int)Math.round(t * 20); }

    static void beats(ServerPlayerEntity player, double lane, double t, int age) {
        ascension(player, lane, age);
        var world = player.getServerWorld();
        var root = IntroScript.boss(lane, t);
        if (age == (int)Math.round((IntroScript.LINES[0].at() - .1) * 20)) {

            for (int side = -1; side <= 1; side += 2)
                world.spawnParticles(player, ParticleTypes.END_ROD, true, root.x() + .35 * side, root.y() + 4.85, root.z() - 2.05,
                    1, 0, 0, 0, 0);
        }
        int roar = (int)Math.round((IntroScript.ROAR_AT + .35) * 20);
        if (age >= roar && age < roar + 24 && age % 2 == 0) {

            double sweep = (age - roar) / 24d * Math.TAU;
            for (int k = 0; k < 3; k++) {
                double a = sweep + k * Math.TAU / 3;
                world.spawnParticles(player, k == 0 ? ParticleTypes.END_ROD : GOLD, true,
                    root.x() + Math.cos(a) * 2.25, root.y() + 3.0 + Math.sin(a) * 2.25, root.z() + 1.1, 1, 0, 0, 0, 0);
            }
        }
        if (age == roar + 24) {
            world.spawnParticles(player, ParticleTypes.FLASH, true, root.x(), root.y() + 3.2, root.z() - .6, 1, 0, 0, 0, 0);
            for (int k = 0; k < 28; k++) {
                double a = k * Math.TAU / 28;
                world.spawnParticles(player, GOLD, true, root.x(), root.y() + 3.0, root.z() + 1.1,
                    0, Math.cos(a), Math.sin(a), 0, .32);
            }
            Trials.cinematicSound(player, SoundEvents.BLOCK_BEACON_POWER_SELECT, root.x(), root.y() + 3, root.z(), .9f, 1.25f);
        }
    }
}
