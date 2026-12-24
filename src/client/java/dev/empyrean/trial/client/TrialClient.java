package dev.empyrean.trial.client;

import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.ArenaImpact;
import dev.empyrean.trial.client.finale.TrialCameraClient;

import dev.empyrean.trial.PlateChoreography;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.Trials;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.client.mixin.FluteModelPredicateInvoker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;
import net.minecraft.util.math.Vec3d;

public final class TrialClient implements ClientModInitializer {
    private static int phase;

    public static int phase() { return phase; }
    private static int phaseTicks;
    private static String intermissionLine="";
    private static boolean hudPage;
    private static boolean gospelNight;
    private static int focus=-1;
    private static Vec3d audienceAnchor;
    private static SpotlightFrame spotlightFrame;

    public record SpotlightFrame(float footX,float footY,float sourceX,float sourceY) {}

    public static void cacheSpotlight(SpotlightFrame frame) { spotlightFrame=frame; }
    private static int spotlightTicks;
    private static VeilEffect veil;
    private static PlateField field;
    private static AttackCue attack;
    private static int weatherBoltId=-128;

    public record AttackCue(PlateChoreography motion,TrialPackets.PlateCue packet,long start) {}

    public static AttackCue attackCue() { return plateField()==null?null:attack; }

    private record Tint(Vec3d sky,Vec3d haze,double weight,double storm) {
        static Tint of(Vec3d sky,Vec3d haze,double storm){return new Tint(sky,haze,1,storm);}
        Tint mix(Tint to,double t){
            return new Tint(sky.lerp(to.sky,t),haze.lerp(to.haze,t),weight+(to.weight-weight)*t,storm+(to.storm-storm)*t);
        }
        Vec3d apply(Vec3d vanilla,boolean fog){return vanilla.multiply(1-weight).add(fog?haze:sky);}
    }
    private static final Tint DUSK=new Tint(Vec3d.ZERO,Vec3d.ZERO,0,0),
        NORMAL=new Tint(new Vec3d(.006,.008,.017),new Vec3d(.027,.022,.026),.165,0),
        FIRE=Tint.of(new Vec3d(.69,.143,.093),new Vec3d(.64,.245,.115),0),
        WATER=Tint.of(new Vec3d(.085,.25,.43),new Vec3d(.24,.39,.51),1),
        GRASS=Tint.of(new Vec3d(.22,.51,.30),new Vec3d(.45,.64,.37),0),
        NIGHT=Tint.of(new Vec3d(.058,.041,.15),new Vec3d(.13,.10,.24),0);
    private static final double SKY_BLEND=60;
    private static Tint tintFrom=DUSK,tintTo=DUSK;
    private static long tintStart;
    private static float nightFrom;
    private static double hourFrom;
    private static long hourStart=Long.MIN_VALUE/2;
    private static double hourTo=Double.NaN;

    private static double skyBlend(float delta,long start) {
        var world=MinecraftClient.getInstance().world;
        if(world==null)return 1;
        double f=Math.clamp((world.getTime()+delta-start)/SKY_BLEND,0,1);
        return f*f*(3-2*f);
    }

    private static Tint tint(float delta) {
        double t=skyBlend(delta,tintStart);
        return t>=1?tintTo:tintFrom.mix(tintTo,t);
    }

    private static void updateSky(ClientWorld world) {
        if(world==null || !inRealm()){
            tintFrom=tintTo=DUSK;
            nightFrom=0;
            hourTo=Double.NaN;
            hourStart=Long.MIN_VALUE/2;
            return;
        }
        double called=hour();
        if(!Double.isNaN(hourTo)){
            long ahead=Math.floorMod(Math.round(called-hourTo),24000L);
            if(ahead>600 && ahead<23400){
                hourFrom=skyTime();
                hourStart=world.getTime();
            }
        }
        hourTo=called;
        var plate=plateField();
        Tint next=gospelNight?NIGHT:plate==null?DUSK:switch(plate.packet().kind()){
            case TrialPackets.Field.NORMAL -> NORMAL;
            case TrialPackets.Field.FIRE -> FIRE;
            case TrialPackets.Field.WATER -> WATER;
            case TrialPackets.Field.GRASS -> GRASS;
            default -> DUSK;
        };
        if(next==tintTo)return;
        nightFrom=nightStrength(0);
        tintFrom=tint(0);
        tintTo=next;
        tintStart=world.getTime();
    }

    public static float stormIntensity(float delta) {
        return inRealm()?(float)tint(delta).storm:0;
    }

    public static boolean skyTinted() {
        return inRealm() && (tintTo!=DUSK || skyBlend(0,tintStart)<1);
    }

    public static Vec3d palette(Vec3d vanilla,float delta,boolean haze) {
        return skyTinted()?tint(delta).apply(vanilla,haze):vanilla;
    }

    public record PlateField(TrialPackets.Field packet,long start) {}
    public static PlateField plateField() { return phase==Trials.BATTLE&&inRealm()?field:null; }

    public record VeilEffect(TrialPackets.Veil packet,long start,long released) {}
    private static Perspective previousPerspective;
    private static boolean previousHudHidden;
    private static final int SCORE_TICKS=3442;
    private static final long SUNSET=12500L;
    private static final float CLOUD_HEIGHT=177f;

    @Override public void onInitializeClient() {
        for(String command:java.util.List.of("arceus_trial_settings","empyrean_settings"))
            net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal(command).executes(ctx -> {
                var mc = ctx.getSource().getClient();
                mc.send(() -> mc.setScreen(new TrialOptionsScreen(null)));
                return 1;
            })));
        FluteModelBaking.register();
        SongScreen.register();
        PlushModelBaking.register();
        dev.empyrean.trial.client.fx.BlockPortals.register();
        GospelBalmClient.register();
        WorldRenderEvents.AFTER_ENTITIES.register(IntroOrbRenderer::render);
        HudRenderCallback.EVENT.register((ctx,tick)->drawDialogueHud(ctx));
        DimensionRenderingRegistry.registerDimensionEffects(TrialMod.id("sky"),new DimensionEffects.Overworld(){
            @Override public float getCloudsHeight(){

                float night=nightStrength(MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false));
                return introActive()||night>.99f?Float.NaN:CLOUD_HEIGHT-90*night;
            }
            @Override public Vec3d adjustFogColor(Vec3d base,float sun) {
                return palette(super.adjustFogColor(base,sun),
                    MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false),true);
            }
            @Override public float[] getFogColorOverride(float angle,float tickDelta) {
                var vanilla=super.getFogColorOverride(angle,tickDelta);
                if(vanilla==null||!skyTinted())return vanilla;
                float night=nightStrength(tickDelta);
                if(night>.99f)return null;
                var glow=palette(new Vec3d(vanilla[0],vanilla[1],vanilla[2]),tickDelta,true);
                return new float[]{(float)glow.x,(float)glow.y,(float)glow.z,vanilla[3]*(1-night)};
            }
        });
        FluteModelPredicateInvoker.empyreanRegister(Registries.ITEM.get(TrialMod.id("empyrean_flute")),
            TrialMod.id("playing"),(stack,world,user,seed)->
                user!=null&&user.isUsingItem()&&user.getActiveItem()==stack ? 1f : 0f);
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Scene.ID,
            (scene,context) -> context.client().execute(()->receive(context.client(),scene)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Line.ID,
            (packet,context)->context.client().execute(()->CinematicDialogue.say(packet.speaker(),packet.text())));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Tip.ID,
            (packet,context)->context.client().execute(()->HudTips.receive(packet)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Abilities.ID,
            (packet,context)->context.client().execute(()->AbilityHud.receive(packet)));
        ClientTickEvents.END_CLIENT_TICK.register(client->AbilityHud.tick());
        ClientTickEvents.END_CLIENT_TICK.register(BattlePortraitSync::tick);
        ArenaAtmosphere.register();
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Voice.ID,
            (packet,context)->context.client().execute(()->showCombatCaption(context.client(),packet.key())));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Veil.ID,
            (packet,context)->context.client().execute(()->receiveVeil(context.client(),packet)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Field.ID,
            (packet,context)->context.client().execute(()->receiveField(context.client(),packet)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.PlateCue.ID,
            (packet,context)->context.client().execute(()->receiveAttack(context.client(),packet)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Impact.ID,
            (packet,context)->context.client().execute(()->ArenaImpactClient.receive(context.client(),plateField(),packet)));
        ClientPlayNetworking.registerGlobalReceiver(TrialPackets.Counter.ID,
            (packet,context)->context.client().execute(()->dev.empyrean.trial.client.fx.CheeseCounterFx.receive(context.client(),packet)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->client.execute(()->{
            TrialAmbience.stop(client);
            reset(client);
            HudTips.clear();
            AbilityHud.clear();
        }));
        ClientTickEvents.END_CLIENT_TICK.register(TrialClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(TrialAmbience::tick);
    }

    public static boolean dialogueOpen() {
        return MinecraftClient.getInstance().currentScreen instanceof AudienceScreen;
    }

    public static boolean inRealm() {
        var client=MinecraftClient.getInstance();
        return client!=null && client.world!=null && client.world.getRegistryKey().equals(TrialMod.REALM);
    }

    public static boolean balmActive() { return phase==Trials.BALM && inRealm(); }

    public static boolean introActive() {
        return phase==Trials.ORB && inRealm();
    }

    public static double spotlightStrength(float delta) {
        return Math.max(0,Math.min(1,(spotlightTicks+(phase==Trials.AUDIENCE?delta:-delta))/12d));
    }

    public static Vec3d spotlightPosition() {
        var world=MinecraftClient.getInstance().world;
        if(world!=null && focus>=0 && world.getEntityById(focus) instanceof com.cobblemon.mod.common.entity.pokemon.PokemonEntity boss)
            audienceAnchor=boss.getPos();
        return audienceAnchor;
    }

    public static VeilEffect veil() { return veil; }

    private static void receiveVeil(MinecraftClient client,TrialPackets.Veil packet) {
        if(!inRealm())return;
        long tick=client.world.getTime();
        if(packet.kind()==TrialPackets.Veil.CLEAR) {
            if(veil!=null)veil=new VeilEffect(veil.packet(),veil.start(),tick);
        } else {
            veil=new VeilEffect(packet,tick,-1);
        }
        TrialCameraClient.veil(packet);
    }

    public static boolean gospelNightActive() {
        return gospelNight && inRealm();
    }

    public static float nightStrength(float delta) {
        if(!inRealm())return 0f;
        float to=tintTo==NIGHT?1:0;
        return nightFrom==to?to:nightFrom+(to-nightFrom)*(float)skyBlend(delta,tintStart);
    }

    private static boolean isScoring() { return phase==Trials.ORIGIN; }

    private static double hour() {

        if(phase==Trials.KNEELING || phase==Trials.BLESSING)return Double.isNaN(hourTo)?18000L:hourTo;
        if(isScoring())return (gospelNight?18000L:SUNSET)+(phaseTicks*24000d)/SCORE_TICKS;
        return SUNSET+5500d*nightStrength(0);
    }

    public static long skyTime() {
        double to=Double.isNaN(hourTo)?hour():hourTo,t=skyBlend(0,hourStart);
        return Math.round(t>=1?to:hourFrom+Math.floorMod(Math.round(to-hourFrom),24000L)*t);
    }

    private static void receiveField(MinecraftClient client,TrialPackets.Field packet) {
        if(!inRealm() || phase!=Trials.BATTLE)return;
        if(field!=null&&field.packet().equals(packet))return;
        field=new PlateField(packet,client.world.getTime());
        attack=null;
        ArenaImpactClient.clear();
    }

    private static void receive(MinecraftClient client,TrialPackets.Scene scene) {
        boolean wasScoring=isScoring();
        if(phase!=scene.phase())CinematicDialogue.clear();
        phase=scene.phase();
        intermissionLine=phase==Trials.INTERMISSION?scene.text():"";
        if(phase!=Trials.BALM)GospelBalmClient.clear();
        gospelNight=scene.gospelNight();
        introView(client,introActive());
        if(phase!=Trials.BATTLE)clearField();
        if(scene.light()) {
            focus=scene.focus();
            if(client.player!=null) {
                double lane=ArenaLayout.laneCenter(client.player.getX());
                audienceAnchor=new Vec3d(lane,226,ArenaLayout.BOSS_Z+.5);
            }
        } else if(phase==Trials.AUDIENCE) {
            spotlightFrame=null;
            focus=-1;
            audienceAnchor=null;
            spotlightTicks=0;
        }
        if(phase==Trials.OUTSIDE) {
            spotlightFrame=null;
            focus=-1;
            audienceAnchor=null;
            spotlightTicks=0;
            veil=null;
        }
        if(wasScoring!=isScoring())phaseTicks=0;
        if(phase==Trials.BALM && scene.page()<0){
            client.setScreen(new dev.empyrean.trial.client.finale.TrialGuide.BalmScreen(scene.serial()));
            return;
        }
        if(scene.text().isEmpty()||phase==Trials.INTERMISSION) {
            if(client.currentScreen instanceof AudienceScreen)TrialCameraClient.showDialogue(client,null,scene);
            return;
        }
        TrialCameraClient.showDialogue(client,new AudienceScreen(scene),scene);
        TrialCameraClient.scene(scene);
    }

    private static void drawDialogueHud(DrawContext context) {
        var client=MinecraftClient.getInstance();
        if(client.currentScreen instanceof AudienceScreen)return;
        String line=inRealm() && phase==Trials.INTERMISSION?intermissionLine:"";
        if(!line.isEmpty()){
            hudPage=true;
            CinematicDialogue.drawPage(context,line.hashCode(),CinematicDialogue.ARCEUS,line,null,false);
            return;
        }
        if(hudPage){hudPage=false;CinematicDialogue.pageClosed();}
        int height=context.getScaledWindowHeight();

        int lift=phase==Trials.BATTLE && inRealm()?Math.clamp(height/4,64,112)-55:0;
        CinematicDialogue.drawTimed(context,lift,battleRows());
    }

    static int battleRows() {
        var battle=com.cobblemon.mod.common.client.CobblemonClient.INSTANCE.getBattle();
        if(battle==null)return 0;
        int rows=1;
        for(var side:battle.getSides()){
            int n=0;
            for(var actor:side.getActors())n+=actor.getActivePokemon().size();
            rows=Math.max(rows,n);
        }
        return rows;
    }

    private static void showCombatCaption(MinecraftClient client,String key) {
        String translation="dialogue.empyrean_trial."+key;
        if(!inRealm() || client.player==null || !Language.getInstance().hasTranslation(translation))return;
        var said=CinematicDialogue.split(Text.translatable(translation).getString(),CinematicDialogue.ARCEUS);
        CinematicDialogue.say(said[0],said[1]);
    }

    private static void introView(MinecraftClient client,boolean active) {
        var options=client.options;
        if(active && previousPerspective==null) {
            previousPerspective=options.getPerspective();
            previousHudHidden=options.hudHidden && !(client.currentScreen instanceof AudienceScreen page && page.hidHud);
            options.setPerspective(Perspective.FIRST_PERSON);
            options.hudHidden=true;
        } else if(!active && previousPerspective!=null) {
            options.setPerspective(previousPerspective);
            options.hudHidden=previousHudHidden;
            previousPerspective=null;
        }
    }

    private static void reset(MinecraftClient client) {
        phase=Trials.OUTSIDE;
        intermissionLine="";
        CinematicDialogue.clear();
        GospelBalmClient.clear();
        gospelNight=false;
        spotlightFrame=null;
        focus=-1;
        audienceAnchor=null;
        spotlightTicks=0;
        veil=null;
        clearField();
        phaseTicks=0;
        introView(client,false);
    }

    private static void clearField() {
        field=null;
        attack=null;
        ArenaImpactClient.clear();
    }

    private static void receiveAttack(MinecraftClient client,TrialPackets.PlateCue packet) {
        if(plateField()==null)return;
        var movement=PlateChoreography.byId(packet.move());
        if(movement!=null&&movement.field==field.packet().kind())
            attack=new AttackCue(movement,packet,client.world.getTime());
    }

    private static void tickWeather(ClientWorld world) {
        if(plateField()==null)return;
        long elapsed=world.getTime()-field.start();
        if(attack!=null) {
            long age=world.getTime()-attack.start();
            if(attack.motion()==PlateChoreography.WATER_THUNDER && age==Math.round(attack.motion().hit*20)) {
                var dest=attack.packet();
                weatherBolt(world,dest.targetX(),dest.floor(),dest.targetZ(),true);
            }
            if(age>Math.round(attack.motion().length*20)+3)attack=null;
        }
        if(field.packet().kind()==TrialPackets.Field.WATER && elapsed>=42 && (elapsed-42)%146==0) {
            double i=(elapsed-42)/146d+1;
            weatherBolt(world,field.packet().x()+30*Math.cos(2.39996*i),field.packet().y()-1,
                field.packet().z()+32*Math.sin(2.39996*i),false);
        }
    }

    private static void weatherBolt(ClientWorld world,double x,double y,double z,boolean attackBolt) {
        var bolt=EntityType.LIGHTNING_BOLT.create(world);
        if(bolt==null)return;
        bolt.setId(weatherBoltId--);
        bolt.setCosmetic(true);

        ((dev.empyrean.trial.client.mixin.PlateLightningAccessor)bolt).trial$setAmbientTick(1);
        if(!attackBolt) {
            var sound=TrialMod.SOUNDS.get(ArenaImpact.THUNDER.cue);
            MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(sound.getId(),
                SoundCategory.WEATHER,.19f,.76f,SoundInstance.createRandom(),false,0,
                SoundInstance.AttenuationType.NONE,0,0,0,true));
        }
        bolt.refreshPositionAfterTeleport(x,y,z);
        world.addEntity(bolt);
    }

    private static void tick(MinecraftClient client) {
        if(phase==Trials.ORB || previousPerspective!=null)introView(client,introActive());
        GospelBalmClient.tick(client);
        updateSky(client.world);
        OriginCosmos.tick(client.world);
        var activePlate=plateField();
        ArenaStoneClient.tick(client.world,activePlate);
        ArenaImpactClient.tick(client,activePlate);
        if(!inRealm()) {
            if(phase!=Trials.OUTSIDE && client.world!=null && !(client.currentScreen instanceof AudienceScreen))reset(client);
            return;
        }
        if(phase==Trials.AUDIENCE&&audienceAnchor!=null)spotlightTicks=Math.min(12,spotlightTicks+2);
        else spotlightTicks=Math.max(0,spotlightTicks-1);
        if(veil!=null&&veil.released()>=0&&client.world.getTime()-veil.released()>=13)veil=null;
        tickWeather(client.world);
        if(isScoring())phaseTicks++;
    }

    private static final class AudienceScreen extends Screen {
        private static final Identifier POOL=Identifier.of("gospel_ascension","textures/empyrean_light_pool.png");
        private final TrialPackets.Scene page;
        private boolean sent;
        AudienceScreen(TrialPackets.Scene page) {
            super(Text.translatable("gui.empyrean_trial.trial"));
            this.page=page;
        }

        @Override public void render(DrawContext context,int mouseX,int mouseY,float tickDelta) {
            int width=this.width,height=this.height;
            if(page.phase()!=Trials.ORB) {
                context.fill(0,0,width,height,page.light()?0x2c151624:0x15080e18);
                if(page.light())drawSpotlight(context,width,height);
            }

            String action=page.phase()==Trials.AUDIENCE?Text.translatable("gui.empyrean_trial.challenge_arceus").getString():Text.translatable("gui.empyrean_trial.continue").getString();

            String speaker=!page.voice().isEmpty()?page.voice():page.phase()==Trials.AFTERMATH?CinematicDialogue.EMPYREAN:CinematicDialogue.ARCEUS;
            CinematicDialogue.drawPage(context,page.serial(),speaker,page.text(),action,
                mouseY>height-CinematicDialogue.bar(height)-60);
        }

        private boolean hidHud;

        @Override protected void init() {
            super.init();
            var options=MinecraftClient.getInstance().options;
            if(!options.hudHidden){hidHud=true;options.hudHidden=true;}
        }

        @Override public void removed() {
            CinematicDialogue.pageClosed();
            if(hidHud && !introActive())MinecraftClient.getInstance().options.hudHidden=false;
            hidHud=false;
            super.removed();
        }

        private static void drawSpotlight(DrawContext context,int width,int height) {
            var aim=spotlightFrame;
            if(aim!=null && (!Float.isFinite(aim.footX())||!Float.isFinite(aim.footY())
                ||aim.footX()<.08f||aim.footX()>.92f||aim.footY()<.20f||aim.footY()>.86f))aim=null;
            float x=width*(aim==null?.50f:aim.footX());
            float y=height*(aim==null?.50f:aim.footY());
            RenderSystem.enableBlend();
            int pool=(int)(height*.41f);
            context.drawTexture(POOL,(int)x-pool/2,(int)y-pool/8,pool,pool/4,0f,0f,256,256,256,256);
            context.setShaderColor(1f,1f,1f,1f);
            RenderSystem.disableBlend();
        }

        private boolean advance() {
            if(!sent) {
                sent=true;
                ClientPlayNetworking.send(new TrialPackets.Advance(page.serial()));
            }
            return true;
        }
        @Override public boolean mouseClicked(double mouseX,double mouseY,int button) { return button==0 && advance(); }
        @Override public boolean keyPressed(int key,int scancode,int mods) { return key==257||key==32 ? advance() : super.keyPressed(key,scancode,mods); }
        @Override public boolean shouldPause(){return false;}
        @Override public boolean shouldCloseOnEsc(){return false;}
    }
}
