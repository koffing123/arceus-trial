package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.battle.ClientBattlePokemon;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=ClientBattlePokemon.class, remap=false)
public interface OriginClientPokemonAspects {
    @Accessor("aspects")
    Set<String> empyrean$getAspects();
}
