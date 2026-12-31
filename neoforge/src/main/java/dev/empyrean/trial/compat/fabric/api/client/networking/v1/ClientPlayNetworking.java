package dev.empyrean.trial.compat.fabric.api.client.networking.v1;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.CustomPayload;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientPlayNetworking {
    public record Context(MinecraftClient client) {}
    public interface PlayPayloadHandler<T extends CustomPayload> { void receive(T payload, Context context); }
    private static final Map<CustomPayload.Id<?>, PlayPayloadHandler<?>> HANDLERS = new HashMap<>();

    public static <T extends CustomPayload> void registerGlobalReceiver(CustomPayload.Id<T> id, PlayPayloadHandler<T> handler) {
        HANDLERS.put(id, handler);
    }

    @SuppressWarnings("unchecked")
    public static void dispatch(CustomPayload payload) {
        var handler = (PlayPayloadHandler<CustomPayload>) HANDLERS.get(payload.getId());
        if (handler != null) handler.receive(payload, new Context(MinecraftClient.getInstance()));
    }

    public static boolean canSend(CustomPayload.Id<?> id) {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        return handler != null && handler.hasChannel(id);
    }

    public static void send(CustomPayload payload) { PacketDistributor.sendToServer(payload); }
}
