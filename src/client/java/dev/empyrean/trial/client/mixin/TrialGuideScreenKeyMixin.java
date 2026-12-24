package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import dev.empyrean.trial.client.finale.TrialGuide;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Screen.class)
public abstract class TrialGuideScreenKeyMixin {
    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void empyrean$guideScreenKey(int key,int scan,int modifiers,CallbackInfoReturnable<Boolean> info){
        if((Object)this instanceof BattleGUI && TrialGuide.key(MinecraftClient.getInstance(),key))info.setReturnValue(true);
    }
}
