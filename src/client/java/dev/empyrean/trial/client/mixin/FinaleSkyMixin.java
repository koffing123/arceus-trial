package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WorldRenderer.class)
public abstract class FinaleSkyMixin {
    @Inject(method="renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V",
        at=@At("HEAD"),cancellable=true)
    private void finale$clouds(CallbackInfo ci){if(FinaleClient.customWeather())ci.cancel();}
}
