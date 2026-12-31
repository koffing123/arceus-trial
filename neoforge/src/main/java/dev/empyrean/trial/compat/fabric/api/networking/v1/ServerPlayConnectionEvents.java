package dev.empyrean.trial.compat.fabric.api.networking.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayNetworkHandler;

public final class ServerPlayConnectionEvents {
    public interface Join { void onPlayReady(ServerPlayNetworkHandler handler, Object sender, MinecraftServer server); }
    public static final Event<Join> JOIN = new Event<>();
}
