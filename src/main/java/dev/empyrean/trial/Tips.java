package dev.empyrean.trial;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class Tips {
    public static final String INFO="info", DANGER="danger", REWARD="reward";

    private Tips() {}

    public static void send(ServerPlayerEntity player,String key) { send(player,INFO,Text.translatable(key),false); }

    public static void urgent(ServerPlayerEntity player,String icon,String key) { send(player,icon,Text.translatable(key),true); }

    public static void send(ServerPlayerEntity player,String icon,Text text,boolean urgent) {
        if(ServerPlayNetworking.canSend(player,TrialPackets.Tip.ID))
            ServerPlayNetworking.send(player,new TrialPackets.Tip(icon,text,urgent));
        else player.sendMessage(text,false);
    }

    static Set<ServerPlayerEntity> audience(PokemonBattle battle) {
        var all=new LinkedHashSet<ServerPlayerEntity>();
        battle.getPlayers().forEach(all::add);
        if(!all.isEmpty()) {
            var players=all.iterator().next().getServer().getPlayerManager();
            for(var id:battle.getSpectators()) {
                var watcher=players.getPlayer(id);
                if(watcher!=null)all.add(watcher);
            }
        }
        return all;
    }
}
