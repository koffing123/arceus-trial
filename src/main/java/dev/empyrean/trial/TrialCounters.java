package dev.empyrean.trial;

import com.cobblemon.mod.common.api.battles.interpreter.BattleMessage;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.entity.pokemon.effects.TransformEffect;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import com.cobblemon.mod.common.net.messages.client.battle.BattleTransformPokemonPacket;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import kotlin.Unit;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.text.Text;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TrialCounters {
    private static final Logger LOG = LoggerFactory.getLogger("EmpyreanTrial");

    public static final String REBUKE = "counter_rebuke", CONDUCT = "counter_conduct", SHRUG = "counter_shrug",
        FLICK = "counter_flick", WELL = "counter_well";

    public enum Kind {
        PERISH("perish", CONDUCT, "counter.empyrean_trial.perish.log",
            "counter.empyrean_trial.perish.line",
            "counter.empyrean_trial.perish.again"),
        DESTINY("destiny", SHRUG, "counter.empyrean_trial.destiny.log",
            "counter.empyrean_trial.destiny.line",
            "counter.empyrean_trial.destiny.again"),
        OHKO("ohko", REBUKE, "counter.empyrean_trial.ohko.log",
            "counter.empyrean_trial.ohko.line",
            "counter.empyrean_trial.ohko.again"),
        PAINSPLIT("painsplit", REBUKE, "counter.empyrean_trial.painsplit.log",
            "counter.empyrean_trial.painsplit.line",
            "counter.empyrean_trial.painsplit.again"),
        ABILITY("ability", SHRUG, "counter.empyrean_trial.ability.log",
            "counter.empyrean_trial.ability.line",
            "counter.empyrean_trial.ability.again"),
        FEAR("fear", FLICK, "counter.empyrean_trial.fear.log",
            "counter.empyrean_trial.fear.line",
            "counter.empyrean_trial.fear.again"),
        PERCENT("percent", SHRUG, "counter.empyrean_trial.percent.log",
            "counter.empyrean_trial.percent.line",
            "counter.empyrean_trial.percent.again"),
        LOCK("lock", CONDUCT, "counter.empyrean_trial.lock.log",
            "counter.empyrean_trial.lock.line",
            "counter.empyrean_trial.lock.again"),
        ITEM("item", REBUKE, "counter.empyrean_trial.item.log",
            "counter.empyrean_trial.item.line",
            "counter.empyrean_trial.item.again"),
        TRANSFORM("transform", FLICK, "counter.empyrean_trial.transform.log",
            "counter.empyrean_trial.transform.line",
            "counter.empyrean_trial.transform.again"),
        PP("pp", WELL, "counter.empyrean_trial.pp.log",
            "counter.empyrean_trial.pp.line",
            "counter.empyrean_trial.pp.again"),
        BIDOOF("bidoof", null, null, null, null),
        UNLOCK("unlock", null, null, null, null);

        final String id, clip, log, line, again;
        Kind(String id, String clip, String log, String line, String again) {
            this.id = id; this.clip = clip; this.log = log; this.line = line; this.again = again;
        }
        static Kind of(String id) {
            for (var k : values()) if (k.id.equals(id)) return k;
            return null;
        }
    }

    static String ohkoLine(String move) {
        return switch (move) {
            case "fissure" -> "counter.empyrean_trial.thou_wouldst_open_the_earth";
            case "sheercold" -> "counter.empyrean_trial.thy_winter_meeteth_my_sun";
            case "guillotine" -> "counter.empyrean_trial.a_blade_against_a_god";
            case "horndrill" -> "counter.empyrean_trial.thy_horn_hath_bent_upon";
            default -> Kind.OHKO.line;
        };
    }

    private static final Map<PokemonBattle, Set<Kind>> SEEN = Collections.synchronizedMap(new WeakHashMap<>());

    private static final Map<UUID, Set<PokemonEntity>> MOCKED = new ConcurrentHashMap<>();

    private TrialCounters() {}

    public static void register() {
        ShowdownInterpreter.registerUpdateInstructionParser("-trialcounter", (battle, instructions, message, remaining) ->
            current -> {
                current.dispatchGo(() -> {
                    try {
                        receive(current, message);
                    } catch (RuntimeException e) {
                        LOG.warn("Cheese counter could not play: {}", message.getRawMessage(), e);
                    }
                    return Unit.INSTANCE;
                });
            });
    }

    private static void receive(PokemonBattle battle, BattleMessage message) {
        if (battle.getEnded()) return;
        Kind kind = Kind.of(message.argumentAt(1));
        if (kind == null) return;
        BattlePokemon boss = message.battlePokemon(0, battle);
        if (boss == null) return;
        BattlePokemon user = present(message.argumentAt(2)) ? message.battlePokemon(2, battle) : null;
        String detail = present(message.argumentAt(3)) ? message.argumentAt(3) : "";
        PokemonEntity bossEntity = entity(boss), userEntity = user == null ? null : entity(user);

        if (kind == Kind.UNLOCK) return;
        if (kind == Kind.BIDOOF || kind == Kind.TRANSFORM) bidoof(battle, message, user, userEntity);
        if (kind == Kind.BIDOOF) {
            effect(bossEntity, userEntity, kind, detail);
            return;
        }

        var name = boss.getName();
        for (var player : Tips.audience(battle)) Tips.send(player, "ward", Text.translatable(kind.log, name), false);
        if (bossEntity != null && kind.clip != null)
            new PlayPosableAnimationPacket(bossEntity.getId(), Set.of(kind.clip), List.of()).sendToPlayers(PlayerLookup.tracking(bossEntity));
        effect(bossEntity, userEntity, kind, detail);

        boolean again = !SEEN.computeIfAbsent(battle, b -> Collections.synchronizedSet(new HashSet<>())).add(kind);
        String line = again ? kind.again : kind == Kind.OHKO ? ohkoLine(detail) : kind.line;
        String speaker = bossEntity != null && bossEntity.getPokemon().getAspects().contains("sky-final-boss")
            ? Trials.EMPYREAN_SPEAKER : Trials.ARCEUS_SPEAKER;
        for (var player : battle.getPlayers()) Trials.storyLine(player, speaker, line);
    }

    private static boolean present(String argument) {
        return argument != null && !argument.isBlank();
    }

    private static PokemonEntity entity(BattlePokemon slot) {
        var entity = slot.getEntity();
        return entity != null ? entity : slot.getOriginalPokemon().getEntity();
    }

    private static void effect(PokemonEntity boss, PokemonEntity user, Kind kind, String detail) {
        var at = boss != null ? boss : user;
        if (at == null) return;
        boolean violet = boss != null && boss.getPokemon().getAspects().contains("origin_light");
        var packet = new TrialPackets.Counter(boss == null ? -1 : boss.getId(), user == null ? -1 : user.getId(), kind.ordinal(), detail, violet);
        for (var player : PlayerLookup.tracking(at))
            if (ServerPlayNetworking.canSend(player, TrialPackets.Counter.ID)) ServerPlayNetworking.send(player, packet);
    }

    private static void bidoof(PokemonBattle battle, BattleMessage message, BattlePokemon user, PokemonEntity entity) {
        if (user == null) return;
        int level = Math.max(1, user.getEffectedPokemon().getLevel());
        var props = PokemonProperties.Companion.parse("bidoof level=" + level);
        if (entity != null) {
            new TransformEffect(props.create(), true).start(entity);
            MOCKED.computeIfAbsent(battle.getBattleId(), id -> ConcurrentHashMap.newKeySet()).add(entity);
        }
        String pnx = message.pnxAndUuid(2).getFirst();
        battle.sendSidedUpdate(user.getActor(), new BattleTransformPokemonPacket(pnx, user, props, true),
            new BattleTransformPokemonPacket(pnx, user, props, false), false);
    }

    static void ended(PokemonBattle battle) {
        SEEN.remove(battle);
        var mocked = MOCKED.remove(battle.getBattleId());
        if (mocked == null) return;
        for (var entity : mocked) {
            if (entity.isRemoved()) continue;
            if (entity.getEffects().getMockEffect() instanceof TransformEffect) entity.getEffects().wipe();
        }
    }
}
