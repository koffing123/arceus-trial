package dev.empyrean.trial.client.fx;

import com.cobblemon.mod.common.client.particle.BedrockParticleOptionsRepository;
import com.cobblemon.mod.common.client.particle.ParticleStorm;
import dev.empyrean.trial.TrialCounters;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CheeseCounterFx {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");

    static final int BEAT = 8;
    private static final int SLOTS = 24;
    private static final Identifier[] ids = new Identifier[SLOTS];
    private static final int[] entity = new int[SLOTS];
    private static final double[] lift = new double[SLOTS];
    private static final long[] due = new long[SLOTS];
    private static final boolean[] used = new boolean[SLOTS];
    private static boolean warned;

    private CheeseCounterFx() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(CheeseCounterFx::tick);
    }

    public static void receive(MinecraftClient client, TrialPackets.Counter packet) {
        if (client.world == null) return;
        var kinds = TrialCounters.Kind.values();
        if (packet.kind() < 0 || packet.kind() >= kinds.length) return;
        var kind = kinds[packet.kind()];
        Entity boss = packet.boss() < 0 ? null : client.world.getEntityById(packet.boss());
        Entity user = packet.user() < 0 ? null : client.world.getEntityById(packet.user());
        var palette = packet.violet() ? ImpactBursts.Palette.VIOLET : ImpactBursts.Palette.GOLD;
        if (boss != null && kind != TrialCounters.Kind.BIDOOF && kind != TrialCounters.Kind.UNLOCK)
            ImpactBursts.incoming(boss.getPos().add(0, boss.getHeight() * .5, 0), palette, ImpactBursts.Size.LIGHT, BEAT);
        switch (kind) {
            case PERISH -> { at(boss, "counter_notes", .6, 0); at(user, "counter_zzz", 1, BEAT + 14); }
            case DESTINY -> at(user, "counter_chain", .5, BEAT);
            case OHKO -> {
                switch (packet.detail()) {
                    case "fissure" -> at(boss, "counter_seal", 0, BEAT - 4);
                    case "sheercold" -> at(boss, "counter_steam", 0, BEAT);
                    case "horndrill" -> { at(boss, "counter_shards", .45, BEAT); at(user, "counter_dizzy", 1, BEAT + 6); }
                    default -> at(boss, "counter_shards", .45, BEAT);
                }
            }
            case PAINSPLIT -> at(user, "counter_split", .5, BEAT);
            case ABILITY -> at(user, "counter_zzz", 1, BEAT + 4);
            case FEAR -> at(user, "counter_flick", .5, BEAT);
            case PERCENT -> at(boss, "counter_sliver", .5, BEAT);
            case LOCK -> { at(user, "counter_splash", 0, BEAT + 2); at(user, "counter_splash", 0, BEAT + 16); }
            case ITEM -> at(user, "counter_bonk", 1, BEAT + 6);
            case TRANSFORM, BIDOOF -> at(user, "counter_poof", .3, kind == TrialCounters.Kind.BIDOOF ? 0 : BEAT);
            case PP -> at(boss, "counter_well", 0, 2);
            default -> {}
        }
    }

    private static void at(Entity target, String effect, double height, int ticks) {
        var client = MinecraftClient.getInstance();
        if (target == null || client.world == null) return;
        for (int i = 0; i < SLOTS; i++) {
            if (used[i]) continue;
            used[i] = true;
            ids[i] = TrialMod.id(effect);
            entity[i] = target.getId();
            lift[i] = height;
            due[i] = client.world.getTime() + Math.max(0, ticks);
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
            var target = client.world.getEntityById(entity[i]);
            if (target == null) continue;

            double up = Math.max(0, target.getHeight() * lift[i] - (lift[i] > 0 ? 1.2 : 0));
            spawn(client, ids[i], target.getPos().add(0, up, 0));
        }
    }

    private static void spawn(MinecraftClient client, Identifier id, Vec3d at) {
        try {
            var options = BedrockParticleOptionsRepository.INSTANCE.getEffect(id);
            if (options == null) return;
            ParticleStorm.Companion.createAtPosition(client.world, options, at).spawn();
        } catch (RuntimeException e) {
            if (!warned) { warned = true; LOG.warn("Cheese counter effect {} could not spawn", id, e); }
        }
    }
}
