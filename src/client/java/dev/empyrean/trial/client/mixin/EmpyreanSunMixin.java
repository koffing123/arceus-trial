package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(WorldRenderer.class)
public abstract class EmpyreanSunMixin {
    @ModifyConstant(method="renderSky",constant=@Constant(floatValue=-90.0f))
    private float empyreanSettingSun(float vanilla) {
        return TrialClient.inRealm()?vanilla+90f:vanilla;
    }

    @ModifyArg(method="renderSky",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionf;)V",ordinal=0),index=0)
    private Quaternionf empyreanSunsetGlow(Quaternionf orientation) {
        return TrialClient.inRealm()?new Quaternionf().rotationY((float)(Math.PI/2)).mul(orientation):orientation;
    }
}

