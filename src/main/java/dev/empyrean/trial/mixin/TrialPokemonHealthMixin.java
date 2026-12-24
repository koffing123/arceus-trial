package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.pokemon.Pokemon;
import dev.empyrean.trial.Trials;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Pokemon.class)
public abstract class TrialPokemonHealthMixin {
    @ModifyArg(method="setCurrentHealth(I)V",at=@At(value="INVOKE",
        target="Lcom/cobblemon/mod/common/entity/pokemon/PokemonEntity;setHealth(F)V",remap=true),
        index=0,remap=false)
    private float empyreanPreserveWorldActor(float health) {
        var entity=((Pokemon)(Object)this).getEntity();
        if(entity==null||!Trials.keepTrialActor(entity))return health;
        Trials.coverBossFaint(entity);
        return 1f;
    }
}
