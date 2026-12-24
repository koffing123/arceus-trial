package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PosableModel.class,remap=false)
public abstract class FinaleSeatMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void finale$captureSeat(RenderContext ctx,MatrixStack stack,VertexConsumer sink,
                                    int light,int overlay,int color,CallbackInfo ci){
        dev.empyrean.trial.client.fx.RoarWave.capture(ctx,(PosableModel)(Object)this,stack);
        FinaleClient.adjustRig((PosableModel)(Object)this);
        FinaleClient.captureSeat((PosableModel)(Object)this,stack);
        dev.empyrean.trial.client.finale.IntroCinematicClient.capture(ctx,(PosableModel)(Object)this,stack);
    }
}
