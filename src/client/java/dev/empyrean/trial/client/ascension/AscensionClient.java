package dev.empyrean.trial.client.ascension;

import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.TransformScript;
import dev.empyrean.trial.client.finale.IntroCinematicClient;
import dev.empyrean.trial.client.OriginCosmos;

import dev.empyrean.trial.ascension.Ascension;
import dev.empyrean.trial.ascension.AscensionPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.PlateChoreography;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.TrialPackets;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Quaternionf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.client.entity.PokemonClientDelegate;
import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;

public final class AscensionClient implements ClientModInitializer {
    private static final int LIGHT=0xF000F0;

    private static final double[] CALL_TIME=dev.empyrean.trial.TransformScript.DRAGON_CALL;
    private static final double LIGHT_TIME=dev.empyrean.trial.TransformScript.DRAGON_LIGHT,
        ORBIT_TIME=dev.empyrean.trial.TransformScript.DRAGON_ORBIT, ABSORB_END=dev.empyrean.trial.TransformScript.DRAGON_ABSORBED;
    private static final double CHALLENGE_END=Ascension.CHALLENGE_TICKS/20d;
    private static final double TRANSFORM=Ascension.TRANSFORM_SECONDS;
    private static final double END_SECONDS=TRANSFORM+1.10;
    private static final String FLIGHT_ASPECT="gospel-ascension-flight";
    private static final Logger LOG=LoggerFactory.getLogger("GospelAscension");
    private static final Identifier[] CLOUDS={
        texture("empyrean_cloud_0"),texture("empyrean_cloud_1"),texture("empyrean_cloud_2")
    };
    private static final Identifier LIGHT_POOL=texture("empyrean_light_pool");
    private static final Identifier PORTAL=texture("creation_portal");
    private static final Identifier RING=texture("creation_ring");
    private static final Identifier[] CHALLENGE_PORTALS={
        texture("dragon_portal/dialga"),texture("dragon_portal/palkia"),texture("dragon_portal/giratina")
    };
    private static final Identifier SPARK=texture("creation_spark");
    private static final Identifier FLASH=texture("creation_flash");
    private static final Identifier METEOR=texture("plate_field/meteor");
    private static final Identifier WAVE_VOLUME=texture("plate_field/wave_volume");
    private static final Identifier FOAM_VOLUME=texture("plate_field/foam_volume");
    private static final Identifier VINE=texture("plate_field/vine_volume");
    private static final Identifier PETAL=texture("plate_field/petal");
    private static final Identifier GOLD_VOLUME=texture("plate_field/gold_volume");
    private static final Identifier LAVA_RUN=texture("plate_field/lava_run");
    private static final Identifier WATER_RUN=texture("plate_field/water_run");
    private static final Identifier CRUST_VOLUME=texture("plate_field/lava_crust");
    private static final Identifier LEAF=texture("plate_field/leaf");
    private static final Identifier VERDANT_PLATE=Identifier.of("gospel_ascension","textures/plate_field/verdant_plate_volume.png");
    private final Map<Integer,Scene> scenes=new HashMap<>();
    private static AscensionClient instance;

    public static void clearChallenges() {
        if(instance!=null)instance.scenes.values().removeIf(scene->scene.challenge);
    }

    private enum Dragon {
        DIALGA("dialga",0.90,-1.76,11.6,-1.15,3.65,6.9,8.4,.98,1.18,0x78beff),
        PALKIA("palkia",1.39,1.76,11.6,0.25,3.55,7.6,8.5,1.32,1.38,0xf0a6ff),
        GIRATINA("giratina",1.88,Math.PI,14.0,3.8,4.10,9.5,9.6,.80,.70,0xffba75);

        final String species;
        final double entry;
        final double angle;
        final double radius;
        final double altitude;
        final double portalLift;
        final double portalWidth;
        final double portalHeight;
        final double cadence;
        final double climb;
        final int color;

        Dragon(String species,double entry,double angle,double radius,double altitude,
               double portalLift,double portalWidth,double portalHeight,double cadence,double climb,int color) {
            this.species=species;
            this.entry=entry;
            this.angle=angle;
            this.radius=radius;
            this.altitude=altitude;
            this.portalLift=portalLift;
            this.portalWidth=portalWidth;
            this.portalHeight=portalHeight;
            this.cadence=cadence;
            this.climb=climb;
            this.color=color;
        }

        double absorptionTime(){return TRANSFORM-.80+ordinal()*.19;}
    }

    record V(double x,double y,double z) {
        V plus(double dx,double dy,double dz){return new V(x+dx,y+dy,z+dz);}
        static V of(Vec3d v){return new V(v.x,v.y,v.z);}
    }

    private static final class Scene {
        final ClientWorld world;
        final long startTick;
        final PokemonEntity owner;
        final PokemonEntity[] dragons;
        final PokemonEntity[] lights;
        final boolean[] heard=new boolean[3];
        final boolean challenge, directed;
        double seconds(float delta) {
            if (directed) {
                double t=IntroCinematicClient.challengeTime(owner.getId(),delta);
                return Double.isNaN(t) ? CHALLENGE_END+1 : t;
            }
            return (world.getTime()-startTick+delta)/20d;
        }
        final boolean[] poseReported=new boolean[Dragon.values().length];
        final double viewingAngle;
        Scene(ClientWorld world,PokemonEntity owner,Vec3d viewPosition,boolean challenge) {
            this.world=world;
            this.challenge=challenge;
            this.startTick=world.getTime();
            this.owner=owner;
            double dx=viewPosition.x-owner.getX();
            double dz=viewPosition.z-owner.getZ();
            directed=challenge && Double.isFinite(IntroCinematicClient.challengeTime(owner.getId(),0));
            this.viewingAngle=directed?1.5*Math.PI:challenge?Math.toRadians(owner.getYaw())+Math.PI/2:
                (Math.hypot(dx,dz)>.1?Math.atan2(dz,dx):Math.toRadians(owner.getYaw()));
            this.dragons=new PokemonEntity[Dragon.values().length];
            this.lights=challenge?new PokemonEntity[3]:null;
            for(var dragon:Dragon.values()) {
                dragons[dragon.ordinal()]=create(world,dragon,challenge,false);
                if(challenge)lights[dragon.ordinal()]=create(world,dragon,true,true);
            }
        }

        private static PokemonEntity create(ClientWorld world,Dragon dragon,boolean challenge,boolean light) {

            var pokemon=new com.cobblemon.mod.common.pokemon.Pokemon();
            var species=com.cobblemon.mod.common.api.pokemon.PokemonSpecies.getByName(dragon.species);
            if(species!=null)pokemon.setSpecies(species);
            PokemonEntity apparition=new PokemonEntity(world,pokemon,com.cobblemon.mod.common.CobblemonEntities.POKEMON);
            var origin=pokemon.getSpecies().getForms().stream()
                .filter(form->form.getName().equalsIgnoreCase("origin")).findFirst();
            origin.ifPresent(pokemon::setForm);

            var aspects=new HashSet<>(pokemon.getAspects());
            aspects.remove("altered-forme");
            aspects.add("origin-forme");
            if(!challenge)aspects.add(FLIGHT_ASPECT);
            else aspects.add("empyrean-challenge-dragon");
            if(light)aspects.add("empyrean-creation-light");
            pokemon.setForcedAspects(Set.copyOf(aspects));
            apparition.setEnablePoseTypeRecalculation(false);
            apparition.setPokemonFlying(true);
            var tracker=apparition.getDataTracker();
            tracker.set(PokemonEntity.getASPECTS(),Set.copyOf(aspects));
            tracker.set(PokemonEntity.getPOSE_TYPE(),PoseType.FLY);
            if(apparition.getDelegate() instanceof PokemonClientDelegate delegate) delegate.initialize(apparition);
            LOG.info("Astral model {} {} {} at native scale {}",dragon.species,pokemon.getForm().getName(),
                tracker.get(PokemonEntity.getASPECTS()),pokemon.getForm().getBaseScale());
            return apparition;
        }
    }

    @Override public void onInitializeClient() {
        instance=this;
        ClientPlayNetworking.registerGlobalReceiver(AscensionPayload.ID,(payload,context)->context.client().execute(()->{
            ClientWorld world=context.client().world;
            if(world!=null && world.getEntityById(payload.entityId()) instanceof PokemonEntity owner) {
                var viewer=context.client().player;
                var viewPosition=viewer!=null ? viewer.getPos() : owner.getPos();
                scenes.put(payload.entityId(),new Scene(world,owner,viewPosition,payload.challenge()));
            }
        }));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            scenes.values().removeIf(scene->client.world!=scene.world || scene.owner.isRemoved()
                || scene.seconds(0)>(scene.challenge?CHALLENGE_END:END_SECONDS));
            for(var scene:scenes.values()) {
                if(scene.challenge)playChallengeCries(client,scene);
            }
            PrismEffects.tick(client);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(this::render);
    }

    private void render(WorldRenderContext ctx) {
        if(ctx.matrixStack()==null || ctx.consumers()==null) return;
        var camera=V.of(ctx.camera().getPos());
        float delta=ctx.tickCounter().getTickDelta(false);
        PrismEffects.render(ctx,camera,delta);
        if(TrialClient.inRealm()&&camera.y>175) {
            float night=TrialClient.nightStrength(delta);
            float clear=1-OriginCosmos.strength(delta);
            if((1-night)*clear>.01f)drawCloudBanks(ctx,camera,(1-night)*clear,delta);
            if(night*clear>.01f)drawCosmicSky(ctx,camera,night*clear,delta);
        }
        if(TrialClient.inRealm()) {
            double strength=TrialClient.spotlightStrength(delta);
            if(strength>.02) {
                var position=TrialClient.spotlightPosition();
                if(position!=null) {
                    var actor=V.of(position);
                    trackSpotlight(ctx,camera,actor);
                    drawAudienceLight(ctx,camera,actor,(ctx.world().getTime()+delta)/20d,strength);
                }
            }
        }
        for(var s:scenes.values()) {
            if(s.world!=ctx.world()) continue;
            double t=s.seconds(delta);
            if(t<0 || t>=(s.challenge?CHALLENGE_END:END_SECONDS)) continue;
            var owner=s.directed ? new V(ArenaLayout.laneCenter(s.owner.getX()),TransformScript.FLOOR,TransformScript.BOSS_Z)
                : new V(s.owner.getX(),s.owner.getY(),s.owner.getZ());
            var center=owner.plus(0,2.5,0);
            if(s.challenge) {
                for(var dragon:Dragon.values()) {
                    drawChallengePortal(ctx,camera,s,dragon,owner,t);
                    drawChallengeDragon(ctx,camera,s,dragon,owner,t);
                    drawChallengeOrb(ctx,camera,s,dragon,owner,t);
                }
                continue;
            }
            for(var dragon:Dragon.values()) drawPortal(ctx,camera,s,dragon,center,t);
            for(var dragon:Dragon.values()) drawDragon(ctx,camera,s,dragon,center,t);
            drawConvergence(ctx,camera,center,t);
        }
        var field=TrialClient.plateField();
        if(field!=null)drawPlateField(ctx,camera,field,delta);
        var veil=TrialClient.veil();
        if(TrialClient.inRealm()&&veil!=null&&veil.packet().kind()==TrialPackets.Veil.GOSPEL_REVEAL)
            drawGospelReveal(ctx,camera,veil,delta);
    }

    private static void trackSpotlight(WorldRenderContext ctx,V camera,V actor) {
        var foot=new V(actor.x,226.08,actor.z);
        var above=foot.plus(-8,21.5,6);
        var view=new Quaternionf(ctx.camera().getRotation()).conjugate();
        var projection=ctx.projectionMatrix();
        var footScreen=project(foot,camera,view,projection);
        var sourceScreen=project(above,camera,view,projection);
        if(footScreen.w>.02f&&sourceScreen.w>.02f)
            TrialClient.cacheSpotlight(new TrialClient.SpotlightFrame(
                .5f+.5f*footScreen.x/footScreen.w,.5f-.5f*footScreen.y/footScreen.w,
                .5f+.5f*sourceScreen.x/sourceScreen.w,.5f-.5f*sourceScreen.y/sourceScreen.w));
    }

    private static Vector4f project(V point,V camera,Quaternionf view,Matrix4f projection) {
        var relative=new org.joml.Vector3f((float)(point.x-camera.x),(float)(point.y-camera.y),(float)(point.z-camera.z));
        return projection.transform(new Vector4f(view.transform(relative),1));
    }

    private static void drawAudienceLight(WorldRenderContext ctx,V camera,V actor,double time,double strength) {
        var floor=new V(actor.x,226.04,actor.z);
        double glow=strength*(.87+.08*Math.sin(time*1.75));
        var source=floor.plus(-8.0,21.5,6.0);
        PrismEffects.bar(ctx,camera,floor.plus(0,.1,.16),source,PrismEffects.ORIGIN,3.55,.18,glow*.30);
        PrismEffects.bar(ctx,camera,floor.plus(-.65,.2,-.33),source.plus(1.1,.35,.4),PrismEffects.ORIGIN,1.72,.25,glow*.27);
        PrismEffects.bar(ctx,camera,floor.plus(1.0,.06,.14),source.plus(-1.8,-1.6,1.1),PrismEffects.ORIGIN,.73,.42,glow*.24);
        var floorFacingUp=new Quaternionf().rotateX((float)-Math.PI/2);
        plane(ctx,camera,floor,LIGHT_POOL,19.2,19.2,floorFacingUp,0xffcc81,glow*.83);
        plane(ctx,camera,floor.plus(0,.013,0),RING,14.8,14.8,floorFacingUp.rotateZ((float)(time*.18)),0xffe8b5,glow*.36);
        quad(ctx,camera,source,FLASH,12.8,10.0,time*.08,0xffffdc,glow*.79);
        for(int i=0;i<19;i++) {
            double age=(time*.34+i*.618)%1;
            double heading=time*.52+i*2.39996;
            var mote=radial(floor.plus(-age*5.6,0,age*4.2),.7+age*1.5,.25+age*14.6,heading);
            quad(ctx,camera,mote,SPARK,.13,.24,heading,0xffe9b3,glow*Math.sin(age*Math.PI)*.72);
        }
    }

    private record Cloud(V center,int sprite,double width,double height,double tilt,int color,double alpha) {}

    private static void drawCloudBanks(WorldRenderContext ctx,V camera,float visibility,float delta) {
        double time=ctx.world().getTime()/20.0;
        double skyAngle=(TrialClient.skyTime()%24000L)/24000.0*2*Math.PI;
        double daylight=.76+.24*Math.cos(skyAngle-Math.PI/2);
        double lane=ArenaLayout.laneCenter(camera.x);
        V horizon=new V(lane,226,31);
        var banks=new ArrayList<Cloud>(37);
        addCloudRing(banks,horizon,time,daylight,14,98,0,127,65,.94,0,delta);
        addCloudRing(banks,horizon,time,daylight,13,143,38,155,91,.98,1,delta);
        addCloudRing(banks,horizon,time,daylight,10,163,88,174,97,.95,2,delta);
        banks.sort(Comparator.comparingDouble((Cloud bank)->distanceSquared(bank.center,camera)).reversed());
        for(var bank:banks)
            quad(ctx,camera,bank.center,CLOUDS[bank.sprite],bank.width,bank.height,bank.tilt,bank.color,bank.alpha*visibility);
    }

    private static void addCloudRing(ArrayList<Cloud> banks,V horizon,double time,double daylight,int count,
                                     double radius,double height,double width,double depth,double opacity,int layer,float delta) {
        for(int i=0;i<count;i++) {
            double heading=2*Math.PI*(i+(layer%2==0?.20:.62))/count+time*(.004+layer*.0015);
            boolean sunBreak=Math.sin(heading)>.956;
            double drift=Math.sin(time*.071+i*1.78+layer)*6;
            double altitude=height+drift+(i%3-1)*12;
            if(sunBreak&&layer==0)altitude-=15;
            if(sunBreak&&layer==1)altitude+=29;
            var p=radial(horizon,radius+(i%3)*9+drift,altitude,heading);
            double warmth=limit(.54+.56*Math.sin(heading),.08,1);
            int red=(int)(255*daylight*(.86+.14*warmth));
            int green=(int)(255*daylight*(.88+.06*warmth));
            int blue=(int)(255*daylight*(1-.15*warmth));
            double alpha=sunBreak&&layer==1?opacity*.71:opacity;
            var color=TrialClient.palette(new Vec3d(red/255d,green/255d,blue/255d),delta,true);
            int tint=((int)(255*color.x)<<16)|((int)(255*color.y)<<8)|(int)(255*color.z);
            banks.add(new Cloud(p,(i+layer)%CLOUDS.length,width+(i%4)*12,
                depth+(i%3)*15,.06*Math.sin(i*2.0+layer),tint,alpha));
        }
    }

    private static final Identifier AURORA=texture("gospel_aurora");
    private static final int[] REVEAL_TINTS={0xffeaac,0xff8052,0x82dcff,0xadd983};
    private static final int[] SKY_TINTS={0x75ffdc,0x8ac8ff,0xde9dff};

    private static void drawCosmicSky(WorldRenderContext ctx,V camera,float night,float delta) {
        double time=(ctx.world().getTime()+delta)/20d;
        double lane=ArenaLayout.laneCenter(camera.x);
        var sky=new V(lane,226,43);
        for(int i=0;i<156;i++) {
            double heading=i*2.3999632297;
            double lift=.18+((i*.6180339887)%1)*1.38;
            double stretch=100+(i%5)*9;
            var star=radial(sky,stretch*Math.cos(lift),43+stretch*Math.sin(lift),heading);
            double flicker=.52+.48*Math.sin(i*4.29+time*(.31+.27*(i%7)));
            double size=.18+(i%13==0?.33:0)+(i%4)*.05;
            quad(ctx,camera,star,SPARK,size,size,i%3*.77,SKY_TINTS[i%3],night*(.27+.72*flicker));
        }
        var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(AURORA));
        var matrix=ctx.matrixStack().peek().getPositionMatrix();
        for(int layer=0;layer<3;layer++) {

            var lower=auroraPoint(sky,time,layer,0,false);
            var upper=auroraPoint(sky,time,layer,0,true);
            double first=auroraOpacity(time,layer,0)*night;
            int color=SKY_TINTS[layer];
            for(int segment=0;segment<96;segment++) {
                double b=(segment+1)*Math.TAU/96;
                var nextUpper=auroraPoint(sky,time,layer,b,true);
                var nextLower=auroraPoint(sky,time,layer,b,false);
                double next=auroraOpacity(time,layer,b)*night;
                float u=(segment%12)/12f, uNext=u+1/12f;
                skyVertex(sink,matrix,camera,upper,u,0,color,first);
                skyVertex(sink,matrix,camera,lower,u,1,color,first);
                skyVertex(sink,matrix,camera,nextLower,uNext,1,color,next);
                skyVertex(sink,matrix,camera,nextUpper,uNext,0,color,next);
                upper=nextUpper;
                lower=nextLower;
                first=next;
            }
        }
    }

    private static V auroraPoint(V sky,double time,int layer,double angle,boolean high) {
        double crest=angle*2.0-time*(.13+layer*.057)+layer*.9;
        double radius=83+layer*15+11*Math.sin(crest)+4.6*Math.sin(angle*7+time*.11);
        double y=23+layer*15+11*Math.sin(crest+.6)+4*Math.sin(angle*6-time*.23);
        if(high)y+=25+10*Math.sin(angle*4+time*.29+layer);
        return radial(sky,radius,y,angle);
    }

    private static double auroraOpacity(double time,int layer,double angle) {
        double drift=time*.021+layer*.77;
        return (.2+.61*Math.pow(.5+.5*Math.cos(angle*2-drift),2))*(.71+.19*Math.sin(angle*8+time*.46+layer));
    }

    private static void skyVertex(VertexConsumer sink,Matrix4f matrix,V camera,V p,float u,float v,int color,double alpha) {
        sink.vertex(matrix,(float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z))
            .color(color>>16&255,color>>8&255,color&255,(int)(alpha*255))
            .texture(u,v).overlay(655360).light(LIGHT).normal(0,1,0);
    }

    private static void drawGospelReveal(WorldRenderContext ctx,V camera,TrialClient.VeilEffect effect,float delta) {
        double now=ctx.world().getTime()+delta;
        double t=(now-effect.start())/20d;
        double fade=effect.released()<0?1:1-ease((now-effect.released())/12);
        if(t<0 || t>9.15 || fade<.015)return;
        var floor=new V(effect.packet().x(),226.10,effect.packet().z());
        var eclipse=floor.plus(0,4.0,0);
        var core=floor.plus(0,3.5+1.8*ease(t/2.4)-1.1*ease((t-3.4)/2.1),0);
        var ground=new Quaternionf().rotateX((float)-Math.PI/2);

        double intro=ease(t/.57)*(1-ease((t-2.91)/.57))*fade;
        for(int i=0;i<4;i++) {
            double age=t-i*.095;
            double gather=ease((age-.72)/2.18);
            double angle=i*Math.PI/2+t*.56+gather*.95;
            var mote=radial(core,13.5-12.9*gather,-3.5+3.7*ease(age/.88)+1.9*Math.sin(gather*Math.PI),angle);
            if(age<0 || intro<.02)continue;
            var spin=new Quaternionf().rotateY((float)(-angle+t*1.14)).rotateZ((float)(t*.83+i*.52));
            int tint=REVEAL_TINTS[i];
            Identifier material=i==0?GOLD_VOLUME:i==1?LAVA_RUN:i==2?FOAM_VOLUME:VERDANT_PLATE;
            double appear=intro*ease(age/.38)*(1-ease((gather-.91)/.09));
            box(ctx,camera,mote,material,.79+.58*gather,2.65-1.34*gather,.52,spin,appear);
            for(int trail=1;trail<=7;trail++) {
                var tail=radial(core,13.5-12.9*gather+trail*.14,
                    -3.48+3.7*ease(age/.88)+1.9*Math.sin(gather*Math.PI)-.1*trail,angle-trail*.082);
                quad(ctx,camera,tail,SPARK,.56-trail*.046,.41-trail*.037,-t*.6,tint,appear*(.9-.1*trail));
            }
            var corner=radial(floor,13.1,0,i*Math.PI/2);
            plane(ctx,camera,corner,RING,4.7+2.0*gather,4.7+2.0*gather,ground,tint,appear*.79);
        }

        double aperture=ease((t-1.30)/.82)*(1-ease((t-3.02)/1.03))*fade;
        if(aperture>.015) {
            double facing=Math.atan2(camera.x-eclipse.x,camera.z-eclipse.z);
            var portal=new Quaternionf().rotateY((float)facing);
            double size=5.1+5.15*ease((t-1.6)/1.32);
            double split=3.6*ease((t-2.96)/.92);
            plane(ctx,camera,eclipse,PORTAL,size,size,portal,0x8878e7,aperture*.95);
            for(int layer=0;layer<2;layer++) {
                var tilt=new Quaternionf(portal).rotateZ((float)(layer==0?t*.67:-t*.75));
                plane(ctx,camera,eclipse.plus(0,(layer==0?1:-1)*split,0),RING,
                    size*(1.03+layer*.18),size*(1.03+layer*.18),tilt,
                    layer==0?0xffd996:0xb9aeff,aperture*.89);
            }
            quad(ctx,camera,core,FLASH,size*.76,size*.83,t*1.24,0xffede0,
                aperture*ease((t-1.91)/.22)*(1-ease((t-2.53)/.46)));
        }

        double waveAge=t-3.03;
        if(waveAge>=0 && waveAge<1.8) {
            double expand=ease(waveAge/1.8);
            double spark=(1-expand)*fade;
            plane(ctx,camera,floor.plus(0,.008,0),RING,5+56*expand,5+56*expand,ground,0xcebdff,spark*.85);
            plane(ctx,camera,floor.plus(0,.014,0),RING,3+46*expand,3+46*expand,ground,0xffdb9c,spark*.57);
            quad(ctx,camera,eclipse,FLASH,8+3*expand,8+3*expand,-waveAge*.59,0xffffda,
                spark*(1-ease(waveAge/.68)));
        }
        double constellation=ease((t-3.0)/1.13)*(1-ease((t-6.38)/2.05))*fade;
        if(constellation>.015) {
            for(int i=0;i<16;i++) {
                double angle=i*Math.TAU/16-t*.69;
                var jewel=radial(core,4.8+1.1*Math.sin(t*.6+i*.54),.9+1.85*Math.sin(angle*2+t*.88),angle);
                var spin=new Quaternionf().rotateY((float)(angle-t)).rotateZ((float)(.55+t*.38));
                double breath=.48+.25*Math.sin(t*4.2+i*1.9);
                box(ctx,camera,jewel,i%3==0?GOLD_VOLUME:FOAM_VOLUME,.18,.52,.18,spin,constellation*breath);
                quad(ctx,camera,jewel,SPARK,.75,.73,angle,SKY_TINTS[i%3],constellation*breath);
            }
            var high=floor.plus(0,10.9,0);
            plane(ctx,camera,high,RING,14,14,new Quaternionf(ground).rotateZ((float)t*.12f),
                0xe6b8ff,constellation*.60);
        }
    }

    private static double distanceSquared(V a,V b) {
        double dx=a.x-b.x,dy=a.y-b.y,dz=a.z-b.z;
        return dx*dx+dy*dy+dz*dz;
    }

    private static V radial(V center,double radius,double height,double angle) {
        return center.plus(radius*Math.cos(angle),height,radius*Math.sin(angle));
    }

    private static void drawPortal(WorldRenderContext ctx,V camera,Scene scene,Dragon dragon,V center,double t) {
        double age=t-dragon.entry;
        double open=ease((age+.72)/.68)*(1-ease((age-1.24)/.65));
        if(open<=.01) return;
        var portal=radial(center,dragon.radius,dragon.altitude+dragon.portalLift,scene.viewingAngle+dragon.angle);
        double w=dragon.portalWidth*open;
        double h=dragon.portalHeight*open;
        quad(ctx,camera,portal,PORTAL,w,h,.24*t,dragon.color,.98*open);
        quad(ctx,camera,portal,RING,1.06*w,1.05*h,-.48*t,dragon.color,.90*open);
        quad(ctx,camera,portal,RING,.96*w,.94*h,.8+.32*t,0xfff4ff,.75*open);
        double flare=ease((age+.13)/.22)*(1-ease((age-.12)/.44));
        quad(ctx,camera,portal,FLASH,.90*w,.92*h,.25+t*.34,dragon.color,.86*flare);
    }

    private void drawDragon(WorldRenderContext ctx,V camera,Scene scene,Dragon dragon,V center,double t) {
        double end=dragon.absorptionTime();
        if(t<dragon.entry || t>end+.28) return;
        for(int i=28;i>=1;i--) {
            double lag=t-i*.025;
            if(lag<dragon.entry || lag>end) continue;
            var p=path(scene,dragon,lag,center).plus(0,1.25,0);
            double glow=ease((lag-dragon.entry)/.30)*(1-i/29.0);
            double size=(.08+.2*glow)*(1+.17*Math.sin(i*2.1+lag*7));
            quad(ctx,camera,p,SPARK,size,.87*size,lag*2.4,dragon.color,glow*.93);
        }
        if(t>=end) {
            double burst=1-ease((t-end)/.28);
            double size=2.05*(1.02-burst);
            quad(ctx,camera,center,FLASH,size,size,t,dragon.color,burst);
            return;
        }

        float scale=(float)(ease((t-dragon.entry)/.24)*(1-ease((t-(end-.96))/.96)));
        if(scale<.012f) return;
        V pos=path(scene,dragon,t,center);
        V previous=path(scene,dragon,Math.max(t-.045,dragon.entry),center);
        V next=path(scene,dragon,t+.045,center);
        double dx=next.x-previous.x;
        double dy=next.y-previous.y;
        double dz=next.z-previous.z;
        double horizontal=Math.hypot(dx,dz);
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        PokemonEntity apparition=scene.dragons[dragon.ordinal()];
        double flightTicks=(t-dragon.entry)*20;
        apparition.age=(int)flightTicks;
        float flightDelta=(float)(flightTicks-apparition.age);
        apparition.bodyYaw=apparition.prevBodyYaw=apparition.headYaw=apparition.prevHeadYaw=yaw;
        apparition.setYaw(yaw);
        if(!(apparition.getDelegate() instanceof PokemonClientDelegate delegate)) return;
        delegate.updateAge(apparition.age);
        var dispatcher=MinecraftClient.getInstance().getEntityRenderDispatcher();
        if(!(dispatcher.getRenderer(apparition) instanceof PokemonRenderer renderer)) return;
        var matrices=ctx.matrixStack();
        matrices.push();
        try {
            matrices.translate(pos.x-camera.x,pos.y-camera.y,pos.z-camera.z);
            if(horizontal>.0001) {
                float forwardX=(float)(dx/horizontal);
                float forwardZ=(float)(dz/horizontal);
                double turn=(pos.x-previous.x)*(next.z-pos.z)-(pos.z-previous.z)*(next.x-pos.x);
                float bank=(float)limit(-turn/(horizontal*horizontal)*7.3,-.42,.32);
                float pitch=(float)limit(Math.atan2(dy,horizontal)*.72,-.33,.30);
                var attitude=new Quaternionf().rotationAxis(bank,forwardX,0,forwardZ)
                    .rotateAxis(-pitch,forwardZ,0,-forwardX);
                matrices.multiply(attitude);
            }
            matrices.scale(scale,scale,scale);
            renderer.render(apparition,yaw,flightDelta,matrices,ctx.consumers(),LIGHT);
            if(!scene.poseReported[dragon.ordinal()] && delegate.getCurrentPose()!=null) {
                scene.poseReported[dragon.ordinal()]=true;
                LOG.info("Ascension flight {} uses pose {}",dragon.species,delegate.getCurrentPose());
            }
        } finally {
            matrices.pop();
        }
    }

    private static double challengeDirection(Scene scene,Dragon dragon) {
        return scene.viewingAngle+switch(dragon) {
            case DIALGA -> Math.PI/2;
            case PALKIA -> -Math.PI/2;
            case GIRATINA -> Math.PI;
        };
    }

    private static V challengePath(Scene scene, V floor, Dragon dragon, double time) {
        int index=dragon.ordinal();
        if(scene.directed) {
            var at=TransformScript.dragon(floor.x,index,time+TransformScript.O_CALL_AT);
            return new V(at.x(),at.y(),at.z());
        }
        double u=ease((time-CALL_TIME[index])/TransformScript.DRAGON_WALK);
        return radial(floor,11.8-6*u,dragon==Dragon.GIRATINA?8.7-5*u:0,challengeDirection(scene,dragon));
    }

    private static double challengePortalOpenness(double age) {
        return ease((age+.78)/.63)*(1-ease((age-1.59)/.91));
    }

    private static void drawChallengePortal(WorldRenderContext ctx,V camera,Scene scene,Dragon dragon,V actor,double time) {
        int index=dragon.ordinal();
        double age=time-CALL_TIME[index];
        double open=challengePortalOpenness(age);
        if(open<.015)return;
        var portal=challengePath(scene,new V(actor.x,TransformScript.FLOOR,actor.z),dragon,CALL_TIME[index])
            .plus(0,dragon.portalHeight*.40,0);
        double cant=switch(dragon) {
            case DIALGA -> .31;
            case PALKIA -> -.31;
            case GIRATINA -> 0;
        };
        double facing=Math.PI/2-scene.viewingAngle+cant;
        float roll=(float)(.12*age+(index-1)*.23);
        var spin=new Quaternionf().rotateY((float)facing).rotateZ(roll);

        var normal=new org.joml.Vector3f(0,0,1);
        new Quaternionf().rotateY((float)facing).transform(normal);
        var cam=new org.joml.Vector3d(camera.x,camera.y,camera.z);
        var matrix=ctx.matrixStack().peek().getPositionMatrix();
        var palette=switch(dragon){
            case DIALGA -> dev.empyrean.trial.client.fx.BlockPortals.DIALGA;
            case PALKIA -> dev.empyrean.trial.client.fx.BlockPortals.PALKIA;
            case GIRATINA -> dev.empyrean.trial.client.fx.BlockPortals.GIRATINA;
        };
        dev.empyrean.trial.client.fx.BlockPortals.portal(ctx,matrix,cam,new org.joml.Vector3d(portal.x,portal.y,portal.z),
            new org.joml.Vector3d(normal),dragon.portalHeight*.96,open,age+1,palette);
        if(dragon!=Dragon.GIRATINA)dev.empyrean.trial.client.fx.BlockPortals.ground(ctx,matrix,cam,
            new org.joml.Vector3d(portal.x,226.02,portal.z),dragon.portalHeight*.55,age+1,open,palette);
        double flash=ease((age+.16)/.17)*(1-ease((age-.02)/.41));
        quad(ctx,camera,portal,SPARK,.9+1.5*flash,1.5+1.4*flash,roll,dragon.color,flash*.78);
    }

    private static void playChallengeCries(MinecraftClient client,Scene scene) {
        double time=scene.seconds(0);
        for(var dragon:Dragon.values()) {
            int index=dragon.ordinal();
            double age=time-CALL_TIME[index];
            if(scene.heard[index] || age<0 || age>=1.8)continue;
            var sound=TrialMod.SOUNDS.get(dragon.species+"_call");
            if(sound==null)continue;
            scene.heard[index]=true;
            client.getSoundManager().play(new PositionedSoundInstance(sound.getId(),SoundCategory.MASTER,
                .91f,1, SoundInstance.createRandom(),false,0,SoundInstance.AttenuationType.NONE,0,0,0,true));
        }
    }

    private static void drawChallengeDragon(WorldRenderContext ctx,V camera,Scene scene,Dragon dragon,V floor,double time) {
        int index=dragon.ordinal();
        boolean flying=dragon==Dragon.GIRATINA;
        double age=time-CALL_TIME[index];
        if(age<0||time>=ORBIT_TIME)return;
        boolean light=time>=LIGHT_TIME;
        V pos=challengePath(scene,new V(floor.x,TransformScript.FLOOR,floor.z),dragon,time);
        double direction=challengeDirection(scene,dragon);
        float yaw=(float)Math.toDegrees(Math.atan2(Math.cos(direction),-Math.sin(direction)));
        if(age>2.40) {
            double face=scene.viewingAngle-Math.PI/2;
            float ready=(float)Math.toDegrees(face);
            yaw+=net.minecraft.util.math.MathHelper.wrapDegrees(ready-yaw)*ease((age-2.40)/.68);
        }
        PoseType pose=flying?PoseType.FLY:age<TransformScript.DRAGON_WALK?PoseType.WALK:PoseType.STAND;
        float scale=(float)(ease(age/.39)*(light?1-ease((time-LIGHT_TIME-.38)/.79):1));
        if(scale>.01f)renderChallengeActor(ctx,camera,light?scene.lights[index]:scene.dragons[index],pos,yaw,age,pose,scale);
    }

    private static double orbPresence(double time) {
        return ease((time-ORBIT_TIME)/.36)*(1-ease((time-(ABSORB_END-.42))/.42));
    }

    private static void drawChallengeOrb(WorldRenderContext ctx,V camera,Scene scene,Dragon dragon,V actor,double time) {
        double alpha=orbPresence(time);
        if(alpha<=.012)return;
        double age=time-ORBIT_TIME;
        boolean flying=dragon==Dragon.GIRATINA;
        double direction=challengeDirection(scene,dragon);
        double approach=ease((age-1.52)/2.50);
        double radius=5.8*(1-approach);
        double angle=direction+age*(1.28+.48*age);
        double crest=4.25+(flying?2.05:-1.25)*(1-ease(age/.92));
        var center=new V(actor.x,actor.y+crest,actor.z);
        var p=radial(center,radius,.8*Math.sin(angle*1.42+age*1.7)*Math.min(1,age*2)*(1-approach),angle);
        var orient=new Quaternionf().rotateY((float)(angle+age*2.6)).rotateZ((float)(.56+age*2.8));
        double size=.54*(.9+.1*Math.sin(8*age+dragon.ordinal()))*(1-.55*approach);
        box(ctx,camera,p,GOLD_VOLUME,size,size,size,orient,alpha);
        quad(ctx,camera,p,FLASH,size*2.6,size*2.6,angle,0xffedbd,alpha*.48);
        for(int i=1;i<=6;i++) {
            double lag=i*.10;
            double arc=angle-lag*(1.5+.68*age);
            var trail=radial(center,radius+.075*i*(1-approach),.65*Math.sin(arc*1.42+age*1.7)*(1-approach),arc);
            quad(ctx,camera,trail,SPARK,.26-i*.021,.22-i*.017,arc,dragon.color,
                alpha*ease((age-lag)/.34)*(1-i/7.0)*.76);
        }
    }

    private static void renderChallengeActor(WorldRenderContext ctx,V camera,PokemonEntity entity,V pos,float yaw,
            double age,PoseType pose,float scale) {
        entity.getDataTracker().set(PokemonEntity.getPOSE_TYPE(),pose);
        entity.setPokemonFlying(pose==PoseType.FLY);
        entity.age=(int)(age*20);
        float delta=(float)(age*20-entity.age);
        entity.bodyYaw=entity.prevBodyYaw=entity.headYaw=entity.prevHeadYaw=yaw;
        entity.setYaw(yaw);
        if(!(entity.getDelegate() instanceof PokemonClientDelegate delegate))return;
        delegate.updateAge(entity.age);
        if(!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof PokemonRenderer renderer))return;
        var matrices=ctx.matrixStack();
        matrices.push();
        try {
            matrices.translate(pos.x-camera.x,pos.y-camera.y,pos.z-camera.z);
            matrices.scale(scale,scale,scale);
            renderer.render(entity,yaw,delta,matrices,ctx.consumers(),LIGHT);
        } finally { matrices.pop(); }
    }

    private static V path(Scene scene,Dragon dragon,double t,V center) {
        double angle=scene.viewingAngle+dragon.angle;
        double age=t-dragon.entry;
        double entryProgress=ease(age/.94);
        double surge=age*dragon.cadence*3.1;
        double phase=angle+((t-.90)*1.38+.16*Math.sin(surge))*entryProgress;
        double collapse=ease((t-(dragon.absorptionTime()-1.42))/1.42);
        double range=(dragon.radius+.8*Math.sin(Math.PI*entryProgress)
                      +.58*entryProgress*Math.sin(surge-.5))*(1-collapse);
        double lift=(dragon.altitude+entryProgress*(.68*Math.sin(phase)+.34
                      +dragon.climb*Math.sin(surge-.8)))*(1-collapse);
        return radial(center,range,lift,phase);
    }

    private static void drawConvergence(WorldRenderContext ctx,V camera,V center,double t) {
        double gather=ease((t-(TRANSFORM-2.0))/1.55)*(1-ease((t-(TRANSFORM+.09))/.72));
        if(gather>.01) {
            double size=.32+1.81*gather;
            quad(ctx,camera,center,FLASH,size,1.13*size,t*.8,0xffe1a9,.60*gather);
            for(int i=0;i<20;i++) {
                double phase=i*2.39996+t*(2+(i%4)*.35);
                double r=4.1*(1-ease((t-(TRANSFORM-1.47)+(i%5)*.035)/1.32));
                V pos=center.plus(r*Math.cos(phase),.62*r*Math.sin(phase*.6),r*Math.sin(phase));
                quad(ctx,camera,pos,SPARK,.062+.04*(i%3),.085,phase,0xffe8a7,gather*.85);
            }
        }
        if(t>=TRANSFORM-.27) {
            double power=ease((t-(TRANSFORM-.27))/.24)*(1-ease((t-(TRANSFORM+.08))/.76));
            double r=.45+9.25*ease((t-(TRANSFORM-.27))/1.02);
            quad(ctx,camera,center,FLASH,r,r,Math.PI*.25-t*.65,0xfff3d4,power*.87);
            quad(ctx,camera,center,RING,r*1.12,r*1.04,-t*.82,0xffdd8a,power*.83);
            quad(ctx,camera,center,FLASH,r*.81,r*.81,t*.84,0xffffff,power*.64);
        }
    }

    private static void drawPlateField(WorldRenderContext ctx,V camera,TrialClient.PlateField field,float delta) {
        var packet=field.packet();
        var center=new V(packet.x(),packet.y(),packet.z());
        if(Math.abs(camera.x-center.x)>42||Math.abs(camera.z-center.z)>50)return;
        double time=Math.max(0,(ctx.world().getTime()+delta-field.start())/20);
        double blend=ease(time/.95);
        switch(packet.kind()) {
            case TrialPackets.Field.NORMAL -> drawJudgmentField(ctx,camera,center,time,blend);
            case TrialPackets.Field.FIRE -> {
                drawFloorStreams(ctx,camera,center,time,blend,true);
                drawMeteorField(ctx,camera,center,time,blend);
            }
            case TrialPackets.Field.WATER -> {
                drawFloorStreams(ctx,camera,center,time,blend,false);
                drawRainField(ctx,camera,center,time,blend);
            }
            case TrialPackets.Field.GRASS -> drawVerdantField(ctx,camera,center,time,blend);
        }
        if(time<4.5)drawInvestiture(ctx,camera,center,time,packet.kind());
        var cue=TrialClient.attackCue();
        if(cue!=null)drawPlateAttack(ctx,camera,cue,delta);
    }

    private record Crown(int x,int z,int top,double radius) {}

    private static final List<Crown> CROWNS=crowns();
    private static List<Crown> crowns() {
        var out=new ArrayList<Crown>();
        for(int x=-ArenaLayout.HALF_WIDTH;x<=ArenaLayout.HALF_WIDTH;x++)
            for(int z=ArenaLayout.FRONT;z<=ArenaLayout.BACK;z++) {
                int top=ArenaLayout.columnTop(x,z);
                if(top==0 || ArenaLayout.columnTop(x-1,z)==0 || ArenaLayout.columnTop(x+1,z)==0
                    || ArenaLayout.columnTop(x,z-1)==0 || ArenaLayout.columnTop(x,z+1)==0)continue;
                int dz=z-ArenaLayout.MID;
                out.add(new Crown(x,dz,top,Math.hypot(x,dz)));
            }
        return List.copyOf(out);
    }

    private static void drawInvestiture(WorldRenderContext ctx,V camera,V center,double time,int kind) {
        int tint=switch(kind) {
            case TrialPackets.Field.FIRE -> 0xff8543;
            case TrialPackets.Field.WATER -> 0x78e4ff;
            case TrialPackets.Field.GRASS -> 0xb0ff82;
            default -> 0xffde8a;
        };
        var up=new Quaternionf().rotateX((float)-Math.PI/2);
        double radius=time*20/ArenaLayout.WAVE_TICKS;
        if(radius<34) {
            double alpha=ease(time/.18)*(1-ease((radius-23)/11));
            plane(ctx,camera,center.plus(0,.048,0),RING,2*radius,2*radius,up,tint,.78*alpha);
            plane(ctx,camera,center.plus(0,.06,0),RING,1.72*radius,1.72*radius,
                new Quaternionf(up).rotateZ((float)(.31-time*.16)),0xfff8d4,.42*alpha);
        }
        for(var column:CROWNS){
            double age=time*20-column.radius*ArenaLayout.WAVE_TICKS-2;
            if(age<=0 || age>column.top+17)continue;
            double rise=ease(age/column.top);
            V point=center.plus(column.x,.11+column.top*rise,column.z);
            double bloom=ease((age-column.top+4)/5);
            double alpha=ease(age/3)*(1-ease((age-column.top-2)/15));
            double width=3.9+3.4*bloom;
            plane(ctx,camera,point,RING,width,width,new Quaternionf(up).rotateZ((float)(rise+.09*age)),tint,.86*alpha);
        }
        for(var column:CROWNS){
            double age=time*20-column.radius*ArenaLayout.WAVE_TICKS-column.top-2;
            if(age< -3 || age>17)continue;
            double alpha=ease((age+3)/4)*(1-ease((age-2)/15));
            V cap=center.plus(column.x,column.top+.34,column.z);
            for(int k=-1;k<=1;k++) {
                double p=limit((age+1.5-Math.abs(k)*2)/15,0,1);
                V ray=cap.plus(k*(.48+.88*p),(.4+4.8*p)*(1-Math.abs(k)*.32),0);
                quad(ctx,camera,ray,SPARK,.47+.82*alpha,1.4+3.3*alpha,-k*.22,tint,alpha);
            }
        }
    }

    private static double noise(double seed) {
        double n=Math.sin(seed*12.9898+78.233)*43758.5453;
        return n-Math.floor(n);
    }

    private static void drawJudgmentField(WorldRenderContext ctx,V camera,V center,double time,double blend) {
        var up=new Quaternionf().rotateX((float)-Math.PI/2);
        var dais=center.plus(0,.022,6.8);
        plane(ctx,camera,dais,RING,22.0,22.0,new Quaternionf(up).rotateZ((float)(time*.088)),0xffd896,blend*.45);
        for(int i=0;i<6;i++) {
            double angle=i*Math.PI/3+time*.095;
            double high=1.45+.38*Math.sin(time*1.65+i);
            V point=radial(dais,12.5,high,angle);
            Quaternionf sway=new Quaternionf().rotateY((float)-angle).rotateZ((float)(.11*Math.sin(time*1.65+i)));
            box(ctx,camera,point,GOLD_VOLUME,.37,1.49,.37,sway,blend*.83);
            box(ctx,camera,point.plus(0,.94,0),GOLD_VOLUME,.26,.26,.26,
                new Quaternionf(sway).rotateZ(.79f),blend*.8);
        }
        for(int i=0;i<24;i++) {
            double age=(time*.23+i*.618)%1;
            double a=i*2.39996+time*.18;
            V point=radial(center,3+9*noise(i+4.0),.18+7.6*age,a);
            box(ctx,camera,point,GOLD_VOLUME,.08,.20,.08,new Quaternionf().rotateY((float)a),
                blend*Math.sin(Math.PI*age)*.65);
        }
    }

    private record StreamPoint(double x,double z,double width) {}
    private record Section(V center,V left,V right) {}

    private static StreamPoint[] stream(double... vertices) {
        var points=new StreamPoint[vertices.length/3];
        for(int i=0;i<points.length;i++) {
            int j=i*3;
            points[i]=new StreamPoint(vertices[j],vertices[j+1],vertices[j+2]);
        }
        return points;
    }

    private static final StreamPoint[][] LAVA_RUNS={
        stream(-2.7,8.5,.78, -1.0,5.8,.81, -2.15,3.15,.68, -.4,.3,.62, -1.65,-2.2,.74, -3.6,-3.55,.57,
            -4.35,-6.0,.48, -6.3,-7.1,.37, -7.9,-11.0,.22),
        stream(-2.15,3.15,.48, -4.6,2.0,.58, -5.4,3.6,.42, -8.2,3.15,.66, -8.9,4.8,.43, -12.55,6.15,.21),
        stream(-1.65,-2.2,.43, 1.8,-3.2,.53, 3.5,-1.75,.52, 6.4,-2.45,.64, 8.9,-5.8,.39, 12.35,-6.3,.25),
        stream(3.0,7.7,.71, 5.3,5.4,.78, 4.6,3.62,.62, 7.0,1.72,.58, 9.3,2.0,.53, 11.7,-.16,.24),
        stream(5.3,5.4,.40, 8.1,6.45,.43, 10.25,9.0,.46, 12.67,9.26,.21),
        stream(-4.35,-6.0,.28, -2.26,-7.67,.40, -1.8,-9.8,.33, .62,-11.8,.18)
    };

    private static final StreamPoint[][] WATER_RUNS={
        stream(-11.5,13.4,.94, -8.5,11.15,1.77, -7.9,7.6,2.26, -10.9,4.5,1.78, -10.4,.6,1.42,
            -7.3,-3.5,2.14, -5.7,-6.7,2.46, -7.1,-9.65,1.73, -10.5,-12.1,1.03),
        stream(10.9,13.9,1.1, 7.9,11.5,1.55, 8.4,8.0,2.32, 11.5,4.3,1.64, 11.3,.84,1.26,
            7.8,-2.1,1.84, 6.55,-5.14,2.17, 8.1,-8.14,1.81, 11.5,-11.3,1.13),
        stream(-7.9,7.6,1.47, -5.8,5.8,1.35, -2.31,4.73,1.25, 1.17,5.44,1.48, 4.94,6.03,1.45, 8.4,8.,1.4),
        stream(-7.3,-3.5,1.15, -4.8,-2.54,.95, -2.21,-2.56,1.45, .62,-3.9,1.63,
            3.3,-4.58,1.09, 6.55,-5.14,1.12)
    };

    private static Section[] makeSections(StreamPoint[] points,double time,int stream,boolean fire) {
        var sections=new Section[points.length];
        for(int i=0;i<points.length;i++) {
            var point=points[i];
            var prev=points[Math.max(0,i-1)];
            var next=points[Math.min(points.length-1,i+1)];
            double dx=next.x-prev.x,dz=next.z-prev.z;
            double length=Math.hypot(dx,dz);
            double half=point.width*.74;
            double y=fire?.056+stream*.0024:.085+stream*.0036
                +.014*Math.sin(time*2.7-point.x*.33-point.z*.25);
            var center=new V(point.x*1.95,y,point.z*1.95);
            sections[i]=new Section(center,center.plus(-dz/length*half,0,dx/length*half),
                center.plus(dz/length*half,0,-dx/length*half));
        }
        return sections;
    }

    private static void drawFloorStreams(WorldRenderContext ctx,V camera,V center,double time,double blend,boolean fire) {
        double fill=ease(time/(fire?2.65:2.4));
        if(fill<.01)return;
        StreamPoint[][] paths=fire?LAVA_RUNS:WATER_RUNS;
        var identity=new Quaternionf();
        var up=new Quaternionf().rotateX((float)-Math.PI/2);
        int opacity=(int)(blend*(fire?248:233));
        for(int i=0;i<paths.length;i++) {
            Section[] segments=makeSections(paths[i],time,i,fire);
            double distance=fill*(segments.length-1);
            drawStreamMesh(ctx,camera,center,segments,distance,time,i,fire,opacity);
            for(int j=2;j<distance && j<segments.length-1;j+=fire?2:3) {
                var local=segments[j];
                if(fire) {
                    double size=.23+noise(i*9+j)*.21;
                    var edge=((i+j)%2==0?local.right:local.left);
                    var rock=center.plus(edge.x,.07,edge.z);
                    box(ctx,camera,rock,CRUST_VOLUME,size,.10+size*.46,size*.71,
                        new Quaternionf(identity).rotateY((float)(noise(j+i*5)*3.9)).rotateZ(.23f),blend*.96);
                    double life=(time*.69+noise(j*7+i*5))%1;
                    if(life>.54)continue;
                    V core=local.center;
                    double height=.13+life*1.0;
                    double ember=.06+.045*noise(j+i*6);
                    box(ctx,camera,center.plus(core.x+life*.24,height,core.z),GOLD_VOLUME,ember,ember*.83,ember,
                        new Quaternionf().rotateY((float)(life*4+j)),blend*(1-life*1.8)*.80);
                } else {
                    double f=(time*(.56+.07*i)+noise(j+7*i))%1;
                    double radius=.31+1.14*f;
                    var eddy=center.plus(local.center.x,local.center.y+.028,local.center.z);
                    plane(ctx,camera,eddy,RING,radius,radius,new Quaternionf(up).rotateZ((float)(time*.45+i)),
                        0xacdfef,blend*Math.sin(f*Math.PI)*.36);
                    if(f<.45) {
                        double width=.063+f*.064;
                        box(ctx,camera,eddy.plus(f*.48,.07+f*.23,f*.29),FOAM_VOLUME,width,width*.87,width,
                            identity,blend*(1-f*2)*.56);
                    }
                }
            }
        }
    }

    private static void drawStreamMesh(WorldRenderContext ctx,V camera,V center,Section[] sections,double distance,
                                       double time,int index,boolean fire,int alpha) {
        if(alpha<=0)return;
        var stack=ctx.matrixStack();
        stack.push();
        try {
            stack.translate(center.x-camera.x,center.y-camera.y,center.z-camera.z);
            Matrix4f matrix=stack.peek().getPositionMatrix();
            var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(fire?LAVA_RUN:WATER_RUN));
            for(int i=0;i<distance && i<sections.length-1;i++) {
                var a=sections[i];
                var b=sections[i+1];
                double growth=Math.min(1,distance-i);
                V bl=between(a.left,b.left,growth);
                V br=between(a.right,b.right,growth);

                int frame=Math.floorMod((int)(time*(fire?6:9))-i+(index*3),8);
                float v0=(frame+.04f)/8f,v1=(frame+.96f)/8f;
                int top=fire?0xffffff:0xe9f9ff;
                int side=fire?0xb06c53:0x85aeba;
                streamVertex(sink,matrix,a.left,0,v0,top,alpha,0,1,0);
                streamVertex(sink,matrix,bl,0,v1,top,alpha,0,1,0);
                streamVertex(sink,matrix,br,1,v1,top,alpha,0,1,0);
                streamVertex(sink,matrix,a.right,1,v0,top,alpha,0,1,0);
                double dx=b.center.x-a.center.x,dz=b.center.z-a.center.z;
                double edge=Math.hypot(dx,dz);
                V floorL=new V(a.left.x,-.021,a.left.z),floorR=new V(a.right.x,-.021,a.right.z);
                V nextFloorL=new V(bl.x,-.021,bl.z),nextFloorR=new V(br.x,-.021,br.z);
                float nx=(float)(dz/edge),nz=(float)(-dx/edge);
                streamVertex(sink,matrix,a.left,.04f,v0,side,alpha,-nx,0,-nz);
                streamVertex(sink,matrix,floorL,.15f,v0,side,alpha,-nx,0,-nz);
                streamVertex(sink,matrix,nextFloorL,.15f,v1,side,alpha,-nx,0,-nz);
                streamVertex(sink,matrix,bl,.04f,v1,side,alpha,-nx,0,-nz);
                streamVertex(sink,matrix,a.right,.96f,v0,side,alpha,nx,0,nz);
                streamVertex(sink,matrix,br,.96f,v1,side,alpha,nx,0,nz);
                streamVertex(sink,matrix,nextFloorR,.85f,v1,side,alpha,nx,0,nz);
                streamVertex(sink,matrix,floorR,.85f,v0,side,alpha,nx,0,nz);
            }
        } finally {
            stack.pop();
        }
    }

    private static void streamVertex(VertexConsumer sink,Matrix4f matrix,V pos,float u,float v,int color,int alpha,
                                     float nx,float ny,float nz) {
        sink.vertex(matrix,(float)pos.x,(float)pos.y,(float)pos.z)
            .color(color>>16&255,color>>8&255,color&255,alpha)
            .texture(u,v).overlay(655360).light(LIGHT).normal(nx,ny,nz);
    }

    private static void drawMeteorField(WorldRenderContext ctx,V camera,V center,double time,double blend) {
        double interval=.83;
        long latest=(long)(time/interval);
        for(long i=Math.max(0,latest-4);i<=latest;i++) {
            double age=time-i*interval;
            double flight=1.38+noise(i*4.18+1)*.37;
            double px=(noise(i*2.11+4)-.5)*49;
            if(Math.abs(px)<2.6)px+=Math.copySign(2.6,px);
            V ground=center.plus(px,.012,(noise(i*4.51+2)-.5)*58);
            double half=.43+.24*noise(i*6.3);
            if(age<flight) {
                double p=age/flight;
                V rock=ground.plus((1-p)*8.8,half+26*(1-p*p),-(1-p)*5.5);
                var spin=new Quaternionf().rotateXYZ((float)(i*.73+age*3.1),(float)(i*.48+age*2.2),(float)(.46+age*3.8));
                V tail=rock.plus(2.85,6.2,-2.03);
                PrismEffects.bar(ctx,camera,rock,tail,PrismEffects.FIRE,.72,.38,blend*Math.min(1,.24+age*5));
                for(int k=1;k<6;k++) {
                    double f=k/6d;
                    V coal=between(rock,tail,f).plus(.25*Math.sin(i+k*5),0,.19*Math.cos(i+k*8));
                    double size=(1-f)*.27+.045;
                    box(ctx,camera,coal,GOLD_VOLUME,size,size,size,spin,blend*(1-f));
                }
                box(ctx,camera,rock,METEOR,half*2,half*2,half*2,spin,blend);
                if(p>.52) {
                    double w=.88+1.4*ease((p-.52)/.48);
                    plane(ctx,camera,ground,RING,w,w,new Quaternionf().rotateX((float)-Math.PI/2),
                        0xff723c,blend*.61*ease((p-.52)/.48));
                }
            } else {
                double ageOnGround=age-flight;
                if(ageOnGround<1.15)eruption(ctx,camera,ground,ageOnGround,half*1.68,i,blend,false);
            }
        }
    }

    private static void eruption(WorldRenderContext ctx,V camera,V center,double elapsed,double scale,double seed,
                                 double alpha,boolean major) {
        if(elapsed<0 || elapsed>1.22)return;
        double p=elapsed/1.22;
        double opacity=alpha*(1-ease((p-.39)/.61));
        double r=scale*(.5+3.3*p);
        plane(ctx,camera,center.plus(0,.012,0),RING,r*2,r*2,
            new Quaternionf().rotateX((float)-Math.PI/2),0xffaa69,opacity*.78);
        int count=major?18:9;
        for(int j=0;j<count;j++){
            double angle=j*Math.PI*2/count+seed*.47;
            double reach=(.61+1.18*noise(j+seed))*(.3+3.1*p)*scale;
            double height=.17+Math.sin(p*Math.PI)*scale*(.75+1.8*noise(j*5+seed));
            var chunk=radial(center,reach,height,angle);
            double size=scale*(.23+noise(j*2+seed)*.34)*(1-p*.48);
            var turn=new Quaternionf().rotateXYZ((float)(angle+p*4),(float)(angle-p*3),(float)(p*9));
            box(ctx,camera,chunk,j%4==0?GOLD_VOLUME:METEOR,size,size*(j%3==0?2:1.1),size,turn,opacity);
        }
        if(major) for(int j=0;j<9;j++) {
            double angle=j*2.39996;
            double height=scale*(.45+noise(j+seed)*.85)*ease(p*7)*(1-ease((p-.50)/.50));
            V spike=radial(center,scale*(1.3+.21*j),height/2,angle);
            box(ctx,camera,spike,METEOR,scale*.48,height,scale*.50,
                new Quaternionf().rotateY((float)angle).rotateX(-.30f),opacity*.92);
        }
    }

    private static void drawRainField(WorldRenderContext ctx,V camera,V center,double time,double blend) {
        var up=new Quaternionf().rotateX((float)-Math.PI/2);
        for(int i=0;i<54;i++) {
            double phase=(time*(.64+.25*noise(i+1))+noise(i*2.31))%1;
            if(phase<.75)continue;
            double age=(phase-.75)/.25;
            double x=(noise(i*3.37+1)-.5)*58, z=(noise(i*7.89+1)-.5)*67;
            double r=.12+1.01*age;
            plane(ctx,camera,center.plus(x,.018,z),RING,r,r,up,0xb4ddff,blend*(1-age)*.46);
        }
    }

    private static void drawVerdantField(WorldRenderContext ctx,V camera,V center,double time,double blend) {
        for(int i=0;i<8;i++) {
            double heading=i*Math.PI/4+noise(i+81)*.22;
            V root=radial(center,1.5,.068,heading);
            double spread=16+noise(i+4)*10;
            vine(ctx,camera,root,heading,spread,.20,.54,time+i*.86,blend*.88,i,10);
        }

        for(int kind=0;kind<2;kind++)for(int i=0;i<72;i++) {
            if((i%5==0)!=(kind==0))continue;
            double age=(time*(.10+.11*noise(i+7))+noise(i*2.43))%1;
            double heading=i*2.39996+time*(.21+(i%4)*.034)+age*.70;
            var p=radial(center,3.2+25.8*noise(i+42),.38+10.4*age,heading);
            double w=.25+noise(i+11)*.34;
            Quaternionf flip=new Quaternionf().rotateXYZ((float)(heading+2.4*age),(float)(6.3*age+noise(i)*2),(float)(.62+heading));
            plane(ctx,camera,p,i%5==0?LEAF:PETAL,w,w*.79,flip,0xffffff,
                blend*Math.sin(age*Math.PI)*(.7+(i%3)*.09));
        }
    }

    private static void vine(WorldRenderContext ctx,V camera,V root,double angle,double reach,double thickness,
                             double height,double shift,double opacity,int seed,int segments) {
        if(opacity<.015||reach<.02)return;
        double dx=Math.cos(angle), dz=Math.sin(angle);
        V previous=root;
        V[] leaves=new V[segments/3];
        double[] tilts=new double[leaves.length];
        for(int j=1;j<=segments;j++) {
            double p=j/(double)segments;
            double side=(Math.sin(p*5.8+shift*.42+seed)-Math.sin(shift*.42+seed))*1.05*p;
            double lift=height*Math.sin(Math.PI*p)*(.62+.38*Math.cos(shift*.75+j*.57));
            V node=root.plus(dx*reach*p-dz*side,.029+lift,dz*reach*p+dx*side);
            double taper=thickness*(1.13-.57*p);
            stem(ctx,camera,previous,node,taper,VINE,opacity);
            if(j%3==0) {
                double sign=(j+seed)%2==0?1:-1;
                double tilt=angle+sign*(.65+p*.71);
                V leaf=node.plus(Math.cos(tilt)*.46,.21,Math.sin(tilt)*.46);
                stem(ctx,camera,node,leaf,taper*.70,VINE,opacity);
                leaves[j/3-1]=leaf;
                tilts[j/3-1]=tilt;
            }
            previous=node;
        }
        for(int i=0;i<leaves.length;i++)
            plane(ctx,camera,leaves[i],LEAF,.71,.64,
                new Quaternionf().rotateY((float)(-tilts[i])).rotateX(-.96f),0xffffff,opacity);
    }

    private static void drawPlateAttack(WorldRenderContext ctx,V camera,TrialClient.AttackCue cue,float delta) {
        double age=(ctx.world().getTime()+delta-cue.start())/20d;
        var motion=cue.motion();
        if(age<0||age>motion.length+.085)return;
        var packet=cue.packet();
        var start=new V(packet.x(),packet.floor(),packet.z());
        var end=new V(packet.targetX(),packet.floor(),packet.targetZ());
        double heading=Math.atan2(end.z-start.z,end.x-start.x);
        double after=age-motion.hit;
        switch(motion) {
            case NORMAL_RUSH,NORMAL_CLAW -> {
                var strike=between(start,end,motion==PlateChoreography.NORMAL_RUSH?.84:.76);
                if(after<0&&age>.88) {
                    double zoom=ease((age-.88)/(motion.hit-.88));
                    V course=between(start,strike,zoom);
                    for(int i=0;i<8;i++) {
                        V path=between(course,start,i*.08).plus(0,.9+(i%3)*.37,0);
                        box(ctx,camera,path,GOLD_VOLUME,.18,.13,.63,
                            new Quaternionf().rotateY((float)(Math.PI/2-heading)),zoom*(1-i/9d)*.72);
                    }
                } else {
                    eruption(ctx,camera,strike,after,.66,3,.73,false);
                    if(motion==PlateChoreography.NORMAL_CLAW && after>=0 && after<.47) {
                        double sweep=ease(after/.47);
                        for(int i=0;i<3;i++) {
                            V base=strike.plus(-Math.sin(heading)*(.35*i-.6),.55+.38*i,Math.cos(heading)*(.35*i-.6));
                            V tip=base.plus(Math.cos(heading)*(1.15+sweep),-.44-.50*sweep,Math.sin(heading)*(1.15+sweep));
                            stem(ctx,camera,base,tip,.09+.06*(1-sweep),GOLD_VOLUME,(1-sweep)*.92);
                        }
                    }
                }
            }
            case FIRE_SMASH -> {
                double unit=packet.blockPerUnit();
                var crater=between(start,end,.32).plus(
                    unit*(23*Math.cos(heading)-42*Math.sin(heading)),0,
                    unit*(23*Math.sin(heading)+42*Math.cos(heading)));
                if(after<0) {
                    double w=1.8+4.4*ease(age/motion.hit);
                    plane(ctx,camera,crater,RING,w,w,new Quaternionf().rotateX((float)-Math.PI/2),0xf57844,.66);
                } else {
                    eruption(ctx,camera,crater,after,1.33,5,1,true);
                    double dist=Math.hypot(end.x-crater.x,end.z-crater.z);
                    for(int i=1;i<=5;i++) {
                        V split=between(crater,end,i/5d);
                        eruption(ctx,camera,split,after-i*dist*.015,.68+i*.072,5+i,.92,i==5);
                    }
                }
            }
            case FIRE_LUNGE -> {
                if(after>=0)eruption(ctx,camera,between(start,end,.84),after,.73,4,.87,false);
            }
            case WATER_SURF -> {
                if(age>.80&&age<1.75) {
                    double travel=ease((age-.92)/.80);
                    var wake=between(start,between(start,end,.76),travel);
                    waves(ctx,camera,wake,heading,age-.80,.54,false);
                }
                if(age>=1.73)waves(ctx,camera,between(start,end,.76),heading,age-1.73,1.42,true);
            }
            case WATER_THUNDER -> {
                if(after>-.21)waves(ctx,camera,end,heading,after+.21,.63,false);
            }
            case GRASS_VINES,GRASS_SWEEP -> {
                double grow=ease((age-.63)/(motion.hit-.63));
                double fade=1-ease((after+.04)/1.22);
                if(grow<.01||fade<.01)return;
                double distance=Math.hypot(end.x-start.x,end.z-start.z);
                for(int i=-2;i<=2;i++) {
                    V foot=start.plus(-Math.sin(heading)*i*.72,.035,Math.cos(heading)*i*.72);
                    vine(ctx,camera,foot,heading+i*.085,Math.min(distance,20)*grow,.28,1.92*grow,age*3.8+i,fade,i+13,13);
                }
                int count=motion==PlateChoreography.GRASS_VINES?10:5;
                for(int i=0;i<count;i++) {
                    var root=radial(end,3.5,.025,i*2.39996);
                    vine(ctx,camera,root,i*2.39996+Math.PI,2.9*ease((after+.15)/.45),
                        .25,2.5*grow,age*5,fade*.93,i,7);
                }
            }
        }
    }

    private static void waves(WorldRenderContext ctx,V camera,V center,double heading,double age,double strength,boolean breach) {
        int fronts=breach?3:2;
        for(int ring=0;ring<fronts;ring++) {
            double time=(age-ring*.24)/1.21;
            if(time<=0 || time>=1)continue;
            double expand=.34+time*(breach?5.9:2.5);
            double visible=ease(time*11)*(1-ease((time-.52)/.48));
            double crest=(breach?2.8:1.12)*Math.sin(Math.PI*time)*strength;
            for(int i=-5;i<=5;i++) {
                double angle=heading+i*(breach?.24:.35);
                double lift=crest*(1-.48*Math.abs(i)/5);
                V shoulder=radial(center,expand,.025+lift*.37,angle);
                Quaternionf curve=new Quaternionf().rotateY((float)(Math.PI/2-angle)).rotateX((float)(-.24+time*.68));
                double width=expand*(breach?.245:.35)+.27;
                box(ctx,camera,shoulder,WAVE_VOLUME,width,Math.max(.04,lift*.8),.66*strength,curve,visible*.91);
                V lip=radial(center,expand+.20,.07+lift*.86,angle);
                box(ctx,camera,lip,FOAM_VOLUME,width*.85,.19*strength,.38,curve,visible*.99);
            }
        }
    }

    private static V between(V start,V end,double ratio) {
        return new V(start.x+(end.x-start.x)*ratio,start.y+(end.y-start.y)*ratio,start.z+(end.z-start.z)*ratio);
    }

    private static void stem(WorldRenderContext ctx,V camera,V start,V end,double width,Identifier material,double alpha) {
        double dx=end.x-start.x,dy=end.y-start.y,dz=end.z-start.z;
        double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(length<.015)return;
        var axis=new Quaternionf().rotationTo(0,0,1,(float)(dx/length),(float)(dy/length),(float)(dz/length));
        box(ctx,camera,between(start,end,.5),material,width,width,length+width*.22,axis,alpha);
    }

    private record VolumeFace(int u,int v,int c0,int c1,int c2,int c3,int tint,float nx,float ny,float nz) {}
    private static final VolumeFace[] VOLUME_FACES={
        new VolumeFace(8,8,3,1,0,2,0xeee9eb,0,0,-1),
        new VolumeFace(24,8,6,4,5,7,0xd3ced1,0,0,1),
        new VolumeFace(0,8,7,5,1,3,0xeee9eb,1,0,0),
        new VolumeFace(16,8,2,0,4,6,0xd3ced1,-1,0,0),
        new VolumeFace(8,0,2,6,7,3,0xffffff,0,1,0),
        new VolumeFace(16,0,4,0,1,5,0xa2a2a2,0,-1,0)
    };

    static void box(WorldRenderContext ctx,V camera,V center,Identifier material,
                            double width,double height,double length,Quaternionf spin,double alpha) {
        if(alpha<.014||width<.015||height<.015||length<.015)return;
        var stack=ctx.matrixStack();
        stack.push();
        try {
            stack.translate(center.x-camera.x,center.y-camera.y,center.z-camera.z);
            stack.multiply(spin);
            var matrix=stack.peek().getPositionMatrix();
            var sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(material));
            float x=(float)width/2,y=(float)height/2,z=(float)length/2;
            int opacity=(int)(Math.min(1,alpha)*255);
            var normal=new org.joml.Vector3f();
            for(var face:VOLUME_FACES) {
                float u=face.u/32f, v=face.v/16f;
                spin.transform(normal.set(face.nx,face.ny,face.nz));
                boxVertex(sink,matrix,face.c0,x,y,z,u,v,face.tint,opacity,normal);
                boxVertex(sink,matrix,face.c1,x,y,z,u,v+.5f,face.tint,opacity,normal);
                boxVertex(sink,matrix,face.c2,x,y,z,u+.25f,v+.5f,face.tint,opacity,normal);
                boxVertex(sink,matrix,face.c3,x,y,z,u+.25f,v,face.tint,opacity,normal);
            }
        } finally {
            stack.pop();
        }
    }

    private static void boxVertex(VertexConsumer sink,Matrix4f matrix,int corner,float x,float y,float z,float u,float v,
                                  int color,int opacity,org.joml.Vector3f normal) {
        sink.vertex(matrix,(corner&1)==0?-x:x,(corner&2)==0?-y:y,(corner&4)==0?-z:z)
            .color(color>>16&255,color>>8&255,color&255,opacity)
            .texture(u,v).overlay(655360).light(LIGHT)
            .normal(normal.x,normal.y,normal.z);
    }

    private static void quad(WorldRenderContext ctx,V camera,V p,Identifier texture,double width,double height,double rotation,int tint,double alpha) {
        plane(ctx,camera,p,texture,width,height,new Quaternionf(ctx.camera().getRotation()).rotateZ((float)rotation),tint,alpha);
    }

    private static void plane(WorldRenderContext ctx,V camera,V p,Identifier texture,double width,double height,
                              Quaternionf orientation,int tint,double alpha) {
        planeRegion(ctx,camera,p,texture,width,height,orientation,tint,alpha,0,0,1,1);
    }

    private static void planeRegion(WorldRenderContext ctx,V camera,V p,Identifier texture,double width,double height,
                              Quaternionf orientation,int tint,double alpha,float u0,float v0,float u1,float v1) {
        if(alpha<.012 || width<.005 || height<.005) return;
        MatrixStack stack=ctx.matrixStack();
        stack.push();
        try {
            stack.translate(p.x-camera.x,p.y-camera.y,p.z-camera.z);
            stack.multiply(orientation);
            Matrix4f matrix=stack.peek().getPositionMatrix();
            VertexConsumer sink=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(texture));
            float x=(float)width/2,y=(float)height/2;
            int a=(int)(Math.min(1,alpha)*255);
            vertex(sink,matrix,-x,y,u0,v0,tint,a);
            vertex(sink,matrix,-x,-y,u0,v1,tint,a);
            vertex(sink,matrix,x,-y,u1,v1,tint,a);
            vertex(sink,matrix,x,y,u1,v0,tint,a);
        } finally {
            stack.pop();
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f m,float x,float y,float u,float v,int color,int alpha) {
        out.vertex(m,x,y,0).color(color>>16&255,color>>8&255,color&255,alpha)
            .texture(u,v).overlay(655360).light(LIGHT).normal(0,0,1);
    }

    private static double limit(double value,double min,double max){return Math.max(min,Math.min(max,value));}
    private static double ease(double a){double t=limit(a,0,1);return t*t*(3-2*t);}
    private static Identifier texture(String name){return Identifier.of("gospel_ascension","textures/"+name+".png");}
}
