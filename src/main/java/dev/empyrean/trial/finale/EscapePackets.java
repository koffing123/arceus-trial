package dev.empyrean.trial.finale;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public final class EscapePackets {
    private EscapePackets() {}

    public record Cue(int index, int direction, int window, int result, int attempt) implements CustomPayload {
        public static final int PROMPT = 0, DODGED = 1, HIT = 2, RESTART = 3;
        public static final Id<Cue> ID = new Id<>(Finale.id("escape_cue"));
        public static final PacketCodec<RegistryByteBuf, Cue> CODEC = PacketCodec.ofStatic((buf, cue) -> {
            buf.writeVarInt(cue.index); buf.writeVarInt(cue.direction); buf.writeVarInt(cue.window);
            buf.writeVarInt(cue.result); buf.writeVarInt(cue.attempt);
        }, buf -> new Cue(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        @Override public Id<Cue> getId() { return ID; }
    }

    public record Sync(int count, int pacingPct, int slowPct, int storyMs, int beatStartMs, int openFor, int attempt)
        implements CustomPayload {
        public static final Id<Sync> ID = new Id<>(Finale.id("escape_sync"));
        public static final PacketCodec<RegistryByteBuf, Sync> CODEC = PacketCodec.ofStatic((buf, sync) -> {
            buf.writeVarInt(sync.count); buf.writeVarInt(sync.pacingPct); buf.writeVarInt(sync.slowPct);
            buf.writeVarInt(sync.storyMs); buf.writeVarInt(sync.beatStartMs); buf.writeVarInt(sync.openFor);
            buf.writeVarInt(sync.attempt);
        }, buf -> new Sync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt()));
        @Override public Id<Sync> getId() { return ID; }
    }

    public record Input(int index, int direction) implements CustomPayload {
        public static final Id<Input> ID = new Id<>(Finale.id("escape_input"));
        public static final PacketCodec<RegistryByteBuf, Input> CODEC = PacketCodec.ofStatic((buf, input) -> {
            buf.writeVarInt(input.index); buf.writeVarInt(input.direction);
        }, buf -> new Input(buf.readVarInt(), buf.readVarInt()));
        @Override public Id<Input> getId() { return ID; }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Cue.ID, Cue.CODEC);
        PayloadTypeRegistry.playS2C().register(Sync.ID, Sync.CODEC);
        PayloadTypeRegistry.playC2S().register(Input.ID, Input.CODEC);
    }
}
