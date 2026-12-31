package dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;

public final class ServerLifecycleEvents {
    public static final Event<Consumer<MinecraftServer>> SERVER_STARTED = new Event<>();
    public static final Event<Consumer<MinecraftServer>> SERVER_STOPPING = new Event<>();
    public static final Event<Consumer<MinecraftServer>> SERVER_STOPPED = new Event<>();
}
