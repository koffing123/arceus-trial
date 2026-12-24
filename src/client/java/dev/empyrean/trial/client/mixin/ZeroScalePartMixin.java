package dev.empyrean.trial.client.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.class)
public abstract class ZeroScalePartMixin {
    @Inject(method="render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V",
            at=@At("HEAD"),cancellable=true)
    private void empyrean$skipCollapsed(MatrixStack stack,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci){
        ModelPart part=(ModelPart)(Object)this;
        if(part.xScale==0f||part.yScale==0f||part.zScale==0f)ci.cancel();
    }
}
