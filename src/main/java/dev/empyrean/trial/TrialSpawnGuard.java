package dev.empyrean.trial;

import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TrialSpawnGuard {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");
    private static int turnedAway;

    private TrialSpawnGuard() {}

    public static void register() {
        CobblemonEvents.ENTITY_SPAWN.subscribe(com.cobblemon.mod.common.api.Priority.HIGHEST, event -> {
            var entity = event.getEntity();
            if (entity != null && isTrialWorld(entity.getWorld())) event.cancel();
            return kotlin.Unit.INSTANCE;
        });
    }

    public static boolean isTrialWorld(World world) {
        return world != null && WayHome.isTrial(world.getRegistryKey().getValue().toString());
    }

    public static boolean allowed(Entity entity) {
        if (!(entity instanceof MobEntity mob)) return true;
        if (!(entity instanceof PokemonEntity mon)) return false;
        if (mon.getOwnerUuid() != null) return true;
        if (Trials.isBoss(mon)) return true;
        return mob.isAiDisabled();
    }

    public static boolean refuse(ServerWorld world, Entity entity) {
        if (!isTrialWorld(world) || allowed(entity)) return false;
        if (turnedAway++ < 8) LOG.info("Kept {} out of {}", entity.getType(), world.getRegistryKey().getValue());
        return true;
    }

    public static void loaded(Entity entity, ServerWorld world) {
        if (isTrialWorld(world) && !allowed(entity)) {
            LOG.info("Removed {} from {}", entity.getType(), world.getRegistryKey().getValue());
            world.getServer().execute(() -> { if (!entity.isRemoved()) entity.discard(); });
        }
    }
}
