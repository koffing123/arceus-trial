package dev.empyrean.trial.compat.fabric.api.client.event.lifecycle.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;

public final class ClientTickEvents {
    public static final Event<Consumer<MinecraftClient>> END_CLIENT_TICK = new Event<>();
}
