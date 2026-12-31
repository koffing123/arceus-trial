package dev.empyrean.trial.compat.mixin;

import dev.empyrean.trial.compat.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerManager.class)
abstract class RespawnMixin {
    @Inject(method = "respawnPlayer", at = @At("TAIL"))
    private void empyrean$respawned(ServerPlayerEntity old, boolean alive, Entity.RemovalReason reason, CallbackInfoReturnable<ServerPlayerEntity> ci) {
        ServerPlayerEvents.AFTER_RESPAWN.each(l -> l.afterRespawn(old, ci.getReturnValue(), alive));
    }
}
