package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import java.util.Set;
import dev.empyrean.trial.TrialMod;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class OpeningArceusGlowMixin {
    @Unique private static final Set<String> EMPYREAN_OTHER_FORMS=
        Set.of("fire-plate","water-plate","grass-plate","gospel","origin_light");

    @Inject(method="getBlockLight(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/BlockPos;)I",
            at=@At("HEAD"),cancellable=true)
    private void empyreanTrialOpeningBlockLight(Entity entity,BlockPos pos,CallbackInfoReturnable<Integer> cir) {
        if(!(entity instanceof PokemonEntity boss) ||
                !entity.getWorld().getRegistryKey().equals(TrialMod.REALM))return;
        var aspects=boss.getAspects();
        if(!aspects.contains("empyrean_trial_boss"))return;
        for(String form:EMPYREAN_OTHER_FORMS) {
            if(aspects.contains(form))return;
        }
        cir.setReturnValue(15);
    }
}
