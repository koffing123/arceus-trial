package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.battles.MoveTarget;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.moves.categories.DamageCategories;
import dev.empyrean.trial.client.finale.FinaleClient;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection;
import dev.empyrean.trial.client.OriginClientTargeting;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BattleMoveSelection.class, remap=false)
public abstract class OriginMoveSelectionMixin {
    @Inject(method="mousePrimaryClicked", at=@At("HEAD"), cancellable=true)
    private void empyrean$submitUnambiguousMove(double x, double y, CallbackInfoReturnable<Boolean> result) {
        var selection = (BattleMoveSelection)(Object)this;
        var request = selection.getRequest();
        var foe = OriginClientTargeting.originOpponent(request.getActivePokemon());
        if (foe == null || request.getActivePokemon().getFormat().getBattleType().getPokemonPerSide() == 1) return;

        for (var tile : selection.getMoveTiles()) {
            if (!tile.isHovered(x,y)) continue;
            if (!tile.getSelectable()) {
                result.setReturnValue(true);
                return;
            }
            var move = tile.getMove();
            var response = tile.getResponse();
            String gimmick = response.getGimmickID();
            var type = gimmick != null && move.getGimmickMove() != null ? move.getGimmickMove().getTarget() : move.getTarget();
            boolean summitAttack = type == MoveTarget.any && FinaleClient.solarBattleActive()
                && !"pollenpuff".equals(move.getId())
                && Moves.INSTANCE.getByNameOrDummy(move.getId()).getDamageCategory() != DamageCategories.INSTANCE.getSTATUS();
            if (type == MoveTarget.any && !summitAttack || type == MoveTarget.adjacentAlly || type == MoveTarget.adjacentAllyOrSelf) return;

            boolean forced = move.mustBeUsed() || move.getMaxpp() <= 0 && request.getMoveSet().getMoves().size() == 1;
            response.setTargetPnx(!forced && (type == MoveTarget.normal || type == MoveTarget.adjacentFoe || summitAttack) ? foe.getPNX() : null);
            if (gimmick != null) {
                for (var option : com.cobblemon.mod.common.battles.ShowdownMoveset.Gimmick.values()) {
                    if (!option.getId().equals(gimmick)) continue;
                    var battle = com.cobblemon.mod.common.client.CobblemonClient.INSTANCE.getBattle();
                    if (battle != null) for (var pending : battle.getPendingActionRequests()) {
                        if (pending.getMoveSet() != null) pending.getMoveSet().getPendingGimmickUsedThisTurn().add(option);
                    }
                    break;
                }
            }
            selection.playDownSound(MinecraftClient.getInstance().getSoundManager());
            selection.getBattleGUI().selectAction(request,response);
            result.setReturnValue(true);
            return;
        }
    }
}
