package dev.empyrean.trial.client;

import dev.empyrean.trial.client.mixin.OriginClientPokemonAspects;
import com.cobblemon.mod.common.client.battle.ActiveClientBattlePokemon;

public final class OriginClientTargeting {
    private OriginClientTargeting() {}
    public static ActiveClientBattlePokemon originOpponent(ActiveClientBattlePokemon actor) {
        for (var slot : actor.getAllActivePokemon()) {
            if (slot == null) continue;
            var mon = slot.getBattlePokemon();
            if (mon == null || mon.getHpValue() <= 0 || slot.isAllied(actor)) continue;
            var aspects = ((OriginClientPokemonAspects) (Object) mon).empyrean$getAspects();
            if (aspects.contains("sky-final-boss") || (aspects.contains("origin_light") && aspects.contains("empyrean_trial_boss"))) return slot;
        }
        return null;
    }}
