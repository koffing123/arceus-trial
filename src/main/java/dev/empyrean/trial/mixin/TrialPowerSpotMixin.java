package dev.empyrean.trial.mixin;

import com.github.yajatkaul.mega_showdown.gimmick.GimmickTurnCheck;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.finale.Finale;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GimmickTurnCheck.class, remap = false)
abstract class TrialPowerSpotMixin {

    @ModifyExpressionValue(method = "check", at = @At(value = "FIELD",
        target = "Lcom/github/yajatkaul/mega_showdown/config/MegaShowdownConfig;dynamaxAnywhere:Z"),
        require = 0, remap = false)
    private static boolean empyrean$powerSpot(boolean anywhere, ServerPlayerEntity player) {
        var dimension = player.getServerWorld().getRegistryKey();
        return anywhere || dimension.equals(TrialMod.REALM) || dimension.equals(Finale.STAGE);
    }
}
