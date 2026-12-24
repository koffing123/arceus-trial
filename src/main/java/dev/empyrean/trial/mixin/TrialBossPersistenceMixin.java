package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.Trials;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.concurrent.CompletableFuture;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PokemonEntity.class)
public abstract class TrialBossPersistenceMixin {
    @Inject(method="shouldSave",at=@At("HEAD"),cancellable=true)
    private void empyreanSkipTrialBossSave(CallbackInfoReturnable<Boolean> result) {
        var self=(PokemonEntity)(Object)this;

        if(Trials.keepTrialActor(self) || dev.empyrean.trial.finale.Finale.isWoundedEmpyrean(self)) result.setReturnValue(false);
    }
    @Inject(method="drop",at=@At("HEAD"),cancellable=true)
    private void empyreanSkipBossLoot(ServerWorld world,DamageSource source,CallbackInfo callback) {
        if(Trials.keepTrialActor((PokemonEntity)(Object)this))callback.cancel();
    }

    @Inject(method="recallWithAnimation",at=@At("HEAD"),cancellable=true,remap=false)
    private void empyreanRetainFaintedBoss(CallbackInfoReturnable<CompletableFuture<Pokemon>> result) {
        var entity=(PokemonEntity)(Object)this;
        if(Trials.keepTrialActor(entity) && entity.getPokemon().getCurrentHealth()==0)
            result.setReturnValue(CompletableFuture.completedFuture(entity.getPokemon()));
    }
}
