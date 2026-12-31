package dev.empyrean.trial.compat.fabric.api.entity.event.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.server.network.ServerPlayerEntity;

public final class ServerPlayerEvents {
    public interface AfterRespawn { void afterRespawn(ServerPlayerEntity old, ServerPlayerEntity player, boolean alive); }
    public static final Event<AfterRespawn> AFTER_RESPAWN = new Event<>();
}
