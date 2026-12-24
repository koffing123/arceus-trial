package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.TrialSplitView;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GameRenderer.class)
public abstract class TrialSplitRenderMixin {
    @Inject(method="renderWorld",at=@At("HEAD"))
    private void empyrean$startSplit(RenderTickCounter counter,CallbackInfo ci){
        TrialSplitView.begin(counter);
    }

    @Inject(method="renderWorld",at=@At("TAIL"))
    private void empyrean$finishSplit(RenderTickCounter counter,CallbackInfo ci){
        TrialSplitView.finish((GameRenderer)(Object)this,counter);
    }
}
