package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import dev.empyrean.trial.client.finale.TrialGuide;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BattleGUI.class,remap=false)
public abstract class TrialGuideBattleMixin {
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true,remap=true)
    private void empyrean$guideClick(double x,double y,int button,CallbackInfoReturnable<Boolean> ci){
        if(TrialGuide.click(x,y,button))ci.setReturnValue(true);
    }

    @Inject(method="render",at=@At("TAIL"),remap=true)
    private void empyrean$guideLayer(DrawContext draw,int mouseX,int mouseY,float partial,CallbackInfo ci){
        TrialGuide.draw(draw);
    }
}
