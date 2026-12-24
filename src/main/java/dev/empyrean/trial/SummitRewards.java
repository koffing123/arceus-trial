package dev.empyrean.trial;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

final class SummitRewards {
    private static final String PROPERTIES = "arceus beta_matter=true level=5";

    private SummitRewards() {}

    enum Result { DELIVERED, ALREADY_OWNED, PC_FULL }

    static UUID betaId(UUID player) {
        return UUID.nameUUIDFromBytes(("empyrean:beta:" + player).getBytes(StandardCharsets.UTF_8));
    }

    static Result giveBetaArceus(ServerPlayerEntity player) {
        var pc = Cobblemon.INSTANCE.getStorage().getPC(player);
        var id = betaId(player.getUuid());
        for (var pokemon : pc) if (pokemon.getUuid().equals(id)) return Result.ALREADY_OWNED;
        for (var pokemon : Cobblemon.INSTANCE.getStorage().getParty(player))
            if (pokemon.getUuid().equals(id)) return Result.ALREADY_OWNED;
        var beta = PokemonProperties.Companion.parse(PROPERTIES).create();
        beta.setOriginalTrainer(player.getUuid());
        beta.setOriginalTrainerName(player.getGameProfile().getName());
        beta.setUuid(id);
        if (!pc.add(beta)) {
            Tips.send(player, Tips.REWARD, Text.translatable("message.empyrean_trial.your_pc_is_full_make"), false);
            return Result.PC_FULL;
        }
        Tips.send(player, Tips.REWARD, Text.translatable("message.empyrean_trial.beta_arceus_was_sent_to"), false);
        return Result.DELIVERED;
    }
}
