package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.client.fx.CameraShake;
import dev.empyrean.trial.finale.Finale;
import dev.empyrean.trial.finale.FinalePacket;
import dev.empyrean.trial.finale.FinaleStory;
import dev.empyrean.trial.finale.Climb;
import dev.empyrean.trial.finale.DiveRam;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.SolarBattle;
import dev.empyrean.trial.finale.SolarFilm;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.sound.BattleMusicController;
import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Set;

public final class FinaleClient implements ClientModInitializer {
    private static final int FULL_LIGHT=0xf000f0;
    private static final Identifier REALM=Finale.id("stage");
    private static final Identifier SPARK=effect("creation_spark");
    private static final Identifier SOLAR_WHITE=Finale.id("textures/solar_white.png");
    private static final Identifier SOLAR_DISC=Finale.id("textures/solar_disc.png");
    private static final Identifier SHAFT=Finale.id("textures/vfx/godray_shaft.png"), GLOW=Finale.id("textures/vfx/glow.png"),
        CLOUD_RIM=Finale.id("textures/vfx/cloud_rim.png"), CLOUD_PUFF=Finale.id("textures/vfx/cloud_puff.png"),
        VAPOR=Finale.id("textures/vfx/vapor.png"), STREAK=Finale.id("textures/vfx/streak.png");
    private static final int[] SIDES={-1,1};
    private static final int[] BREAK_COLORS={0xffffff,0xffb35a,0x8a2f1c};
    private static final Point SUN=new Point(0,287,SolarBattle.FOE_Z-4);
    static final Point VERDICT_ORIGIN=new Point(0,263,SolarBattle.FOE_Z);

    private static FinalePacket shot;
    private static Point solarTarget, attackTarget;
    private static int solarCue, solarAge, attackAge, attackCue;
    private static double solarFrameDelta;
    private static boolean solarFragments, charged;

    private static int age;
    private static int captureAge=-1;
    private static PokemonEntity beta;
    private static com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity captureBall;
    private static double capturePose=-1;
    public static double capturePose(){return capturePose;}
    private static ClientWorld actorWorld;
    private static PokemonEntity arceus,rayquaza,originRig,transformedRig;
    private static PokemonEntity sunRig,earthRig,haloRig,beamRig,spanRig,shockRig;
    private static PokemonEntity carrier,chaser;
    private static PokemonEntity ringRelic,shibanRelic,plateRelic;
    private static boolean samplingSeat,samplingAbsorption;
    private static Vector3f torsoSample;
    private static Point absorptionFocus;
    private static Vector3f seat, seatForward, seatNormal;
    private static float plantedGrip;
    private static double posingPlayer=-1;

    @Override public void onInitializeClient() {
        CameraShake.init();
        dev.empyrean.trial.client.fx.ImpactBursts.init();
        dev.empyrean.trial.client.fx.CheeseCounterFx.init();
        ClientPlayNetworking.registerGlobalReceiver(FinalePacket.TYPE,(packet,context)->context.client().execute(()->receive(packet)));
        ClientPlayNetworking.registerGlobalReceiver(dev.empyrean.trial.finale.EscapePackets.Cue.ID,
            (cue,context)->context.client().execute(()->EscapeClient.receive(cue)));
        ClientPlayNetworking.registerGlobalReceiver(dev.empyrean.trial.finale.EscapePackets.Sync.ID,
            (sync,context)->context.client().execute(()->EscapeClient.sync(sync)));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            if(ArrivalFlight.tick(client) && !active())resetActors(null);
            TrialMusic.tick(client);
            if(active()){
                if(client.isPaused())return;
                age++;
                if(captureAge>=0)captureAge++;
                if(shot.phase()==FinalePacket.BATTLE){
                    TrialMusic.finale(client);
                    var music=BattleMusicController.INSTANCE;
                    if(TrialMusic.enabled(client) && music.getMusic()!=null && client.getSoundManager().isPlaying(music.getMusic())){
                        client.getSoundManager().stop(music.getMusic());
                        music.endMusic();
                    }
                    solarAge++;
                    if(attackCue!=0){
                        attackAge++;
                        if(attackCue==SolarBattle.OPEN && attackAge==Math.round(20*SolarFilm.FRACTURE))
                            FinaleAudio.collapseBroken(client);
                        double end=attackCue==SolarBattle.OPEN?SolarFilm.BREAK_END:attackCue==SolarBattle.SUNFIRE?SolarFilm.END:3.4;
                        if(attackAge>=Math.round(20*end))attackCue=0;
                    }
                    return;
                }
                if(shot.phase()==FinalePacket.ESCAPE)EscapeClient.tick(client);
                if(escapePhase()){
                    boolean storm=shot.phase()==FinalePacket.AFTERMATH
                        || shot.phase()==FinalePacket.DIVE && age>=DIVE_STORM*20;
                    client.world.setRainGradient(storm?.55f:0);
                    client.world.setThunderGradient(storm?.5f:0);
                    if(storm && age%97==31)client.world.setLightningTicksLeft(2);
                    return;
                }
                if(shot.phase()==FinalePacket.TRANSFORMATION)TrialMusic.finale(client);
                boolean flying=shot.phase()==FinalePacket.FLIGHT;
                double time=age/20d;
                float rain=FinaleStorm.rainStrength(flying,time);
                client.world.setRainGradient(rain);
                client.world.setThunderGradient(rain*.87f);
                if(FinaleStorm.flash(flying,time)>.43f)client.world.setLightningTicksLeft(2);
                FinaleAudio.tick(client,flying,age);
            }else if(client.world==null)clear();
            else {
                FinaleAudio.reset(client);
                TrialMusic.endFinale();
            }
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{
            TrialMusic.stop(client);
            clear();
        }));
        TrialCameraClient.register();
        IntroCinematicClient.register();
        WorldRenderEvents.AFTER_ENTITIES.register(FinaleClient::render);
        dev.empyrean.trial.client.fx.RoarWave.register();
    }

    private static void receive(FinalePacket next) {
        if(next.phase()==FinalePacket.CAPTURE){
            if(shot!=null && shot.phase()==FinalePacket.AFTERMATH && next.center()==shot.center()){
                captureAge=next.age();
                dialogueSince=returnSince=-1;
                beta=null;
                captureBall=null;
            }
            return;
        }
        if(next.phase()==FinalePacket.CUE){
            if(shot==null || shot.phase()!=FinalePacket.BATTLE || shot.center()!=next.center())return;
            Point target=new Point(next.x(),next.y(),next.z());
            if(next.age()==SolarBattle.SUNFIRE || next.age()==SolarBattle.STRIKE){

                if(solarCue==SolarBattle.MARK || solarCue==SolarBattle.SPLIT)solarCue=SolarBattle.CLEAR;
                attackTarget=target;
                attackCue=next.age();
                attackAge=0;
                if(attackCue==SolarBattle.SUNFIRE)charged=false;
                else TrialCameraClient.verdict(target,next.center());
                return;
            }
            solarTarget=target;
            solarCue=next.age();
            solarAge=0;
            if(solarCue==SolarBattle.FRAGMENTS || solarCue==SolarBattle.SPLIT)solarFragments=true;
            if(solarCue==SolarBattle.LAST || solarCue==SolarBattle.OPEN || solarCue==SolarBattle.VICTORY)solarFragments=false;
            if(solarCue==SolarBattle.OPEN){
                attackCue=SolarBattle.OPEN;
                attackAge=0;
            }
            if(solarCue==SolarBattle.SUN)charged=true;
            else if(solarCue==SolarBattle.SUNFIRE || solarCue==SolarBattle.OPEN || solarCue==SolarBattle.OPENING)charged=false;
            return;
        }
        if(next.phase()==FinalePacket.STOP){ clear(); return; }
        boolean restart=next.phase()==FinalePacket.RUN && next.age()==0;
        if(next.phase()==FinalePacket.ESCAPE && (shot==null || shot.phase()!=FinalePacket.ESCAPE)){
            EscapeClient.reset();
            chaseEnd=null;
            chaseCamera.reset();
            body.clear();
            clearTrails();
            lastGodX=Double.NaN;
        }
        if(next.phase()!=FinalePacket.ESCAPE && shot!=null && shot.phase()==FinalePacket.ESCAPE)
            EscapeAudio.stop(MinecraftClient.getInstance());
        if(next.phase()==FinalePacket.AFTERMATH && (shot==null || shot.phase()!=FinalePacket.AFTERMATH)){
            dialogueSince=returnSince=-1;
            playerView=null;
        }
        if(shot==null||shot.phase()!=next.phase()||shot.center()!=next.center()||restart){
            FinaleAudio.reset(MinecraftClient.getInstance());
            age=next.age();
            resetActors(null);
            seat=seatForward=seatNormal=null;
        }else if(Math.abs(age-next.age())>6)age=next.age();
        shot=next;
    }

    private static void clear(){
        var client=MinecraftClient.getInstance();
        if(active()){
            client.world.setRainGradient(0);
            client.world.setThunderGradient(0);
            client.world.setLightningTicksLeft(0);
        }
        FinaleAudio.reset(client);
        TrialMusic.endFinale();
        shot=null;
        captureAge=-1;
        beta=null;
        captureBall=null;
        EscapeClient.reset();
        chaseEnd=null;
        clearTrails();
        lastGodX=Double.NaN;
        dialogueSince=returnSince=-1;
        playerView=null;
        chaseCamera.reset();
        body.clear();
        solarCue=solarAge=attackCue=attackAge=0;
        solarFragments=charged=false;
        solarTarget=attackTarget=null;
        age=0;
        resetActors(null);
        seat=seatForward=seatNormal=null;
    }

    private static void resetActors(ClientWorld world){
        actorWorld=world;
        torsoSample=null;
        absorptionFocus=null;
        arceus=rayquaza=originRig=transformedRig=null;
        carrier=chaser=null;
        ringRelic=shibanRelic=plateRelic=null;
        sunRig=earthRig=haloRig=beamRig=spanRig=shockRig=null;
    }

    private static boolean active() {
        var world=MinecraftClient.getInstance().world;
        return shot!=null && world!=null && world.getRegistryKey().getValue().equals(REALM);
    }

    public static boolean blocksBackgroundMusic(){
        return TrialMusic.playing() || active() && TrialMusic.enabled(MinecraftClient.getInstance());
    }

    public static boolean frame(DrawContext draw, float partialTick) {
        if(ArrivalFlight.active()){ArrivalFlight.frame(draw,partialTick);return true;}
        if(transforming()){
            int width=draw.getScaledWindowWidth(),height=draw.getScaledWindowHeight(),bar=Math.max(7,height/14);
            draw.fill(0,0,width,bar,0xff04050b);
            draw.fill(0,height-bar,width,height,0xff04050b);
            double flash=FinaleStory.flash((age+partialTick)/20d);
            if(flash>.02)draw.fill(0,0,width,height,((int)(flash*255)<<24)|0xfff2cc);
            return true;
        }
        if(solarBattleActive() && solarFilmPlaying()){
            int width=draw.getScaledWindowWidth(),height=draw.getScaledWindowHeight(),bar=Math.max(7,height/12);
            draw.fill(0,0,width,bar,0xff04050b);
            draw.fill(0,height-bar,width,height,0xff04050b);
            double now=(attackAge+partialTick)/20d;
            double flash=attackCue==SolarBattle.OPEN?SolarFilm.interceptFlash(now):SolarFilm.flash(now);
            if(flash>.02)draw.fill(0,0,width,height,((int)(flash*255)<<24)|0xffebbf);
            return true;
        }
        if(active() && escapePhase())return escapeFrame(draw,partialTick);
        if(!active() || shot.phase()!=FinalePacket.FLIGHT)return false;
        int width=draw.getScaledWindowWidth(),height=draw.getScaledWindowHeight();
        int border=Math.max(7,height/14);
        FinaleWindStreaks.draw(draw,width,height,(age+partialTick)/20d);
        draw.fill(0,0,width,border,0xff030308);
        draw.fill(0,height-border,width,height,0xff030308);
        double t=age/20d;
        double skyFade=1-FlightPath.ease(Math.abs(t-FlightPath.CLOUDS)/.71);
        double exit=FlightPath.ease((t-(FlightPath.END-1.15))/1.14);
        if(exit>.01)draw.fill(0,0,width,height,(int)(exit*255)<<24);
        else if(skyFade>.02)draw.fill(0,0,width,height,((int)(skyFade*250)<<24)|0xdbe6ef);
        return true;
    }

    public static boolean solarBattleActive(){
        return active() && shot.phase()==FinalePacket.BATTLE;
    }

    private static boolean transforming(){
        return active() && shot.phase()==FinalePacket.TRANSFORMATION;
    }

    public static boolean customWeather() { return active(); }

    static boolean atCrater() { return active() && shot.phase()==FinalePacket.AFTERMATH; }

    public static int ambientPhase() {
        return active() && !solarHaloAway()?shot.phase():FinalePacket.STOP;
    }

    public static Shot shot(float delta) {
        if(ArrivalFlight.active())return ArrivalFlight.camera(delta);
        if(!active())return null;
        var player=MinecraftClient.getInstance().player;
        if(shot.phase()==FinalePacket.TRANSFORMATION){
            var camera=FinaleStory.camera((age+delta)/20d);
            return new Shot(world(camera.eye()),world(camera.target()));
        }
        if(shot.phase()==FinalePacket.ESCAPE || shot.phase()==FinalePacket.DIVE)return escapeShot(delta);
        if(shot.phase()==FinalePacket.AFTERMATH)return courtShot(delta);
        if(shot.phase()==FinalePacket.RUN) {
            if(player==null)return null;
            var pos=player.getLerpedPos(delta);
            var target=new Point(pos.x,pos.y+.8,pos.z+2.3);
            return new Shot(target.add(5.9,2.1,-8.7),target);
        }
        if(shot.phase()==FinalePacket.BATTLE){
            if(!solarFilmPlaying() && !TrialCameraCompatibility.battleCamera())return null;
            double now=(attackAge+delta)/20d;
            var stage=attackCue==SolarBattle.OPEN?SolarFilm.intercept(now):attackCue==SolarBattle.SUNFIRE?SolarFilm.camera(now):SolarFilm.BATTLE;
            var framed=new Shot(world(stage.eye()),world(stage.target()));
            return solarFilmPlaying()?framed:TrialCameraClient.battleShot(delta,framed);
        }
        var local=FlightPath.camera((age+delta)/20d,shot.x(),shot.y(),shot.z());
        return new Shot(world(local.eye()),world(local.target()));
    }

    private static double stageCenter(){return ArrivalFlight.active()?ArrivalFlight.lane():shot.center();}
    private static Point world(Point relative){return relative.add(stageCenter(),0,0);}

    private static void render(WorldRenderContext ctx) {
        if(ArrivalFlight.active()){
            if(ctx.matrixStack()==null || ctx.consumers()==null)return;
            if(actorWorld!=ctx.world())resetActors(ctx.world());
            if(carrier==null)carrier=actor("rayquaza",Set.of("mega","finale-ray-carry"));
            double t=ArrivalFlight.time(ctx.tickCounter().getTickDelta(false));
            var forward=ArrivalFlight.direction(t);
            float bank=(float)(-.31*Math.sin(Math.PI*Math.min(1,t/5.55))+.35*FlightPath.ease((t-7.5)/.82));
            renderCarrier(ctx,ArrivalFlight.root(t),EscapeChoreography.yaw(forward),EscapeChoreography.pitch(forward),bank,t,null,0);
            return;
        }
        if(dev.empyrean.trial.client.OriginCosmos.strength(ctx.tickCounter().getTickDelta(false))>0){
            FinaleWeather.stageOrigin(ctx);
            return;
        }
        if(!active()||ctx.matrixStack()==null||ctx.consumers()==null)return;
        double t=(age+ctx.tickCounter().getTickDelta(false))/20d;
        if(escapePhase()){
            renderEscape(ctx,t,ctx.tickCounter().getTickDelta(false));
            return;
        }
        if(shot.phase()==FinalePacket.BATTLE){
            FinaleWeather.stage(ctx,true,FlightPath.END,shot.center(),0,0,0);
            solarFrameDelta=ctx.tickCounter().getTickDelta(false);
            if(solarFilmPlaying())renderSolarModels(ctx,(attackAge+solarFrameDelta)/20d);
            else if(charged){
                prepareSolarModels(ctx);
                var spin=new Quaternionf().rotationYXZ((float)(.35+t*.092),.26f,.07f);
                drawActor(ctx,sunRig,SUN,0,spin,t,3.8,3.8,3.8);
            }
            if(attackCue==SolarBattle.STRIKE)renderVerdictModels(ctx,(attackAge+solarFrameDelta)/20d);
            return;
        }
        if(shot.phase()==FinalePacket.TRANSFORMATION){
            solarFrameDelta=ctx.tickCounter().getTickDelta(false);
            FinaleWeather.stage(ctx,false,t,shot.center(),0,0,0);
            renderTransformation(ctx,t);
            return;
        }
        boolean flying=shot.phase()==FinalePacket.FLIGHT;
        FinaleWeather.stage(ctx,flying,t,shot.center(),shot.x(),shot.y(),shot.z());
        if(!flying)return;
        if(actorWorld!=ctx.world())resetActors(ctx.world());
        if(arceus==null || rayquaza==null){
            arceus=actor("arceus",Set.of("mega","finale-ascension"));
            rayquaza=actor("rayquaza",Set.of("mega","finale-ray"));
        }
        if(t>=FlightPath.REVEAL) {
            float reveal=(float)FlightPath.ease((t-FlightPath.REVEAL)/.94);
            var god=FlightPath.empyrean(t).add(0,-6*(1-reveal),0);
            double settle=FlightPath.ease((t-36)/5.65);
            god=god.mix(new Point(0,SolarBattle.Y,SolarBattle.FOE_Z),settle);
            float yaw=(float)(180+90*settle);
            renderActor(ctx,arceus,god,yaw,0,0,t,2.70f);
        }
        if(t>=39)return;
        var ray=FlightPath.ray(t,shot.x(),shot.y(),shot.z());
        var direction=FlightPath.direction(t,shot.x(),shot.y(),shot.z());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x(),direction.z()));
        float pitch=(float)Math.atan2(direction.y(),Math.hypot(direction.x(),direction.z()));
        pitch=(float)Math.min(.87,pitch*.86);
        float bank=(float)FlightPath.bank(t);
        samplingSeat=t<FlightPath.LAND;
        seat=seatForward=seatNormal=null;
        var reference=new org.joml.Matrix4f(ctx.matrixStack().peek().getPositionMatrix()).invert();
        try { renderActor(ctx,rayquaza,ray,yaw,pitch,bank,t,1.58f); }
        finally { samplingSeat=false; }
        if(seat!=null){
            reference.transformPosition(seat);
            reference.transformPosition(seatForward);
            reference.transformPosition(seatNormal);
        }
        rider(ctx,t);
        trails(ctx,t);
    }

    private static void renderTransformation(WorldRenderContext ctx,double t){
        if(actorWorld!=ctx.world())resetActors(ctx.world());
        if(originRig==null || transformedRig==null){
            originRig=actor("arceus",Set.of("empyrean_trial_boss","origin_light","finale-story-origin"),"Origin Trial");
            transformedRig=actor("arceus",Set.of("mega","finale-story-leap"),"Solar Finale");
        }
        float yaw=FinaleStory.heading(t);
        if(t<FinaleStory.REVEAL){
            torsoSample=null;
            absorptionFocus=null;
            var reference=new Matrix4f(ctx.matrixStack().peek().getPositionMatrix()).invert();
            samplingAbsorption=true;
            try{
                renderActor(ctx,originRig,FinaleStory.originBody(t),yaw,0,0,t,1.75f);
            }finally{
                samplingAbsorption=false;
            }
            if(torsoSample!=null){
                reference.transformPosition(torsoSample);
                var camera=ctx.camera().getPos();
                absorptionFocus=new Point(torsoSample.x+camera.x-shot.center(),
                    torsoSample.y+camera.y,torsoSample.z+camera.z);
            }
        }else{
            absorptionFocus=null;
            renderActor(ctx,transformedRig,FinaleStory.leapBody(t),yaw,FinaleStory.leapPitch(t),0,
                t-FinaleStory.REVEAL,2.70f);
        }
    }

    private static PokemonEntity actor(String species,Set<String> aspects){
        return actor(species,aspects,species.equals("arceus")?"Empyreus":"Mega");
    }

    private static PokemonEntity actor(String species,Set<String> aspects,String form){

        var pokemon=new com.cobblemon.mod.common.pokemon.Pokemon();
        var data=com.cobblemon.mod.common.api.pokemon.PokemonSpecies.getByName(species);
        if(data!=null)pokemon.setSpecies(data);
        var entity=new PokemonEntity(actorWorld,pokemon,com.cobblemon.mod.common.CobblemonEntities.POKEMON);
        pokemon.getSpecies().getForms().stream()
            .filter(candidate->candidate.getName().equalsIgnoreCase(form)).findFirst().ifPresent(pokemon::setForm);
        pokemon.setForcedAspects(aspects);
        entity.setEnablePoseTypeRecalculation(false);
        entity.setPokemonFlying(true);
        entity.getDataTracker().set(PokemonEntity.getASPECTS(),aspects);
        entity.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),PoseType.FLY);
        if(entity.getDelegate() instanceof PokemonClientDelegate delegate)delegate.initialize(entity);
        return entity;
    }

    private static void renderActor(WorldRenderContext ctx,PokemonEntity entity,Point pos,float yaw,float pitch,float bank,double time,float size) {
        drawActor(ctx,entity,pos,yaw,attitude(yaw,pitch,bank),time,size,size,size);
    }

    private static void drawActor(WorldRenderContext ctx,PokemonEntity entity,Point pos,float yaw,Quaternionf rotation,
                                  double time,double sx,double sy,double sz) {
        if(entity==null)return;
        entity.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),entity==originRig?PoseType.HOVER:PoseType.FLY);
        entity.setPokemonFlying(true);
        entity.age=(int)(time*20);
        entity.bodyYaw=entity.prevBodyYaw=entity.headYaw=entity.prevHeadYaw=yaw;
        entity.setYaw(yaw);
        if(!(entity.getDelegate() instanceof PokemonClientDelegate delegate))return;
        delegate.updateAge(entity.age);
        if(!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof PokemonRenderer renderer))return;
        var cam=ctx.camera().getPos();
        var p=world(pos);
        var stack=ctx.matrixStack();
        stack.push();
        try{
            stack.translate(p.x()-cam.x,p.y()-cam.y,p.z()-cam.z);
            stack.multiply(rotation);
            float base=entity.getPokemon().getForm().getBaseScale();
            stack.scale((float)(sx/base),(float)(sy/base),(float)(sz/base));
            renderer.render(entity,yaw,(float)(time*20-entity.age),stack,ctx.consumers(),FULL_LIGHT);
        }finally{ stack.pop(); }
    }

    private static boolean solarFilmPlaying(){
        return attackCue==SolarBattle.SUNFIRE || attackCue==SolarBattle.OPEN;
    }

    public static boolean solarHaloAway(){
        return solarBattleActive() && solarFilmPlaying();
    }

    public static boolean hideEarlySummitBoss(PokemonEntity entity){
        return active() && shot.phase()!=FinalePacket.BATTLE && entity.getAspects().contains("sky-final-boss");
    }

    public static void faceBattleModel(PokemonEntity entity){
        if(!solarBattleActive())return;
        if(entity.getAspects().contains("sky-final-boss")){
            SolarBattle.face(entity,SolarBattle.BOSS_YAW);
            return;
        }
        var player=MinecraftClient.getInstance().player;
        var battle=CobblemonClient.INSTANCE.getBattle();
        if(player==null || battle==null)return;
        for(var side:battle.getSides()){
            for(var actor:side.getActors()){
                if(!actor.getUuid().equals(player.getUuid()))continue;
                var slots=actor.getActivePokemon();
                for(int i=0;i<slots.size();i++){
                    var pokemon=slots.get(i).getBattlePokemon();
                    if(pokemon!=null && pokemon.getUuid().equals(entity.getPokemon().getUuid())){
                        SolarBattle.face(entity,SolarBattle.allyYaw(i));
                        return;
                    }
                }
            }
        }
    }

    private static void prepareSolarModels(WorldRenderContext ctx){
        if(actorWorld!=ctx.world())resetActors(ctx.world());
        if(sunRig==null || earthRig==null || haloRig==null || beamRig==null || spanRig==null || shockRig==null){
            sunRig=actor("arceus",Set.of("mega","solar-film-sun"));
            earthRig=actor("arceus",Set.of("mega","solar-film-earth"));
            haloRig=actor("arceus",Set.of("mega","solar-film-halo"));
            beamRig=actor("arceus",Set.of("mega","solar-film-beam"));
            spanRig=actor("arceus",Set.of("mega","solar-film-span"));
            shockRig=actor("arceus",Set.of("mega","solar-film-shock"));
        }
    }

    private static void renderSolarModels(WorldRenderContext ctx,double t){
        if(t<SolarFilm.ORBIT_START || (attackCue==SolarBattle.OPEN && t>=SolarFilm.RETURN))return;
        prepareSolarModels(ctx);
        if(t<SolarFilm.EARTH_CUT){
            var sunSpin=new Quaternionf().rotationYXZ((float)(.35+t*.092),.26f,.07f);
            drawActor(ctx,sunRig,SolarFilm.SUN,0,sunSpin,t,10.5,10.5,10.5);
            Point opening=SolarFilm.FOCUS;

            Point exit=opening.add(SolarFilm.SUN_SHOT.scale(SolarFilm.BEAM_REACH));
            var aim=beamRotation(opening,exit).rotateZ((float)(t*.45));
            var scale=2.45*FlightPath.ease((t-SolarFilm.ORBIT_START)/.64);
            if(attackCue==SolarBattle.OPEN){
                double snap=FlightPath.ease((t-SolarFilm.FRACTURE)/.12);
                scale*=1-snap;
                if(scale>.01)drawActor(ctx,haloRig,opening,0,aim,t,scale,scale,scale);
                return;
            }
            drawActor(ctx,haloRig,opening,0,aim,t,scale,scale,scale);
            if(t>=SolarFilm.RELEASE)drawBeamRig(ctx,opening,opening.mix(exit,
                FlightPath.ease((t-SolarFilm.RELEASE)/.29)),t,2.8);
        }else if(t<SolarFilm.ORBIT_END){
            var earthSpin=new Quaternionf().rotationYXZ((float)(.55+(t-SolarFilm.EARTH_CUT)*.22),.28f,-.10f);
            drawActor(ctx,earthRig,SolarFilm.EARTH,0,earthSpin,t,8.5,8.5,8.5);

            Point from=SolarFilm.earthRayStart(), into=SolarFilm.EARTH;
            drawBeamRig(ctx,from,from.mix(into,earthReach(t)),t,2.65);
        }else{
            double flight=FlightPath.ease((t-SolarFilm.ORBIT_END)/(SolarFilm.HIT-SolarFilm.ORBIT_END));
            double time=t-SolarFilm.HIT;
            double taper=1-FlightPath.ease((time-.52)/1.42);
            Point sky=SolarFilm.skyRayStart();
            drawBeamRig(ctx,sky,sky.mix(SolarFilm.IMPACT.add(0,-1.2,0),flight),t,3.55*taper);
            for(int i=0;i<3;i++){
                double after=time-i*.16;
                if(after<=0 || after>=1.48)continue;
                double scale=(1+after*8)*(1-FlightPath.ease((after-.75)/.73));
                var spin=new Quaternionf().rotationX((float)(Math.PI/2)).rotateZ((float)(i+after*.5));
                drawActor(ctx,shockRig,SolarFilm.IMPACT.add(0,.3+i*.30,0),0,spin,t,scale,scale,1.8);
            }
        }
    }

    private static final double EARTH_TRAVEL=.80;
    private static double earthReach(double t){
        return Math.min(1,Math.max(0,(t-SolarFilm.EARTH_CUT)/EARTH_TRAVEL));
    }

    private static void drawBeamRig(WorldRenderContext ctx,Point start,Point end,double t,double width){
        double length=start.subtract(end).length();
        if(length<.03 || width<.03)return;

        float fogStart=com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        float fogEnd=com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
        var immediate=ctx.consumers() instanceof net.minecraft.client.render.VertexConsumerProvider.Immediate i?i:null;
        if(immediate!=null)immediate.draw();
        try{
            com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(1e6f);
            com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(2e6f);

            var aim=beamRotation(start,end);
            int pieces=(int)Math.ceil(length/24);
            double piece=length/pieces;
            Point dir=end.subtract(start).norm();

            for(int i=0;i<pieces;i++)
                drawActor(ctx,i==0?beamRig:spanRig,start.add(dir.scale(i*piece)),0,aim,t,width,width,piece*1.12/7);
            if(immediate!=null)immediate.draw();
        }finally{
            com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogStart);
            com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(fogEnd);
        }
    }

    private static Quaternionf beamRotation(Point start,Point end){
        var dir=end.subtract(start).norm();
        return new Quaternionf().rotationTo(0,0,1,(float)dir.x(),(float)dir.y(),(float)dir.z());
    }

    public static boolean replacesPlayer(Entity entity){
        if(ArrivalFlight.active())return entity==MinecraftClient.getInstance().player;
        if(!active() || entity!=MinecraftClient.getInstance().player)return false;
        if(shot.phase()==FinalePacket.ESCAPE || shot.phase()==FinalePacket.DIVE)return true;
        if(captureAge>=0)return true;
        if(shot.phase()==FinalePacket.AFTERMATH && age<DISMOUNT_END*20)return true;
        if(shot.phase()==FinalePacket.AFTERMATH){

            var camera=MinecraftClient.getInstance().gameRenderer.getCamera();
            if(camera.isReady() && camera.getPos().squaredDistanceTo(entity.getEyePos())<2.5*2.5)return true;
        }
        return shot.phase()==FinalePacket.FLIGHT && age<FlightPath.LAND*20;
    }

    public static double playerPoseTime(){return posingPlayer;}

    public static float plantedGrip(){return plantedGrip;}

    public static void captureSeat(com.cobblemon.mod.common.client.render.models.blockbench.PosableModel model,MatrixStack matrices){
        if(samplingAbsorption && torsoSample==null)
            torsoSample=findLocator(model.getLocatorAccess(),matrices,"absorption_core");
        if(samplingSeat && seat==null)locateSeat(model.getLocatorAccess(),matrices);
        if(samplingBody && model.getRelevantPartsByName().containsKey("ray_segment")){
            samplingBody=false;
            sampleBody(model,matrices);
        }
        if(samplingTarget && targetSample==null)targetSample=findLocator(model.getLocatorAccess(),matrices,"ram_target");
        if(samplingSnout && snoutSample==null)snoutSample=findLocator(model.getLocatorAccess(),matrices,"ram_contact");
    }

    private static Vector3f findLocator(com.cobblemon.mod.common.client.render.models.blockbench.LocatorAccess rig,
                                         MatrixStack matrices,String name){
        matrices.push();
        try{
            if(rig.getJoint()!=null)rig.getJoint().transform(matrices);
            var locator=rig.getLocators().get(name);
            if(locator!=null)return locatorPosition(locator,matrices);
            for(var child:rig.getChildren()){
                var position=findLocator(child,matrices,name);
                if(position!=null)return position;
            }
            return null;
        }finally{
            matrices.pop();
        }
    }

    private static boolean locateSeat(com.cobblemon.mod.common.client.render.models.blockbench.LocatorAccess rig,MatrixStack matrices) {
        matrices.push();
        try {
            if(rig.getJoint()!=null)rig.getJoint().transform(matrices);
            var locators=rig.getLocators();
            if(locators.containsKey("finale_grab") && locators.containsKey("finale_grab_forward")
                    && locators.containsKey("finale_grab_normal")) {
                seat=locatorPosition(locators.get("finale_grab"),matrices);
                seatForward=locatorPosition(locators.get("finale_grab_forward"),matrices);
                seatNormal=locatorPosition(locators.get("finale_grab_normal"),matrices);
                return true;
            }
            for(var child:rig.getChildren())if(locateSeat(child,matrices))return true;
            return false;
        } finally { matrices.pop(); }
    }

    private static Vector3f locatorPosition(com.cobblemon.mod.common.client.render.models.blockbench.pose.Bone locator,
                                            MatrixStack matrices){
        matrices.push();
        try {
            locator.transform(matrices);
            return matrices.peek().getPositionMatrix().getTranslation(new Vector3f());
        } finally { matrices.pop(); }
    }

    private static Vector3f relative(WorldRenderContext ctx,Point point){
        var cam=ctx.camera().getPos();
        var at=world(point);
        return new Vector3f((float)(at.x()-cam.x),(float)(at.y()-cam.y),(float)(at.z()-cam.z));
    }

    private static void rider(WorldRenderContext ctx,double t) {
        var player=MinecraftClient.getInstance().player;
        if(player==null || t>=FlightPath.LAND)return;
        float grip=(float)FlightPath.grip(t), release=(float)FlightPath.release(t);
        var fall=relative(ctx,FlightPath.freeFall(t,shot.x(),shot.y(),shot.z()));
        var stack=ctx.matrixStack();
        var rotation=new Quaternionf().rotationX(.18f);
        var shift=relative(ctx,FlightPath.rider(t,shot.x(),shot.y(),shot.z()));
        float attachment=0;
        if(seat!=null) {
            var along=new Vector3f(seatForward).sub(seat).normalize();
            var normal=new Vector3f(seatNormal).sub(seat).normalize();
            var side=new Vector3f(normal).cross(along).normalize();
            normal.set(along).cross(side).normalize();
            var up=new Vector3f(along).mul(.978148f).fma(.207912f,normal);
            var front=new Vector3f(along).mul(.207912f).fma(-.978148f,normal);
            var frame=new org.joml.Matrix3f().setColumn(0,side).setColumn(1,up).setColumn(2,front);
            var hold=new Quaternionf().setFromNormalized(frame);

            var plantedRoot=new Vector3f(seat).fma(-.52f,front).fma(-1.5594f,up);
            shift=fall.lerp(plantedRoot,grip);
            rotation.slerp(hold,grip);
            attachment=grip*(1-release);
        }
        shift.lerp(relative(ctx,FlightPath.landing()),release);
        rotation.slerp(new Quaternionf().rotationY((float)Math.PI),release);
        float body=player.bodyYaw,oldBody=player.prevBodyYaw,head=player.headYaw,oldHead=player.prevHeadYaw;
        stack.push();
        try{
            stack.translate(shift.x,shift.y,shift.z);
            stack.multiply(rotation);
            player.bodyYaw=player.prevBodyYaw=player.headYaw=player.prevHeadYaw=0;
            posingPlayer=t;
            plantedGrip=attachment;
            MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player)
                .render(player,0,(float)(t*20%1),stack,ctx.consumers(),FULL_LIGHT);
        }finally{
            posingPlayer=-1;
            plantedGrip=0;
            player.bodyYaw=body; player.prevBodyYaw=oldBody; player.headYaw=head; player.prevHeadYaw=oldHead;
            stack.pop();
        }
    }

    private static Quaternionf attitude(float yaw,float pitch,float bank){
        double a=Math.toRadians(yaw);
        return new Quaternionf().rotationAxis(bank,(float)-Math.sin(a),0,(float)Math.cos(a))
            .rotateAxis(-pitch,(float)Math.cos(a),0,(float)Math.sin(a));
    }

    private static void trails(WorldRenderContext ctx,double t){
        if(t<.24)return;
        for(int side:SIDES)for(int i=0;i<14;i++){
            double past=Math.max(.05,t-i*.038);
            var here=FlightPath.ray(past,shot.x(),shot.y(),shot.z());
            var along=FlightPath.direction(past,shot.x(),shot.y(),shot.z());
            var perpendicular=along.cross(new Point(0,1,0)).norm();
            var pos=here.add(along.scale(-1.3)).add(perpendicular.scale(side*(1.22+i*.075))).add(0,.65,0);
            double amount=1-i/14d;
            billboard(ctx,pos,.12+.27*amount,.14+.25*amount,SPARK,0xffd268,amount*.8);
        }
    }

    private static void billboard(WorldRenderContext ctx,Point p,double width,double height,Identifier texture,int tint,double opacity){
        var camera=ctx.camera().getPos();
        var facing=new Point(camera.x-shot.center()-p.x(),camera.y-p.y(),camera.z-p.z()).norm();
        Point right=facing.cross(new Point(0,1,0)).norm(), up=right.cross(facing).norm();
        ribbon(ctx,p.subtract(right.scale(width/2)),p.add(right.scale(width/2)),up,height,texture,tint,opacity);
    }

    private static void ribbon(WorldRenderContext ctx,Point a,Point b,Point side,double width,Identifier texture,int tint,double opacity) {
        if(opacity<.015)return;
        var camera=ctx.camera().getPos();
        var off=new Point(shot.center()-camera.x,-camera.y,-camera.z);
        Point plus=side.scale(width/2);
        var buffer=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(texture));
        var matrix=ctx.matrixStack().peek().getPositionMatrix();
        int alpha=(int)(FlightPath.clamp(opacity)*255);
        vertex(buffer,matrix,a.add(plus).add(off),0,0,tint,alpha);
        vertex(buffer,matrix,a.subtract(plus).add(off),0,1,tint,alpha);
        vertex(buffer,matrix,b.subtract(plus).add(off),1,1,tint,alpha);
        vertex(buffer,matrix,b.add(plus).add(off),1,0,tint,alpha);
    }

    private static java.util.function.Consumer<SolarDraw> escapeAfterSky;

    private static void afterSky(java.util.function.Consumer<SolarDraw> step){

        afterSkySteps=escapeAfterSky==null?0:afterSkySteps+1;
        escapeAfterSky=escapeAfterSky==null || afterSkySteps>4?step:escapeAfterSky.andThen(step);
        if(afterSkySteps>4)afterSkySteps=0;
    }
    private static int afterSkySteps;

    private static final Identifier TRAIL=Finale.id("textures/vfx/trail.png");

    private static final dev.empyrean.trial.client.fx.RibbonTrail RAY_HEAD_TRAIL=new dev.empyrean.trial.client.fx.RibbonTrail(40,.5,3.4,.7),
        RAY_TAIL_TRAIL=new dev.empyrean.trial.client.fx.RibbonTrail(40,.65,2.4,.7),
        GOD_TRAIL=new dev.empyrean.trial.client.fx.RibbonTrail(32,.45,4.5,.6);
    private static SolarDraw trailDraw;
    private static int trailTint;
    private static final dev.empyrean.trial.client.fx.RibbonTrail.Sink TRAIL_SINK=(ax,ay,az,bx,by,bz,w,a)->
        trailDraw.axial(new Point(ax,ay,az),new Point(bx,by,bz),w,TRAIL,trailTint,a);

    private static void drawTrails(SolarDraw draw,double t){
        trailDraw=draw;
        trailTint=0x8fe8ff; RAY_HEAD_TRAIL.draw(t,TRAIL_SINK);
        trailTint=0x5fc8ff; RAY_TAIL_TRAIL.draw(t,TRAIL_SINK);
        trailTint=0xffd27a; GOD_TRAIL.draw(t,TRAIL_SINK);
        trailDraw=null;
    }

    private static void clearTrails(){ RAY_HEAD_TRAIL.clear(); RAY_TAIL_TRAIL.clear(); GOD_TRAIL.clear(); }
    private static double lastGodX=Double.NaN,lastGodY,lastGodZ,lastGodT;

    static void drawSolarAfterSky(Matrix4f view,Matrix4f projection,Point camera){
        if(escapeAfterSky!=null){
            var draw=new SolarDraw(camera);
            try{ escapeAfterSky.accept(draw); }finally{ escapeAfterSky=null; }
            draw.flush(view,projection);
            return;
        }
        if(transforming()){
            var draw=new SolarDraw(camera);
            absorptionStreams(draw,(age+solarFrameDelta)/20d);
            renderLeap(draw,(age+solarFrameDelta)/20d);
            draw.flush(view,projection);
            return;
        }
        if(!solarBattleActive())return;
        if(attackCue==0 && !charged && !solarFragments && solarCue!=SolarBattle.MARK
            && solarCue!=SolarBattle.SPLIT && solarCue!=SolarBattle.VICTORY
            && solarCue!=SolarBattle.SHATTER && solarCue!=SolarBattle.OPEN)return;
        var draw=new SolarDraw(camera);
        double t=(attackAge+solarFrameDelta)/20d;
        if(attackCue==SolarBattle.OPEN)renderIntercept(draw,t);
        else if(attackCue==SolarBattle.SUNFIRE)renderSolarFilm(draw,t);
        else {
            renderSolar(draw,(solarAge+solarFrameDelta)/20d);
            if(attackCue!=0)renderSolarStrike(draw,t);
        }
        draw.flush(view,projection);
    }

    static boolean solarOrbit(){
        double t=(attackAge+solarFrameDelta)/20d;
        return solarBattleActive() && solarFilmPlaying() && SolarFilm.inOrbit(t)
            && (attackCue!=SolarBattle.OPEN || t<SolarFilm.RETURN);
    }

    private record SolarQuad(Point a,Point b,Point c,Point d,Identifier texture,int tint,int alpha,float[] uv){
        SolarQuad(Point a,Point b,Point c,Point d,Identifier texture,int tint,int alpha){this(a,b,c,d,texture,tint,alpha,null);}
    }
    private static final class SolarDraw {
        private static final Point UP=new Point(0,1,0);
        private static VertexBuffer mesh;
        private final Point camera;

        private final java.util.Map<Identifier,java.util.List<SolarQuad>> quads=new java.util.LinkedHashMap<>();

        private void add(SolarQuad quad){
            quads.computeIfAbsent(quad.texture(),key->new java.util.ArrayList<>()).add(quad);
        }

        SolarDraw(Point camera){this.camera=camera;}

        void billboard(Point at,double width,double height,Identifier texture,int tint,double alpha){
            Point facing=camera.subtract(at).norm();
            Point right=facing.cross(UP).norm();
            Point up=right.cross(facing).norm();
            ribbon(at.subtract(right.scale(width/2)),at.add(right.scale(width/2)),up,height,texture,tint,alpha);
        }

        void ribbon(Point a,Point b,Point side,double width,Identifier texture,int tint,double alpha){
            if(alpha<.015)return;
            Point offset=side.scale(width/2);
            add(new SolarQuad(a.add(offset),a.subtract(offset),b.subtract(offset),b.add(offset),
                texture,tint,(int)(FlightPath.clamp(alpha)*255)));
        }

        void axial(Point a,Point b,double width,Identifier texture,int tint,double alpha){
            Point side=b.subtract(a).cross(camera.subtract(a.mix(b,.5)));
            if(side.length()<1e-4)return;
            ribbon(a,b,side.norm(),width,texture,tint,alpha);
        }

        void box(Point c,Point x,Point y,Point z,double w,double h,double d,
                 dev.empyrean.trial.client.fx.BlockBox.Skin skin,int tint,double alpha){
            if(alpha<.015)return;
            int a=(int)(FlightPath.clamp(alpha)*255);
            Identifier texture=skin.texture();
            double hx=w/2,hy=h/2,hz=d/2;

            face(c,y,hy,x,hx,z,hz,skin.rect(0),texture,tint,a);
            face(c,y,-hy,x,hx,z,-hz,skin.rect(1),texture,tint,a);
            face(c,x,-hx,z,hz,y,-hy,skin.rect(2),texture,tint,a);
            face(c,z,-hz,x,-hx,y,-hy,skin.rect(3),texture,tint,a);
            face(c,x,hx,z,-hz,y,-hy,skin.rect(4),texture,tint,a);
            face(c,z,hz,x,hx,y,-hy,skin.rect(5),texture,tint,a);
        }

        private void face(Point c,Point n,double hn,Point u,double hu,Point v,double hv,float[] uv,
                          Identifier texture,int tint,int a){

            double fx=c.x()+hn*n.x(),fy=c.y()+hn*n.y(),fz=c.z()+hn*n.z();
            double facing=(camera.x()-fx)*n.x()+(camera.y()-fy)*n.y()+(camera.z()-fz)*n.z();
            if(hn>0 ? facing<=0 : facing>=0)return;
            double ux=u.x()*hu,uy=u.y()*hu,uz=u.z()*hu,vx=v.x()*hv,vy=v.y()*hv,vz=v.z()*hv;
            add(new SolarQuad(new Point(fx-ux-vx,fy-uy-vy,fz-uz-vz),new Point(fx-ux+vx,fy-uy+vy,fz-uz+vz),
                new Point(fx+ux+vx,fy+uy+vy,fz+uz+vz),new Point(fx+ux-vx,fy+uy-vy,fz+uz-vz),texture,tint,a,uv));
        }

        Point camera(){ return camera; }

        void flush(Matrix4f view,Matrix4f projection){
            if(quads.isEmpty())return;
            if(mesh==null)mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            for(var group:quads.entrySet()){
                var texture=group.getKey();
                var vertices=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
                for(var quad:group.getValue()){
                    point(vertices,quad.a(),0,0,quad);
                    point(vertices,quad.b(),0,1,quad);
                    point(vertices,quad.c(),1,1,quad);
                    point(vertices,quad.d(),1,0,quad);
                }
                mesh.bind();
                mesh.upload(vertices.end());
                RenderSystem.setShaderTexture(0,texture);
                boolean additive=texture.equals(TRAIL);
                if(additive)RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA,
                    com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE);
                mesh.draw(view,projection,GameRenderer.getPositionTexColorProgram());
                if(additive)RenderSystem.defaultBlendFunc();
            }
        }

        private void point(BufferBuilder out,Point position,float u,float v,SolarQuad quad){
            int c=quad.tint();
            if(quad.uv()!=null){ u=quad.uv()[0]+(quad.uv()[2]-quad.uv()[0])*u; v=quad.uv()[1]+(quad.uv()[3]-quad.uv()[1])*v; }
            out.vertex((float)(position.x()-camera.x()),(float)(position.y()-camera.y()),(float)(position.z()-camera.z())).texture(u,v)
                .color(c>>16&255,c>>8&255,c&255,quad.alpha());
        }
    }

    private static void renderLeap(SolarDraw draw,double t){
        double l=t-FinaleStory.TAKEOFF;
        if(l<0 || l>=1.6)return;

        Point floor=FinaleStory.ALTAR.add(0,-.02,0);
        for(int i=0;i<3;i++){
            double age=l-i*.09;
            if(age<0)continue;
            double fade=1-FlightPath.ease(age/1.1);

            solarRing(draw,floor.add(0,.06+i*.03,0),1.5+age*(13-3*i),.5-.08*i,i==1?0xffe2a0:0xf0b64e,fade);
        }
    }

    private static final int[][] ABSORB_RAMPS={
        {0xa37740,0xc2974c,0xdab25d,0xfdeba7,0xfff8e0},
        {0x2f6fc0,0x4596e0,0x7fc0f2,0xbfe6ff,0xeefaff},
        {0xc46fbf,0xe59ad6,0xf6c6ea,0xffe6f8,0xffffff},
        {0x55359a,0x7d5cc4,0xa98de0,0xd2c4f5,0xf3eeff},
        {0x2f8f6a,0x4fb889,0x8fdcb4,0xcdf2de,0xf3fff8},
        {0xc2974c,0xe9c977,0xf8e3a3,0xfff2d2,0xffffff}};
    private static void absorptionStreams(SolarDraw draw,double t){
        var heart=absorptionFocus;
        if(heart==null || t>=FinaleStory.REVEAL)return;
        double gathering=FlightPath.ease((t-2.6)/5.5);
        double seal=1-FlightPath.ease((t-FinaleStory.REVEAL+.55)/.55);
        if(gathering*seal<=.01)return;
        var skin=dev.empyrean.trial.client.fx.BlockPortals.TILE;
        for(int i=0;i<24;i++){
            double start=3.6+i*.37;
            if(t<start)continue;
            double angle=i*2.399963+i*.031*t;
            double radius=15+3*(i%5);
            Point source=FinaleStory.ALTAR.add(Math.cos(angle)*radius,4+(i%7)*3.5,Math.sin(angle)*radius);

            Point bend=heart.mix(source,.55).add(3*Math.sin(angle+1.1),4+Math.sin(i),3*Math.cos(angle+1.1));
            double bright=FlightPath.ease((t-start)/1.7)*gathering*seal;
            int[] ramp=ABSORB_RAMPS[i%ABSORB_RAMPS.length];

            int segs=12;
            for(int k=0;k<segs;k++){
                double u0=k/(double)segs,u1=(k+1)/(double)segs,um=(u0+u1)/2;
                Point a=bez(source,bend,heart,u0),b=bez(source,bend,heart,u1);
                Point d=b.subtract(a);
                double len=d.length();
                if(len<1e-3)continue;
                Point x=d.scale(1/len),y=perp(x),z=x.cross(y).norm();
                double w=.3-.12*um;
                draw.box(a.mix(b,.5),x,y,z,len*1.04,w,w,skin,sample(ramp,.8+2.6*um),bright*(.42+.36*um));
            }

            for(int k=0;k<4;k++){
                double u=((t-start)*.42+k*.25+i*.11)%1;
                Point p=bez(source,bend,heart,u);
                Point x=new Point(Math.cos(t*2+k+i),0,Math.sin(t*2+k+i)),y=new Point(0,1,0),z=x.cross(y).norm();
                double s=.5-.22*u;
                draw.box(p,x,y,z,s,s,s,skin,sample(ramp,1.5+2.5*u),bright*Math.min(1,Math.sin(u*Math.PI)*1.6));
            }
        }
    }

    private static Point bez(Point a,Point b,Point c,double u){
        return a.mix(b,u).mix(b.mix(c,u),u);
    }

    private static Point perp(Point x){
        Point up=Math.abs(x.y())>.9?new Point(1,0,0):new Point(0,1,0);
        return up.cross(x).norm();
    }

    private static int sample(int[] ramp,double x){
        x=Math.max(0,Math.min(ramp.length-1,x));
        int i=(int)Math.floor(x);
        if(i>=ramp.length-1)return ramp[ramp.length-1];
        double f=x-i;
        int a=ramp[i],b=ramp[i+1];
        int r=(int)Math.round((a>>16&255)+((b>>16&255)-(a>>16&255))*f);
        int g=(int)Math.round((a>>8&255)+((b>>8&255)-(a>>8&255))*f);
        int bl=(int)Math.round((a&255)+((b&255)-(a&255))*f);
        return r<<16|g<<8|bl;
    }

    private static final String[] VANE={
        "        4",
        "      443",
        "     4432",
        "    44321",
        "   443421",
        "  443421",
        "  43421 1",
        " 43421221",
        " 3343221",
        " 234211",
        " 134  1",
        "  34221",
        "  3421",
        "  431",
        "  41",
        "  3",
        "  2"
    };
    private static final int[] DAWN={0x904629,0xe57c32,0xffbe52,0xffeb98,0xfffce0};
    private static final int[] FROST={0x364b97,0x408ede,0x62dcf4,0xbafcff,0xf7ffff};
    private static final int[] PEARL={0x8b5980,0xdf9091,0xffbf94,0xffedd0,0xffffff};

    private record Barb(double x,int row,int width,int tone){}
    private static final Barb[][] BARBS=bakeVane();

    private static Barb[][] bakeVane(){
        var orders=new Barb[4][];
        for(int order=0;order<4;order++){
            var runs=new java.util.ArrayList<Barb>();
            for(int k=0;k<VANE.length;k++){
                int row=(order&2)==0?k:VANE.length-1-k;
                String line=VANE[row];
                int first=runs.size();
                for(int j=0;j<line.length();){
                    char pixel=line.charAt(j);
                    int start=j++;
                    if(pixel==' ')continue;
                    while(j<line.length() && line.charAt(j)==pixel)j++;
                    runs.add(new Barb((start+j-9)*.5,row,j-start,pixel-'1'));
                }
                if((order&1)!=0)java.util.Collections.reverse(runs.subList(first,runs.size()));
            }
            orders[order]=runs.toArray(Barb[]::new);
        }
        return orders;
    }

    private static double along(Point p,Point axis){
        return p.x()*axis.x()+p.y()*axis.y()+p.z()*axis.z();
    }

    private static void vane(SolarDraw draw,Point c,Point x,Point y,Point normal,double radius,
                             int[] palette,double energy){
        if(radius<.035)return;
        double px=radius/8;
        Point eye=draw.camera().subtract(c);
        int order=(along(eye,x)<0?1:0)|(along(eye,y)>0?2:0);
        for(var b:BARBS[order]){
            double light=1.0-Math.min(1,Math.abs(15-b.row-15*energy)*.35);
            Point p=c.add(x.scale(b.x*px)).add(y.scale((8-b.row)*px));
            draw.box(p,x,y,normal,px*b.width,px,px*(b.tone==3?2.1:1.6),
                dev.empyrean.trial.client.fx.BlockPortals.TILE,sample(palette,b.tone+light),1);
        }
    }

    private static void solarPlume(SolarDraw draw,Point c,double r,int hue,double turn,double energy){
        double yaw=.32+.49*Math.sin(turn), bank=.56*Math.cos(turn*1.6);
        Point up=new Point(0,1,0);
        Point right=new Point(Math.cos(yaw),0,-Math.sin(yaw));
        Point face=new Point(Math.sin(yaw),0,Math.cos(yaw));
        Point x=right.scale(Math.cos(bank)).add(up.scale(Math.sin(bank)));
        Point y=up.scale(Math.cos(bank)).subtract(right.scale(Math.sin(bank)));
        vane(draw,c,x,y,face,r,hue==0x68cbff?FROST:DAWN,energy);
    }

    private static void markSlot(SolarDraw draw,Point at,double pulse){
        var tile=dev.empyrean.trial.client.fx.BlockPortals.TILE;
        Point up=new Point(0,1,0);
        for(int i=0;i<4;i++){
            double a=i*Math.PI/2;
            Point radial=new Point(Math.cos(a),0,Math.sin(a)),side=radial.cross(up);
            for(int step=-2;step<=2;step++){
                int distance=Math.abs(step);
                Point pos=at.add(radial.scale(1.23+.25*pulse+.21*distance)).add(side.scale(.22*step));
                draw.box(pos,radial,up,side,.34,.09,.24,tile,distance==0?0xfffae4:distance==1?0xffc440:0xff7938,1);
            }
        }
    }

    private static void renderSolar(SolarDraw ctx,double t){
        Point altar=new Point(0,SolarBattle.Y+.12,SolarBattle.FOE_Z);
        double clock=age+solarFrameDelta;
        if(solarCue==SolarBattle.VICTORY){
            double alpha=1-FlightPath.ease(t/3.4);
            for(int i=0;i<3;i++)solarRing(ctx,altar,1.4+t*(3+i),.08,0xffe9b8,alpha*.72);
            return;
        }
        if(solarFragments && solarCue!=SolarBattle.SHATTER){
            for(int i=0;i<3;i++){
                double angle=clock*.027+i*2*Math.PI/3;
                var at=altar.add(5.2*Math.cos(angle),4.7+.55*Math.sin(angle*2),5.2*Math.sin(angle));
                solarPlume(ctx,at,1.03,0xffb655,angle,.5+.44*Math.cos(angle*3));
            }
        }
        if(solarTarget==null)return;
        double pulse=.68+.24*Math.sin(t*6);
        if(solarCue==SolarBattle.MARK || solarCue==SolarBattle.SPLIT){
            markSlot(ctx,solarTarget.add(0,.10,0),pulse);
            Point tip=solarTarget.add(0,11,0);
            solarColumn(ctx,solarTarget,tip,.045,0xffce91,.42);
        }
        if(charged){
            for(int j=0;j<9;j++){
                double phase=clock*.011+j*Math.TAU/9;
                Point ember=SUN.add(6*Math.cos(phase),2*Math.sin(2*phase),6*Math.sin(phase));
                ctx.axial(ember,ember.add(-1.4*Math.sin(phase),.68*Math.cos(phase*2),1.4*Math.cos(phase)),
                    .28,TRAIL,0xffca50,pulse);
            }
            for(int side:SIDES){
                Point seal=altar.add(5.4*side,4.1,0);
                solarPlume(ctx,seal,1.52,side<0?0xf8a444:0x68cbff,side*clock*.044,pulse);
            }
        }
        if(solarCue==SolarBattle.SHATTER){
            double alpha=1-FlightPath.ease(t/1.7);
            solarRing(ctx,altar.add(0,3,0),2+t*7,.12,0xcef4ff,alpha*.92);
        }
    }

    private static void renderIntercept(SolarDraw draw,double t){
        boolean court=t>=SolarFilm.RETURN;
        Point center=court || t<SolarFilm.ORBIT_START
            ?new Point(0,SolarBattle.Y+5,SolarBattle.FOE_Z):SolarFilm.FOCUS;
        double dt=t-(court?SolarFilm.RETURN:SolarFilm.FRACTURE);
        if(dt<0){
            double close=FlightPath.ease((t-SolarFilm.ORBIT_START)/1.8);
            for(int s:SIDES){
                Point p=center.add(s*(6-5*close),3*Math.sin(close*Math.PI),0);
                solarPlume(draw,p,1.5+close,s<0?0xf8a444:0x68cbff,s*t,close>0?close:.6);
            }
            return;
        }
        double fade=1-FlightPath.ease((dt-.31)/(court?1.1:.88));
        double scale=court?.42:1;
        if(fade<.025)return;
        Point normal=court?new Point(.31,.14,1).norm():SolarFilm.SUN_SHOT.scale(-1);
        Point x=perp(normal),y=normal.cross(x);
        for(int i=0;i<12;i++){
            double a=i*Math.TAU/12+.12*Math.sin(8*i);
            Point u=x.scale(Math.cos(a)).add(y.scale(Math.sin(a)));
            Point v=y.scale(Math.cos(a)).subtract(x.scale(Math.sin(a)));
            double age=Math.max(0,dt-.055-(i%4)*.023);
            double flight=1-Math.exp(-3.4*age);
            double reach=12+(i*7%9), wind=6+4*Math.sin(i*13);
            double drift=9*Math.cos(3.74*i);
            Point p=splinter(center,u,v,normal,scale,reach,wind,drift,age,flight);
            int[] palette=i%3==0?FROST:i%3==1?DAWN:PEARL;
            double roll=flight*(.85+Math.sin(7*i)*.69)+age*(i%2==0?1:-1);
            Point tip=u.scale(Math.cos(roll)).add(v.scale(Math.sin(roll)));
            Point edge=u.scale(Math.sin(roll)).subtract(v.scale(Math.cos(roll)));
            double flutter=.84*Math.sin(age*6+i);
            Point right=edge.scale(Math.cos(flutter)).add(normal.scale(Math.sin(flutter)));
            vane(draw,p,right,tip,right.cross(tip),scale*(i%2==0?2.45:1.5)*fade,palette,flight);
            Point prev=p;
            for(int k=1;k<=3 && age>0;k++){
                double lag=Math.max(0,age-.043*k);
                Point tail=splinter(center,u,v,normal,scale,reach,wind,drift,lag,1-Math.exp(-3.4*lag));
                draw.axial(tail,prev,(4-k)*.25*scale,TRAIL,palette[4-k],fade*(4-k)*.24);
                if(lag==0)break;
                prev=tail;
            }
        }
    }

    private static Point splinter(Point c,Point u,Point v,Point normal,double scale,double reach,
                                  double wind,double drift,double age,double flight){
        return c.add(u.scale((6.6+reach*flight)*scale)).add(v.scale(wind*flight*flight*scale))
            .add(normal.scale(drift*flight*scale)).add(0,-age*age*6*scale,0);
    }

    private static void renderSolarFilm(SolarDraw draw,double t){
        Point impact=SolarFilm.IMPACT;
        if(t<SolarFilm.ORBIT_START){
            double lock=FlightPath.ease(t/.45);
            solarRing(draw,impact.add(0,.2,0),8-3.5*lock,.24,0xffa049,lock);
            solarRing(draw,impact.add(0,.25,0),3.0,.12,0xffe692,lock*.9);
            solarColumn(draw,impact,impact.add(0,58,0),.14,0xffd299,lock*.8);
            return;
        }
        if(t>=SolarFilm.EARTH_CUT && t<SolarFilm.ORBIT_END){

            Point toward=SolarFilm.earthRayStart().subtract(SolarFilm.EARTH).norm();
            Point surface=SolarFilm.EARTH.add(toward.scale(SolarFilm.EARTH_RADIUS+.6));
            double hit=FlightPath.ease((t-SolarFilm.EARTH_CUT-EARTH_TRAVEL+.04)/.12);
            if(hit>.01){
                double pulse=.85+.15*Math.sin(t*23);
                draw.billboard(surface,9*hit*pulse,9*hit*pulse,SOLAR_DISC,0xffe9b0,.95*hit);
                draw.billboard(surface.add(toward.scale(.4)),4*hit,4*hit,SOLAR_WHITE,0xffffff,.8*hit);
                for(int i=0;i<3;i++){
                    double age=(t*1.6+i/3d)%1;
                    solarRing(draw,surface.add(toward.scale(.3)),2+7*age,.28,i%2==0?0xffcb71:0xfff5d0,hit*(1-age)*.9);
                }
            }
        }
        if(t<SolarFilm.HIT)return;
        double since=t-SolarFilm.HIT;
        draw.billboard(impact.add(0,1,0),8+4*since,8+4*since,SOLAR_DISC,0xffe4a1,
            1-FlightPath.ease(since/.85));
        for(int i=0;i<5;i++){
            double age=since-i*.12;
            if(age<0)continue;
            double fade=1-FlightPath.ease(age/2.08);
            solarRing(draw,impact.add(0,.25+i*.17,0),2+age*(16-i),.34,
                i%2==0?0xffcb71:0xfff5d0,fade*.91);
        }
        double dome=FlightPath.ease(since/1.5);
        for(int i=1;i<=4;i++){
            double a=i*Math.PI/10;
            solarRing(draw,impact.add(0,16*dome*Math.sin(a),0),18*dome*Math.cos(a),.16,
                0xffdeb2,(1-dome)*.57);
        }
        for(int i=0;i<24;i++){
            double a=i*2.399963;
            double speed=3+i%5*.88;
            var pos=impact.add(speed*since*Math.cos(a),.35+(8+i%4)*since-4.2*since*since,
                speed*since*Math.sin(a));
            if(pos.y()>impact.y())draw.billboard(pos,.25,.5,SOLAR_WHITE,0xffc66e,
                1-FlightPath.ease(since/2.3));
        }
    }

    private static void renderSolarStrike(SolarDraw ctx,double t){
        if(attackTarget==null || t>=SolarBattle.VERDICT_RELEASE)return;
        double flare=FlightPath.ease(t/.16);
        ctx.billboard(VERDICT_ORIGIN,4*flare,4*flare,SPARK,0xffe2a0,flare);
        solarRing(ctx,attackTarget.add(0,.25,0),2,.25,0xffb268,flare);
    }

    private static void renderVerdictModels(WorldRenderContext ctx,double t){
        if(attackTarget==null || t<SolarBattle.VERDICT_RELEASE)return;
        double sinceHit=t-SolarBattle.VERDICT_HIT;
        double taper=1-FlightPath.ease((sinceHit-.20)/.68);
        if(taper<=0)return;
        prepareSolarModels(ctx);
        double travel=FlightPath.ease((t-SolarBattle.VERDICT_RELEASE)/(SolarBattle.VERDICT_HIT-SolarBattle.VERDICT_RELEASE));
        drawBeamRig(ctx,VERDICT_ORIGIN,VERDICT_ORIGIN.mix(attackTarget,travel),t,2.1*taper);
        if(sinceHit>0){
            double scale=(.75+sinceHit*5)*taper;
            var spin=new Quaternionf().rotationX((float)(Math.PI/2)).rotateZ((float)(sinceHit*.5));
            drawActor(ctx,shockRig,attackTarget.add(0,.32,0),0,spin,t,scale,scale,1);
        }
    }

    private static void solarColumn(SolarDraw ctx,Point a,Point b,double width,int color,double alpha){
        Point axis=b.subtract(a).norm();
        Point right=axis.cross(Math.abs(axis.x())>.9?new Point(0,1,0):new Point(1,0,0)).norm();
        Point up=right.cross(axis).norm();
        ctx.ribbon(a,b,right,width,SOLAR_WHITE,color,alpha);
        ctx.ribbon(a,b,up,width,SOLAR_WHITE,color,alpha);
    }

    private static void solarRing(SolarDraw ctx,Point at,double radius,double width,int color,double alpha){
        if(alpha<.02)return;
        for(int i=0;i<40;i++){
            double a=i*(Math.PI/20),b=(i+1)*(Math.PI/20);
            var side=new Point(Math.cos((a+b)*.5),0,Math.sin((a+b)*.5));
            ctx.ribbon(at.add(radius*Math.cos(a),0,radius*Math.sin(a)),
                at.add(radius*Math.cos(b),0,radius*Math.sin(b)),side,width,SOLAR_WHITE,color,alpha);
        }
    }

    private static void vertex(VertexConsumer buffer,org.joml.Matrix4f matrix,Point p,float u,float v,int col,int alpha) {
        buffer.vertex(matrix,(float)p.x(),(float)p.y(),(float)p.z()).color(col>>16&255,col>>8&255,col&255,alpha)
            .texture(u,v).overlay(655360).light(FULL_LIGHT).normal(0,0,1);
    }

    private static final double DIVE_STORM=3.2, DIVE_IMPACT=EscapeChoreography.IMPACT, DIVE_END=6;
    private static final double PICKUP=EscapeChoreography.PICKUP;

    private static final double COURT_SHOT=9.0, COURT_BLEND=1.2;

    private static EscapeChoreography.Start chaseEnd;

    private static int phaseCues;
    private static double dialogueSince=-1;
    private static Shot playerView;

    private static boolean escapePhase(){
        return shot!=null && (shot.phase()==FinalePacket.ESCAPE || shot.phase()==FinalePacket.DIVE
            || shot.phase()==FinalePacket.AFTERMATH);
    }

    private static Point anchor(){ return new Point(shot.x(),shot.y(),shot.z()); }

    private static double chaseClock(float delta){ return EscapeClient.clock(delta); }

    private static EscapeChoreography.Pose chasePose(double t,float delta){
        int dir=EscapeClient.maneuver(delta);
        return EscapeChoreography.carrierPose(t,dir,EscapeClient.maneuverTime(delta),
            EscapeClient.earlierManeuver(delta),EscapeClient.earlierTime(delta),EscapeClient.sinceHit(delta));
    }

    private static Shot escapeShot(float delta){
        if(shot.phase()==FinalePacket.DIVE){
            double s=(age+delta)/20d;
            var start=chaseEnd==null?EscapeChoreography.Start.fallback():chaseEnd;
            var dive=start.dive();
            var frame=DiveRam.frame(dive,s);
            return shaken(DiveRam.camera(dive,frame,s),diveShake(s),s,CameraShake.frequency("escape_dive",s));
        }
        double t=chaseClock(delta);
        var ray=chasePose(t,delta);
        Point god=EscapeChoreography.god(t);
        var script=EscapeClient.script;
        double b=EscapeClient.beat(delta);
        var beat=script.at(b);
        Shot chase;
        chaseRoll=0;
        if(beat.kind()==dev.empyrean.trial.finale.EscapeScript.Kind.SNATCH){

            var mount=Climb.mountCamera(b,EscapeChoreography.PICKUP_SPOT,ray.at());
            chase=new Shot(EscapeChoreography.clear(mount.eye(),god),mount.target());
            chaseCamera.reset();
        }else{

            double local=b-beat.start();
            boolean launch=beat.kind()==dev.empyrean.trial.finale.EscapeScript.Kind.LAUNCH && local<LAUNCH_BLEND;
            var moment=new ChaseCamera.Moment(t,EscapeClient.maneuver(delta),EscapeClient.maneuverTime(delta),
                EscapeClient.earlierManeuver(delta),EscapeClient.earlierTime(delta),EscapeClient.sinceHit(delta),
                FlightPath.ease(EscapeClient.slowAmount(delta)));
            var view=chaseCamera.update(moment,script,b,System.nanoTime()*1e-9,
                launch?Climb.mountCamera(b,EscapeChoreography.PICKUP_SPOT,ray.at()):null,
                launch?FlightPath.ease(local/LAUNCH_BLEND):1,body);
            chase=view.shot();
            chaseRoll=view.roll();
        }
        return shaken(chase,EscapeClient.shake(delta),(age+delta)/20d,EscapeClient.shakeFrequency());
    }

    private static final double LAUNCH_BLEND=2.0;

    private static final ChaseCamera chaseCamera=new ChaseCamera();
    private static final ChaseCamera.Body body=new ChaseCamera.Body();
    private static double chaseRoll;

    private static boolean samplingBody;
    private static Point bodyRoot;
    private static ChaseCamera.Basis bodyBasis;

    public static float cameraRoll(){
        return active() && shot.phase()==FinalePacket.ESCAPE ? (float)chaseRoll : 0f;
    }

    private static void sampleBody(com.cobblemon.mod.common.client.render.models.blockbench.PosableModel model,MatrixStack matrices){
        Object part=model.getRootPart();
        if(!(part instanceof net.minecraft.client.model.ModelPart root))return;
        var cam=MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        double ox=cam.x-shot.center(),oy=cam.y,oz=cam.z;
        body.clear();
        var mid=new org.joml.Vector3f();
        var axis=new org.joml.Vector3f();
        Point[] half=new Point[3];
        root.forEachCuboid(matrices,(entry,path,index,cuboid)->{
            var m=entry.getPositionMatrix();
            m.transformPosition((cuboid.minX+cuboid.maxX)/32f,(cuboid.minY+cuboid.maxY)/32f,(cuboid.minZ+cuboid.maxZ)/32f,mid);
            Point centre=new Point(mid.x+ox,mid.y+oy,mid.z+oz).subtract(bodyRoot);
            if(centre.length()>ChaseCamera.FAR)return;
            float[] h={(cuboid.maxX-cuboid.minX)/32f,(cuboid.maxY-cuboid.minY)/32f,(cuboid.maxZ-cuboid.minZ)/32f};
            double size=0;
            for(int k=0;k<3;k++){
                m.transformDirection(k==0?h[0]:0,k==1?h[1]:0,k==2?h[2]:0,axis);
                half[k]=bodyBasis.toLocal(new Point(axis.x,axis.y,axis.z));
                size=Math.max(size,half[k].length());
            }
            if(size<1e-3)return;
            body.add(bodyBasis.toLocal(centre),half[0],half[1],half[2]);
        });
    }

    private static double diveShake(double s){ return CameraShake.sample("escape_dive",s); }

    private static Shot shaken(Shot base,double shake,double time){ return shaken(base,shake,time,6); }

    private static Shot shaken(Shot base,double shake,double time,double freq){
        if(shake<=0)return new Shot(world(base.eye()),world(base.target()));
        Point jitter=new Point(CameraShake.jitter(0,time,freq),
            CameraShake.jitter(1,time,freq),
            CameraShake.jitter(2,time,freq)).scale(.3*shake);
        return new Shot(world(base.eye().add(jitter)),world(base.target().add(jitter.scale(.4))));
    }

    private static Shot courtShot(float delta){
        var client=MinecraftClient.getInstance();
        var player=client.player;
        if(player==null)return null;
        double t=(age+delta)/20d;
        Point crater=anchor();
        var eyePos=player.getCameraPosVec(delta);
        var look=player.getRotationVec(delta);
        Point eye=new Point(eyePos.x-shot.center(),eyePos.y,eyePos.z);
        Shot own=new Shot(eye,eye.add(look.x*8,look.y*8,look.z*8));
        if(captureAge>=0){
            var film=CaptureShot.camera(crater,FinalePacket.captureSeconds(captureAge+delta),own);
            return new Shot(world(film.eye()),world(film.target()));
        }
        boolean talking=dev.empyrean.trial.client.TrialClient.dialogueOpen();
        if(talking){
            if(dialogueSince<0){
                dialogueSince=t;
                playerView=t<COURT_SHOT+COURT_BLEND?courtOpening(crater,t):own;
            }
            double u=FlightPath.ease((t-dialogueSince)/.9);
            Shot framed=EscapeChoreography.dialogueShot(crater);
            Shot mixed=playerView.mix(framed,u);
            return new Shot(world(mixed.eye()),world(mixed.target()));
        }
        if(dialogueSince>=0){

            dialogueSince=-1;
            playerView=EscapeChoreography.dialogueShot(crater);
            returnSince=t;
        }
        if(returnSince>=0){
            double u=FlightPath.ease((t-returnSince)/.8);
            if(u>=1){returnSince=-1;return null;}
            Shot mixed=playerView.mix(own,u);
            return new Shot(world(mixed.eye()),world(mixed.target()));
        }
        if(t>=COURT_SHOT+COURT_BLEND)return null;
        Shot opening=courtOpening(crater,t);
        Shot mixed=opening.mix(own,FlightPath.ease((t-COURT_SHOT)/COURT_BLEND));
        return new Shot(world(mixed.eye()),world(mixed.target()));
    }

    private static double returnSince=-1;

    private static Shot courtOpening(Point crater,double t){
        return EscapeChoreography.courtShot(crater,EscapeChoreography.setdown(crater,Math.min(t,COURT_SHOT)),t);
    }

    private static boolean escapeFrame(DrawContext draw,float delta){
        int width=draw.getScaledWindowWidth(),height=draw.getScaledWindowHeight();
        double t=(age+delta)/20d;
        if(shot.phase()==FinalePacket.AFTERMATH){
            if(captureAge>=0){
                double seconds=FinalePacket.captureSeconds(captureAge+delta);
                double flash=CaptureShot.ramp(seconds,2.23,2.60)*(1-CaptureShot.ramp(seconds,2.81,3.20));
                if(flash>0)draw.fill(0,0,width,height,((int)(255*flash)<<24)|0xfff4cf);
                int strip=(int)(height*.076*(1-CaptureShot.ramp(seconds,7.4,8.12)));
                draw.fill(0,0,width,strip,0xff050509);
                draw.fill(0,height-strip,width,height,0xff050509);
                return true;
            }
            double fade=1-FlightPath.ease(t/1.6);
            boolean bars=t<COURT_SHOT && !dev.empyrean.trial.client.TrialClient.dialogueOpen();
            if(bars){
                int bar=(int)(Math.max(7,height/14)*(1-FlightPath.ease((t-COURT_SHOT+1)/1)));
                draw.fill(0,0,width,bar,0xff030308);
                draw.fill(0,height-bar,width,height,0xff030308);
            }
            if(fade>.01)draw.fill(0,0,width,height,((int)(fade*255)<<24)|0xf4f1ea);
            return fade>.01 || bars;
        }
        int bar=Math.max(7,height/14);
        double clock=chaseClock(delta);
        if(shot.phase()==FinalePacket.ESCAPE){

            double big=Math.max(EscapeClient.slowAmount(delta),EscapeClient.finalCharge(delta)?1:0);
            bar=(int)Math.round(bar*(1+.55*big));
        }
        if(shot.phase()==FinalePacket.ESCAPE && clock>=PICKUP)FinaleWindStreaks.draw(draw,width,height,clock);
        draw.fill(0,0,width,bar,0xff030308);
        draw.fill(0,height-bar,width,height,0xff030308);
        if(shot.phase()==FinalePacket.ESCAPE){
            EscapeClient.drawHud(draw,width,height,delta);
        }else{

            double h=t-DIVE_IMPACT;
            double impact=h<0?Math.max(0,1+h/.06):h<EscapeChoreography.FREEZE?1:Math.max(0,1-(h-EscapeChoreography.FREEZE)/.35);
            double clouds=Math.max(0,1-Math.abs(t-DIVE_STORM)/.55);
            double white=FlightPath.ease((t-(DIVE_END-1.3))/1.1);
            double flash=Math.max(impact*.92,Math.max(clouds*.9,white));
            double f=t-DIVE_IMPACT-EscapeChoreography.FREEZE;
            if(f>0)FinaleWindStreaks.plunge(draw,width,height,t,FlightPath.ease((f-.1)/.7)*(1-white));
            if(flash>.01)draw.fill(0,0,width,height,((int)(flash*255)<<24)|0xf4f1ea);
        }
        return true;
    }

    private static void cue(PokemonEntity entity,String name,int bit){
        if((phaseCues&bit)!=0)return;
        if(play(entity,name))phaseCues|=bit;
    }

    private static boolean play(PokemonEntity entity,String name){
        if(entity==null || !(entity.getDelegate() instanceof PokemonClientDelegate delegate) || delegate.getCurrentModel()==null)return false;
        delegate.addFirstAnimation(Set.of(name));
        if(name.equals("cry") && entity==chaser)dev.empyrean.trial.client.fx.RoarWave.start(entity);
        return true;
    }

    private static void renderEscape(WorldRenderContext ctx,double ignored,float delta){
        if(actorWorld!=ctx.world())resetActors(ctx.world());
        if(carrier==null || chaser==null){
            carrier=actor("rayquaza",Set.of("mega","finale-ray-carry"));
            chaser=actor("arceus",Set.of("mega","empyrean-chase"),"Solar Finale");
            phaseCues=0;
        }
        double t=(age+delta)/20d;
        if(shot.phase()==FinalePacket.AFTERMATH){
            FinaleWeather.stage(ctx,false,t,shot.center(),0,0,0);
            renderAftermath(ctx,t);
            if(captureAge>=0)renderCapture(ctx,FinalePacket.captureSeconds(captureAge+delta));
            return;
        }
        boolean storm=shot.phase()==FinalePacket.DIVE && t>=DIVE_STORM;
        if(storm)FinaleWeather.stage(ctx,false,t,shot.center(),0,0,0);
        else FinaleWeather.stage(ctx,true,FlightPath.END,shot.center(),0,0,0);
        if(shot.phase()==FinalePacket.DIVE){
            renderDive(ctx,t);
            return;
        }

        double clock=chaseClock(delta);
        for(var name:EscapeClient.takeRayCues())play(carrier,name);
        for(var name:EscapeClient.takeGodCues())play(chaser,name);
        var pose=chasePose(clock,delta);
        Point god=EscapeChoreography.god(clock);
        Point chest=EscapeChoreography.chest(god);
        var f=pose.forward();
        double weight=EscapeClient.maneuver(delta)==EscapeClient.LEFT?.6:1;
        double radius=clock<PICKUP?0:EscapeChoreography.radius(clock-PICKUP);

        Point head=pose.at().add(f.norm().scale(HEAD_AHEAD));

        samplingBody=true;
        bodyRoot=pose.at();
        bodyBasis=ChaseCamera.basis(pose);
        try{
            renderCarrier(ctx,pose.at(),EscapeChoreography.yaw(f),EscapeChoreography.pitch(f),(float)pose.bank(),clock,
                chest.subtract(head).norm().scale(weight),radius);
        }finally{ samplingBody=false; }
        chaseEnd=new EscapeChoreography.Start(pose.at(),f,god);

        {
            double dodge=EscapeClient.maneuver(delta)>=0?Math.sin(Math.PI*FlightPath.clamp(EscapeClient.maneuverTime(delta)/1.1)):0;
            double rush=Math.max(dodge,EscapeClient.burst(delta));
            Point fn=f.norm();
            RAY_HEAD_TRAIL.push(head.x(),head.y(),head.z(),clock,rush);
            Point tail=pose.at().subtract(fn.scale(26));
            RAY_TAIL_TRAIL.push(tail.x(),tail.y(),tail.z(),clock,rush*.8);

            Point godChest=god.add(0,EscapeChoreography.CHEST,0);
            double speed=0;
            if(!Double.isNaN(lastGodX) && clock>lastGodT)
                speed=Math.sqrt(Math.pow(godChest.x()-lastGodX,2)+Math.pow(godChest.y()-lastGodY,2)+Math.pow(godChest.z()-lastGodZ,2))/(clock-lastGodT);
            lastGodX=godChest.x(); lastGodY=godChest.y(); lastGodZ=godChest.z(); lastGodT=clock;
            GOD_TRAIL.push(godChest.x(),godChest.y(),godChest.z(),clock,FlightPath.clamp((speed-9)/12));
            afterSky(draw->drawTrails(draw,clock));
        }
        Point toRay=pose.at().subtract(chest);
        float godYaw=EscapeChoreography.yaw(toRay);
        float godPitch=(float)(.22*Math.atan2(toRay.y(),Math.hypot(toRay.x(),toRay.z())));
        drawActor(ctx,chaser,god,godYaw,attitude(godYaw,godPitch,0),clock,2.7,2.7,2.7);
        renderBeams(ctx,clock,delta,pose,god);
        renderBreaks(ctx,clock,god,toRay);
    }

    private static void renderBreaks(WorldRenderContext ctx,double t,Point god,Point toRay){
        var breaks=EscapeClient.breaks();
        if(breaks.isEmpty())return;
        prepareSolarModels(ctx);
        Point back=EscapeChoreography.flat(toRay).scale(-1);
        Point side=back.cross(EscapeChoreography.UPWARD).norm();
        int n=0;
        for(double at:breaks){
            double a=t-at;
            n++;
            if(a<0 || a>=4)continue;
            double s=n%2==0?1:-1;
            Point origin=god.add(0,EscapeChoreography.CHEST+5,0).add(back.scale(5)).add(side.scale(3*s));

            Point at2=origin.add(back.scale(4*a)).add(side.scale(2.5*s*a)).add(0,2*a-3.2*a*a,0);
            double fade=1-FlightPath.ease((a-2.6)/1.4);
            var spin=new Quaternionf().rotationY((float)(a*.9*s)).rotateX((float)(1.2+a*1.7));
            double scale=(2.6-.5*a)*fade;
            if(scale>.05)drawActor(ctx,shockRig,at2,0,spin,t,scale,scale,.8);

            for(int i=0;i<7;i++){
                double ang=i*.9+n*1.7;
                Point dir=back.scale(Math.cos(ang)).add(side.scale(Math.sin(ang))).add(0,.6+.3*Math.sin(i*2.3),0).norm();
                Point chip=origin.add(dir.scale(7*FlightPath.ease(a/1.2))).add(0,-2.4*a*a,0);
                double alpha=(1-FlightPath.ease(a/2.2))*.9;
                if(alpha>.03)billboard(ctx,chip,.5+.3*(i%3),.5+.3*(i%3),SPARK,0xffd268,alpha);
            }
        }
    }

    private static Point diveCorrection=new Point(0,0,0);
    private static boolean samplingTarget,samplingSnout;
    private static Vector3f targetSample,snoutSample;
    private static double lastDive=-1;
    private static boolean diveBurst;

    private static final float BEND_SIGN=1, SWAY_SIGN=1;
    private static double[] rigBend,rigSway;

    private static void renderDive(WorldRenderContext ctx,double t){
        var start=(chaseEnd==null?EscapeChoreography.Start.fallback():chaseEnd).dive();
        if(t<lastDive || lastDive<0){ diveCorrection=new Point(0,0,0); diveBurst=false; }
        lastDive=t;
        var frame=DiveRam.frame(start,t);
        if(t>=1.25)cue(carrier,"ram",1);
        if(t>=DIVE_IMPACT)cue(chaser,"escape_rammed",2);
        if(t>=DIVE_IMPACT+1.1)cue(chaser,"escape_plunge",4);
        var reference=new Matrix4f(ctx.matrixStack().peek().getPositionMatrix()).invert();
        var cam=ctx.camera().getPos();

        samplingTarget=true;
        targetSample=null;
        try{ drawActor(ctx,chaser,frame.godFeet(),0,basisRotation(frame.god()),t,2.7,2.7,2.7); }
        finally{ samplingTarget=false; }
        Point target=stagePoint(reference,targetSample,cam);

        double weight=FlightPath.ease((t-DiveRam.HANG)/(DiveRam.IMPACT-DiveRam.HANG));
        Point root=frame.ray().add(diveCorrection.scale(weight));
        var basis=frame.rayBasis();
        samplingSeat=samplingSnout=true;
        seat=seatForward=seatNormal=null;
        snoutSample=null;
        rigBasis(basis,frame.look(),frame.bend(),frame.sway());
        try{ drawActor(ctx,carrier,root,0,basisRotation(basis),t,1.58*frame.sx(),1.58*frame.sy(),1.58*frame.sz()); }
        finally{ samplingSeat=samplingSnout=false; rigPending=false; rigBend=rigSway=null; }
        if(seat!=null){
            reference.transformPosition(seat);
            reference.transformPosition(seatForward);
            reference.transformPosition(seatNormal);
        }
        carriedRider(ctx,t);
        Point snout=stagePoint(reference,snoutSample,cam);

        if(target!=null && snout!=null && t>=DiveRam.HANG){
            Point planned=root.add(basis.model(DiveRam.SNOUT,DiveRam.RAY_SIZE,frame.sx(),frame.sy(),frame.sz()));
            Point plannedTarget=frame.contact()!=null?frame.contact():target;
            Point error=target.subtract(plannedTarget).subtract(snout.subtract(planned)).subtract(diveCorrection);
            Point next=diveCorrection.add(error.scale(.6));
            diveCorrection=next.length()>4?next.scale(4/next.length()):next;
        }

        if(frame.flash()>0 && t>=DIVE_IMPACT && t<DIVE_IMPACT+1.6){

            double after=t-DIVE_IMPACT;
            prepareSolarModels(ctx);
            Point at=frame.contact();
            var f=basis.forward();
            for(int i=0;i<4;i++){
                double a=after-DiveRam.FREEZE-i*.08;
                if(a<=0)continue;
                double scale=(1.5+a*12)*(1-FlightPath.ease((a-.55)/.8));
                var spin=beamRotation(at,at.add(f)).rotateZ((float)(i+a*.8));
                drawActor(ctx,shockRig,at.subtract(f.scale(i*.6)),0,spin,t,scale,scale,1.4);
            }
            billboard(ctx,at,4+14*frame.flash(),4+14*frame.flash(),SPARK,0xfff1c9,frame.flash());
            if(!diveBurst && at!=null){

                diveBurst=true;
                Point w=world(at);
                dev.empyrean.trial.client.fx.ImpactBursts.impact(new net.minecraft.util.math.Vec3d(w.x(),w.y(),w.z()),
                    dev.empyrean.trial.client.fx.ImpactBursts.Palette.SKY,dev.empyrean.trial.client.fx.ImpactBursts.Size.HEAVY);
            }
        }
        if(frame.wake()>0)cloudWake(ctx,frame,root,t);
        if(frame.fall()>0){ var falling=frame; afterSky(draw->plungeSpeed(draw,falling,t)); }

        double strike=t>=DiveRam.HANG && t<DIVE_IMPACT+.3?Math.sin(Math.PI*FlightPath.clamp((t-DiveRam.HANG)/(DIVE_IMPACT+.3-DiveRam.HANG))):0;
        double plunge=FlightPath.ease((frame.fall()-.05)/.6);
        double rush=Math.max(strike,plunge*.8);
        if(snout!=null)RAY_HEAD_TRAIL.push(snout.x(),snout.y(),snout.z(),t,rush);
        Point tail=root.subtract(basis.forward().scale(26));
        RAY_TAIL_TRAIL.push(tail.x(),tail.y(),tail.z(),t,rush*.8);
        if(target!=null)GOD_TRAIL.push(target.x(),target.y(),target.z(),t,plunge*.7);
        afterSky(draw->drawTrails(draw,t));
    }

    private static void plungeSpeed(SolarDraw draw,DiveRam.Frame frame,double t){
        double f=frame.fall();
        double power=FlightPath.ease((f-.05)/.6);
        if(power<.01)return;
        Point up=new Point(0,1,0);
        Point chest=frame.contact();
        Point nose=chest.add(0,-11,0);

        double[][] cone={{0,5,2.4,.62},{4.5,9.5,3,.5},{10,13.5,3.4,.38},{17,16.5,3.6,.22}};
        int around=26;
        for(int k=0;k<cone.length;k++){
            double h=cone[k][0],r=cone[k][1]*(1+.04*Math.sin(t*23+k)),w=cone[k][2],a=cone[k][3]*power;
            double dr=k+1<cone.length?cone[k+1][1]-cone[k][1]:3, dh=k+1<cone.length?cone[k+1][0]-cone[k][0]:6;
            double spin=t*(.9+.3*k)*(k%2==0?1:-1);
            for(int i=0;i<around;i++){
                double a0=spin+i*2*Math.PI/around, a1=a0+2*Math.PI/around*1.7;
                Point p0=nose.add(r*Math.cos(a0),h,r*Math.sin(a0)), p1=nose.add(r*Math.cos(a1),h,r*Math.sin(a1));
                Point radial=new Point(Math.cos(a0),0,Math.sin(a0));
                Point slope=radial.scale(dr).add(up.scale(dh)).norm();
                double flick=.7+.3*Math.sin(t*31+i*2.3+k);
                draw.ribbon(p0,p1,slope,w,VAPOR,0xf2f6ff,a*flick);
            }
        }

        for(int n=0;n<3;n++){
            double age=(t*2.4+n/3d)%1;
            double h=age*34, r=5+age*16, alpha=.7*power*Math.sin(age*Math.PI);
            for(int i=0;i<around;i++){
                double a0=i*2*Math.PI/around+n, a1=a0+2*Math.PI/around*1.6;
                Point p0=nose.add(r*Math.cos(a0),h,r*Math.sin(a0)), p1=nose.add(r*Math.cos(a1),h,r*Math.sin(a1));
                draw.ribbon(p0,p1,up,1.3+1.5*age,VAPOR,0xffffff,alpha);
            }
        }

        double rush=60+30*f;
        for(int i=0;i<30;i++){
            double cycle=95;
            double y=((t*rush*(.8+.4*noise(i,20))+noise(i,21)*cycle)%cycle)-50;
            double a=noise(i,22)*2*Math.PI, r=11+24*noise(i,23);
            Point p=chest.add(r*Math.cos(a),y,r*Math.sin(a));
            double len=13+12*noise(i,24), wid=2.5+3.5*noise(i,25);
            double fade=Math.min(1,Math.min((y+50)/14,(45-y)/14));
            draw.axial(p,p.add(0,len,0),wid,CLOUD_PUFF,0xe9edf3,.42*power*Math.max(0,fade));
        }

        for(int i=0;i<26;i++){
            double cycle=70;
            double y=((t*rush*1.5*(.8+.4*noise(i,30))+noise(i,31)*cycle)%cycle)-36;
            double a=noise(i,32)*2*Math.PI, r=6+9*noise(i,33);
            Point p=chest.add(r*Math.cos(a),y,r*Math.sin(a));
            double fade=Math.min(1,Math.min((y+36)/8,(34-y)/8));
            int tint=i%5==0?0xffd27a:0xc9ced8;
            draw.axial(p,p.add(0,2.5+2*noise(i,34),0),.35+.3*noise(i,35),STREAK,tint,.85*power*Math.max(0,fade));
        }

        Point eye=draw.camera();
        Point view=chest.subtract(eye).norm();
        for(int i=0;i<70;i++){
            double cycle=80;
            double y=((t*rush*1.9*(.75+.5*noise(i,40))+noise(i,41)*cycle)%cycle)-40;
            double a=noise(i,42)*2*Math.PI, r=4+18*noise(i,43);
            double ahead=6+30*noise(i,44);
            Point p=eye.add(view.scale(ahead)).add(r*Math.cos(a),y,r*Math.sin(a));
            double fade=Math.min(1,Math.min((y+40)/10,(40-y)/10));
            draw.axial(p,p.add(0,7+12*noise(i,45),0),.07+.12*noise(i,46),STREAK,0xf4f8ff,.8*power*Math.max(0,fade));
        }
    }

    private static Quaternionf basisRotation(DiveRam.Basis b){
        Point f=b.forward(),u=b.up(),x=u.cross(f);
        var m=new org.joml.Matrix3f(
            (float)x.x(),(float)x.y(),(float)x.z(),
            (float)u.x(),(float)u.y(),(float)u.z(),
            (float)f.x(),(float)f.y(),(float)f.z());
        return new Quaternionf().setFromNormalized(m);
    }

    private static Point stagePoint(Matrix4f reference,Vector3f sample,net.minecraft.util.math.Vec3d cam){
        if(sample==null)return null;
        var v=new Vector3f(sample);
        reference.transformPosition(v);
        return new Point(v.x+cam.x-shot.center(),v.y+cam.y,v.z+cam.z);
    }

    private static void cloudWake(WorldRenderContext ctx,DiveRam.Frame frame,Point root,double t){
        var dir=frame.rayBasis().forward();
        Point head=frame.contact();
        for(int i=0;i<26;i++){
            double age=(i*.11+t*.9)%2.6;

            double f=Math.max(0,frame.fall()-age);
            double dropNow=9*frame.fall()*frame.fall()+14*frame.fall(), dropThen=9*f*f+14*f;
            Point at=head.add(0,dropNow-dropThen,0).subtract(dir.scale(2+3*age));
            double spread=1.5+age*3.2;
            at=at.add(spread*Math.sin(i*2.39),spread*.3*Math.sin(i*1.7),spread*Math.cos(i*2.39));
            double alpha=frame.wake()*(1-age/2.6)*.55;
            double size=3+age*5.5;
            billboard(ctx,at,size,size,SPARK,0xf4f1ea,alpha);
        }
    }

    private static void rigBasis(DiveRam.Basis basis,Point look,double[] bend,double[] sway){
        rigLookYaw=rigLookPitch=0;
        lookYawSmooth=lookPitchSmooth=0;
        Point f=basis.forward(),u=basis.up(),r=basis.side();
        if(look!=null && look.length()>1e-3){
            Point d=look.norm();
            double fx=d.x()*f.x()+d.y()*f.y()+d.z()*f.z();
            double rx=d.x()*r.x()+d.y()*r.y()+d.z()*r.z();
            double ux=d.x()*u.x()+d.y()*u.y()+d.z()*u.z();
            rigLookYaw=(float)Math.clamp(Math.atan2(-rx,Math.max(fx,.05)),-1.0,1.0);
            rigLookPitch=(float)Math.clamp(Math.atan2(ux,Math.hypot(fx,rx)),-.6,.6);
        }
        rigCurveSmooth=0;
        rigCurve=0;
        rigBend=bend;
        rigSway=sway;
        rigPending=true;
    }

    private static void renderCarrier(WorldRenderContext ctx,Point ray,float yaw,float pitch,float bank,double t,
                                      Point look,double orbit){
        samplingSeat=true;
        seat=seatForward=seatNormal=null;
        rig(yaw,pitch,bank,look,orbit);
        var reference=new Matrix4f(ctx.matrixStack().peek().getPositionMatrix()).invert();
        try{ renderActor(ctx,carrier,ray,yaw,pitch,bank,t,1.58f); }
        finally{ samplingSeat=false; rigPending=false; }
        if(seat!=null){
            reference.transformPosition(seat);
            reference.transformPosition(seatForward);
            reference.transformPosition(seatNormal);
        }
        carriedRider(ctx,t);
    }

    private static final String[] RAY_SPINE={"ray_segment","ray_segment2","ray_segment3","ray_segment4","ray_segment5",
        "ray_segment6","ray_segment7","ray_segment8","ray_segment9","ray_segment10","ray_segment11","ray_segment12",
        "ray_segment13","ray_tip"};

    private static final double JOINT=1.68;

    private static final float LOOK_SIGN=sign("empyrean.lookSign",-1), LIFT_SIGN=sign("empyrean.liftSign",-1),
        CURVE_SIGN=sign("empyrean.curveSign",-1);

    private static final double LOOK_REACH=sign("empyrean.lookReach",2.1f), LIFT_REACH=.85;

    private static final double HEAD_AHEAD=11.4;
    private static boolean rigPending;
    private static float rigLookYaw,rigLookPitch,rigCurve;
    private static double rigCurveSmooth,lookYawSmooth,lookPitchSmooth;

    private static float sign(String name,float fallback){
        String v=System.getProperty(name);
        return v==null?fallback:Float.parseFloat(v);
    }

    private static void rig(float yaw,float pitch,float bank,Point look,double orbit){
        double curve=0,lookYaw=0,lookPitch=0;
        double a=Math.toRadians(yaw);
        Point f=new Point(-Math.sin(a)*Math.cos(pitch),Math.sin(pitch),Math.cos(a)*Math.cos(pitch)).norm();
        Point right=f.cross(new Point(0,1,0)).norm();
        Point up=right.cross(f).norm();
        Point r2=right.scale(Math.cos(bank)).subtract(up.scale(Math.sin(bank)));
        Point u2=up.scale(Math.cos(bank)).add(right.scale(Math.sin(bank)));
        if(look!=null && look.length()>1e-3){
            Point d=look.norm();
            double fx=d.x()*f.x()+d.y()*f.y()+d.z()*f.z();
            double rx=d.x()*r2.x()+d.y()*r2.y()+d.z()*r2.z();
            double ux=d.x()*u2.x()+d.y()*u2.y()+d.z()*u2.z();
            double weight=Math.min(1,look.length());
            lookYaw=Math.clamp(Math.atan2(-rx,fx),-LOOK_REACH,LOOK_REACH)*weight;
            lookPitch=Math.clamp(Math.atan2(ux,Math.hypot(fx,rx)),-LIFT_REACH,LIFT_REACH)*weight;
            if(orbit>0)curve=JOINT/orbit*Math.signum(-rx);
        }

        rigCurveSmooth+=(curve-rigCurveSmooth)*.15;
        lookYawSmooth+=(lookYaw-lookYawSmooth)*.2;
        lookPitchSmooth+=(lookPitch-lookPitchSmooth)*.2;
        rigCurve=(float)rigCurveSmooth;
        rigLookYaw=(float)lookYawSmooth;
        rigLookPitch=(float)lookPitchSmooth;
        rigPending=true;
    }

    private static final boolean HEAD_LOOK=Boolean.getBoolean("empyrean.headLook");

    private static final String[] ARRIVAL_RIBBONS={"ray_ribbon_top_left","ray_ribbon_top_right",
        "ray_ribbon_bottom_left","ray_ribbon_bottom_right"};

    public static void adjustRig(com.cobblemon.mod.common.client.render.models.blockbench.PosableModel model){
        if(!rigPending)return;
        rigPending=false;
        var parts=model.getRelevantPartsByName();
        if(!parts.containsKey("ray_head"))return;
        if(ArrivalFlight.active()){

            float spread=(float)(.65*FlightPath.ease((ArrivalFlight.time(
                MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false))-2.1)/1.85));
            for(var name:ARRIVAL_RIBBONS){
                var part=parts.get(name);
                if(part!=null)part.yaw+=Math.signum(part.pivotX)*spread;
            }
        }
        for(int i=0;i<RAY_SPINE.length;i++){
            var part=parts.get(RAY_SPINE[i]);
            if(part==null)continue;
            part.yaw+=CURVE_SIGN*rigCurve*(i<3?.5f:1f);
            if(rigBend!=null && i<rigBend.length)part.pitch+=BEND_SIGN*(float)rigBend[i];
            if(rigSway!=null && i<rigSway.length)part.yaw+=SWAY_SIGN*(float)rigSway[i];
        }

        if(!HEAD_LOOK)return;

        String[] chain={"ray_neck","ray_neck2","ray_head"};
        float[] yawShare={.3f,.36f,.34f}, liftShare={.2f,.35f,.45f};
        for(int i=0;i<chain.length;i++){
            var part=parts.get(chain[i]);
            if(part==null)continue;
            part.yaw+=LOOK_SIGN*rigLookYaw*yawShare[i];
            part.pitch+=LIFT_SIGN*rigLookPitch*liftShare[i];
        }
    }

    private record SeatFrame(Vector3f root,Quaternionf hold,Vector3f up,Vector3f front){}

    private static SeatFrame seatFrame(){
        if(seat==null)return null;
        var along=new Vector3f(seatForward).sub(seat).normalize();
        var normal=new Vector3f(seatNormal).sub(seat).normalize();
        var side=new Vector3f(normal).cross(along).normalize();
        normal.set(along).cross(side).normalize();
        var up=new Vector3f(along).mul(.978148f).fma(.207912f,normal);
        var front=new Vector3f(along).mul(.207912f).fma(-.978148f,normal);
        var frame=new org.joml.Matrix3f().setColumn(0,side).setColumn(1,up).setColumn(2,front);

        return new SeatFrame(new Vector3f(seat).fma(-.52f,front).fma(-1.5594f,up),
            new Quaternionf().setFromNormalized(frame),up,front);
    }

    private static Climb.Seat stageSeat(WorldRenderContext ctx){
        if(seat==null)return null;
        Point at=stage(ctx,seat);
        return new Climb.Seat(at,stage(ctx,seatForward).subtract(at),stage(ctx,seatNormal).subtract(at));
    }

    private static Point stage(WorldRenderContext ctx,Vector3f relative){
        var cam=ctx.camera().getPos();
        return new Point(relative.x+cam.x-stageCenter(),relative.y+cam.y,relative.z+cam.z);
    }

    private static boolean grabCued;

    private static void carriedRider(WorldRenderContext ctx,double t){
        var player=MinecraftClient.getInstance().player;
        if(player==null)return;
        if(ArrivalFlight.active()){
            var sampled=stageSeat(ctx);
            if(sampled!=null)drawClimber(ctx,Climb.dismount(ArrivalFlight.dismount(t),ArrivalFlight.FEET,sampled,Climb.setdownHeading()),t);
            return;
        }
        var frame=seatFrame();
        if(shot.phase()==FinalePacket.DIVE || t>=Climb.LIFT){
            if(frame!=null)drawRider(ctx,frame.root(),frame.hold(),FlightPath.CLOUDS,1,t);
            return;
        }
        var s=stageSeat(ctx);
        if(s==null)return;
        if(t<Climb.GRAB-.05)grabCued=false;
        else if(t>=Climb.GRAB && !grabCued){
            grabCued=true;
            EscapeAudio.play(EscapeAudio.GRAB,.9f,.8f);
        }
        drawClimber(ctx,Climb.mount(t,EscapeChoreography.PICKUP_SPOT,s),t);
    }

    private static void drawClimber(WorldRenderContext ctx,Climb.Pose pose,double t){
        Point side=pose.side(),up=pose.up(),front=pose.front();
        var frame=new org.joml.Matrix3f().setColumn(0,(float)side.x(),(float)side.y(),(float)side.z())
            .setColumn(1,(float)up.x(),(float)up.y(),(float)up.z()).setColumn(2,(float)front.x(),(float)front.y(),(float)front.z());
        climbLimbs=pose.limbs();
        climbRide=(float)pose.ride();
        try{ drawRider(ctx,relative(ctx,pose.root()),new Quaternionf().setFromNormalized(frame),FlightPath.CLOUDS,(float)pose.planted(),t); }
        finally{ climbLimbs=null; climbRide=1; }
    }

    private static Climb.Limbs climbLimbs;
    private static float climbRide=1;

    public static Climb.Limbs climbLimbs(){return climbLimbs;}

    public static float climbRide(){return climbRide;}

    private static void drawRider(WorldRenderContext ctx,Vector3f shift,Quaternionf rotation,double poseTime,float planted,double t){
        var player=MinecraftClient.getInstance().player;
        if(player==null)return;
        var stack=ctx.matrixStack();
        float body=player.bodyYaw,oldBody=player.prevBodyYaw,head=player.headYaw,oldHead=player.prevHeadYaw;
        stack.push();
        try{
            stack.translate(shift.x,shift.y,shift.z);
            stack.multiply(rotation);
            player.bodyYaw=player.prevBodyYaw=player.headYaw=player.prevHeadYaw=0;
            posingPlayer=poseTime;
            plantedGrip=planted;
            MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player)
                .render(player,0,(float)(t*20%1),stack,ctx.consumers(),FULL_LIGHT);
        }finally{
            posingPlayer=-1;
            plantedGrip=0;
            player.bodyYaw=body; player.prevBodyYaw=oldBody; player.headYaw=head; player.prevHeadYaw=oldHead;
            stack.pop();
        }
    }

    private static final double DISMOUNT_END=Climb.D_END;
    private static boolean landCued,releaseCued;
    private static Climb.Seat lastSeat;

    private static void dismountRider(WorldRenderContext ctx,double t,float delta){
        var player=MinecraftClient.getInstance().player;
        if(player==null || t>=DISMOUNT_END)return;
        var s=stageSeat(ctx);
        if(s!=null)lastSeat=s;
        else s=lastSeat;
        if(s==null)return;
        if(t<Climb.D_RELEASE){ landCued=releaseCued=false; }
        else if(!releaseCued){ releaseCued=true; EscapeAudio.play(EscapeAudio.GRAB,.6f,1.1f); }
        if(t>=Climb.D_LAND && !landCued){
            landCued=true;
            EscapeAudio.play(EscapeAudio.LAND,.8f,.9f);
        }
        var feet=player.getLerpedPos(delta);
        Point ground=new Point(feet.x-shot.center(),feet.y,feet.z);
        double yaw=Math.toRadians(player.getBodyYaw());
        Point facing=new Point(-Math.sin(yaw),0,Math.cos(yaw));
        drawClimber(ctx,Climb.dismount(t,ground,s,facing),t);
    }

    private static void renderBeams(WorldRenderContext ctx,double t,float delta,EscapeChoreography.Pose ray,Point god){
        if(t<PICKUP)return;
        Point aim=EscapeChoreography.flat(ray.at().subtract(EscapeChoreography.chest(god)));
        Point from=god.add(0,EscapeChoreography.MUZZLE,0).add(aim.scale(6));
        Point body=ray.at().add(ray.forward().scale(3)).add(0,.8,0);
        double charge=EscapeClient.charge(delta);
        boolean big=EscapeClient.finalCharge(delta);
        if(charge>0){
            double k=big?2.3:1;
            double pulse=1+.08*Math.sin(t*9)*charge;
            billboard(ctx,from,(1.4+5.5*charge)*k*pulse,(1.4+5.5*charge)*k*pulse,SPARK,0xffe2a0,.35+.6*charge);
            prepareSolarModels(ctx);
            var spin=beamRotation(from,body).rotateZ((float)(t*2.4));
            double ring=(.6+1.8*charge)*k;
            drawActor(ctx,shockRig,from.mix(body,.03),0,spin,t,ring,ring,.6);
            if(big){

                var spin2=beamRotation(from,body).rotateZ((float)(-t*1.6));
                double ring2=ring*(1.6-.5*charge);
                drawActor(ctx,shockRig,from.mix(body,.06),0,spin2,t,ring2,ring2,.4);
                Point up=EscapeChoreography.UPWARD, across=aim.cross(up).norm();
                for(int i=0;i<12;i++){
                    double phase=(t*.7+i/12d)%1;
                    double r=16*(1-phase);
                    double a=i*2.4+t*.5;
                    Point mote=from.add(across.scale(Math.cos(a)*r)).add(up.scale(Math.sin(a)*r)).add(aim.scale(-2*r*.3));
                    billboard(ctx,mote,.6+.6*phase,.6+.6*phase,SPARK,0xffe7b0,.8*phase*charge);
                }
            }
        }
        for(var shot:EscapeClient.scriptBeams()){
            double a=t-shot.at();
            if(a<0 || a>=.9)continue;
            prepareSolarModels(ctx);
            Point across=ray.forward().cross(EscapeChoreography.UPWARD).norm();
            Point past=ray.at().add(ray.forward().scale(10)).add(across.scale(shot.aside())).add(0,shot.lift(),0);
            Point end=past.add(past.subtract(from).norm().scale(70));
            double reach=FlightPath.ease(a/.16), taper=1-FlightPath.ease((a-.32)/.5);
            drawBeamRig(ctx,from,from.mix(end,reach),t,(Math.abs(shot.aside())>6?2.4:1.6)*taper);
            if(Math.abs(shot.aside())>6 && a>.1){

                for(int i=0;i<5;i++){
                    Point puff=past.add(past.subtract(from).norm().scale(i*3-6)).add(0,.6*Math.sin(i*1.7),0);
                    double s2=2.5+4*FlightPath.ease((a-.1)/.6);
                    billboard(ctx,puff,s2,s2,SPARK,0xfff4dc,.55*(1-FlightPath.ease((a-.2)/.6)));
                }
            }
        }
        double age=EscapeClient.beamAge(delta);
        if(age<0)return;
        prepareSolarModels(ctx);

        Point line=EscapeChoreography.orbit(t-PICKUP).add(ray.forward().scale(3)).add(0,.8,0);
        Point far=line.add(line.subtract(from).norm().scale(60));
        Point end=EscapeClient.beamHit()?body:far;
        double reach=FlightPath.ease(age/.16);
        double taper=1-FlightPath.ease((age-.32)/.5);
        drawBeamRig(ctx,from,from.mix(end,reach),t,(EscapeClient.finalBeam()?4.6:2.6)*taper);
        if(EscapeClient.beamHit() && age>.12){
            double a=age-.12;
            var spin=new Quaternionf().rotationX((float)(Math.PI/2)).rotateZ((float)a);
            double scale=(.8+a*7)*(1-FlightPath.ease((a-.3)/.4));
            drawActor(ctx,shockRig,body,0,spin,t,scale,scale,1);
        }
    }

    private static void renderCapture(WorldRenderContext ctx,double t){
        var crater=anchor();
        var hand=CaptureShot.hand(crater,t);
        var mc=MinecraftClient.getInstance();
        capturePose=t;
        try{drawRider(ctx,relative(ctx,CaptureShot.feet(crater)),new Quaternionf(),t,0,t);}
        finally{capturePose=-1;}
        var stack=ctx.matrixStack();
        var shift=relative(ctx,hand);
        stack.push();
        try{
            stack.translate(shift.x,shift.y,shift.z);
            double click=Math.max(0,t-5.19);
            stack.multiply(new Quaternionf().rotateZ((float)(.36*Math.sin(click*22)*Math.exp(-click*4))));

            if(captureBall==null || captureBall.getWorld()!=ctx.world()){
                captureBall=new com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity(ctx.world());

                captureBall.setCaptureState(com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity.CaptureState.FALL);
            }
            stack.translate(0,-.115,0);
            stack.scale(.76f,.76f,.76f);
            mc.getEntityRenderDispatcher().getRenderer(captureBall).render(captureBall,
                0,(float)(t*20%1),stack,ctx.consumers(),FULL_LIGHT);
        }finally{stack.pop();}
        if(t>=2.63 && t<5.19){
            if(beta==null)beta=actor("arceus",Set.of("beta_matter"),"Beta");
            float scale=(float)(.31*(1-CaptureShot.ramp(t,4.36,5.19)));
            if(scale>.001)renderActor(ctx,beta,CaptureShot.beta(crater,t),180,0,0,t,scale);
        }
        afterSky(draw->{
            if(t>1.75 && t<2.78){
                double p=CaptureShot.ramp(t,1.75,2.78);
                for(int i=0;i<3;i++)solarRing(draw,crater.add(0,.3+i*.72+p,0),4.8*(1-p)+.2,.10,0xffe3a2,p);
            }
            if(t>3.94 && t<5.18)solarColumn(draw,hand,CaptureShot.beta(crater,t).add(0,.32,0),.075,0xff9f85,.9);
            double u=CaptureShot.ramp(t,5.19,5.84);
            if(u>0 && u<1)solarRing(draw,hand,u*.81,.052,0xffdf73,1-u);
        });
    }

    private static void renderAftermath(WorldRenderContext ctx,double t){
        Point crater=anchor();
        {

            if(t>=Climb.D_LAND-.6)cue(carrier,"setdown",1);
            if(t>=Climb.D_LEAVE)cue(carrier,"surge",2);
            Point at=dev.empyrean.trial.finale.CourtFlight.root(crater,t);
            Point f=dev.empyrean.trial.finale.CourtFlight.forward(crater,t);
            Point look=t<Climb.D_LEAVE+.2?crater.add(0,1,-11).subtract(at.add(f.scale(10))).norm().scale(.6):null;
            float bank=(float)(t<Climb.D_ARRIVE?-.35*Math.sin(Math.PI*t/Climb.D_ARRIVE):0);
            double circling=dev.empyrean.trial.finale.CourtFlight.onCircle(t);
            double orbit=0;
            if(circling>0){

                Point centre=dev.empyrean.trial.finale.CourtFlight.centre(crater);
                Point head=at.add(f.scale(HEAD_AHEAD));
                Point in=new Point(centre.x()-head.x(),0,centre.z()-head.z());
                Point right=f.cross(new Point(0,1,0)).norm();
                double inward=(in.x()*right.x()+in.z()*right.z())/Math.max(1e-6,in.length());
                bank+=(float)(COURT_BANK*circling*Math.signum(inward));
                look=in.norm().scale(.6);
                orbit=dev.empyrean.trial.finale.CourtFlight.RADIUS/Math.max(.05,circling);
            }
            float yaw=EscapeChoreography.yaw(f),pitch=EscapeChoreography.pitch(f);
            rig(yaw,pitch,bank,look,orbit);
            samplingSeat=t<DISMOUNT_END;
            seat=seatForward=seatNormal=null;
            var reference=new Matrix4f(ctx.matrixStack().peek().getPositionMatrix()).invert();
            try{ renderActor(ctx,carrier,at,yaw,pitch,bank,t,1.58f); }
            finally{ rigPending=false; samplingSeat=false; }
            if(seat!=null){
                reference.transformPosition(seat);
                reference.transformPosition(seatForward);
                reference.transformPosition(seatNormal);
            }
        }
        dismountRider(ctx,t,ctx.tickCounter().getTickDelta(false));
        courtRelics(ctx,crater,t);
        afterSky(draw->godRays(draw,crater,t));
    }

    private static final double COURT_BANK=.28;

    private static final double RELIC_RING_SIZE=1.0, RELIC_RING_TILT=Math.toRadians(3), RELIC_RING_TURN=Math.toRadians(-28);
    private static final double RELIC_RING_LIFT=Double.parseDouble(System.getProperty("empyrean.ringLift","0.98"));
    private static final float RELIC_RING_FLIP=sign("empyrean.ringFlip",1);

    private static final double RELIC_SHIBAN_SIZE=1.215*3;

    private static void courtRelics(WorldRenderContext ctx,Point crater,double t){
        if(ringRelic==null || shibanRelic==null || plateRelic==null){
            ringRelic=actor("arceus",Set.of("mega","empyrean-relic-ring"));
            shibanRelic=actor("arceus",Set.of("mega","empyrean-relic-shiban"));
            plateRelic=actor("arceus",Set.of("mega","empyrean-relic-plate"));
        }
        Point floor=crater.add(0,1,0);
        var lie=new Quaternionf().rotationY((float)RELIC_RING_TURN).rotateX((float)(RELIC_RING_FLIP*Math.PI/2))
            .rotateY((float)RELIC_RING_TILT);
        drawActor(ctx,ringRelic,floor.add(dev.empyrean.trial.finale.CrashArena.RING_X,RELIC_RING_LIFT,
            dev.empyrean.trial.finale.CrashArena.RING_Z),0,lie,t,RELIC_RING_SIZE,RELIC_RING_SIZE,RELIC_RING_SIZE);
        drawActor(ctx,shibanRelic,floor,0,new Quaternionf(),t,RELIC_SHIBAN_SIZE,RELIC_SHIBAN_SIZE,RELIC_SHIBAN_SIZE);

        for(int i=0;i<dev.empyrean.trial.finale.CourtPlates.COUNT;i++){
            var plate=dev.empyrean.trial.finale.CourtPlates.at(i,t);
            if(plate==null)continue;
            var basis=new org.joml.Matrix3f().setColumn(0,vec(plate.width())).setColumn(1,vec(plate.length()))
                .setColumn(2,vec(plate.normal()));
            double size=dev.empyrean.trial.finale.CourtPlates.SIZE;
            drawActor(ctx,plateRelic,crater.add(plate.centre()),0,new Quaternionf().setFromNormalized(basis),t,size,size,size);
        }
    }

    private static org.joml.Vector3f vec(Point p){ return new org.joml.Vector3f((float)p.x(),(float)p.y(),(float)p.z()); }

    private static final Point BREAK_OFFSET=new Point(-16,64,26);

    private static void godRays(SolarDraw draw,Point crater,double t){
        double breathe=.9+.06*Math.sin(t*.7)+.04*Math.sin(t*1.9+1);
        Point source=crater.add(BREAK_OFFSET);
        Point body=crater.add(0,1.6,0);
        Point axis=body.subtract(source).norm();
        Point east=axis.cross(new Point(0,1,0)).norm(), north=east.cross(axis).norm();

        draw.billboard(source.add(axis.scale(-6)),80,80,GLOW,0xffcf72,.7*breathe);
        draw.billboard(source.add(axis.scale(-3)),46,46,GLOW,0xffe6b0,.8*breathe);
        draw.billboard(source,24,24,GLOW,0xfffaf0,.95*breathe);
        for(int i=0;i<16;i++){
            double a=i*2*Math.PI/16+.21*Math.sin(i*3.1)+t*.012;
            double r=17+4*noise(i,1);
            Point at=source.add(r*Math.cos(a),-2+3*noise(i,2),r*Math.sin(a));
            double size=15+8*noise(i,3);
            draw.billboard(at,size*1.5,size,CLOUD_RIM,0xffe8c4,.88);
        }
        for(int i=0;i<18;i++){
            double a=i*2*Math.PI/18+.3*noise(i,4)+t*.008;
            double r=33+12*noise(i,5);
            Point at=source.add(r*Math.cos(a),1+4*noise(i,6),r*Math.sin(a));
            double size=22+10*noise(i,7);
            draw.billboard(at,size*1.6,size,CLOUD_PUFF,0x6e727e,.9);
        }

        double[][] rays={{0,0,6.5,.42},{-4.5,2,3.2,.36},{4,-1.5,2.2,.34},{-1.5,-5,4.4,.26},{7,4,1.6,.3},{-8,-2,2.6,.22},
            {2,7,1.3,.28},{-3,9,3.6,.18}};
        for(int i=0;i<rays.length;i++){
            double[] r=rays[i];
            double pulse=.75+.25*Math.sin(t*(.35+.11*i)+i*1.7);
            Point land=body.add(east.scale(r[0])).add(0,-1.4,0).add(north.scale(r[1]*.3)).add(r[1]*.2,0,r[1]*.9);
            Point top=source.add(east.scale(r[0]*1.9)).add(north.scale(r[1]*1.4));
            Point from=top.mix(land,.04), to=land.add(axis.scale(4));
            draw.axial(from,to,r[2],SHAFT,0xffe2a4,r[3]*pulse*breathe);
        }

        draw.axial(source.mix(body,.25),body.add(axis.scale(3)),2.4,SHAFT,0xfff6e2,.38*breathe);

        draw.billboard(body.add(0,1,0),15,11,GLOW,0xffd890,.42*breathe);
        draw.billboard(body.add(0,.6,0),7,5,GLOW,0xfff6e6,.5*breathe);

        for(int i=0;i<70;i++){
            double phase=(t*(.035+.02*noise(i,8))+noise(i,9))%1;
            double along=.35+.65*phase;
            Point p=source.mix(body,along).add(east.scale(9*(noise(i,10)-.5)*(1.2-along*.6))).add(north.scale(5*(noise(i,11)-.5)));
            p=p.add(.8*Math.sin(t*.4+i),.5*Math.sin(t*.3+i*1.3),.8*Math.cos(t*.35+i*.7));
            double twinkle=.55+.45*Math.sin(t*(1.3+noise(i,12))+i);
            double alpha=Math.sin(phase*Math.PI)*twinkle*.85;
            double size=.12+.14*noise(i,13);
            draw.billboard(p,size,size,GLOW,0xfff1c9,alpha);
        }
    }

    private static double noise(int i,int salt){
        int h=i*0x9e3779b9+salt*0x85ebca6b;
        h^=h>>>16; h*=0x7feb352d; h^=h>>>15; h*=0x846ca68b; h^=h>>>16;
        return (h>>>8)/16777216d;
    }

    private static Identifier effect(String name){return Identifier.of("gospel_ascension","textures/"+name+".png");}
}
