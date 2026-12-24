package dev.empyrean.trial.client.mixin;

import com.cobblemon.mod.common.battles.MoveTarget;
import com.cobblemon.mod.common.battles.Targetable;
import com.cobblemon.mod.common.client.battle.ActiveClientBattlePokemon;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection;
import java.util.ArrayList;
import java.util.List;
import dev.empyrean.trial.client.OriginClientTargeting;
import kotlin.jvm.functions.Function1;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value=BattleTargetSelection.class, remap=false)
public abstract class OriginBattleTargetsMixin {
    @Shadow public abstract MoveTarget getTargetType();

    @Redirect(method="<init>", at=@At(value="INVOKE",
        target="Lcom/cobblemon/mod/common/client/battle/ActiveClientBattlePokemon;getAllActivePokemon()Ljava/util/List;"))
    private List<ActiveClientBattlePokemon> empyrean$occupiedTargets(ActiveClientBattlePokemon actor) {
        return actor.getAllActivePokemon().stream().filter(slot -> slot != null && slot.hasPokemon()).toList();
    }

    @Redirect(method="<init>", at=@At(value="INVOKE",
        target="Lkotlin/jvm/functions/Function1;invoke(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object empyrean$selectableTargets(Function1<Object,Object> list, Object input) {
        Object original = list.invoke(input);
        MoveTarget type = getTargetType();
        if (!(input instanceof ActiveClientBattlePokemon actor) ||
                type != MoveTarget.normal && type != MoveTarget.any && type != MoveTarget.adjacentFoe)
            return original;
        var boss = OriginClientTargeting.originOpponent(actor);
        if (boss == null || !(original instanceof List<?> valid)) return original;
        if (valid.contains(boss)) return original;
        var targets = new ArrayList<Object>(valid);
        targets.add(boss);
        return targets;
    }

    @Redirect(method="<init>", at=@At(value="INVOKE",
        target="Lcom/cobblemon/mod/common/client/battle/ActiveClientBattlePokemon;getMultiTargetList(Lcom/cobblemon/mod/common/battles/MoveTarget;)Ljava/util/List;"))
    private List<Targetable> empyrean$implicitTargets(ActiveClientBattlePokemon actor, MoveTarget type) {
        if (type == MoveTarget.randomNormal) {
            var boss = OriginClientTargeting.originOpponent(actor);
            if (boss != null) return List.of(boss);
        }
        return actor.getMultiTargetList(type);
    }

}
