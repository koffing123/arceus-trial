package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=InGameHud.class)
public abstract class FinaleHudMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void finale$frame(DrawContext draw,RenderTickCounter tick,CallbackInfo ci){
        if(dev.empyrean.trial.client.finale.IntroCinematicClient.frame(draw,tick.getTickDelta(false))){ci.cancel();return;}
        if(FinaleClient.frame(draw,tick.getTickDelta(false)))ci.cancel();
    }
}
