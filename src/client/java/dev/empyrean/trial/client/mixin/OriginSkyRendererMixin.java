package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.OriginCosmos;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderer.class)
public abstract class OriginSkyRendererMixin {
    @Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V",
        at = @At("HEAD"), cancellable = true)
    private void empyreanDrawOriginSky(Matrix4f view, Matrix4f projection, float delta,
                                      Camera camera, boolean thickFog, Runnable setupFog, CallbackInfo ci) {
        if (thickFog || camera.getSubmersionType() != CameraSubmersionType.NONE || OriginCosmos.strength(delta) < 1) {
            return;
        }
        setupFog.run();
        ci.cancel();
    }

    @Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V",
        at = @At("HEAD"), cancellable = true)
    private void empyreanHideVanillaClouds(CallbackInfo ci) {
        if (OriginCosmos.strength(0) >= 1) {
            ci.cancel();
        }
    }
}

