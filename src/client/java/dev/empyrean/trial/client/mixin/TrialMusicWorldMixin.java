package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.TrialMusic;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class TrialMusicWorldMixin {
    @Inject(method="joinWorld",at=@At("HEAD"))
    private void empyreanKeepMusic(ClientWorld world,DownloadingTerrainScreen.WorldEntryReason reason,CallbackInfo ci) {
        TrialMusic.worldChange(((MinecraftClient)(Object)this).world!=null);
    }

    @Inject(method="joinWorld",at=@At("RETURN"))
    private void empyreanWorldChanged(ClientWorld world,DownloadingTerrainScreen.WorldEntryReason reason,CallbackInfo ci) {
        TrialMusic.worldChange(false);
    }

    @Redirect(method="reset",at=@At(value="INVOKE",target="Lnet/minecraft/client/sound/SoundManager;stopAll()V"))
    private void empyreanStopSounds(SoundManager manager) {
        TrialMusic.stopSounds(manager);
    }
}
