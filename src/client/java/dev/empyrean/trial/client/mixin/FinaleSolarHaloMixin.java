package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PosableModel.class,remap=false)
public abstract class FinaleSolarHaloMixin {
    @Unique private ModelPart finale$ring;
    @Unique private float finale$x,finale$y,finale$z;

    @Inject(method="render",at=@At("HEAD"))
    private void finale$hideHalo(RenderContext context,MatrixStack stack,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci){
        if(!FinaleClient.solarHaloAway())return;
        var model=(PosableModel)(Object)this;
        if(!(model.getCurrentState() instanceof PokemonClientDelegate delegate) ||
                !delegate.getEntity().getAspects().contains("sky-final-boss"))return;
        var ring=model.getRelevantPartsByName().get("back_color_ring");
        if(ring==null)return;
        finale$ring=ring;
        finale$x=ring.xScale;
        finale$y=ring.yScale;
        finale$z=ring.zScale;
        ring.xScale=ring.yScale=ring.zScale=0;
    }

    @Inject(method="render",at=@At("RETURN"))
    private void finale$restoreHalo(RenderContext context,MatrixStack stack,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci){
        if(finale$ring==null)return;
        finale$ring.xScale=finale$x;
        finale$ring.yScale=finale$y;
        finale$ring.zScale=finale$z;
        finale$ring=null;
    }
}
