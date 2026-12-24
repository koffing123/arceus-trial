package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.IntroCinematicClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
public abstract class CinematicToastMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void empyrean$hideDuringScene(DrawContext context, CallbackInfo ci) {
        if (IntroCinematicClient.active()) ci.cancel();
    }
}
