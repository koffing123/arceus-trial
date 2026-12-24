package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import net.minecraft.client.MinecraftClient;
import dev.empyrean.trial.client.GospelBalmClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class GospelBalmInputMixin {
    @Inject(method="doItemUse()V",at=@At("HEAD"),cancellable=true)
    private void empyreanBalmUse(CallbackInfo ci) {
        if(!TrialClient.balmActive())return;
        GospelBalmClient.usePressed();
        ci.cancel();
    }

    @Inject(method="doAttack()Z",at=@At("HEAD"),cancellable=true)
    private void empyreanBalmAttack(CallbackInfoReturnable<Boolean> ci) {
        if(TrialClient.balmActive())ci.setReturnValue(false);
    }
}
