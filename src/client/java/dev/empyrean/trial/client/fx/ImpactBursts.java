package dev.empyrean.trial.client.fx;

import com.cobblemon.mod.common.client.particle.BedrockParticleOptionsRepository;
import com.cobblemon.mod.common.client.particle.ParticleStorm;
import dev.empyrean.trial.TrialMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ImpactBursts {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");
    public enum Palette { GOLD, VIOLET, SKY }

    public enum Size {
        LIGHT(false, true, true, false, true, false),
        HEAVY(true, true, true, true, true, true);
        final boolean gather, flash, ring, shock, debris, smoke;
        Size(boolean gather, boolean flash, boolean ring, boolean shock, boolean debris, boolean smoke) {
            this.gather = gather; this.flash = flash; this.ring = ring; this.shock = shock; this.debris = debris; this.smoke = smoke;
        }
    }

    private static final String[] LAYERS = {"gather", "flash", "ring", "shock", "debris", "smoke"};
    private static final Identifier[][] IDS = new Identifier[Palette.values().length][LAYERS.length];
    static {
        for (var p : Palette.values())
            for (int l = 0; l < LAYERS.length; l++)
                IDS[p.ordinal()][l] = TrialMod.id("impact_" + LAYERS[l] + "_" + p.name().toLowerCase());
    }
    private static final int GATHER = 0, FLASH = 1, RING = 2, SHOCK = 3, DEBRIS = 4, SMOKE = 5;
    private static final double RANGE = 160;
    private static final Identifier METEOR = TrialMod.id("unmaking_meteor");

    private static final int SLOTS = 32;
    private static final double[] sx = new double[SLOTS], sy = new double[SLOTS], sz = new double[SLOTS];
    private static final long[] due = new long[SLOTS];
    private static final int[] what = new int[SLOTS];
    private static final boolean[] used = new boolean[SLOTS];
    private static boolean warned;

    private ImpactBursts() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(ImpactBursts::tick);
        ClientEntityEvents.ENTITY_UNLOAD.register(ImpactBursts::unloaded);
    }

    public static void impact(Vec3d at, Palette palette, Size size) {
        var client = MinecraftClient.getInstance();
        if (client.world == null || !near(client, at)) return;
        if (size.flash) spawn(client.world, palette, FLASH, at);
        if (size.ring) spawn(client.world, palette, RING, at);
        if (size.shock) spawn(client.world, palette, SHOCK, at);
        if (size.debris) spawn(client.world, palette, DEBRIS, at);
        if (size.smoke) schedule(at, palette, SMOKE, 2);
    }

    public static void incoming(Vec3d at, Palette palette, Size size, int ticks) {
        if (size.gather) schedule(at, palette, GATHER, Math.max(0, ticks - 6));
        schedule(at, palette, size == Size.HEAVY ? -1 : -2, ticks);
    }

    private static void schedule(Vec3d at, Palette palette, int layer, int ticks) {
        var client = MinecraftClient.getInstance();
        if (client.world == null) return;
        for (int i = 0; i < SLOTS; i++) {
            if (used[i]) continue;
            used[i] = true;
            sx[i] = at.x; sy[i] = at.y; sz[i] = at.z;
            due[i] = client.world.getTime() + ticks;

            what[i] = palette.ordinal() << 8 | (layer & 0xff);
            return;
        }
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null) { java.util.Arrays.fill(used, false); return; }
        if (client.isPaused()) return;
        long now = client.world.getTime();
        for (int i = 0; i < SLOTS; i++) {
            if (!used[i] || due[i] > now) continue;
            used[i] = false;
            if (now - due[i] > 40) continue;
            var palette = Palette.values()[what[i] >> 8];
            int layer = (byte)(what[i] & 0xff);
            var at = new Vec3d(sx[i], sy[i], sz[i]);
            if (layer == -1) impact(at, palette, Size.HEAVY);
            else if (layer == -2) impact(at, palette, Size.LIGHT);
            else if (near(client, at)) spawn(client.world, palette, layer, at);
        }
    }

    private static void unloaded(Entity entity, ClientWorld world) {
        if (!(entity instanceof DisplayEntity.BlockDisplayEntity display)) return;
        if (entity.getRemovalReason() != Entity.RemovalReason.DISCARDED) return;
        var data = display.getData();
        if (data == null || !METEOR.equals(Registries.BLOCK.getId(data.blockState().getBlock()))) return;
        var at = entity.getPos();
        impact(at, Palette.VIOLET, Size.HEAVY);
        schedule(at.add(0, 2, 0), Palette.VIOLET, SHOCK, 4);
        schedule(at.add(0, 1, 0), Palette.VIOLET, SMOKE, 8);
    }

    private static boolean near(MinecraftClient client, Vec3d at) {
        var cam = client.gameRenderer.getCamera().getPos();
        return cam.squaredDistanceTo(at) < RANGE * RANGE;
    }

    private static void spawn(ClientWorld world, Palette palette, int layer, Vec3d at) {
        try {
            var options = BedrockParticleOptionsRepository.INSTANCE.getEffect(IDS[palette.ordinal()][layer]);
            if (options == null) return;
            ParticleStorm.Companion.createAtPosition(world, options, at).spawn();
        } catch (RuntimeException e) {
            if (!warned) { warned = true; LOG.warn("Impact burst {} could not spawn", IDS[palette.ordinal()][layer], e); }
        }
    }
}
