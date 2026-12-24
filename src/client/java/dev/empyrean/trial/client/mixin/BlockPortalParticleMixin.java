package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.net.effect.SpawnSnowstormParticleHandler;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket;
import dev.empyrean.trial.client.fx.BlockPortals;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpawnSnowstormParticleHandler.class)
abstract class BlockPortalParticleMixin {
    @Inject(method="handle(Lcom/cobblemon/mod/common/net/messages/client/effect/SpawnSnowstormParticlePacket;Lnet/minecraft/client/MinecraftClient;)V",
        at=@At("HEAD"),cancellable=true)
    private void empyreanTrialBlockPortal(SpawnSnowstormParticlePacket packet,MinecraftClient client,CallbackInfo ci) {
        if(!packet.getEffectId().toString().equals("empyrean_trial:invocation_gate"))return;
        var at=packet.getPosition();
        client.execute(()->BlockPortals.invocation(at));
        ci.cancel();
    }
}
