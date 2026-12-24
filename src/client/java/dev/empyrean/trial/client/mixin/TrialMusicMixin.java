package dev.empyrean.trial.client.mixin;

import net.minecraft.client.sound.MusicTracker;
import dev.empyrean.trial.client.finale.FinaleClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MusicTracker.class)
public abstract class TrialMusicMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void empyreanMuteBackground(CallbackInfo ci) {
        if(FinaleClient.blocksBackgroundMusic())ci.cancel();
    }
}
