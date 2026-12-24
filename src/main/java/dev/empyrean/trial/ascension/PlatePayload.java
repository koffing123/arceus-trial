package dev.empyrean.trial.ascension;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record PlatePayload(int entityId,boolean flame) implements CustomPayload {
    public static final CustomPayload.Id<PlatePayload> ID =
        new CustomPayload.Id<>(Identifier.of("gospel_ascension","plate_transition"));
    static final PacketCodec<RegistryByteBuf,PlatePayload> CODEC=PacketCodec.ofStatic(
        (buffer,value)->{buffer.writeVarInt(value.entityId());buffer.writeBoolean(value.flame());},
        buffer->new PlatePayload(buffer.readVarInt(),buffer.readBoolean()));
    @Override public CustomPayload.Id<PlatePayload> getId(){return ID;}
}

