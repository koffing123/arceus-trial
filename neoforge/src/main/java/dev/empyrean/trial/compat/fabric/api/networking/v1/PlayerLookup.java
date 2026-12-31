package dev.empyrean.trial.compat.fabric.api.networking.v1;

import java.util.Collection;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.PlayerAssociatedNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkManager;

public final class PlayerLookup {
    public static Collection<ServerPlayerEntity> tracking(Entity entity) {
        if (!(entity.getWorld().getChunkManager() instanceof ServerChunkManager chunks)) throw new IllegalArgumentException("Only on the server");
        var tracker = chunks.chunkLoadingManager.entityTrackers.get(entity.getId());
        return tracker == null ? List.of() : tracker.listeners.stream().map(PlayerAssociatedNetworkHandler::getPlayer).toList();
    }
}
