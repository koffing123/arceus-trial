package dev.empyrean.trial;

import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import kotlin.Unit;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

final class AbilityPanel {
    private static final Pattern CHIP=Pattern.compile("([a-z]{1,16}):(\\d{0,2}):([a-z0-9]{0,24})");
    private static final int MOST=6;

    private AbilityPanel() {}

    static void register() {
        ShowdownInterpreter.registerUpdateInstructionParser("-trialstate",(battle,instructions,message,remaining)->
            current->current.dispatchGo(()->{
                if(current.getEnded())return Unit.INSTANCE;
                var packet=new TrialPackets.Abilities(current.getBattleId(),parse(message.argumentAt(1)));
                for(var player:Tips.audience(current))
                    if(ServerPlayNetworking.canSend(player,TrialPackets.Abilities.ID))ServerPlayNetworking.send(player,packet);
                return Unit.INSTANCE;
            }));
    }

    static List<TrialPackets.Abilities.Chip> parse(String state) {
        var chips=new ArrayList<TrialPackets.Abilities.Chip>();
        if(state!=null)for(String part:state.trim().split(",")) {
            var m=CHIP.matcher(part);
            if(m.matches() && chips.size()<MOST)chips.add(new TrialPackets.Abilities.Chip(m.group(1),
                m.group(2).isEmpty()?-1:Integer.parseInt(m.group(2)),m.group(3)));
        }
        return List.copyOf(chips);
    }
}
