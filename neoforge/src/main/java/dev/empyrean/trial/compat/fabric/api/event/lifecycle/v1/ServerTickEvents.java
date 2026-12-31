package dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;

public final class ServerTickEvents {
    public static final Event<Consumer<MinecraftServer>> END_SERVER_TICK = new Event<>();
}
