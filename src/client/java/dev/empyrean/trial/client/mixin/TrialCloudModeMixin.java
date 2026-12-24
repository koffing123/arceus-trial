package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameOptions.class)
public abstract class TrialCloudModeMixin {
    @Inject(method="getCloudRenderModeValue",at=@At("RETURN"),cancellable=true)
    private void empyreanClouds(CallbackInfoReturnable<CloudRenderMode> result) {
        if(result.getReturnValue()==CloudRenderMode.OFF && TrialClient.inRealm()) {
            result.setReturnValue(CloudRenderMode.FANCY);
        }
    }
}
