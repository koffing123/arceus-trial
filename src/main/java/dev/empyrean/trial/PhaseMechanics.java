package dev.empyrean.trial;

import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import kotlin.Unit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public final class PhaseMechanics implements ModInitializer {
    public enum OriginTip {
        START, ZENITH, INFERNO, DELUGE, VERDURE, MARK, STRIKE, STAGGER, CONVERGENCE, UNMAKING, COUNTDOWN, COLLAPSE, HEAVENFALL, RITEIMPACT, RITECANCEL, INVOCATION, COUNCIL;

        static OriginTip fromSignal(String cue) {
            for (OriginTip tip : values())
                if (tip.name().equalsIgnoreCase(cue)) return tip;
            return null;
        }
    }

    public record Cue(String phase, int stage, double x, double y, double z, String detail) implements CustomPayload {
        public static final Id<Cue> ID = new Id<>(TrialMod.id("phase_mechanic"));
        private static final OriginTip[] ORIGIN_TIPS = OriginTip.values();
        static final PacketCodec<RegistryByteBuf, Cue> CODEC = PacketCodec.ofStatic((buf, cue) -> {
            buf.writeString(cue.phase);
            buf.writeVarInt(cue.stage);
            buf.writeDouble(cue.x);
            buf.writeDouble(cue.y);
            buf.writeDouble(cue.z);
            if (cue.phase.equals("origin")) buf.writeString(cue.detail);
        }, buf -> {
            String phase = buf.readString(8);
            int stage = buf.readVarInt();
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            return new Cue(phase, stage, x, y, z, phase.equals("origin") ? buf.readString(32) : "");
        });

        public Cue(String phase, int stage, double x, double y, double z) {
            this(phase, stage, x, y, z, "");
        }

        static Cue origin(OriginTip tip, String detail) {
            String value = detail == null ? "" : detail;
            if (value.length() > 32) {
                int end = Character.isHighSurrogate(value.charAt(31)) ? 31 : 32;
                value = value.substring(0, end);
            }
            return new Cue("origin", tip.ordinal(), 0, 0, 0, value);
        }

        public OriginTip originTip() {
            return phase.equals("origin") && stage >= 0 && stage < ORIGIN_TIPS.length ? ORIGIN_TIPS[stage] : null;
        }

        @Override
        public Id<Cue> getId() { return ID; }
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(Cue.ID, Cue.CODEC);
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreanmechanic", (battle, instructions, message, remaining) ->
            current -> current.dispatchGo(() -> {
                var slot = message.battlePokemon(0, current);
                if (slot == null || current.getEnded() || !Trials.isPlateChallenge(current, slot.getEffectedPokemon()))
                    return Unit.INSTANCE;
                String phase = message.argumentAt(1), value = message.argumentAt(2);
                if (phase == null || value == null || !value.matches("[0-4]")) return Unit.INSTANCE;
                int stage = Integer.parseInt(value);
                if (phase.equals("boon") || phase.equals("forest") && stage==3) {
                    for (var player : current.getPlayers()) Trials.plateObjective(current,player,stage);
                    if(phase.equals("boon")){
                        if(stage==0)for(var player:current.getPlayers()){
                            if(ServerPlayNetworking.canSend(player,Cue.ID))
                                ServerPlayNetworking.send(player,new Cue("broken",0,0,0,0));
                        }
                        return Unit.INSTANCE;
                    }
                }
                var entity = slot.getEntity();
                if (entity == null) entity = slot.getOriginalPokemon().getEntity();
                if (entity == null) return Unit.INSTANCE;
                var cue = new Cue(phase, stage, entity.getX(), entity.getY(), entity.getZ());
                for (var p : current.getPlayers()) {
                    if (ServerPlayNetworking.canSend(p, Cue.ID)) ServerPlayNetworking.send(p, cue);
                }
                return Unit.INSTANCE;
            }));
    }
}
