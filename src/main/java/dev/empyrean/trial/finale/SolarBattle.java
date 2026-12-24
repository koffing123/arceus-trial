package dev.empyrean.trial.finale;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.status.PersistentStatusContainer;
import com.cobblemon.mod.common.battles.*;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.battle.BattleSwitchPokemonPacket;

import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import java.util.*;

public final class SolarBattle {
    public static final double Y=251, FOE_Z=22.5, ALLY_Z=37.5;
    public static final double ALLY_SPACING=7.5, VERDICT_HIT=.52;

    public static final double VERDICT_RELEASE=.22;
    public static final float BOSS_YAW=-90;
    public static final int OPENING=1, MARK=2, STRIKE=3, FRAGMENTS=4, SPLIT=5, SHATTER=6,
        LAST=7, SUN=8, SUNFIRE=9, OPEN=10, CLEAR=11, VICTORY=12, SPENT=13;
    public static final Map<String,Integer> CUES=Map.ofEntries(
        Map.entry("opening",OPENING),Map.entry("mark",MARK),Map.entry("strike",STRIKE),
        Map.entry("fragments",FRAGMENTS),Map.entry("split",SPLIT),Map.entry("shatter",SHATTER),
        Map.entry("last",LAST),Map.entry("sun",SUN),Map.entry("sunfire",SUNFIRE),
        Map.entry("open",OPEN),Map.entry("spent",SPENT),Map.entry("clear",CLEAR));

    private record PartyState(int hp,PersistentStatusContainer status,int[] pp) {
        PartyState(Pokemon p){
            this(p.getCurrentHealth(),copy(p.getStatus()),p.getMoveSet().getMovesWithNulls().stream()
                .mapToInt(m->m==null?-1:m.getCurrentPp()).toArray());
        }
        private static PersistentStatusContainer copy(PersistentStatusContainer status){
            return status==null?null:new PersistentStatusContainer(status.getStatus(),status.getSecondsLeft());
        }
        void reset(Pokemon p) {
            p.setCurrentHealth(hp);
            p.setStatus(copy(status));
            for(int i=0;i<pp.length;i++){
                var move=p.getMoveSet().getMovesWithNulls().get(i);
                if(move!=null && pp[i]>=0)move.setCurrentPp(Math.min(pp[i],move.getMaxPp()));
            }
        }
    }

    private final Map<UUID,PartyState> checkpoint=new HashMap<>();
    private final PokemonEntity[] allies=new PokemonEntity[2];
    private final ServerBossBar bossBar=new ServerBossBar(Text.translatable("solar.empyrean_trial.judgment"),
        BossBar.Color.byName("yellow"),BossBar.Style.PROGRESS);
    private int phase;
    PokemonEntity boss;
    private ActiveBattlePokemon opponentSlot;
    UUID battleId;
    int victoryTicks=-1;

    boolean start(ServerPlayerEntity player,ServerWorld stage,int center) {
        if(battleId!=null || victoryTicks>=0 || BattleRegistry.getBattleByParticipatingPlayer(player)!=null)return false;
        var party=Cobblemon.INSTANCE.getStorage().getParty(player);
        var ready=new ArrayList<Pokemon>();
        for(var p:party)if(p.getCurrentHealth()>0)ready.add(p);
        if(ready.size()<2){
            message(player,"message.empyrean_trial.empyrean_challenges_two_conscious_pokemon");
            return false;
        }
        boss=PokemonProperties.Companion.parse("arceus level=100 uncatchable=true").createEntity(stage);
        var mon=boss.getPokemon();
        var form=mon.getSpecies().getForms().stream().filter(f->f.getName().equals("Solar Finale")).findFirst();
        if(form.isEmpty()){
            boss=null;
            message(player,"message.empyrean_trial.the_solar_finale_form_could");
            return false;
        }
        clearAbandonedBosses(stage,center);
        mon.getPersistentData().putUuid("arceus_trial_solar_owner",player.getUuid());
        mon.setForcedAspects(Set.of("mega","sky-final-boss"));
        mon.setForm(form.get());
        mon.updateAspects();
        mon.setNickname(Text.translatable("cobblemon.species.arceus-solar-finale.name"));
        mon.setCurrentHealth(mon.getMaxHealth());
        var attacks=List.of("dazzlinggleam","aurasphere","earthpower","psychic");
        mon.getMoveSet().clear();
        for(int i=0;i<attacks.size();i++)mon.getMoveSet().setMove(i,Moves.getByNameOrDummy(attacks.get(i)).create());
        boss.refreshPositionAndAngles(center,Y,FOE_Z,BOSS_YAW,0);
        faceBoss();
        boss.setPersistent();
        boss.setAiDisabled(true);
        boss.setInvulnerable(true);
        boss.setCountsTowardsSpawnCap(false);
        if(!stage.spawnEntity(boss)){
            boss.discard();
            boss=null;
            return false;
        }
        for(var p:party)checkpoint.putIfAbsent(p.getUuid(),new PartyState(p));
        var result=BattleBuilder.INSTANCE.pve(player,boss,ready.get(0).getUuid(),BattleFormat.Companion.getGEN_9_DOUBLES(),false,false,64f);
        if(result instanceof SuccessfulBattleStart start) {
            for(var actor:start.getBattle().getActors()) {
                if(actor instanceof com.cobblemon.mod.common.battles.actor.PokemonBattleActor opponent
                        && opponent.getUuid().equals(mon.getUuid())){
                    opponentSlot=opponent.getActivePokemon().getFirst();
                    opponentSlot.setBattlePokemon(opponent.getPokemon());
                    break;
                }
            }
            battleId=start.getBattle().getBattleId();
            phase=0;
            bossBar.setName(Text.translatable("solar.empyrean_trial.judgment"));
            bossBar.setPercent(1);
            bossBar.addPlayer(player);
            return true;
        }
        boss.discard();
        boss=null;
        message(player,"message.empyrean_trial.could_not_open_the_battle");
        return false;
    }

    boolean update(ServerPlayerEntity player,int center) {
        if(battleId==null || victoryTicks>=0)return false;
        var battle=BattleRegistry.getBattle(battleId);
        if(battle==null || battle.getEnded()){
            battleId=null;
            opponentSlot=null;
            bossBar.clearPlayers();
            if(boss!=null)boss.discard();
            boss=null;
            Arrays.fill(allies,null);
            return true;
        }
        var p=boss.getPokemon();
        faceBoss();
        bossBar.setPercent((float)p.getCurrentHealth()/Math.max(1,p.getMaxHealth()));
        var actor=battle.getActor(player);
        if(actor==null)return false;
        for(int i=0;i<Math.min(2,actor.getActivePokemon().size());i++){
            var slot=actor.getActivePokemon().get(i);
            var mon=slot.getBattlePokemon();
            var entity=mon==null?null:mon.getEntity();
            if(entity==null || entity.isRemoved() || !slot.isAlive()){ allClear(i); continue; }
            float yaw=allyYaw(i);
            if(allies[i]!=entity) {
                double x=center+allyX(i);
                entity.refreshPositionAndAngles(x,Y,ALLY_Z,yaw,0);
                allies[i]=entity;
            }
            face(entity,yaw);
        }
        return false;
    }

    void restore(ServerPlayerEntity player) {
        for(var p:Cobblemon.INSTANCE.getStorage().getParty(player)){
            var state=checkpoint.get(p.getUuid());
            if(state!=null)state.reset(p);
        }
    }

    private void allClear(int slot){allies[slot]=null;}

    void showPhase(int cue) {
        int next=cue==FRAGMENTS?1:cue==LAST?2:cue==OPEN || cue==SPENT?3:cue==VICTORY?4:phase;
        if(next==phase)return;
        phase=next;
        var title=switch(phase){
            case 1 -> "solar.empyrean_trial.empyrean_broken_heaven";
            case 2 -> "solar.empyrean_trial.empyrean_the_last_turn";
            case 3 -> "solar.empyrean_trial.empyrean_halo_shattered";
            default -> "solar.empyrean_trial.empyrean_solar_dominion_broken";
        };
        bossBar.setName(Text.translatable(title));
        if(phase==4)bossBar.setPercent(0);
    }

    void syncOpponent(ServerPlayerEntity player) {
        if(opponentSlot==null || opponentSlot.getBattlePokemon()==null)return;
        new BattleSwitchPokemonPacket(opponentSlot.getPNX(),opponentSlot.getBattlePokemon(),false,null)
            .sendToPlayer(player);
    }

    private void faceBoss(){
        face(boss,BOSS_YAW);
    }

    static double allyX(int slot){ return slot==0?ALLY_SPACING:-ALLY_SPACING; }

    public static float allyYaw(int slot){ return (float)Math.toDegrees(Math.atan2(allyX(slot),FOE_Z-ALLY_Z)); }

    public static void face(PokemonEntity entity,float yaw){
        entity.setYaw(yaw);
        entity.bodyYaw=entity.prevBodyYaw=entity.headYaw=entity.prevHeadYaw=yaw;
    }

    void clean() {
        bossBar.clearPlayers();
        var battle=battleId==null?null:BattleRegistry.getBattle(battleId);
        if(battle!=null&&!battle.getEnded())battle.stop();
        if(boss!=null)boss.discard();
    }

    static void clearAbandonedBosses(ServerWorld stage,int center) {
        var arena=new Box(center-10,Y-4,FOE_Z-8,center+10,Y+12,FOE_Z+8);

        for(var drop:stage.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,
                new Box(center-4,Y-2,FOE_Z-4,center+4,Y+4,FOE_Z+4),e->true))drop.discard();
        for(var orb:stage.getEntitiesByClass(net.minecraft.entity.ExperienceOrbEntity.class,arena,e->true))orb.discard();
        for(var stale:stage.getEntitiesByClass(PokemonEntity.class,arena,
                entity->entity.getPokemon().getAspects().contains("sky-final-boss"))) {
            stale.discard();
        }
    }

    static void message(ServerPlayerEntity player,String text){ dev.empyrean.trial.Tips.send(player,text); }
}
