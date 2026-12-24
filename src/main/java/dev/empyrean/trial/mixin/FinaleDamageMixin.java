package dev.empyrean.trial.mixin;

import dev.empyrean.trial.finale.Finale;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ServerPlayerEntity.class)
public abstract class FinaleDamageMixin {
    @Inject(method="damage",at=@At("HEAD"),cancellable=true)
    private void finale$protectRunner(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir){
        if(Finale.isStaged((ServerPlayerEntity)(Object)this))cir.setReturnValue(false);
    }
}
