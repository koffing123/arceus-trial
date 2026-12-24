package dev.empyrean.trial.finale;

import dev.empyrean.trial.BossTags;
import dev.empyrean.trial.ArenaLayout;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.Trials;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

public final class TrialPresentation {
    private record Recall(UUID battle,int deadline,boolean healParty){}
    private static final Map<UUID,Recall> RECALLS=new HashMap<>();
    private static final Set<UUID> APPROACHED=new HashSet<>();

    private TrialPresentation(){}

    static void register(){
        CobblemonEvents.LOOT_DROPPED.subscribe(event->{
            if(event.getEntity() instanceof PokemonEntity boss
                && boss.getWorld().getRegistryKey().equals(TrialMod.REALM)
                && Trials.isBoss(boss) && boss.getAspects().contains("origin_light"))event.cancel();
        });
    }

    static void queueRecall(ServerPlayerEntity player,UUID battle,boolean healParty){
        RECALLS.put(player.getUuid(),new Recall(battle,player.getServer().getTicks()+80,healParty));
    }

    static void clear(){
        RECALLS.clear();
        APPROACHED.clear();
    }

    static void tick(MinecraftServer server){
        if(!RECALLS.isEmpty())RECALLS.entrySet().removeIf(entry->recall(server,entry.getKey(),entry.getValue()));
        if(server.getTicks()%4!=0)return;
        var world=server.getWorld(TrialMod.REALM);
        if(world==null)return;
        var players=world.getPlayers();
        if(!APPROACHED.isEmpty())APPROACHED.removeIf(id->{
            var player=server.getPlayerManager().getPlayer(id);
            return player==null || player.getServerWorld()!=world;
        });
        for(var player:players){
            if(player.getY()<225.65 || player.getZ()<ArenaLayout.FRONT
                || player.getZ()>46 || APPROACHED.contains(player.getUuid())
                || BattleRegistry.getBattleByParticipatingPlayer(player)!=null)continue;
            double lane=ArenaLayout.laneCenter(player.getX());
            if(Math.abs(player.getX()-lane)>10)continue;
            var id=player.getUuid();

            var boss=Trials.bossOf(player);
            if(boss==null || !boss.getBoundingBox().intersects(player.getBoundingBox().expand(68)))continue;
            var tag=boss.getPokemon().getPersistentData();
            if(tag.getInt(BossTags.FORM)!=0 || !tag.getUuid(BossTags.OWNER).equals(id))continue;
            Trials.greet(player,boss);
            APPROACHED.add(id);
        }
    }

    private static boolean recall(MinecraftServer server,UUID id,Recall recall){
        var player=server.getPlayerManager().getPlayer(id);
        if(player==null || !player.getServerWorld().getRegistryKey().equals(TrialMod.REALM)
            || server.getTicks()>=recall.deadline())return true;
        var current=BattleRegistry.getBattleByParticipatingPlayer(player);
        if(current!=null && !current.getEnded())return !current.getBattleId().equals(recall.battle());
        for(var pokemon:Cobblemon.INSTANCE.getStorage().getParty(player)){

            if(recall.healParty())pokemon.heal();
            var entity=pokemon.getEntity();
            if(entity!=null && entity.isAlive() && entity.getWorld()==player.getServerWorld()){
                entity.recallWithAnimation();
            }
        }
        return true;
    }
}
