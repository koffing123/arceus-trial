package dev.empyrean.trial.finale;

import java.util.UUID;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.battles.interpreter.instructions.MoveInstruction;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record TrialCameraCue(UUID battle,int user,int target,String move,int style) implements CustomPayload {
    public static final Id<TrialCameraCue> ID=new Id<>(Finale.id("battle_camera"));
    private static final PacketCodec<RegistryByteBuf,TrialCameraCue> CODEC=PacketCodec.ofStatic((buf,p)->{
        buf.writeUuid(p.battle); buf.writeVarInt(p.user); buf.writeVarInt(p.target);
        buf.writeString(p.move); buf.writeVarInt(p.style);
    },buf->new TrialCameraCue(buf.readUuid(),buf.readVarInt(),buf.readVarInt(),buf.readString(80),buf.readVarInt()));

    @Override public Id<TrialCameraCue> getId(){return ID;}

    static void register(){PayloadTypeRegistry.playS2C().register(ID,CODEC);}

    public static void onMove(PokemonBattle battle,MoveInstruction instruction){
        var user=instruction.getUserPokemon().getEntity();
        if(user==null || battle.getEnded() || battle.getPlayers().isEmpty())return;
        boolean trial=java.util.stream.StreamSupport.stream(battle.getActors().spliterator(),false).flatMap(actor->actor.getPokemonList().stream())
            .anyMatch(pokemon->{
                var aspects=pokemon.getOriginalPokemon().getAspects();
                return aspects.contains("empyrean_trial_boss") || aspects.contains("sky-final-boss");
            });
        if(!trial)return;
        var target=instruction.getTargetPokemon();
        PokemonEntity victim=target==null?null:target.getEntity();
        var move=instruction.getMove();
        var name=move.getName();
        if(name.equals("solarcollapse")||name.equals("solarverdict"))return;
        boolean spread=instruction.getSpreadTargets().size()>1;
        int style=TrialFilm.forMove(name,move.getDamageCategory().getName(),spread);
        var cue=new TrialCameraCue(battle.getBattleId(),user.getId(),victim==null?-1:victim.getId(),name,style);
        for(var player:battle.getPlayers()){
            var dimension=player.getServerWorld().getRegistryKey().getValue();
            if(!dimension.equals(Identifier.of("empyrean_trial","empyrean")) && !Finale.isStaged(player))continue;
            if(ServerPlayNetworking.canSend(player,ID))ServerPlayNetworking.send(player,cue);
        }
    }
}
