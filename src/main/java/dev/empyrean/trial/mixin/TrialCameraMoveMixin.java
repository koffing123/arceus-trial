package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.api.battles.interpreter.Effect;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.moves.animations.ActionEffectTimeline;
import com.cobblemon.mod.common.battles.dispatch.DispatchResult;
import com.cobblemon.mod.common.battles.interpreter.instructions.MoveInstruction;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import dev.empyrean.trial.finale.TrialCameraCue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=MoveInstruction.class,remap=false)
public abstract class TrialCameraMoveMixin {
    @Inject(method="invoke$lambda$1",at=@At("HEAD"))
    private static void empyrean$actionCamera(MoveInstruction move,PokemonBattle battle,
            BattlePokemon target,Effect source,ActionEffectTimeline effects,CallbackInfoReturnable<DispatchResult> ci){
        TrialCameraCue.onMove(battle,move);
    }
}
