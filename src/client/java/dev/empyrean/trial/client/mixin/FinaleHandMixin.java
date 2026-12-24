package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import dev.empyrean.trial.client.finale.TrialCameraClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GameRenderer.class)
public abstract class FinaleHandMixin {
    @Inject(method="renderHand",at=@At("HEAD"),cancellable=true)
    private void finale$hideHand(Camera camera,float delta,Matrix4f projection,CallbackInfo ci){

        var known=TrialCameraClient.cameraShot();
        if(known!=null?known:FinaleClient.shot(delta)!=null || TrialCameraClient.shot(delta)!=null)ci.cancel();
    }
}
