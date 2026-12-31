package dev.empyrean.trial.compat.fabric.api.networking.v1;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;


public final class PayloadTypeRegistry {
    private static final PayloadTypeRegistry S2C = new PayloadTypeRegistry(), C2S = new PayloadTypeRegistry();
    public final Map<CustomPayload.Id<?>, PacketCodec<? super RegistryByteBuf, ?>> types = new LinkedHashMap<>();
    private PayloadTypeRegistry() {}
    public static PayloadTypeRegistry playS2C() { return S2C; }
    public static PayloadTypeRegistry playC2S() { return C2S; }
    public <T extends CustomPayload> void register(CustomPayload.Id<T> id, PacketCodec<? super RegistryByteBuf, T> codec) {
        if (types.putIfAbsent(id, codec) != null) throw new IllegalArgumentException("Payload registered twice: " + id.id());
    }
}
