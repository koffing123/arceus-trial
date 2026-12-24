package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PokemonRenderer.class,remap=false)
public abstract class FinaleBossFacingMixin {
    @Inject(method="render(Lcom/cobblemon/mod/common/entity/pokemon/PokemonEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At("HEAD"),cancellable=true,remap=true)
    private void finale$fixFacing(PokemonEntity entity,float yaw,float delta,MatrixStack stack,
                                 VertexConsumerProvider consumers,int light,CallbackInfo ci){

        if(entity.getY()>250 && dev.empyrean.trial.client.OriginCosmos.active()
                && !entity.getAspects().contains("empyrean_trial_boss")
                && entity.getWorld().getEntityById(entity.getId())==entity){
            ci.cancel();
            return;
        }
        if(FinaleClient.hideEarlySummitBoss(entity)){
            ci.cancel();
            return;
        }
        FinaleClient.faceBattleModel(entity);
    }
}
