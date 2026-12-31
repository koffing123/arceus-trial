package dev.empyrean.trial.compat.fabric.api.networking.v1;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ServerPlayNetworking {
    public record Context(MinecraftServer server, ServerPlayerEntity player) {}
    public interface PlayPayloadHandler<T extends CustomPayload> { void receive(T payload, Context context); }
    private static final Map<CustomPayload.Id<?>, PlayPayloadHandler<?>> HANDLERS = new HashMap<>();

    public static <T extends CustomPayload> void registerGlobalReceiver(CustomPayload.Id<T> id, PlayPayloadHandler<T> handler) {
        HANDLERS.put(id, handler);
    }

    @SuppressWarnings("unchecked")
    public static void dispatch(CustomPayload payload, ServerPlayerEntity player) {
        var handler = (PlayPayloadHandler<CustomPayload>) HANDLERS.get(payload.getId());
        if (handler != null) handler.receive(payload, new Context(player.getServer(), player));
    }

    public static boolean canSend(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return player.networkHandler != null && player.networkHandler.hasChannel(id);
    }

    public static void send(ServerPlayerEntity player, CustomPayload payload) { PacketDistributor.sendToPlayer(player, payload); }
}
