package dev.empyrean.trial.compat.mixin;

import dev.empyrean.trial.compat.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.world.ClientWorld$ClientEntityHandler")
abstract class ClientEntityLoadMixin {
    @Inject(method = "startTracking(Lnet/minecraft/entity/Entity;)V", at = @At("TAIL"))
    private void empyrean$loaded(Entity entity, CallbackInfo ci) {
        ClientEntityEvents.ENTITY_LOAD.each(l -> l.accept(entity, (ClientWorld) entity.getWorld()));
    }

    @Inject(method = "stopTracking(Lnet/minecraft/entity/Entity;)V", at = @At("HEAD"))
    private void empyrean$unloaded(Entity entity, CallbackInfo ci) {
        ClientEntityEvents.ENTITY_UNLOAD.each(l -> l.accept(entity, (ClientWorld) entity.getWorld()));
    }
}
