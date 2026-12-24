package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleWeather;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GameRenderer.class)
public abstract class FinaleSkyCompositeMixin {
    @Inject(method="renderWorld",at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lnet/minecraft/client/render/LightmapTextureManager;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void finale$background(RenderTickCounter tick,CallbackInfo ci){FinaleWeather.draw();}
}
