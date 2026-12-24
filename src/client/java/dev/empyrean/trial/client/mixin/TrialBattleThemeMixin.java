package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.net.battle.BattleMusicHandler;
import com.cobblemon.mod.common.net.messages.client.battle.BattleMusicPacket;
import dev.empyrean.trial.client.finale.TrialMusic;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BattleMusicHandler.class,remap=false)
public abstract class TrialBattleThemeMixin {
    @Inject(method="handle(Lcom/cobblemon/mod/common/net/messages/client/battle/BattleMusicPacket;Lnet/minecraft/class_310;)V",
        at=@At("HEAD"),cancellable=true,remap=false)
    private void empyreanKeepTrialMusic(BattleMusicPacket packet,MinecraftClient client,CallbackInfo ci) {
        if(packet.getMusic()!=null && TrialMusic.playing())ci.cancel();
    }
}
