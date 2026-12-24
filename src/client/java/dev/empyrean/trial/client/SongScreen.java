package dev.empyrean.trial.client;

import dev.empyrean.trial.FluteSong;
import dev.empyrean.trial.TrialMod;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

public abstract class SongScreen extends Screen {
    private static final Identifier SKIN=TrialMod.id("textures/gui/celestica.png");
    private static final String[] PITCH={"C","D","E","F","F#","G","A","B"};
    private static final Text[] LABELS=new Text[FluteSong.KEYS];
    int left,top,closeX,closeY;
    float scale;

    static {
        for(int n=0;n<LABELS.length;n++)LABELS[n]=Text.literal(PITCH[n%8]+(6-n/8));
    }

    public static boolean playing(){
        return net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof Instrument;
    }

    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(FluteSong.Open.ID,(packet,ctx)->ctx.client().execute(()->{
            var mc=ctx.client();
            if(packet.dismiss()){
                if(mc.currentScreen instanceof Instrument flute && flute.token==packet.token()){
                    flute.finished=true;
                    flute.close();
                }
            }else if(mc.player!=null && mc.player.isAlive()){
                mc.setScreen(packet.reading()?new Score():new Instrument(packet.token()));
            }
        }));
    }

    SongScreen(Text title){super(title);}

    void backdrop(DrawContext d,float delta){d.fill(0,0,width,height,0x44101010);}

    @Override public boolean shouldPause(){return false;}

    @Override public void tick(){
        if(client.player==null || !client.player.isAlive())close();
    }

    boolean overClose(double x,double y){
        return x>=closeX && x<closeX+18 && y>=closeY && y<closeY+19;
    }

    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return false;
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(overClose(x,y))close();
        else press(x,y);
        return true;
    }

    void press(double x,double y){}

    static void sprite(DrawContext d,int x,int y,int u,int v,int w,int h){
        d.drawTexture(SKIN,x,y,w,h,(float)u,(float)v,w,h,352,384);
    }

    void text(DrawContext d,Text label,int x,int y,int span,int rgb,boolean shadow){
        int w=textRenderer.getWidth(label);
        float k=Math.min(1f,span/(float)Math.max(1,w));
        if(k==1){
            d.drawText(textRenderer,label,x-w/2,y,rgb,shadow);
            return;
        }
        var m=d.getMatrices();
        m.push();
        m.translate(x,y,0);
        m.scale(k,k,1);
        d.drawText(textRenderer,label,-w/2,0,rgb,shadow);
        m.pop();
    }

    abstract void closeIcon(DrawContext d,boolean hover);

    abstract void content(DrawContext d,double x,double y);

    @Override public final void render(DrawContext d,int mx,int my,float delta){
        double x=(mx-left)/scale,y=(my-top)/scale;
        var m=d.getMatrices();
        m.push();
        backdrop(d,delta);
        HudSprites.begin();
        try{
            m.translate(left,top,0);
            m.scale(scale,scale,1);
            content(d,x,y);
            closeIcon(d,overClose(x,y));
        }finally{
            HudSprites.end();
            m.pop();
        }
    }

    private static final class Score extends SongScreen {
        private static final int W=176,H=184,PAGE=40,GLYPHS=192;
        private static final int INK=0xff4a3428,PENCIL=0xff7a5e46;
        private static final int BAR=4,FIRST=50,STEP=29;
        private static final int[] STAVES={54,118};

        Score(){super(Text.translatable("item.empyrean_trial.celestica_score"));}

        @Override protected void init(){
            scale=Math.min(1f,Math.min((width-6f)/W,(height-8f)/H));
            left=(width-Math.round(W*scale))/2;
            top=(height-Math.round(H*scale))/2;
            closeX=149;
            closeY=10;
        }

        @Override void closeIcon(DrawContext d,boolean hover){
            sprite(d,closeX+6,closeY+6,GLYPHS+(hover?48:32),PAGE,7,7);
        }

        @Override void content(DrawContext d,double mx,double my){
            sprite(d,0,0,0,PAGE,W,H);
            int name=Math.min(128,textRenderer.getWidth(title));
            text(d,title,14+name/2,16,128,INK,false);
            d.fill(14,27,14+name,28,PENCIL);
            for(int i=0;i<FluteSong.length();i++){
                int note=FluteSong.at(i),step=note%8,staff=STAVES[i/BAR];
                int rise=(1-note/8)*7+(step>3?step-1:step)-2;
                int x=FIRST+i%BAR*STEP,y=staff+24-3*rise;
                if(step==4)sprite(d,x-10,y-4,GLYPHS+16,PAGE,5,8);
                sprite(d,x-3,y-2,GLYPHS,PAGE,7,5);
                if(rise<4)d.fill(x+3,y-15,x+4,y+1,INK);
                else d.fill(x-3,y,x-2,y+16,INK);
                text(d,LABELS[note],x,staff+32,STEP,INK,false);
            }
        }
    }

    private static final class Instrument extends SongScreen {
        private static final String KEYS="QWERTYUIASDFGHJKZXCVBNM,";
        private static final int COL=37,ROW=37,RADIUS=16;
        private static final int W=7*COL+RADIUS*2,H=2*ROW+RADIUS*2;
        private static final Text[] BINDINGS=KEYS.chars().mapToObj(c->Text.literal(String.valueOf((char)c)).formatted(net.minecraft.util.Formatting.BOLD)).toArray(Text[]::new);
        private final boolean[] held=new boolean[FluteSong.KEYS];
        private final long[] until=new long[FluteSong.KEYS];
        private final int token;
        private boolean finished,restoreHud;
        private Perspective previousView;
        private final FlutePerformance music=new FlutePerformance();

        Instrument(int token){
            super(Text.translatable("item.empyrean_trial.empyrean_flute"));
            this.token=token;
        }

        @Override protected void init(){
            scale=Math.min(width*.49f/W,height/360f);
            left=width-Math.round((W+20)*scale);
            top=Math.round(height*.43f-H*scale*.5f);
            closeX=Math.round((width-left)/scale)-24;
            closeY=6-Math.round(top/scale);
            if(previousView==null){
                previousView=client.options.getPerspective();
                client.options.setPerspective(Perspective.FIRST_PERSON);
            }
            if(!client.options.hudHidden){
                restoreHud=true;
                client.options.hudHidden=true;
            }
        }

        @Override boolean overClose(double x,double y){
            double dx=x-closeX-9,dy=y-closeY-9;
            return dx*dx+dy*dy<=81;
        }

        @Override void closeIcon(DrawContext d,boolean hover){
            sprite(d,closeX,closeY,hover?152:128,1,19,19);
        }

        @Override void backdrop(DrawContext d,float delta){
            d.fillGradient(0,0,width,height,0x08101010,0x54101010);
            music.draw(d,width,height);
            d.getMatrices().translate(0,0,900);
        }

        @Override public void removed(){
            if(client!=null){
                if(restoreHud)client.options.hudHidden=false;
                if(previousView!=null)client.options.setPerspective(previousView);
            }
            if(!finished && client!=null && client.getNetworkHandler()!=null)
                ClientPlayNetworking.send(new FluteSong.Key(token,-1));
        }

        private void play(int n){
            long now=Util.getMeasuringTimeMs();
            until[n]=now+155;
            music.sound(n,now);
            client.getSoundManager().play(PositionedSoundInstance.master(TrialMod.SOUNDS.get("note_"+n),1f,.74f));
            ClientPlayNetworking.send(new FluteSong.Key(token,n));
        }

        @Override public boolean keyPressed(int key,int code,int mods){
            int n=KEYS.indexOf(key);
            if(n<0)return super.keyPressed(key,code,mods);
            if(!held[n])play(n);
            held[n]=true;
            return true;
        }

        @Override public boolean keyReleased(int key,int code,int mods){
            int n=KEYS.indexOf(key);
            if(n<0)return super.keyReleased(key,code,mods);
            held[n]=false;
            return true;
        }

        private static int at(double x,double y){
            int col=(int)Math.round((x-RADIUS)/COL),row=(int)Math.round((y-RADIUS)/ROW);
            if(col<0 || col>=8 || row<0 || row>=3)return -1;
            double dx=x-RADIUS-col*COL,dy=y-RADIUS-row*ROW;
            return dx*dx+dy*dy<=RADIUS*RADIUS?row*8+col:-1;
        }

        @Override void press(double x,double y){
            int n=at(x,y);
            if(n>=0)play(n);
        }

        @Override void content(DrawContext d,double mx,double my){
            long now=Util.getMeasuringTimeMs();
            int hover=at(mx,my);
            for(int n=0;n<FluteSong.KEYS;n++){
                boolean active=held[n] || now<until[n];
                int mode=active?2:hover==n?1:0;
                int x=RADIUS+(n%8)*COL,y=RADIUS+(n/8)*ROW+(active?1:mode==1?-1:0);
                sprite(d,x-18,y-18,mode*40,0,37,37);
                text(d,BINDINGS[n],x,y-9,16,0xffffffff,true);
                text(d,LABELS[n],x,y+1,21,0xffffffff,true);
            }
        }
    }
}
