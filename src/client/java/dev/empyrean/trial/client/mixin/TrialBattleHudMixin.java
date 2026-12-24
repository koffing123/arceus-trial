package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress;
import com.cobblemon.mod.common.client.battle.ClientBallDisplay;
import com.cobblemon.mod.common.client.gui.battle.BattleOverlay;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.pokemon.Gender;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.pokemon.status.PersistentStatus;
import kotlin.Triple;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.TrialPackets;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value=BattleOverlay.class,remap=false)
public abstract class TrialBattleHudMixin {
    @ModifyArgs(method="drawBattleTile",slice=@Slice(from=@At(value="INVOKE",
        target="Lcom/cobblemon/mod/common/client/CobblemonResources;getWHITE()Lnet/minecraft/class_2960;")),
        at=@At(value="INVOKE",ordinal=0,
            target="Lcom/cobblemon/mod/common/api/gui/GuiUtilsKt;blitk$default(Lnet/minecraft/class_4587;Lnet/minecraft/class_2960;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;Ljava/lang/Number;ZFILjava/lang/Object;)V"),
        remap=false)
    private void tintPlateHp(Args bar,DrawContext context,float x,float y,float partialTicks,boolean reversed,
            Species species,int level,MutableText displayName,Gender gender,PersistentStatus status,
            PosableState state,Triple<?,?,?> colour,float opacity,ClientBallDisplay ballState,int maxHealth,
            float health,boolean selected,boolean hovered,boolean compact,MutableText actorDisplayName,
            boolean flatHealth,PokedexEntryProgress dex) {
        var field=TrialClient.plateField();
        if(!reversed || field==null || !species.getResourceIdentifier().toString().equals("cobblemon:arceus"))return;
        int palette=colorFor(field.packet().kind());
        if(palette<0)return;
        bar.set(11,(palette>>16&255)/255f);
        bar.set(12,(palette>>8&255)/255f);
        bar.set(13,(palette&255)/255f);
    }

    private static int colorFor(int phase) {
        return switch(phase) {
            case TrialPackets.Field.FIRE -> 0xe84b40;
            case TrialPackets.Field.WATER -> 0x469be9;
            case TrialPackets.Field.GRASS -> 0x79b753;
            default -> -1;
        };
    }
}
