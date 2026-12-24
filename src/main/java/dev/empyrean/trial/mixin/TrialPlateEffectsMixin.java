package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.api.moves.animations.ActionEffects;
import com.cobblemon.mod.common.api.moves.animations.ActionEffectTimeline;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.PlateChoreography;
import dev.empyrean.trial.Trials;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ActionEffects.class)
public abstract class TrialPlateEffectsMixin {
    @Inject(method="getEffectWithBattleContext",at=@At("HEAD"),cancellable=true,remap=false)
    private void empyreanUseMeshEffects(Identifier move,BattlePokemon user,CallbackInfoReturnable<ActionEffectTimeline> callback) {
        var phase=Trials.arenaPlateEffect(user);
        if(phase==null)return;
        var movePath=move.getPath().replace("_","").replace("-","");
        var choreography=PlateChoreography.select(phase,movePath);
        var registry=ActionEffects.INSTANCE.getActionEffects();
        String key=choreography==null?empyreanImpactTimeline(phase,movePath):choreography.effect();
        var timeline=registry.get(TrialMod.id(key));
        if(timeline==null&&!phase.equals(key))timeline=registry.get(TrialMod.id(phase));
        if(timeline!=null)callback.setReturnValue(timeline);
    }

    @org.spongepowered.asm.mixin.Unique
    private static String empyreanImpactTimeline(String phase,String move) {
        if(phase.equals("arena_plate_move")) {
            return switch(move) {
                case "judgment" -> "arena_impact_judgment";
                case "recover" -> "arena_impact_recover";
                default -> phase;
            };
        }
        if(phase.equals("arena_fire_move")) {
            return switch(move) {
                case "solarbeam" -> "arena_impact_solar_beam";
                case "eruption" -> "arena_impact_eruption";
                default -> phase;
            };
        }
        if (phase.equals("arena_water_move")) {
            return switch(move) {
                case "icebeam" -> "arena_impact_icebeam";
                case "calmmind" -> "arena_impact_calmmind";
                default -> phase;
            };
        }
        if (phase.equals("arena_grass_move")) {
            return switch(move) {
                case "energyball" -> "arena_impact_energyball";
                case "gigadrain" -> "arena_impact_gigadrain";
                default -> phase;
            };
        }
        return phase;
    }
}
