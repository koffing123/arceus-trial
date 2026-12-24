package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonServerDelegate;
import dev.empyrean.trial.Trials;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PokemonServerDelegate.class)
public abstract class TrialBossLifeMixin {
    @Shadow(remap=false) public abstract PokemonEntity getEntity();

    @ModifyArg(method="updateHealth",at=@At(value="INVOKE",
        target="Lcom/cobblemon/mod/common/entity/pokemon/PokemonEntity;setHealth(F)V",ordinal=0,remap=true),
        index=0,remap=false)
    private float empyreanKeepActorAlive(float health) {
        var boss=getEntity();
        if(!Trials.keepTrialActor(boss))return health;
        Trials.coverBossFaint(boss);
        return 1f;
    }

    @Inject(method="doDeathDrops",at=@At("HEAD"),cancellable=true,remap=false)
    private void empyreanNoBossDrops(CallbackInfo callback) {
        if(Trials.keepTrialActor(getEntity()))callback.cancel();
    }
}

