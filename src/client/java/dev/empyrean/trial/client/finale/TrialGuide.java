package dev.empyrean.trial.client.finale;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.gui.PokemonGuiUtilsKt;
import com.cobblemon.mod.common.client.gui.ProfileTransformType;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.pokemon.RenderablePokemon;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.TrialMod;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

public final class TrialGuide {

    record Entry(String move,Text name,Text text,String clip){}

    enum Boss {
        NORMAL("normal","guide.empyrean_trial.normal",0xe5c783,Set.of("empyrean_trial_boss"),.08f,false),
        FIRE("fire","guide.empyrean_trial.fire",0xff9871,Set.of("empyrean_trial_boss","fire-plate"),.26f,false),
        WATER("water","guide.empyrean_trial.water",0x87c8fa,Set.of("empyrean_trial_boss","water-plate"),.26f,false),
        GRASS("grass","guide.empyrean_trial.grass",0xb4db78,Set.of("empyrean_trial_boss","grass-plate"),.26f,false),
        GOSPEL("gospel","guide.empyrean_trial.gospel",0xf3cb75,Set.of("empyrean_trial_boss","gospel"),.26f,false),
        ORIGIN("origin","guide.empyrean_trial.origin",0xcbb7ff,Set.of("empyrean_trial_boss","origin_light"),.16f,true),
        EMPYREAN("empyrean","guide.empyrean_trial.empyrean",0xffc689,Set.of("mega","sky-final-boss"),.16f,true);

        final String id;
        final String title;
        final int color;
        final Set<String> aspects;
        final float vertical;
        final boolean wide;

        Boss(String id,String title,int color,Set<String> aspects,float vertical,boolean wide){
            this.id=id;
            this.title=title;
            this.color=color;
            this.aspects=aspects;
            this.vertical=vertical;
            this.wide=wide;
        }
    }

    static final int W=244, PAD=6, TITLE_H=14;
    static final int PREVIEW_X=6, PREVIEW_Y=22, PREVIEW_W=96, PREVIEW_H=82;
    static final int ROW_X=106, ROW_W=W-6-ROW_X, ROW_H=14, ABILITY_Y=22, MOVES_Y=40, ROW_STEP=16;
    static final int DESC_Y=108, DESC_PAD=6, LINE=10, BUTTON_W=52, BUTTON_H=16;
    static final int BODY_COLOR=0xffe6e6e6, MUTED=0xffb1b1b1, TITLE_COLOR=0xffffffff;

    private static final Identifier FRAME=TrialMod.id("tip/frame"), INSET=TrialMod.id("tip/inset"),
        TITLE=TrialMod.id("tip/title"), ROW=TrialMod.id("tip/row"), ROW_FOCUS=TrialMod.id("tip/row_focus"),
        ROW_HOVER=TrialMod.id("tip/row_hover"), SIGIL=TrialMod.id("tip/sigil"), BUTTON=TrialMod.id("tip/button"),
        BUTTON_HOVER=TrialMod.id("tip/button_hover"), CHECK=TrialMod.id("tip/check"),
        CHECK_HOVER=TrialMod.id("tip/check_hover"), CHECK_ON=TrialMod.id("tip/check_on");
    private static final Identifier TYPES=Identifier.of("cobblemon","textures/gui/types_small.png");
    private static final Identifier CATEGORIES=Identifier.of("cobblemon","textures/gui/categories.png");

    private static final EnumMap<Boss,RenderablePokemon> PORTRAITS=new EnumMap<>(Boss.class);
    private static final EnumMap<Boss,List<Entry>> ENTRIES=new EnumMap<>(Boss.class);
    private static final Set<Boss> SEEN=EnumSet.noneOf(Boss.class);
    private static boolean open, hideChecked, dragging;
    private static Boss page;
    private static FloatingState portraitState;
    private static int selected;
    private static float yaw=.52f;
    private static double dragX;

    private static float originX, originY, scale=1;
    private static int height;

    private TrialGuide(){}

    static void register(){
        for(String command:List.of("arceustrialtips","empyreantips"))
            ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->dispatcher.register(
            ClientCommandManager.literal(command).then(ClientCommandManager.literal("reset").executes(ctx->{
                TipPrefs.reset();
                SEEN.clear();
                ctx.getSource().sendFeedback(Text.translatable("tip.empyrean_trial.reset"));
                return 1;
            }))));
    }

    static void reset(){page=null;open=false;portraitState=null;dragging=false;}

    static void newRun(){reset();SEEN.clear();}

    static void tick(boolean enabled,Boss boss,boolean ready){
        if(!enabled || boss==null){reset();return;}
        if(page!=boss)reset();
        if(open || !ready)return;
        var client=MinecraftClient.getInstance();
        if(client.player==null || !(client.currentScreen instanceof BattleGUI))return;
        if(SEEN.contains(boss) || TipPrefs.hidden(boss.id))return;
        page=boss;
        portraitState=new FloatingState();
        selected=0;
        yaw=.52f;
        hideChecked=false;
        open=true;
    }

    public static boolean isOpen(){return open;}

    public static boolean key(MinecraftClient client,int key){
        if(!(client.currentScreen instanceof BattleGUI) || !open)return false;
        if(key==GLFW.GLFW_KEY_ESCAPE || key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_H)close();
        else if(key==GLFW.GLFW_KEY_UP)select(Math.max(0,selected-1));
        else if(key==GLFW.GLFW_KEY_DOWN)select(Math.min(entries(page).size()-1,selected+1));
        return true;
    }

    public static boolean click(double x,double y,int button){
        if(!open || page==null)return false;
        if(button!=0)return true;
        double px=(x-originX)/scale, py=(y-originY)/scale;
        var entries=entries(page);
        for(int i=0;i<entries.size();i++){
            if(inside(px,py,ROW_X,rowY(i),ROW_W,ROW_H)){select(i);return true;}
        }
        int foot=footY();
        if(inside(px,py,W-PAD-BUTTON_W,foot,BUTTON_W,BUTTON_H)){close();return true;}
        if(inside(px,py,PAD,foot,hideWidth(),BUTTON_H)){hideChecked=!hideChecked;return true;}
        if(inside(px,py,PREVIEW_X,PREVIEW_Y,PREVIEW_W,PREVIEW_H)){dragging=true;dragX=x;}
        return true;
    }

    private static void select(int index){
        selected=index;
        String clip=entries(page).get(index).clip();
        if(portraitState!=null && portraitState.getCurrentModel()!=null){

            portraitState.getActiveAnimations().clear();
            portraitState.addFirstAnimation(Set.of(clip));
        }
    }

    private static void close(){
        if(page!=null){
            SEEN.add(page);
            if(hideChecked)TipPrefs.hide(page.id);
        }
        reset();
    }

    static int rowY(int index){return index==0?ABILITY_Y:MOVES_Y+ROW_STEP*(index-1);}

    static int descHeight(int lines){return DESC_PAD+LINE+4+lines*LINE+DESC_PAD-2;}

    private static int footY(){return height-PAD-BUTTON_H;}

    private static int hideWidth(){
        return Math.min(W-2*PAD-BUTTON_W-3,15+MinecraftClient.getInstance().textRenderer.getWidth(Text.translatable("tip.empyrean_trial.hide")));
    }

    private static boolean inside(double x,double y,int left,int top,int w,int h){
        return x>=left && x<left+w && y>=top && y<top+h;
    }

    public static void draw(DrawContext draw){
        if(!open || page==null)return;
        var client=MinecraftClient.getInstance();
        if(!(client.currentScreen instanceof BattleGUI))return;
        var font=client.textRenderer;
        int sw=draw.getScaledWindowWidth(),sh=draw.getScaledWindowHeight();
        var entries=entries(page);
        int textWidth=W-2*PAD-2*DESC_PAD;
        int lines=0;
        for(var entry:entries)lines=Math.max(lines,font.wrapLines(entry.text(),textWidth).size());
        int descH=descHeight(lines);
        height=DESC_Y+descH+5+BUTTON_H+PAD;
        scale=Math.min(1f,Math.min((sw-12f)/W,(sh-12f)/height));
        originX=Math.round((sw-W*scale)/2f);
        originY=Math.round((sh-height*scale)/2f);
        double mouseX=client.mouse.getX()*sw/client.getWindow().getWidth();
        double mouseY=client.mouse.getY()*sh/client.getWindow().getHeight();
        double mx=(mouseX-originX)/scale, my=(mouseY-originY)/scale;
        if(dragging){
            if(GLFW.glfwGetMouseButton(client.getWindow().getHandle(),GLFW.GLFW_MOUSE_BUTTON_LEFT)!=GLFW.GLFW_PRESS)dragging=false;
            else{yaw+=(float)((mouseX-dragX)*.035);dragX=mouseX;}
        }

        var matrices=draw.getMatrices();
        matrices.push();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try{
            matrices.translate(originX,originY,190);
            matrices.scale(scale,scale,1);
            draw.drawGuiTexture(FRAME,0,0,W,height);

            Text title=Text.translatable(page.title);
            int tabW=Math.min(W-6,font.getWidth(title)+30);
            draw.drawGuiTexture(TITLE,3,4,tabW,TITLE_H);
            tint(page.color);
            draw.drawGuiTexture(SIGIL,7,6,9,9);
            untint();
            fit(draw,title,20,7,tabW-24,TITLE_COLOR);

            draw.drawGuiTexture(INSET,PREVIEW_X,PREVIEW_Y,PREVIEW_W,PREVIEW_H);
            draw.fill(PREVIEW_X+2,PREVIEW_Y+PREVIEW_H-22,PREVIEW_X+PREVIEW_W-1,PREVIEW_Y+PREVIEW_H-1,0xff4b4b4b);
            draw.fill(PREVIEW_X+2,PREVIEW_Y+PREVIEW_H-22,PREVIEW_X+PREVIEW_W-1,PREVIEW_Y+PREVIEW_H-21,0xff595959);
            drawPortrait(draw,PREVIEW_X+2,PREVIEW_Y+2,PREVIEW_W-3,PREVIEW_H-3);

            for(int i=0;i<entries.size();i++){
                var entry=entries.get(i);
                int y=rowY(i);
                var template=entry.move()==null?null:Moves.getByName(entry.move());
                int hue=template==null?page.color:template.getElementalType().getHue();
                tint(hue);
                draw.drawGuiTexture(ROW,ROW_X,y,ROW_W,ROW_H);
                untint();
                if(i==selected)draw.drawGuiTexture(ROW_FOCUS,ROW_X,y,ROW_W,ROW_H);
                else if(inside(mx,my,ROW_X,y,ROW_W,ROW_H))draw.drawGuiTexture(ROW_HOVER,ROW_X,y,ROW_W,ROW_H);
                if(template==null)draw.drawGuiTexture(SIGIL,ROW_X+3,y+2,9,9);
                else{
                    draw.drawTexture(TYPES,ROW_X+3,y+2,9,9,template.getElementalType().getTextureXMultiplier()*18f,0f,18,18,324,18);

                    if(font.getWidth(entry.name())<=ROW_W-15-22)
                        draw.drawTexture(CATEGORIES,ROW_X+ROW_W-19,y+3,12,8,0f,template.getDamageCategory().getTextureXMultiplier()*16f,24,16,24,48);
                }
                fit(draw,entry.name(),ROW_X+15,y+3,ROW_W-19,0xffffffff);
            }

            var entry=entries.get(selected);
            draw.drawGuiTexture(INSET,PAD,DESC_Y,W-2*PAD,descH);
            int tx=PAD+DESC_PAD, ty=DESC_Y+DESC_PAD;
            fit(draw,entry.name(),tx,ty,textWidth-font.getWidth(meta(entry))-4,TITLE_COLOR);
            Text meta=meta(entry);
            draw.drawTextWithShadow(font,meta,W-PAD-DESC_PAD-font.getWidth(meta),ty,MUTED);
            List<OrderedText> body=font.wrapLines(entry.text(),textWidth);
            for(int i=0;i<body.size();i++)draw.drawTextWithShadow(font,body.get(i),tx,ty+LINE+4+i*LINE,BODY_COLOR);

            int foot=footY();
            boolean hideHover=inside(mx,my,PAD,foot,hideWidth(),BUTTON_H);
            draw.drawGuiTexture(hideChecked?CHECK_ON:hideHover?CHECK_HOVER:CHECK,PAD+2,foot+4,9,9);
            fit(draw,Text.translatable("tip.empyrean_trial.hide"),PAD+15,foot+5,W-2*PAD-BUTTON_W-18,TITLE_COLOR);
            boolean closeHover=inside(mx,my,W-PAD-BUTTON_W,foot,BUTTON_W,BUTTON_H);
            draw.drawGuiTexture(closeHover?BUTTON_HOVER:BUTTON,W-PAD-BUTTON_W,foot,BUTTON_W,BUTTON_H);
            Text close=Text.translatable("tip.empyrean_trial.close");
            fit(draw,close,W-PAD-BUTTON_W+Math.max(3,(BUTTON_W-font.getWidth(close))/2),foot+4,BUTTON_W-6,0xffffffff);
            SEEN.add(page);
        }finally{
            untint();
            RenderSystem.disableBlend();
            matrices.pop();
        }
    }

    private static Text meta(Entry entry){
        if(entry.move()==null)return Text.translatable("tip.empyrean_trial.ability");
        var template=Moves.getByName(entry.move());
        if(template==null)return Text.empty();
        var category=template.getDamageCategory().getDisplayName().copy();
        if(template.getPower()>0)category.append("  "+(int)template.getPower());
        return category;
    }

    private static void tint(int rgb){
        RenderSystem.setShaderColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,1f);
    }

    private static void fit(DrawContext draw,Text label,int x,int y,int limit,int color) {
        var font=MinecraftClient.getInstance().textRenderer;
        float size=Math.clamp((float)limit/Math.max(1,font.getWidth(label)),.1f,1f);
        var matrices=draw.getMatrices();
        matrices.push();
        matrices.translate(x,y+4*(1-size),0);
        matrices.scale(size,size,1);
        draw.drawTextWithShadow(font,label,0,0,color);
        matrices.pop();
    }

    private static void untint(){RenderSystem.setShaderColor(1f,1f,1f,1f);}

    public static final class BalmScreen extends net.minecraft.client.gui.screen.Screen {
        private final int token;
        private final FloatingState state=new FloatingState();
        private int left,top;
        private float zoom;
        private boolean sent;
        public BalmScreen(int token){super(Text.translatable("tip.empyrean_trial.balm.title"));this.token=token;}
        @Override public boolean shouldPause(){return false;}
        @Override public void close(){
            if(!sent){
                sent=true;
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                    new dev.empyrean.trial.TrialPackets.Advance(token));
            }
            super.close();
        }
        @Override public boolean keyPressed(int key,int code,int mods){
            if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_SPACE){close();return true;}
            return super.keyPressed(key,code,mods);
        }
        @Override public boolean mouseClicked(double x,double y,int b){
            double u=(x-left)/zoom,v=(y-top)/zoom;
            if(b==0 && u>=86 && u<174 && v>=132 && v<150){close();return true;}
            return super.mouseClicked(x,y,b);
        }
        @Override public void render(DrawContext d,int mx,int my,float dt){
            zoom=Math.min(1f,Math.min((width-8)/260f,(height-8)/156f));
            left=(int)((width-260*zoom)/2); top=(int)((height-156*zoom)/2);
            d.fill(0,0,width,height,0x95101010);
            var m=d.getMatrices();
            m.push();
            m.translate(left,top,0);
            m.scale(zoom,zoom,1);
            d.drawGuiTexture(FRAME,0,0,260,156);
            d.drawGuiTexture(TITLE,6,5,248,14);
            d.drawCenteredTextWithShadow(textRenderer,title,130,8,TITLE_COLOR);
            d.drawGuiTexture(INSET,6,24,88,101);
            var species=PokemonSpecies.getByName("arceus");
            if(species!=null){
                var portrait=PORTRAITS.computeIfAbsent(Boss.GOSPEL,k->new RenderablePokemon(species,k.aspects,ItemStack.EMPTY));
                d.enableScissor(Math.round(left+6*zoom),Math.round(top+24*zoom),
                    Math.round(left+94*zoom),Math.round(top+125*zoom));
                m.push();
                m.translate(50,52,30);
                PokemonGuiUtilsKt.drawProfilePokemon(portrait,m,new Quaternionf().rotationY(.52f),PoseType.PROFILE,state,
                    0,52,ProfileTransformType.PROFILE,false,1,1,1,1,0,0,15);
                m.pop(); d.disableScissor();
            }
            int row=0;
            for(Text tip:List.of(Text.translatable("tip.empyrean_trial.balm.throw"),
                    Text.translatable("tip.empyrean_trial.balm.dodge"),Text.translatable("tip.empyrean_trial.balm.core"))){
                int y=24+35*row++;
                d.drawGuiTexture(INSET,98,y,156,33);
                m.push();m.translate(104,y+4,0);m.scale(.8f,.8f,1);
                int line=0;
                for(var words:textRenderer.wrapLines(tip,180))
                    d.drawText(textRenderer,words,0,10*line++,row==3?TITLE_COLOR:BODY_COLOR,false);
                m.pop();
            }
            boolean hover=mx>=left+86*zoom&&mx<left+174*zoom&&my>=top+132*zoom&&my<top+150*zoom;
            d.drawGuiTexture(hover?BUTTON_HOVER:BUTTON,86,132,88,18);
            d.drawCenteredTextWithShadow(textRenderer,net.minecraft.screen.ScreenTexts.DONE,130,137,TITLE_COLOR);
            m.pop();
        }
    }

    private static void drawPortrait(DrawContext draw,int x,int y,int w,int h){
        var pokemon=PORTRAITS.get(page);
        if(pokemon==null){
            var species=PokemonSpecies.getByName("arceus");
            if(species==null)return;
            pokemon=new RenderablePokemon(species,page.aspects,ItemStack.EMPTY);
            PORTRAITS.put(page,pokemon);
        }
        var matrices=draw.getMatrices();

        draw.enableScissor(Math.round(originX+x*scale),Math.round(originY+y*scale),
            Math.round(originX+(x+w)*scale),Math.round(originY+(y+h)*scale));
        matrices.push();
        try{

            matrices.translate(x+w/2f,y+h*page.vertical,30);
            float size=h*(page.wide?.43f:.56f);
            PokemonGuiUtilsKt.drawProfilePokemon(pokemon,matrices,new Quaternionf().rotationY(yaw),
                PoseType.PROFILE,portraitState,0,size,ProfileTransformType.PROFILE,
                false,1,1,1,1,0,0,15);
        }finally{
            matrices.pop();
            draw.disableScissor();
        }
    }

    static List<Entry> entries(Boss boss){
        return ENTRIES.computeIfAbsent(boss,TrialGuide::build);
    }

    private static Entry ability(Text name,Text text,String clip){return new Entry(null,name,text,clip);}

    private static Entry move(String id,Text text,String clip){
        var template=Moves.getByName(id);
        Text name=template==null?Text.literal(id):template.getDisplayName();
        return new Entry(id,name,text,clip);
    }

    private static List<Entry> build(Boss boss){
        var list=new ArrayList<Entry>();
        switch(boss){
            case NORMAL -> {
                list.add(ability(Text.translatable("cobblemon.ability.empyreanplates"),Text.translatable("tip.empyrean_trial.normal.ability"),"counter_shrug"));
                list.add(move("judgment",Text.translatable("tip.empyrean_trial.normal.judgment"),"arena_judgment"));
                list.add(move("extremespeed",Text.translatable("tip.empyrean_trial.normal.extremespeed"),"arena_extremespeed"));
                list.add(move("shadowclaw",Text.translatable("tip.empyrean_trial.normal.shadowclaw"),"arena_shadowclaw"));
                list.add(move("recover",Text.translatable("tip.empyrean_trial.normal.recover"),"arena_recover"));
            }
            case FIRE -> {
                list.add(ability(Text.translatable("cobblemon.ability.primordialflame"),Text.translatable("tip.empyrean_trial.fire.ability"),"challenge_ready"));
                list.add(move("flamethrower",Text.translatable("tip.empyrean_trial.fire.flamethrower"),"arena_flamethrower"));
                list.add(move("earthpower",Text.translatable("tip.empyrean_trial.fire.earthpower"),"arena_earthpower"));
                list.add(move("solarbeam",Text.translatable("tip.empyrean_trial.fire.solarbeam"),"arena_solarbeam"));
                list.add(move("eruption",Text.translatable("tip.empyrean_trial.fire.eruption"),"challenge_cast"));
            }
            case WATER -> {
                list.add(ability(Text.translatable("cobblemon.ability.abyssalpressure"),Text.translatable("tip.empyrean_trial.water.ability"),"challenge_ready"));
                list.add(move("surf",Text.translatable("tip.empyrean_trial.water.surf"),"arena_surf"));
                list.add(move("icebeam",Text.translatable("tip.empyrean_trial.water.icebeam"),"arena_icebeam"));
                list.add(move("thunder",Text.translatable("tip.empyrean_trial.water.thunder"),"arena_thunder"));
                list.add(move("calmmind",Text.translatable("tip.empyrean_trial.water.calmmind"),"challenge_focus"));
            }
            case GRASS -> {
                list.add(ability(Text.translatable("cobblemon.ability.eternallife"),Text.translatable("tip.empyrean_trial.grass.ability"),"challenge_focus"));
                list.add(move("energyball",Text.translatable("tip.empyrean_trial.grass.energyball"),"arena_energyball"));
                list.add(move("earthpower",Text.translatable("tip.empyrean_trial.grass.earthpower"),"arena_earthpower"));
                list.add(move("airslash",Text.translatable("tip.empyrean_trial.grass.airslash"),"arena_airslash"));
                list.add(move("gigadrain",Text.translatable("tip.empyrean_trial.grass.gigadrain"),"challenge_focus"));
            }
            case GOSPEL -> {
                list.add(ability(Text.translatable("cobblemon.ability.gospelascension"),Text.translatable("tip.empyrean_trial.gospel.ability"),"status"));
                list.add(move("legendarium",Text.translatable("tip.empyrean_trial.gospel.legendarium"),"legendarium"));
                list.add(move("zenithverdict",Text.translatable("tip.empyrean_trial.gospel.zenithverdict"),"zenithverdict"));
                list.add(move("ringbreakedict",Text.translatable("tip.empyrean_trial.gospel.ringbreakedict"),"ringbreakedict"));
                list.add(move("starweavesanctuary",Text.translatable("tip.empyrean_trial.gospel.starweavesanctuary"),"starweavesanctuary"));
            }
            case ORIGIN -> {
                list.add(ability(Text.translatable("cobblemon.ability.originprinciple"),Text.translatable("tip.empyrean_trial.origin.ability"),"origin_stagger"));
                list.add(move("paleverdict",Text.translatable("tip.empyrean_trial.origin.paleverdict"),"paleverdict"));
                list.add(move("firmamentfall",Text.translatable("tip.empyrean_trial.origin.firmamentfall"),"firmamentfall"));
                list.add(move("worldlinesever",Text.translatable("tip.empyrean_trial.origin.worldlinesever"),"worldlinesever"));
                list.add(move("stillpoint",Text.translatable("tip.empyrean_trial.origin.stillpoint"),"stillpoint"));
            }
            case EMPYREAN -> {
                list.add(ability(Text.translatable("cobblemon.ability.solardominion"),Text.translatable("tip.empyrean_trial.empyrean.ability"),"genesislight"));
                list.add(move("dazzlinggleam",Text.translatable("tip.empyrean_trial.empyrean.dazzlinggleam"),"special"));
                list.add(move("aurasphere",Text.translatable("tip.empyrean_trial.empyrean.aurasphere"),"special"));
                list.add(move("earthpower",Text.translatable("tip.empyrean_trial.empyrean.earthpower"),"special"));
                list.add(move("psychic",Text.translatable("tip.empyrean_trial.empyrean.psychic"),"special"));
            }
        }
        return List.copyOf(list);
    }
}
