package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerEntityRenderer.class)
public abstract class FinaleRiderTransformMixin {
    @Inject(method="setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V",
        at=@At("HEAD"),cancellable=true)
    private void finale$useGripFrame(AbstractClientPlayerEntity player,MatrixStack matrices,float progress,
            float mountedYaw,float partialTick,float scale,CallbackInfo ci) {
        if(FinaleClient.playerPoseTime()<0 || player!=MinecraftClient.getInstance().player)return;

        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
        ci.cancel();
    }
}
