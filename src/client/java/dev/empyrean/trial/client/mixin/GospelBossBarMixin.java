package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.GospelBossBar;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.entity.boss.BossBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossBarHud.class)
abstract class GospelBossBarMixin {
    @Inject(method="renderBossBar(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/entity/boss/BossBar;)V",
            at=@At("HEAD"),cancellable=true)
    private void empyreanTrialCosmicBar(DrawContext context,int x,int y,BossBar bar,CallbackInfo ci) {
        if(GospelBossBar.draw(context,y,bar))ci.cancel();
    }
}
