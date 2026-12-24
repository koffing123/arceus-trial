package dev.empyrean.trial.mixin;

import com.cobblemon.mod.common.battles.ActiveBattlePokemon;
import dev.empyrean.trial.OriginFinale;
import net.minecraft.util.math.Vec3d;
import dev.empyrean.trial.finale.Finale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ActiveBattlePokemon.class, remap=false)
public abstract class OriginAllyPlacementMixin {
    @Inject(method="getSendOutPosition", at=@At("HEAD"), cancellable=true)
    private void empyrean$placeOriginAlly(CallbackInfoReturnable<Vec3d> result) {
        var slot=(ActiveBattlePokemon)(Object)this;
        var position = Finale.allySendOutPosition(slot);
        if(position==null)position=OriginFinale.allySendOutPosition(slot);
        if (position != null) result.setReturnValue(position);
    }
}
