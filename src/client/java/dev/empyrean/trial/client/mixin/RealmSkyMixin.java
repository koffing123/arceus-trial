package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.TrialMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.Properties.class)
public abstract class RealmSkyMixin {
    @Inject(method="getTimeOfDay",at=@At("HEAD"),cancellable=true)
    private void empyreanSkyTime(CallbackInfoReturnable<Long> ci) {
        var client=MinecraftClient.getInstance();
        var world=client==null?null:client.world;
        if(world!=null && world.getLevelProperties()==(Object)this && world.getRegistryKey().equals(TrialMod.REALM)) {
            ci.setReturnValue(TrialClient.skyTime());
        }
    }
}
