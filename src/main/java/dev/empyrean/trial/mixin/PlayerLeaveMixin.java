package dev.empyrean.trial.mixin;

import dev.empyrean.trial.TrialMod;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerManager.class)
public abstract class PlayerLeaveMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void empyrean$leave(ServerPlayerEntity player, CallbackInfo ci) {
        TrialMod.playerLeft(player);
    }
}
