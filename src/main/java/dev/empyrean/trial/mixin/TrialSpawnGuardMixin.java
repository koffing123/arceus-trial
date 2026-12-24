package dev.empyrean.trial.mixin;

import dev.empyrean.trial.TrialSpawnGuard;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerWorld.class)
public abstract class TrialSpawnGuardMixin {
    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void empyrean$guard(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (TrialSpawnGuard.refuse((ServerWorld)(Object)this, entity)) cir.setReturnValue(false);
    }
}
