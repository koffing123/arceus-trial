package dev.empyrean.trial.ascension;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record AscensionPayload(int entityId,boolean challenge) implements CustomPayload {
    public static final CustomPayload.Id<AscensionPayload> ID=
        new CustomPayload.Id<>(Identifier.of("gospel_ascension","convergence"));
    static final PacketCodec<RegistryByteBuf,AscensionPayload> CODEC=PacketCodec.ofStatic(
        (buffer,value)->{buffer.writeVarInt(value.entityId());buffer.writeBoolean(value.challenge());},
        buffer->new AscensionPayload(buffer.readVarInt(),buffer.readBoolean()));
    @Override public CustomPayload.Id<AscensionPayload> getId(){return ID;}
}

