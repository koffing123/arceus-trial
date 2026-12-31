package dev.empyrean.trial.compat.mixin;

import dev.empyrean.trial.compat.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.server.world.ServerWorld$ServerEntityHandler")
abstract class ServerEntityLoadMixin {
    @Inject(method = "startTracking(Lnet/minecraft/entity/Entity;)V", at = @At("TAIL"))
    private void empyrean$loaded(Entity entity, CallbackInfo ci) {
        ServerEntityEvents.ENTITY_LOAD.each(l -> l.accept(entity, (ServerWorld) entity.getWorld()));
    }
}
