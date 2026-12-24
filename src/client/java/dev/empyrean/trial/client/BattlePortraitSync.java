package dev.empyrean.trial.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.client.mixin.OriginClientPokemonAspects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;

public final class BattlePortraitSync {
    private BattlePortraitSync() {}

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || !TrialClient.inRealm()) return;
        var battle = CobblemonClient.INSTANCE.getBattle();
        if (battle == null) return;
        HashMap<UUID, Set<String>> bosses = null;
        Set<String> inBattle = null;
        for (var side : battle.getSides()) for (var actor : side.getActors()) {
            if (actor.getUuid().equals(client.player.getUuid())) continue;
            for (var slot : actor.getActivePokemon()) {
                var shown = slot.getBattlePokemon();
                if (shown == null) continue;
                if (bosses == null) {
                    bosses = new HashMap<>();
                    for (var mon : client.world.getEntitiesByClass(PokemonEntity.class, client.player.getBoundingBox().expand(128),
                            mon -> mon.getAspects().contains("empyrean_trial_boss"))) {
                        bosses.put(mon.getPokemon().getUuid(), mon.getAspects());
                        if (battle.getBattleId().equals(mon.getBattleId())) inBattle = mon.getAspects();
                    }
                }
                var current = bosses.get(shown.getUuid());

                if (current == null && inBattle != null && shown.getSpecies().getResourceIdentifier().getPath().equals("arceus"))
                    current = inBattle;
                if (current == null || current.isEmpty()) continue;
                var aspects = ((OriginClientPokemonAspects)(Object)shown).empyrean$getAspects();
                if (!current.equals(aspects)) shown.updateAspects(new HashSet<>(current));
            }
        }
    }
}
