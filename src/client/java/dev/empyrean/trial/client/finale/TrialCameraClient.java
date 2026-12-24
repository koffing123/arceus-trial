package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.client.TrialPreferences;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.TrialCameraCue;
import dev.empyrean.trial.finale.TrialFilm;

import java.util.HashSet;
import java.util.UUID;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import dev.empyrean.trial.PhaseMechanics;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.Trials;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class TrialCameraClient {
    record Split(Shot left,Shot right){}
    private record Beat(int style,int start,int length,int user,int target,Point focal,boolean signature){}
    private static Beat beat;
    private static int ticks,phase,field=-1,meeting=-1,selectionAge;
    private static Screen greetingDialogue;
    private static boolean met,hasBattle;
    private static ClientWorld world;
    private static PokemonEntity boss,lead;
    private static Point allies;
    private static int alliesCount;
    private static final TrialCameraClearance CAMERA=new TrialCameraClearance();
    private static final TrialCameraClearance SPLIT_LEFT=new TrialCameraClearance();
    private static final TrialCameraClearance SPLIT_RIGHT=new TrialCameraClearance();

    private TrialCameraClient(){}

    private static Boolean cameraShot;
    public static void cameraShot(Boolean on){cameraShot=on;}
    public static Boolean cameraShot(){return cameraShot;}

    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(TrialCameraCue.ID,(p,c)->c.client().execute(()->receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(TrialCameraClient::tick);
        TrialGuide.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{
            reset(null);
            TrialGuide.newRun();
            TrialSplitView.dispose();
        }));
        HudRenderCallback.EVENT.register((draw,counter)->{
            if(MinecraftClient.getInstance().currentScreen==null){
                if(greetingDialogue!=null){
                    int w=draw.getScaledWindowWidth(),h=draw.getScaledWindowHeight(),border=Math.max(5,h/13);
                    draw.fill(0,0,w,border,0xff050509);
                    draw.fill(0,h-border,w,h,0xff050509);
                }
                TrialGuide.draw(draw);
            }
        });
    }

    private static void reset(ClientWorld next){
        world=next;
        phase=Trials.OUTSIDE;
        beat=null;
        ticks=0;
        field=meeting=-1;
        met=hasBattle=false;
        boss=lead=null;
        greetingDialogue=null;
        selectionAge=0;
        allies=null;
        alliesCount=0;
        CAMERA.reset();
        SPLIT_LEFT.reset();
        SPLIT_RIGHT.reset();
        TrialGuide.reset();
    }

    public static void scene(TrialPackets.Scene scene){
        var client=MinecraftClient.getInstance();
        if(world!=client.world)reset(client.world);
        if(!TrialClient.inRealm())return;
        int old=phase;
        phase=scene.phase();
        if(old!=phase && (phase==Trials.OUTSIDE || phase==Trials.ORB || phase==Trials.COMPLETE))TrialGuide.newRun();
        if(phase==Trials.CONVERGENCE && old!=phase){
            focal(TrialFilm.CONVERGENCE,arenaBoss(client).add(0,3,0),150);
        }
    }

    public static void showDialogue(MinecraftClient client,Screen screen,TrialPackets.Scene scene){
        var player=client.player;
        if(screen!=null && player!=null && TrialClient.inRealm() && scene.phase()==Trials.AUDIENCE
            && (phase==Trials.STAIRS || greetingDialogue!=null) && atStairs(player) && (!met || meeting>=0)){
            if(greetingDialogue==null){
                meeting=ticks;
                met=true;
            }
            greetingDialogue=screen;
        }else{
            greetingDialogue=null;
            client.setScreen(screen);
        }
    }

    public static void veil(TrialPackets.Veil veil){
        if(!TrialClient.inRealm())return;
        var center=new Point(veil.x(),veil.y()+3,veil.z());
        if(veil.kind()==TrialPackets.Veil.GOSPEL_REVEAL)focal(TrialFilm.GOSPEL,center,124);
        if(veil.kind()==TrialPackets.Veil.TIDE && (beat==null || !beat.signature))
            focal(TrialFilm.WATER,center,50);
    }

    public static void mechanic(PhaseMechanics.Cue cue){
        if(!TrialClient.inRealm() || !cue.phase().equals("origin"))return;
        var center=arenaBoss(MinecraftClient.getInstance());
        if(cue.stage()==0 && CobblemonClient.INSTANCE.getBattle()!=null)phase=Trials.ORIGIN;
        switch(cue.stage()){
            case 8 -> focal(TrialFilm.ORIGIN,center,96);
            case 9 -> {
                double lane=Math.floor((center.x()+96)/192)*192;
                focal(TrialFilm.UNMAKING,new Point(lane,226.025,46.5),TrialFilm.length(TrialFilm.UNMAKING));
            }
            case 11 -> {
                if(beat==null || beat.style!=TrialFilm.UNMAKING)focal(TrialFilm.IMPACT,center,52);
            }
            case 6 -> focal(TrialFilm.BEAM,null,38);
            default -> {}
        }
    }

    static void verdict(Point target,int center){
        var mark=target.add(center,0,0);
        beat=new Beat(TrialFilm.VERDICT,ticks,32,-1,-1,mark,true);
    }

    private static void receive(TrialCameraCue packet){
        var battle=CobblemonClient.INSTANCE.getBattle();
        if(battle==null || !packet.battle().equals(battle.getBattleId()))return;
        if(!TrialClient.inRealm() && !FinaleClient.solarBattleActive())return;
        if(beat!=null && beat.signature && ticks-beat.start<beat.length)return;
        beat=new Beat(packet.style(),ticks,TrialFilm.length(packet.style()),packet.user(),packet.target(),null,false);
    }

    private static void focal(int style,Point position,int length){
        beat=new Beat(style,ticks,length,-1,-1,position,true);
    }

    private static void tick(MinecraftClient client){
        if(world!=client.world)reset(client.world);
        if(world==null || client.player==null || client.isPaused())return;
        ticks++;
        boolean realm=TrialClient.inRealm(), summit=FinaleClient.solarBattleActive();
        if(!realm && !summit){hasBattle=false;TrialGuide.reset();return;}
        var battle=CobblemonClient.INSTANCE.getBattle();
        hasBattle=battle!=null;
        var player=client.player;
        if(hasBattle || !met || phase==Trials.AUDIENCE || beat!=null)trackCombatants(client);
        if(greetingDialogue!=null && ticks-meeting>=45){
            var dialogue=greetingDialogue;
            greetingDialogue=null;
            if(phase==Trials.AUDIENCE && client.currentScreen==null)client.setScreen(dialogue);
        }
        var selection=selection(client);
        selectionAge=hasBattle && selection!=null && !(selection instanceof
            com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection)?selectionAge+1:0;
        var plate=realm?TrialClient.plateField():null;
        int kind=plate==null?-1:plate.packet().kind();
        if(kind!=field){
            field=kind;
            int style=switch(kind){case 1 -> TrialFilm.FIRE; case 2 -> TrialFilm.WATER; case 5 -> TrialFilm.GRASS; default -> -1;};
            if(style>=0){
                var p=plate.packet();
                focal(style,new Point(p.x(),p.y()+3,p.z()),104);
            }
        }
        if(beat!=null && ticks-beat.start>=beat.length)beat=null;
        boolean choosing=selection!=null && !(selection instanceof
            com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection);
        TrialGuide.tick(hasBattle,guideBoss(),choosing && (beat==null || !beat.signature));
    }

    private static boolean atStairs(Entity player){
        return player.getY()>=225.65 && player.getZ()>=ArenaLayout.FRONT && player.getZ()<=46;
    }

    private static com.cobblemon.mod.common.client.gui.battle.subscreen.BattleActionSelection selection(MinecraftClient client){
        return client.currentScreen instanceof com.cobblemon.mod.common.client.gui.battle.BattleGUI gui
            ?gui.getCurrentActionSelection():null;
    }

    private static void trackCombatants(MinecraftClient client){
        var battle=CobblemonClient.INSTANCE.getBattle();
        var player=client.player;
        var own=new HashSet<UUID>();
        UUID first=null;
        if(battle!=null)for(var side:battle.getSides())for(var actor:side.getActors()){
            if(!actor.getUuid().equals(player.getUuid()))continue;
            for(var slot:actor.getActivePokemon()){
                var pokemon=slot.getBattlePokemon();
                if(pokemon!=null && pokemon.getHpValue()>0){
                    if(first==null)first=pokemon.getUuid();
                    own.add(pokemon.getUuid());
                }
            }
        }
        var regions=world.getEntitiesByClass(PokemonEntity.class,player.getBoundingBox().expand(76),
            mon->own.contains(mon.getPokemon().getUuid()) || mon.getAspects().contains("empyrean_trial_boss")
            || mon.getAspects().contains("sky-final-boss"));
        boss=lead=null;
        alliesCount=0;
        Point sum=new Point(0,0,0);
        for(var mon:regions){
            if(own.contains(mon.getPokemon().getUuid())){
                sum=sum.add(focus(mon,1));
                if(lead==null || mon.getPokemon().getUuid().equals(first))lead=mon;
                alliesCount++;
            }else if(boss==null || player.squaredDistanceTo(mon)<player.squaredDistanceTo(boss))boss=mon;
        }
        allies=alliesCount==0?null:sum.scale(1d/alliesCount);
    }

    private static boolean gripping(Entity entity){
        return entity instanceof PokemonEntity mon && mon.getAspects().contains("origin_ledge");
    }

    private static Point focus(Entity e,float delta){
        var xyz=e.getLerpedPos(delta);
        if(e==boss && TrialClient.inRealm()){
            if(gripping(e))return new Point(xyz.x,xyz.y+10,xyz.z+9);
            if(boss.getPokemon().getForm().getBaseScale()==2)return new Point(xyz.x,xyz.y+5.6,xyz.z);
        }
        double height=Math.max(.65,Math.min(8,e.getHeight()*.55));
        return new Point(xyz.x,xyz.y+height,xyz.z);
    }

    private static Point face(Entity entity,float delta){
        if(entity==boss && TrialClient.inRealm()){
            if(gripping(entity))return focus(entity,delta).add(0,4.8,7.2);
            if(boss.getPokemon().getForm().getBaseScale()==2)return focus(entity,delta).add(0,3.4,-2.6);
        }
        double yaw=Math.toRadians(entity.getYaw());
        double reach=Math.min(2.4,entity.getWidth()*.30);
        return focus(entity,delta).add(-Math.sin(yaw)*reach,Math.min(3.1,entity.getHeight()*.29),Math.cos(yaw)*reach);
    }

    private static Point arenaBoss(MinecraftClient client){
        if(boss!=null)return focus(boss,1);
        var player=client.player;
        double x=player==null?0:ArenaLayout.laneCenter(player.getX());
        return new Point(x,229,ArenaLayout.BOSS_Z+.5);
    }

    static TrialGuide.Boss guideBoss(){
        if(FinaleClient.solarBattleActive())return TrialGuide.Boss.EMPYREAN;
        if(TrialClient.inRealm() && hasBattle)return detectBoss();
        if(!TrialClient.inRealm() || phase==Trials.OUTSIDE || phase==Trials.ORB || phase==Trials.BALM
                || phase==Trials.KNEELING || phase==Trials.BLESSING || phase==Trials.COMPLETE)return null;
        return detectBoss();
    }

    private static TrialGuide.Boss detectBoss(){
        if(phase==Trials.ORIGIN)return TrialGuide.Boss.ORIGIN;
        if(phase==Trials.CONVERGENCE)return TrialGuide.Boss.GOSPEL;
        if(boss!=null){
            var aspects=boss.getAspects();
            if(aspects.contains("fire-plate"))return TrialGuide.Boss.FIRE;
            if(aspects.contains("water-plate"))return TrialGuide.Boss.WATER;
            if(aspects.contains("grass-plate"))return TrialGuide.Boss.GRASS;
            if(aspects.contains("origin_light"))return TrialGuide.Boss.ORIGIN;
            if(aspects.contains("gospel"))return TrialGuide.Boss.GOSPEL;
            String form=boss.getPokemon().getForm().getName().toLowerCase(java.util.Locale.ROOT);
            if(form.contains("gospel"))return TrialGuide.Boss.GOSPEL;
            if(form.contains("origin"))return TrialGuide.Boss.ORIGIN;
            if(form.contains("flame"))return TrialGuide.Boss.FIRE;
            if(form.contains("tide"))return TrialGuide.Boss.WATER;
            if(form.contains("verdant"))return TrialGuide.Boss.GRASS;
        }
        if(field==1)return TrialGuide.Boss.FIRE;
        if(field==2)return TrialGuide.Boss.WATER;
        if(field==5)return TrialGuide.Boss.GRASS;
        return TrialGuide.Boss.NORMAL;
    }

    public static boolean leaveBattleCameraAlone(){
        if(beat!=null && beat.signature){
            switch(beat.style){
                case TrialFilm.FIRE, TrialFilm.WATER, TrialFilm.GRASS -> {return !TrialPreferences.get().plateCamera();}
                case TrialFilm.GOSPEL, TrialFilm.CONVERGENCE, TrialFilm.ORIGIN, TrialFilm.UNMAKING -> {return false;}
            }
        }
        return hasBattle && !TrialCameraCompatibility.battleCamera();
    }

    public static Shot shot(float delta){
        if(!TrialClient.inRealm() || world==null)return null;
        var client=MinecraftClient.getInstance();
        var player=client.player;
        if(player==null)return null;
        var intro=IntroCinematicClient.shot(delta);
        if(intro!=null)return avoidPillars(client,CAMERA,intro,delta);
        if(leaveBattleCameraAlone())return null;
        if(hasBattle || (beat!=null && beat.signature)){
            var challenger=allies==null?focus(player,delta):allies;
            var foe=arenaBoss(client);
            Shot base=TrialFilm.decision(challenger,foe,alliesCount>1);
            var shot=hasBattle?battleShot(delta,base):renderBeat(delta,base,challenger,foe,false);
            return avoidPillars(client,CAMERA,shot,delta);
        }
        if(meeting>=0 && (phase==Trials.STAIRS || phase==Trials.AUDIENCE)
                && (player.getY()>224 && player.getZ()>=ArenaLayout.FRONT)){
            double u=FlightPath.clamp((ticks+delta-meeting)/96d);
            Shot meetingShot=TrialFilm.meeting(focus(player,delta),arenaBoss(client),u);
            if(phase==Trials.AUDIENCE || u<1)return avoidPillars(client,CAMERA,meetingShot,delta);
        }
        return null;
    }

    static Shot battleShot(float delta,Shot base){
        var client=MinecraftClient.getInstance();
        var battle=CobblemonClient.INSTANCE.getBattle();
        if(client.player==null || battle==null)return base;
        var selection=selection(client);
        var challenger=allies==null?focus(client.player,delta):allies;
        var foe=boss==null?base.target():focus(boss,delta);
        if(beat!=null && (selection==null || beat.signature))
            return renderBeat(delta,base,challenger,foe,selection!=null);
        if(selectionAge==0 || selection==null || selection instanceof
            com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection
            || TrialGuide.isOpen() || boss==null || lead==null)return base;
        boolean flame=detectBoss()==TrialGuide.Boss.FIRE;
        return TrialFilm.selection(base,challenger,focus(lead,delta),foe,face(lead,delta),
            flame?flameFace(boss,delta):face(boss,delta),selectionAge+delta,flame,alliesCount,bossDistance());
    }

    static Split split(float delta){
        if(!hasBattle || beat!=null || boss==null || lead==null || TrialGuide.isOpen()
            || !(TrialClient.inRealm() || FinaleClient.solarBattleActive()))return null;
        var client=MinecraftClient.getInstance();
        var selection=selection(client);
        if(!boss.isAlive() || !lead.isAlive() || selection==null ||
            selection instanceof com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection)return null;
        double time=selectionAge%350+delta;
        if(time<44 || time>=94 || !TrialCameraCompatibility.splitAvailable())return null;
        double drift=FlightPath.ease((time-44)/50);
        var allyFocus=focus(lead,delta);
        var bossFocus=focus(boss,delta);
        boolean flame=detectBoss()==TrialGuide.Boss.FIRE;
        var close=TrialFilm.faceoff(allyFocus,bossFocus,face(lead,delta),
            flame?flameFace(boss,delta):face(boss,delta),flame,drift,alliesCount,bossDistance());
        return new Split(avoidPillars(client,SPLIT_LEFT,close.left(),delta),
            avoidPillars(client,SPLIT_RIGHT,close.right(),delta));
    }

    private static double bossDistance(){
        if(boss==null || !TrialClient.inRealm())return 1;
        return gripping(boss)?2.5:boss.getPokemon().getForm().getBaseScale()==2?1.65:1;
    }

    private static Point flameFace(PokemonEntity mon,float delta){
        if(mon.getDelegate() instanceof PokemonClientDelegate state){
            var locator=state.getLocatorStates().get("trial_flame_camera");
            if(locator!=null){
                var pos=locator.getOrigin();
                var at=new Point(pos.x,pos.y,pos.z);
                if(at.subtract(focus(mon,delta)).length()<10)return at;
            }
        }
        return face(mon,delta).add(0,.7,0);
    }

    private static Shot renderBeat(float delta,Shot base,Point allied,Point foe,boolean selecting){
        if(beat==null || selecting && !beat.signature)return base;
        double elapsed=ticks+delta-beat.start;
        double weight=FlightPath.ease(elapsed/5)*(1-FlightPath.ease((elapsed-beat.length+10)/10));
        if(weight<=0)return base;
        var user=entityFocus(beat.user,delta);
        var victim=entityFocus(beat.target,delta);
        if(beat.style>=TrialFilm.FIRE && beat.focal!=null){
            user=boss==null?beat.focal:focus(boss,delta);
        }else if(beat.focal!=null){
            user=foe;
            victim=beat.focal;
        }
        if(user==null)user=foe;
        if(victim==null)victim=user.subtract(foe).length()<3?allied:foe;
        var attacker=beat.user>=0?world.getEntityById(beat.user):boss;
        boolean flame=detectBoss()==TrialGuide.Boss.FIRE;
        var source=attacker==null?user.add(0,1,0):
            flame && attacker==boss?flameFace(boss,delta):face(attacker,delta);
        if(beat.style==TrialFilm.VERDICT){
            double lane=Math.floor((victim.x()+96)/192)*192;
            source=FinaleClient.VERDICT_ORIGIN.add(lane,0,0);
        }
        return base.mix(TrialFilm.beat(beat.style,user,source,victim,FlightPath.clamp(elapsed/beat.length),
            flame?(attacker==boss?-1:1):1),weight);
    }

    private static Point entityFocus(int id,float delta){
        if(id<0 || world==null)return null;
        var entity=world.getEntityById(id);
        return entity==null?null:focus(entity,delta);
    }

    private static Shot avoidPillars(MinecraftClient client,TrialCameraClearance clearance,Shot shot,float delta){
        return clearance.frame(shot,ticks,delta,(aim,eye)->{
            var ray=new RaycastContext(vector(aim),vector(eye),RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,client.player);
            var hit=world.raycast(ray);
            if(hit.getType()==HitResult.Type.MISS)return Double.POSITIVE_INFINITY;
            var position=hit.getPos();
            return new Point(position.x,position.y,position.z).subtract(aim).length();
        });
    }

    private static Vec3d vector(Point p){return new Vec3d(p.x(),p.y(),p.z());}
}
