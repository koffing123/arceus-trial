package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.TrialGuide;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Keyboard.class)
public abstract class TrialGuideKeyMixin {
    @Inject(method="onKey",at=@At("HEAD"),cancellable=true)
    private void empyrean$guideKey(long window,int key,int scan,int action,int modifiers,CallbackInfo ci){
        if(action==1 && TrialGuide.key(MinecraftClient.getInstance(),key))ci.cancel();
    }
}
