package dev.empyrean.trial;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import dev.empyrean.trial.GospelBalmGeometry.Move;
import dev.empyrean.trial.GospelBalmGeometry.Rect;
import dev.empyrean.trial.GospelBalmPackets.Box;
import dev.empyrean.trial.GospelBalmPackets.Frame;
import dev.empyrean.trial.GospelBalmPackets.Input;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import static dev.empyrean.trial.GospelBalmGeometry.*;
import static dev.empyrean.trial.GospelBalmPackets.*;

public final class GospelBalmEncounter {
    enum Result { RUNNING, WON, LOST }

    private static final int RECOVERY_TICKS=32;
    private final Poise poise=new Poise();
    private static final int MAX_BOLTS=5;
    private static final int EDGE_BOLT_ID=10_000;
    private static final int IMPACT_ID=20_000;
    private final ServerPlayerEntity owner;
    private final boolean startedFlying;
    private int lastGrounded;

    private int run;
    private final Rect board;
    public static final String BOSS_TITLE="boss.empyrean_trial.gospel_balm";
    private final ServerBossBar bossBar;
    private final List<Hazard> hazards=new ArrayList<>();
    private final List<Bolt> bolts=new ArrayList<>();
    private int ward=WARDS,health=BOSS_HEALTH;
    private int guardUntil,nextPattern,chargeStarted=-1,lastThrow=-1000,finishAt=-1;
    private int nextId=1,impactAt=-1000;
    private Vec3d impact,exposedCenter;
    private int phase,exposedUntil,retryUntil,ultimateUntil,ultimateWard;
    private int phaseReward=-1;
    private final int blessings;
    private final boolean encore;
    private boolean flame,tide;
    private int jumps,repairs,returnAt=-1000;
    private Rect rune;
    private boolean diverted;
    private boolean linked;
    private boolean offered;
    private Attack previous;
    private int rushStart=-1,rushEnd=-1;
    private double perchX,perchZ;
    private int blinkAt=-1,side=1;
    private double toX,toZ;
    private double rushFrom,rushTo,rushZ;
    private static final double BOSS_Z=ArenaLayout.BOSS_Z+.5;

    private enum Attack { LANE, WAVE, SKY, GRID, SPLIT, RUSH, ULTIMATE }

    private static final class Hazard {
        final int id;
        final Attack attack;
        final int born,hit,ends;
        final boolean tracks;
        Rect area;
        double gap;

        Hazard(int id,Attack attack,int born,int hit,int ends,Rect area,boolean tracks) {
            this.id=id;
            this.attack=attack;
            this.born=born;
            this.hit=hit;
            this.ends=ends;
            this.area=area;
            this.tracks=tracks;
        }

        boolean follows(int tick) {return tracks&&tick>=born&&tick<hit-SKY_LOCK_TICKS;}

        boolean grazed, jumped;
        List<Rect> edges;
        void updateWave(Rect board,int tick) {
            if(tick<hit)return;
            if(attack==Attack.SPLIT)edges=splitWave(board,area.x(),area.z(),waveRadius(tick-hit),gap);
            else if(attack==Attack.WAVE)edges=wave(board,area.x(),area.z(),waveRadius(tick-hit));
        }

        boolean hits(int tick,double x,double y,double z) {
            if(tick<hit||tick>=ends||y<FLOOR-.3)return false;
            if((attack==Attack.WAVE||attack==Attack.SPLIT) && y>=FLOOR+JUMP_CLEARANCE)return false;
            if(attack==Attack.LANE && y>=FLOOR+2.3)return false;
            if(edges==null)return area.touches(x,z,PLAYER_MARGIN);
            for(var edge:edges)if(edge.touches(x,z,PLAYER_MARGIN))return true;
            return false;
        }
    }

    private static final class Bolt {
        final int id,until,power;
        final boolean aimedAtOpenCore;
        final double gravity;
        Vec3d position,velocity;

        Bolt(int id,int tick,int power,boolean aimedAtOpenCore,Vec3d position,Vec3d velocity,double gravity) {
            this.id=id;
            this.until=tick+52;
            this.power=power;
            this.aimedAtOpenCore=aimedAtOpenCore;
            this.position=position;
            this.velocity=velocity;
            this.gravity=gravity;
        }
    }

    GospelBalmEncounter(ServerPlayerEntity player,double lane,int tick,int blessings,boolean encore) {
        this.blessings=blessings;
        this.encore=encore;
        resetGifts();
        owner=player;
        startedFlying=player.getAbilities().flying;
        board=board(lane);
        perchX=board.x();perchZ=BOSS_Z;
        run=tick;
        lastGrounded=tick;
        stopTravel(player);
        nextPattern=tick+31;
        bossBar=new ServerBossBar(Text.translatable(BOSS_TITLE),
            BossBar.Color.PURPLE,BossBar.Style.PROGRESS);
        bossBar.addPlayer(player);
        bossBar.setPercent(1);
        label();
    }

    private void resetGifts(){
        flame=(blessings&2)!=0;
        tide=(blessings&4)!=0;
        jumps=repairs=0;
        rune=null;
        returnAt=-1000;
        offered=diverted=linked=false;
    }

    void close() {
        bossBar.clearPlayers();
        var abilities=owner.getAbilities();
        if(startedFlying && abilities.allowFlying && !abilities.flying) {
            abilities.flying=true;
            owner.sendAbilitiesUpdate();
        }
    }

    void input(ServerPlayerEntity player,Input input,int tick) {
        if(input.run()!=run||finishAt>=0||ward<=0||tick<retryUntil)return;
        if(input.mode()==CANCEL) {
            chargeStarted=-1;
            return;
        }
        if(player.isSpectator() || player.getAbilities().flying || player.isFallFlying() ||
                player.hasVehicle() || movement(board,player.getX(),player.getY(),
                    player.getZ(),player.isOnGround(),tick-lastGrounded)!=Move.ALLOW) {
            chargeStarted=-1;
            return;
        }
        switch(input.mode()) {
            case PRESS -> {
                if(chargeStarted<0)chargeStarted=tick;
            }
            case RELEASE -> release(player,tick);
            default -> {}
        }
    }

    private void release(ServerPlayerEntity player,int tick) {
        if(chargeStarted<0)return;
        float weight=charge(tick-chargeStarted);
        chargeStarted=-1;
        if(tick-lastThrow<9 || bolts.size()>=MAX_BOLTS)return;
        lastThrow=tick;
        var direction=player.getRotationVec(1);
        var center=player.getEyePos();
        var velocity=direction.multiply(balmSpeed(weight));
        int damage=balmDamage(weight);
        if(flame && weight>=1){
            damage*=2;
            flame=false;
            sound(player,SoundEvents.ITEM_FIRECHARGE_USE,.5f,1.25f);
        }
        bolts.add(new Bolt(nextId++,tick,damage,tick<exposedUntil,center,velocity,balmGravity(weight)));
        sound(player,SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,.62f,.91f+weight*.5f);
    }

    Result tick(ServerPlayerEntity player,PokemonEntity boss,int tick) {
        if(!player.isAlive()||player.isSpectator())return Result.LOST;
        if(finishAt>=0) {
            publish(player,tick);
            return tick>=finishAt?Result.WON:Result.RUNNING;
        }
        enforceArena(player,tick);
        if(ward<=0)return restart(player,boss,tick);
        if(ultimateUntil>0 && tick>=ultimateUntil) {
            if(ward==ultimateWard&&phaseReward!=phase&&ward<WARDS) {
                ward++;
                phaseReward=phase;
            }
            ultimateUntil=0;
            exposedUntil=tick+40;
            nextPattern=exposedUntil;
            subtitle(player,"message.empyrean_trial.the_core_is_exposed_throw");
        }
        if(tick>=nextPattern)cast(player,boss,tick);
        if(blinkAt>=0)blink(player,boss,tick);
        updateBoss(boss,tick);
        hazards.removeIf(hazard->tick>=hazard.ends);
        boolean reflect=false;
        boolean sounded=false;
        for(var hazard:hazards) {
            if(tick<hazard.born)continue;
            hazard.updateWave(board,tick);
            if(hazard.follows(tick))hazard.area=skyRect(player);
            if(tick==hazard.hit-SKY_LOCK_TICKS && hazard.tracks){
                boolean aligned=rune!=null && hazard.area.touches(rune.x(),rune.z(),0);
                sound(player,aligned?SoundEvents.BLOCK_BELL_RESONATE:SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,.88f,aligned?1.2f:1.61f);
                linked=aligned;
            }
            if(tick==hazard.hit && hazard.tracks && rune!=null && !diverted
                    && hazard.area.touches(rune.x(),rune.z(),0)
                    && !hazard.area.touches(player.getX(),player.getZ(),PLAYER_MARGIN))reflect=true;
            if(hazard.attack==Attack.WAVE||hazard.attack==Attack.SPLIT){
                if(tick==hazard.hit-12)sound(player,SoundEvents.BLOCK_BELL_USE,.68f,hazard.attack==Attack.WAVE?.78f:1.16f);
                if(hazard.edges!=null && (blessings&8)!=0 && repairs<2){
                    boolean crossing=hazard.hits(tick,player.getX(),FLOOR,player.getZ());
                    if(crossing){
                        if(player.getY()<FLOOR+JUMP_CLEARANCE)hazard.grazed=true;
                        else if(ward<WARDS)hazard.jumped=true;
                    }else if(hazard.jumped && !hazard.grazed){
                        hazard.grazed=true;
                        if(ward<WARDS && ++jumps==2){
                            jumps=0;repairs++;ward++;
                            sound(player,SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,.9f,1.25f);
                        }
                    }
                }
            }
            if(tick==hazard.hit && !sounded) {
                sound(player,SoundEvents.BLOCK_BEACON_POWER_SELECT,.94f,hazard.attack==Attack.WAVE?.56f:.87f);
                sounded=true;
            }
            if(hazard.attack==Attack.RUSH && tick>=hazard.hit) {
                double x=bossX(tick);
                hazard.area=Rect.center((x+bossX(tick-1))*.5,rushZ,1.6+Math.abs(x-bossX(tick-1))*.5,1.65);
            }
            if(tick>=guardUntil && hazard.hits(tick,player.getX(),player.getY(),player.getZ()))hurt(player,tick);
        }
        if(ward<=0)return restart(player,boss,tick);
        if(reflect){

            hazards.removeIf(h->h.hit>tick);
            diverted=true;
            returnAt=tick;
            exposedUntil=tick+40;
            nextPattern=exposedUntil;
            play(boss,"balm_break");
            sound(player,SoundEvents.BLOCK_BELL_USE,.92f,1.46f);
            subtitle(player,"message.empyrean_trial.the_core_is_exposed_throw");
        }
        if(boss!=null)tickBolts(player,boss,tick);
        publish(player,tick);
        return Result.RUNNING;
    }

    private void enforceArena(ServerPlayerEntity player,int tick) {
        boolean travel=stopTravel(player);
        double x=player.getX(),y=player.getY(),z=player.getZ();
        if(y<=FLOOR+.12 && y>=FLOOR-.24)lastGrounded=tick;
        var move=movement(board,x,y,z,player.isOnGround(),tick-lastGrounded);
        if(move==Move.ALLOW && !travel)return;
        if(move==Move.RESET || travel) {
            hurt(player,tick);
            player.setVelocity(0,0,0);
            player.teleport(player.getServerWorld(),board.x(),FLOOR,34.5,0,0);
            player.fallDistance=0;
            lastGrounded=tick;
        } else {
            double safeX=Math.clamp(x,board.left()+PLAYER_MARGIN,board.right()-PLAYER_MARGIN);
            double safeZ=Math.clamp(z,board.near()+PLAYER_MARGIN,board.far()-PLAYER_MARGIN);
            var velocity=player.getVelocity();
            player.setVelocity(x==safeX?velocity.x:0,velocity.y,z==safeZ?velocity.z:0);
            player.teleport(player.getServerWorld(),safeX,y,safeZ,player.getYaw(),player.getPitch());
        }
    }

    private static boolean stopTravel(ServerPlayerEntity player) {
        boolean riding=player.hasVehicle(),gliding=player.isFallFlying();
        var abilities=player.getAbilities();
        boolean flying=abilities.flying;
        if(riding)player.stopRiding();
        if(gliding)player.stopFallFlying();
        if(flying) {
            abilities.flying=false;
            player.sendAbilitiesUpdate();
        }
        return riding||gliding||flying;
    }

    private Rect skyRect(ServerPlayerEntity player) {
        double hx=1.75,hz=1.75;
        var x=Math.clamp(player.getX(),board.left()+hx,board.right()-hx);
        var z=Math.clamp(player.getZ(),board.near()+hz,board.far()-hz);
        return Rect.center(x,z,hx,hz);
    }

    private void cast(ServerPlayerEntity player,PokemonEntity boss,int tick) {
        int nextPhase=phase(health);
        boolean entered=phase!=nextPhase;
        phase=nextPhase;
        if(entered) {
            label();
            sound(player,SoundEvents.BLOCK_BEACON_POWER_SELECT,1.0f,.49f);
        }
        Attack[] pool=switch(phase) {
            case 0 -> new Attack[]{Attack.LANE,Attack.WAVE,Attack.SKY};
            case 1 -> new Attack[]{Attack.GRID,Attack.SPLIT,Attack.RUSH,Attack.SKY};
            default -> new Attack[]{Attack.GRID,Attack.SPLIT,Attack.RUSH,Attack.ULTIMATE};
        };
        var choices=java.util.Arrays.stream(pool).filter(a->a!=previous).toList();
        var rng=ThreadLocalRandom.current();
        var attack=entered ? (phase==1?Attack.GRID:Attack.ULTIMATE)
            : previous==null ? Attack.LANE : choices.get(rng.nextInt(choices.size()));
        if(!offered && !entered && previous!=null && phase<2)attack=Attack.SKY;
        previous=attack;
        if(attack!=Attack.RUSH && attack!=Attack.ULTIMATE){

            side=-side;
            toX=board.x()+side*(9+rng.nextInt(4));
            toZ=player.getZ()>51?32.5+rng.nextInt(7):60.5+rng.nextInt(9);
            if(Math.hypot(player.getX()-toX,player.getZ()-toZ)<12)
                toZ=player.getZ()>51?30.5:67.5;
            blinkAt=tick+13;
        }
        rune=null;
        linked=diverted=false;
        switch(attack) {
            case LANE -> {
                boolean crosswise=rng.nextBoolean();
                int sign=rng.nextBoolean()?1:-1;
                for(int i=0;i<3;i++)for(int bank=-1;bank<=1;bank+=2)
                    add(Attack.LANE,tick,tick+30+i*13,8,lane(board,crosswise,bank*15+(i-1)*9*sign,1.8),false);
                nextPattern=tick+73;
                play(boss,"balm_lane");
            }
            case WAVE -> {
                startWave(tick,tick+30);

                add(Attack.SKY,tick+38,tick+77,8,skyRect(player),true);
                nextPattern=tick+90;
                play(boss,"balm_wave");
            }
            case SKY -> {
                offered=true;
                double side=player.getX()<board.x()?-1:1;
                double z=22.5+12*Math.clamp(Math.round((player.getZ()-22.5)/12),0,4);
                rune=Rect.center(board.x()+side*16,z,1.75,1.75);
                Tips.urgent(player,Tips.INFO,"trial.lure");

                add(Attack.SKY,tick,tick+45,9,skyRect(player),true);
                add(Attack.SKY,tick+31,tick+89,8,skyRect(player),true);
                if(phase>0 || encore)add(Attack.SKY,tick+75,tick+116,8,skyRect(player),true);
                nextPattern=tick+(phase>0 || encore?129:103);
                play(boss,"balm_sky");
            }
            case GRID -> {
                int offset=rng.nextInt(2);
                int volleys=phase==2 || encore?3:2;
                for(int volley=0;volley<volleys;volley++)for(int row=0;row<GRID_SIDE;row++)for(int col=0;col<GRID_SIDE;col++) {
                    if((col+row+offset)%2!=volley%2)continue;

                    int warn=tick+volley*44;
                    add(Attack.GRID,warn,warn+35,9,tile(board,GRID_SIDE,col,row,GRID_INSET),false);
                }
                subtitle(player,"message.empyrean_trial.judgment_of_creation_step_onto");
                nextPattern=tick+volleys*44+7;
                play(boss,"balm_sky");
            }
            case SPLIT -> {
                int direction=rng.nextBoolean()?1:-1;
                for(int i=0;i<2;i++) {
                    int lead=tick+i*24;
                    add(Attack.SPLIT,lead,lead+31,waveTicks(board),Rect.center(board.x(),board.z(),1.4,1.4),false);
                    hazards.getLast().gap=board.x()+(i==0?1:-1)*direction*6;
                }
                subtitle(player,"message.empyrean_trial.spacial_collapse_jump_or_move");
                nextPattern=tick+55+waveTicks(board);
                play(boss,"balm_wave");
            }
            case RUSH -> {
                var sign=rng.nextBoolean()?1:-1;
                rushFrom=board.x()+sign*(board.hx()-2.3);
                rushTo=2*board.x()-rushFrom;
                rushZ=Math.clamp(player.getZ(),board.near()+4,board.far()-4);
                rushStart=tick+31;
                rushEnd=rushStart+24;
                add(Attack.RUSH,tick,rushStart,24,Rect.center(board.x(),rushZ,board.hx(),1.65),false);
                subtitle(player,"message.empyrean_trial.godspeed_clear_the_marked_lane");
                add(Attack.SKY,tick+34,tick+72,8,skyRect(player),true);
                nextPattern=tick+84;
                play(boss,"balm_lane");
            }
            case ULTIMATE -> {
                int side=JUDGMENT_SIDE;
                int safeCol=Math.clamp((int)((player.getX()-board.left())/(2*board.hx())*side),0,side-1);
                int safeRow=Math.clamp((int)((player.getZ()-board.near())/(2*board.hz())*side),0,side-1);
                if(rng.nextBoolean())safeCol+=safeCol==side-1?-1:1;
                else safeRow+=safeRow==side-1?-1:1;
                for(int row=0;row<side;row++)for(int col=0;col<side;col++) {
                    if(row==safeRow&&col==safeCol)continue;
                    add(Attack.ULTIMATE,tick,tick+62,15,tile(board,side,col,row,0),false);
                }
                ultimateWard=ward;
                ultimateUntil=tick+78;
                nextPattern=ultimateUntil+40;
                subtitle(player,"message.empyrean_trial.final_judgment_find_the_unlit");
                play(boss,"balm_sky");
            }
        }
        sound(player,SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK,.57f,1.13f);
    }

    private void label() {
        var key=switch(phase) {case 1 -> ".wrath"; case 2 -> ".judgment"; default -> ".divine";};
        bossBar.setName(Text.translatable(BOSS_TITLE+key));
    }

    private static void play(PokemonEntity boss,String clip) {
        if(boss!=null)Trials.play(boss,clip);
    }

    private static void subtitle(ServerPlayerEntity player,String text) {
        Tips.urgent(player,text.contains("core")?Tips.INFO:Tips.DANGER,text);
    }

    private void blink(ServerPlayerEntity player,PokemonEntity boss,int tick){
        if(boss==null || tick<exposedUntil){blinkAt=-1;return;}
        var world=player.getServerWorld();
        int left=blinkAt-tick;
        if(left>0){
            if(left==13)sound(player,SoundEvents.BLOCK_AMETHYST_CLUSTER_HIT,.58f,1.45f);

            for(int j=0;j<3;j++){
                double a=Math.TAU*j/3+left*.44,d=.35+.115*left;
                world.spawnParticles(player,net.minecraft.particle.ParticleTypes.END_ROD,true,
                    toX+Math.cos(a)*d,FLOOR+.2+(13-left)*.23,toZ+Math.sin(a)*d,1,0,0,0,.016);
            }
            return;
        }
        blinkAt=-1;
        world.spawnParticles(player,net.minecraft.particle.ParticleTypes.REVERSE_PORTAL,true,
            boss.getX(),FLOOR+2.5,boss.getZ(),48,.84,1.25,.84,.11);
        perchX=toX;perchZ=toZ;
        world.spawnParticles(player,net.minecraft.particle.ParticleTypes.END_ROD,true,
            perchX,FLOOR+2,perchZ,24,.68,1,.68,.08);
        sound(player,SoundEvents.ENTITY_ENDERMAN_TELEPORT,.46f,1.55f);
    }

    private double bossX(int tick) {
        if(rushStart<0)return board.x();
        double p=Math.clamp((tick-rushStart)/(double)(rushEnd-rushStart),0,1);
        return rushFrom+(rushTo-rushFrom)*p;
    }

    private void updateBoss(PokemonEntity boss,int tick) {
        if(boss==null)return;
        double x=perchX,z=perchZ,y=FLOOR;
        if(rushStart>=0) {
            if(tick<=rushEnd+18) {
                x=bossX(tick);
                z=rushZ;
                y+=.33;
            } else {
                rushStart=-1;
            }
        }
        if(ultimateUntil>0) y+=3.15*Math.clamp((78-(ultimateUntil-tick))/24.0,0,1);
        if(Math.abs(x-boss.getX())+Math.abs(y-boss.getY())+Math.abs(z-boss.getZ())>.001)
            boss.setPosition(x,y,z);
        boss.setVelocity(Vec3d.ZERO);
        exposedCenter=boss.getBoundingBox().getCenter();
    }

    private Result restart(ServerPlayerEntity player,PokemonEntity boss,int tick) {
        health=BOSS_HEALTH;
        ward=WARDS;
        phase=0;
        phaseReward=-1;
        previous=null;
        hazards.clear();
        bolts.clear();
        impact=null;
        chargeStarted=-1;
        poise.reset();
        resetGifts();
        perchX=board.x();perchZ=BOSS_Z;blinkAt=-1;side=1;
        rushStart=-1;
        exposedUntil=ultimateUntil=0;
        run=tick;
        nextId=1;
        guardUntil=retryUntil=nextPattern=tick+68;
        lastGrounded=tick;
        player.setVelocity(0,0,0);
        player.teleport(player.getServerWorld(),board.x(),FLOOR,34.5,0,0);
        player.fallDistance=0;
        bossBar.setPercent(1);
        label();
        updateBoss(boss,tick);
        subtitle(player,"message.empyrean_trial.your_ward_reformed_gospel_starts");
        publish(player,tick);
        return Result.RUNNING;
    }

    private void startWave(int tick,int hit) {
        add(Attack.WAVE,tick,hit,waveTicks(board),Rect.center(board.x(),board.z(),1.4,1.4),false);
    }

    private void add(Attack attack,int born,int hit,int duration,Rect rect,boolean tracks) {
        hazards.add(new Hazard(nextId++*8,attack,born,hit,hit+duration,rect,tracks));
    }

    private void hurt(ServerPlayerEntity player,int tick) {
        if(tick<guardUntil)return;
        guardUntil=tick+GUARDED_TICKS;
        if(tide){
            tide=false;
            sound(player,SoundEvents.ITEM_SHIELD_BLOCK,.7f,1.44f);
            return;
        }
        ward=Math.max(0,ward-1);
        sound(player,SoundEvents.ENTITY_PLAYER_HURT,.84f,.79f);
    }

    private void tickBolts(ServerPlayerEntity player,PokemonEntity boss,int tick) {
        var iterator=bolts.iterator();
        while(iterator.hasNext()) {
            var bolt=iterator.next();
            if(tick>=bolt.until) {
                iterator.remove();
                continue;
            }
            var next=bolt.position.add(bolt.velocity);
            var world=player.getServerWorld();
            var block=world.raycast(new RaycastContext(bolt.position,next,
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,player));
            var target=boss.getBoundingBox().expand(.25);
            var collision=target.contains(bolt.position)?java.util.Optional.of(bolt.position)
                :target.raycast(bolt.position,next);
            if(collision.isPresent() && (block.getType()==HitResult.Type.MISS
                    || bolt.position.squaredDistanceTo(collision.get())<bolt.position.squaredDistanceTo(block.getPos()))) {
                iterator.remove();
                strike(player,boss,bolt,collision.get(),tick);
                if(finishAt>=0)return;
            } else if(block.getType()!=HitResult.Type.MISS) {
                iterator.remove();
            } else {
                bolt.position=next;
                bolt.velocity=bolt.velocity.add(0,-bolt.gravity,0);
            }
        }
    }

    private void strike(ServerPlayerEntity player,PokemonEntity boss,Bolt bolt,Vec3d point,int tick) {
        if(tick<retryUntil)return;
        int amount=bolt.power;

        if(tick<exposedUntil || bolt.aimedAtOpenCore) {
            var middle=boss.getBoundingBox().getCenter();
            boolean core=Math.abs(point.x-middle.x)<.75 &&
                Math.abs(point.y-middle.y)<.75;
            amount=core?Math.round(amount*1.65f):Math.round(amount*1.24f);
        } else if(ultimateUntil>0) {
            amount=Math.max(1,amount/2);
        } else if(poise.breakOnHit(phase,health,amount)) {
            hazards.clear();
            rune=null;
            blinkAt=-1;
            rushStart=-1;
            exposedUntil=tick+32;
            nextPattern=exposedUntil;
            subtitle(player,"message.empyrean_trial.gospel_staggered_aim_for_its");
            play(boss,"balm_break");
        }
        int floor=healthFloor(phase,ultimateUntil>0);
        health=Math.max(floor,health-amount);
        bossBar.setPercent(health/(float)BOSS_HEALTH);
        impact=point;
        impactAt=tick;
        sound(player,SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,1.0f,health==0?.65f:1.38f);
        if(health==0) {
            hazards.clear();
            bolts.clear();
            chargeStarted=-1;
            finishAt=tick+RECOVERY_TICKS;
            rushStart=-1;
            exposedUntil=ultimateUntil=0;
            updateBoss(boss,tick);
            Trials.play(boss,"balm_break");
        }
    }

    private void publish(ServerPlayerEntity player,int tick) {
        if(!ServerPlayNetworking.canSend(player,Frame.ID))return;
        var boxes=new ArrayList<Box>(Math.min(MAX_BOXES,hazards.size()+bolts.size()+9));
        if(finishAt<0) {
            var gate=Rect.center(board.x(),board.near(),board.hx(),.075);
            addBox(boxes,STAIR_SEAL_ID,WAVE,gate,FLOOR+1.4,1.4f,.50f);
            addBox(boxes,STAIR_SEAL_ID+1,WAVE,gate,FLOOR+2.775,.055f,.96f);
        }
        for(var hazard:hazards) {
            if(tick<hazard.born)continue;
            var hit=tick>=hazard.hit;
            if(!hit) {
                float pulse=.57f+.22f*(float)Math.sin(tick*.62);
                boolean locked=hazard.attack==Attack.SKY&&!hazard.follows(tick);
                int warning=switch(hazard.attack) {
                    case LANE,RUSH -> BEAM_WARNING;
                    case SKY -> locked?LOCK:SKY_WARNING;
                    case GRID,ULTIMATE -> SKY_WARNING;
                    case WAVE,SPLIT -> WARNING;
                };
                addBox(boxes,hazard.id,warning,hazard.area,FLOOR+.025,.020f,
                    locked?.96f:Math.min(.9f,pulse+.25f*(1-(hazard.hit-tick)/52f)));
                continue;
            }
            switch(hazard.attack) {
                case WAVE,SPLIT -> {
                    int i=0;
                    for(var area:hazard.edges)addBox(boxes,hazard.id+i++,WAVE,area,FLOOR+.30,.30f,.92f);
                }
                case LANE,RUSH -> addBox(boxes,hazard.id,BEAM,hazard.area,FLOOR+1.15,1.15f,.96f);
                case SKY,GRID,ULTIMATE -> addBox(boxes,hazard.id,SKY,hazard.area,FLOOR+SKY_HALF_HEIGHT,SKY_HALF_HEIGHT,.91f);
            }
        }
        if(rune!=null && finishAt<0 && (diverted?tick-returnAt<16:hazards.stream().anyMatch(h->h.tracks))){
            addBox(boxes,IMPACT_ID+80,INSCRIPTION,rune,FLOOR+.055,.02f,linked?1:.74f);
            if(diverted && exposedCenter!=null){
                double u=Math.clamp((tick-returnAt)/14d,0,1);
                var start=new Vec3d(rune.x(),FLOOR+1,rune.z());
                var p=start.lerp(exposedCenter,u).add(0,6*Math.sin(u*Math.PI),0);
                boxes.add(new Box(IMPACT_ID+81,RETURN_LIGHT,p.x,p.y,p.z,.5f,.5f,.5f,1));
            }
        }
        if(exposedCenter!=null&&tick<exposedUntil) {
            var offset=player.getEyePos().subtract(exposedCenter).normalize().multiply(.88);
            var gem=exposedCenter.add(offset);
            float pulse=.82f+.17f*(float)Math.sin(tick*.65);
            boxes.add(new Box(IMPACT_ID+99,HIT,gem.x,gem.y,gem.z,.33f,.39f,.33f,pulse));
        }
        for(var bolt:bolts) {
            var p=bolt.position;
            boxes.add(new Box(EDGE_BOLT_ID+bolt.id,BALM,p.x,p.y,p.z,.14f,.17f,.14f,1));
        }
        if(impact!=null && tick-impactAt<14) {
            float t=(tick-impactAt)/14f;
            for(int i=0;i<6;i++) {
                double angle=i*Math.PI/3+t*1.25,range=.24+t*.92;
                boxes.add(new Box(IMPACT_ID+i,HIT,impact.x+Math.cos(angle)*range,
                    impact.y+.26*i/5+t*.89,impact.z+Math.sin(angle)*range,
                    .065f,.15f,.065f,1-t));
            }
        }
        int state=finishAt>=0?Frame.COMPLETE:tick<retryUntil?Frame.RECOVERING:Frame.ACTIVE;
        ServerPlayNetworking.send(player,new Frame(run,ward,Math.clamp(guardUntil-tick,0,GUARDED_TICKS),
            state,(flame?2:0)|(tide?4:0)|(repairs<2?blessings&8:0),List.copyOf(boxes)));
    }

    private static void addBox(List<Box> all,int id,int material,Rect area,double y,float hy,float alpha) {
        all.add(new Box(id,material,area.x(),y,area.z(),area.hx(),hy,area.hz(),alpha));
    }

    private static void sound(ServerPlayerEntity player,SoundEvent sample,float volume,float pitch) {
        player.playSoundToPlayer(sample,SoundCategory.MASTER,volume,pitch);
    }
}
