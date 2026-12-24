package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.net.effect.SpawnSnowstormEntityParticleHandler;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket;
import dev.empyrean.trial.client.ascension.PrismEffects;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpawnSnowstormEntityParticleHandler.class)
abstract class EmpyreanVolumeParticleMixin {
    @Inject(method="handle(Lcom/cobblemon/mod/common/net/messages/client/effect/SpawnSnowstormEntityParticlePacket;Lnet/minecraft/client/MinecraftClient;)V",
        at=@At("HEAD"),cancellable=true)
    private void empyreanTrialVolume(SpawnSnowstormEntityParticlePacket packet,MinecraftClient client,CallbackInfo ci) {
        if(PrismEffects.replace(packet,client))ci.cancel();
    }
}
