package dev.empyrean.trial.compat.fabric.api.client.networking.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import java.util.function.BiConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;

public final class ClientPlayConnectionEvents {
    public static final Event<BiConsumer<ClientPlayNetworkHandler, MinecraftClient>> DISCONNECT = new Event<>();
}
