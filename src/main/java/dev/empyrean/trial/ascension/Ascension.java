package dev.empyrean.trial.ascension;

import dev.empyrean.trial.BossTags;
import java.util.ArrayList;
import dev.empyrean.trial.Trials;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.BenchedMove;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.battles.interpreter.BattleMessage;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.battles.ShowdownInterpreter;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import com.cobblemon.mod.common.pokemon.Pokemon;
import kotlin.Unit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Ascension implements ModInitializer {
    public static final float TRANSFORM_SECONDS=7.2f;
    private static final float PLATE_CINEMATIC_SECONDS=6.2f;
    public static final int CHALLENGE_TICKS=426;
    private static final Logger LOG=LoggerFactory.getLogger("GospelAscension");
    private static final String TEMPORARY_ORIGIN="gospel_ascension_temporary_origin";
    private static final String GOSPEL_MOVESET="gospel_ascension_original_moves";
    private static final List<String> ORIGIN_MOVES=List.of(
        "paleverdict","firmamentfall","worldlinesever","stillpoint");

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(AscensionPayload.ID,AscensionPayload.CODEC);
        ShowdownInterpreter.registerUpdateInstructionParser("-gospelascension",
            (battle,instructions,message,remaining)->current->revive(current,message));
        ShowdownInterpreter.registerUpdateInstructionParser("-gospeloriginmoves",
            (battle,instructions,message,remaining)->current->current.dispatchGo(()->applyOriginMoves(current,message)));
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreanplate",
            (battle,instructions,message,remaining)->current->insertPlate(current,message));
        ShowdownInterpreter.registerUpdateInstructionParser("-empyreanplatemoves",
            (battle,instructions,message,remaining)->current->current.dispatchGo(()->refreshPlateMoves(current,message)));
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(event->{
            for(var actor:event.getBattle().getActors()) {
                for(var slot:actor.getPokemonList()) {
                    preparePokemon(slot.getEffectedPokemon());
                    if(slot.getOriginalPokemon()!=slot.getEffectedPokemon()) preparePokemon(slot.getOriginalPokemon());
                }
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            for(var member:Cobblemon.INSTANCE.getStorage().getParty(handler.player)) {
                preparePokemon(member);
            }
        });
    }

    public static void restoreAfterBattle(PokemonBattle battle) {
        for(var actor:battle.getActors()) {
            for(var slot:actor.getPokemonList()) restoreGospel(slot.getEffectedPokemon());
        }
    }

    private static boolean gospel(Pokemon pokemon) {
        return pokemon.getSpecies().getName().equalsIgnoreCase("arceus")
            && pokemon.getAspects().contains("gospel")
            && !pokemon.getAspects().contains("origin_light");
    }

    private static boolean origin(Pokemon pokemon) {
        return pokemon.getSpecies().getName().equalsIgnoreCase("arceus")
            && pokemon.getAspects().contains("origin_light");
    }

    private static void preparePokemon(Pokemon pokemon) {
        restoreGospel(pokemon);
        refreshLegacyAbility(pokemon);
        if(!origin(pokemon)) return;

        var learned=new HashSet<String>();
        for(var move:pokemon.getMoveSet()) learned.add(move.getName());
        for(var move:pokemon.getBenchedMoves()) learned.add(move.getMoveTemplate().getName());
        var newMoves=new ArrayList<BenchedMove>();
        for(String id:ORIGIN_MOVES) {
            var template=Moves.getByName(id);
            if(template!=null && !learned.contains(id)) newMoves.add(new BenchedMove(template,0));
        }
        if(!newMoves.isEmpty()) pokemon.getBenchedMoves().addAll(newMoves);
    }

    private static void refreshLegacyAbility(Pokemon pokemon) {
        String current=pokemon.getAbility().getTemplate().getName();
        String expected;
        if(gospel(pokemon) && current.equalsIgnoreCase("magicguard")) {
            expected="gospelascension";
        } else if(origin(pokemon) && current.equalsIgnoreCase("pressure")) {
            expected="firstprinciple";
        } else {
            return;
        }
        var newAbility=pokemon.rollAbility();
        if(newAbility.getTemplate().getName().equalsIgnoreCase(expected)) {
            pokemon.updateAbility(newAbility);
        }
    }

    private static boolean validPlate(String type) {
        return "fire".equals(type)||"water".equals(type)||"grass".equals(type);
    }

    private static void insertPlate(PokemonBattle battle,BattleMessage message) {
        BattlePokemon slot=message.battlePokemon(0,battle);
        String type=message.argumentAt(1);
        if(slot==null || !validPlate(type) || !Trials.isPlateChallenge(battle,slot.getEffectedPokemon())
            || !Trials.isNextPlate(slot.getEffectedPokemon(),type))return;
        PokemonEntity entity=slot.getEntity();
        if(entity!=null)battle.dispatchWaiting(PLATE_CINEMATIC_SECONDS,()->{
            if(!battle.getEnded()) {
                switch(type) {
                    case "fire" -> {
                        for(var player:battle.getPlayers())Trials.combatVoice(player,"arceus_flame");
                        Trials.play(entity,"arena_flame_plate");
                    }
                    case "water" -> {
                        for(var player:battle.getPlayers())Trials.combatVoice(player,"arceus_tide");
                        Trials.play(entity,"arena_tide_plate");
                    }
                    case "grass" -> Trials.play(entity,"arena_grass_plate");
                }
            }
            return Unit.INSTANCE;
        });
        battle.dispatchGo(()->{
            if(!battle.getEnded()) {
                Trials.applyPlate(battle,slot.getEffectedPokemon(),type);
                slot.sendUpdate();
            }
            return Unit.INSTANCE;
        });
    }

    private static Unit refreshPlateMoves(PokemonBattle battle,BattleMessage message) {
        BattlePokemon slot=message.pokemonByUuid(0,battle);
        String type=message.argumentAt(1);
        if(slot!=null && validPlate(type) && !battle.getEnded() && Trials.isPlateChallenge(battle,slot.getEffectedPokemon())) {
            Trials.applyPlateMoves(slot.getEffectedPokemon(),type);
            slot.sendUpdate();
        }
        return Unit.INSTANCE;
    }

    private static void revive(PokemonBattle battle,BattleMessage message) {
        BattlePokemon slot=message.battlePokemon(0,battle);
        if(slot==null) return;
        PokemonEntity entity=slot.getEntity();
        if(entity==null) {
            battle.dispatchGo(()->finish(battle,slot));
            return;
        }
        battle.dispatchWaiting(TRANSFORM_SECONDS,()->{
            if(!battle.getEnded() && gospel(slot.getEffectedPokemon())) {
                start(entity);
            }
            return Unit.INSTANCE;
        });
        battle.dispatchGo(()->finish(battle,slot));
    }

    public static void startChallenge(PokemonEntity entity,net.minecraft.server.network.ServerPlayerEntity challenger) {
        var payload=new AscensionPayload(entity.getId(),true);
        var watchers=new HashSet<>(PlayerLookup.tracking(entity));
        watchers.add(challenger);
        if(ServerPlayNetworking.canSend(challenger,AscensionPayload.ID))ServerPlayNetworking.send(challenger,payload);
        new PlayPosableAnimationPacket(entity.getId(),Set.of("challenge_ascension"),List.of()).sendToPlayers(watchers);
    }

    private static void start(PokemonEntity entity) {
        var payload=new AscensionPayload(entity.getId(),false);
        var watchers=PlayerLookup.tracking(entity);
        for(var player:watchers) {
            if(ServerPlayNetworking.canSend(player,AscensionPayload.ID)) {
                ServerPlayNetworking.send(player,payload);
            }
        }
        new PlayPosableAnimationPacket(entity.getId(),Set.of("gospel_ascension"),List.of())
            .sendToPlayers(watchers);
        LOG.debug("Gospel ascension started for entity {}",entity.getId());
    }

    private static Unit finish(PokemonBattle battle,BattlePokemon slot) {
        Pokemon effected=slot.getEffectedPokemon();
        if(battle.getEnded() || !gospel(effected)) return Unit.INSTANCE;
        effected.getPersistentData().putBoolean(TEMPORARY_ORIGIN,true);
        PokemonProperties.Companion.parse("gospel=false origin_light=true").apply(effected);
        refreshLegacyAbility(effected);
        effected.setCurrentHealth(effected.getMaxHealth());
        slot.sendUpdate();
        LOG.debug("Gospel ascended to {} at {}/{} HP",effected.getForm().getName(),
            effected.getCurrentHealth(),effected.getMaxHealth());
        return Unit.INSTANCE;
    }

    private static Unit applyOriginMoves(PokemonBattle battle,BattleMessage message) {
        BattlePokemon slot=message.pokemonByUuid(0,battle);
        if(slot==null || battle.getEnded()) return Unit.INSTANCE;
        Pokemon pokemon=slot.getEffectedPokemon();
        var data=pokemon.getPersistentData();
        if(!data.getBoolean(TEMPORARY_ORIGIN) || data.contains(GOSPEL_MOVESET,9)) {
            return Unit.INSTANCE;
        }
        String replacement=message.argumentAt(1);
        String oldPp=message.argumentAt(2);
        if(replacement==null || oldPp==null) return Unit.INSTANCE;
        String[] ids=replacement.split(",");
        if(ids.length!=4) return Unit.INSTANCE;
        var originMoves=new NbtList();
        for(String id:ids) {
            var template=Moves.getByName(id);
            if(template==null) {
                LOG.warn("Missing Origin move {}",id);
                return Unit.INSTANCE;
            }
            originMoves.add(template.create().saveToNBT(new NbtCompound()));
        }

        for(String entry:oldPp.split(",")) {
            String[] pair=entry.split(":",2);
            if(pair.length!=2 || !pair[1].matches("[0-9]{1,3}")) continue;
            for(var move:pokemon.getMoveSet()) {
                if(move.getName().equals(pair[0])) {
                    move.setCurrentPp(Math.min(Integer.parseInt(pair[1]),move.getMaxPp()));
                }
            }
        }
        data.put(GOSPEL_MOVESET,pokemon.getMoveSet().getNBT());
        loadMoves(pokemon,originMoves);
        slot.sendUpdate();
        LOG.debug("Temporary Origin equipped moves {}",replacement);
        return Unit.INSTANCE;
    }

    private static void loadMoves(Pokemon pokemon,NbtList moves) {
        var container=new NbtCompound();
        container.put("MoveSet",moves);
        pokemon.getMoveSet().loadFromNBT(container);
    }

    private static void restoreGospel(Pokemon pokemon) {
        var data=pokemon.getPersistentData();
        if(!data.getBoolean(TEMPORARY_ORIGIN)) return;
        if(data.contains(BossTags.OWNER)) {
            data.remove(GOSPEL_MOVESET);
            data.remove(TEMPORARY_ORIGIN);
            return;
        }
        if(pokemon.getSpecies().getName().equalsIgnoreCase("arceus")
            && pokemon.getAspects().contains("origin_light")) {
            int remaining=pokemon.getCurrentHealth();
            PokemonProperties.Companion.parse("origin_light=false gospel=true").apply(pokemon);
            pokemon.setCurrentHealth(Math.min(remaining,pokemon.getMaxHealth()));
            if(data.contains(GOSPEL_MOVESET,9)) loadMoves(pokemon,data.getList(GOSPEL_MOVESET,10));
            LOG.debug("Temporary Origin returned to Gospel at {}/{} HP",
                pokemon.getCurrentHealth(),pokemon.getMaxHealth());
        }
        data.remove(GOSPEL_MOVESET);
        data.remove(TEMPORARY_ORIGIN);
    }
}
