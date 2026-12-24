package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.client.SongScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=EntityRenderDispatcher.class)
public abstract class FinalePlayerRenderMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private <E extends Entity> void finale$ridingActor(E entity,Frustum frustum,double x,double y,double z,
                                                         CallbackInfoReturnable<Boolean> cir){
        if(FinaleClient.replacesPlayer(entity) || entity instanceof ClientPlayerEntity && SongScreen.playing()){
            cir.setReturnValue(false);
            return;
        }

        if(entity instanceof PokemonEntity mon && TrialClient.inRealm()){
            var pokemon=mon.getPokemon();
            double scale=pokemon.getForm().getBaseScale()*pokemon.getScaleModifier();
            if(scale>1.2 && entity.squaredDistanceTo(x,y,z)<256*256){
                double r=3.2*scale,h=7*scale;
                var room=new Box(entity.getX()-r,entity.getY()-1,entity.getZ()-r,entity.getX()+r,entity.getY()+h,entity.getZ()+r);
                if(frustum.isVisible(room))cir.setReturnValue(true);
            }
        }
    }
}
