package dev.empyrean.trial.client;

import dev.empyrean.trial.GospelBalmEncounter;
import dev.empyrean.trial.TrialMod;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;

public final class GospelBossBar {
    private static final int WIDTH=244, STRIP=10, HEIGHT=30, FILL_START=18, FILL_WIDTH=208;
    private static final Identifier ATLAS=TrialMod.id("textures/gui/gospel_boss_bar.png");

    private static final int[] GATES={24,65};
    private GospelBossBar() {}

    private static void solar(DrawContext d,int y,float percent,String phase){
        int w=Math.min(210,d.getScaledWindowWidth()-42), x=(d.getScaledWindowWidth()-w)/2;
        int hp=Math.clamp(Math.round(w*percent),0,w);
        int base=percent>.5?0xff19c878:percent>.2?0xfff5b83f:0xffe65157;
        int jewel=phase.endsWith("last_turn")?0xffff8559:phase.endsWith("broken_heaven")?0xff8ad9ff:0xffffda78;

        d.fill(x-6,y-1,x+w+6,y+8,0xff2f2f2f);
        d.fill(x-10,y,x+w+10,y+7,0xff2f2f2f);
        d.fill(x-5,y,x+w+5,y+6,0xffc6c6c6);
        d.fill(x-1,y,x+w+1,y+7,0xff2f2f2f);
        d.fill(x,y+1,x+w,y+6,0xff3d3d3d);
        if(hp>0){
            d.fill(x,y+1,x+hp,y+6,base);
            d.fill(x,y+1,x+hp,y+2,0x66ffffff);
            d.fill(x,y+5,x+hp,y+6,0x50000000);
            d.fill(x+hp-1,y+1,x+hp,y+5,0xffffffff);
        }
        for(int gate:GATES){
            int mark=x+w*gate/100;
            d.fill(mark,y,mark+1,y+7,0xff2f2f2f);
            d.fill(mark-1,y,mark+2,y+1,0xffc6c6c6);
        }
        for(int side=-1;side<=1;side+=2){
            int cx=side<0?x-7:x+w+6;
            d.fill(cx-5,y+2,cx+6,y+5,0xff2f2f2f);
            d.fill(cx-4,y+3,cx+5,y+4,jewel);
            for(int k=-3;k<=3;k++){
                int span=3-Math.abs(k);
                d.fill(cx-span,y+3+k,cx+span+1,y+4+k,jewel);
            }
            d.fill(cx-1,y+2,cx+2,y+5,0xff4b4b4b);
            d.fill(cx,y+2,cx+1,y+4,0xffffffff);
        }
    }

    public static boolean draw(DrawContext context,int y,BossBar bar) {
        if(bar.getName().getContent() instanceof TranslatableTextContent text
                && text.getKey().startsWith("solar.empyrean_trial.")){
            solar(context,y,bar.getPercent(),text.getKey());
            return true;
        }
        if(!TrialClient.balmActive() ||
                !(bar.getName().getContent() instanceof TranslatableTextContent title) ||
                !(title.getKey().equals(GospelBalmEncounter.BOSS_TITLE) || title.getKey().startsWith(GospelBalmEncounter.BOSS_TITLE+".")))return false;
        int full=context.getScaledWindowWidth();
        int width=Math.min(WIDTH,full-14);
        if(width<48)return false;

        int left=(full-width)/2;
        int fill=filledPixels(bar.getPercent());
        int first=Math.round(FILL_START*width/(float)WIDTH);
        int last=Math.round((FILL_START+fill)*width/(float)WIDTH);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            drawStrip(context,left,y-1,width,0,0,WIDTH);
            if(last>first)drawStrip(context,left+first,y-1,last-first,FILL_START,STRIP,fill);
            drawStrip(context,left,y-1,width,0,STRIP*2,WIDTH);
        } finally {
            RenderSystem.disableBlend();
        }
        return true;
    }

    static int filledPixels(float percent) {
        return Math.round(FILL_WIDTH*Math.clamp(percent,0f,1f));
    }

    private static void drawStrip(DrawContext context,int x,int y,int width,int u,int v,int sourceWidth) {
        context.drawTexture(ATLAS,x,y,width,STRIP,u,v,sourceWidth,STRIP,WIDTH,HEIGHT);
    }
}
