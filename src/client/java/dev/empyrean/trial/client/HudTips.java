package dev.empyrean.trial.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.client.finale.TrialGuide;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

public final class HudTips {
    static final int EDGE=22, GAP=4, TEXT_X=22, LINE=10, BATTLE_TEXT=150, FIELD_TEXT=220, FIELD_Y=38, LOG_CLEAR=88;

    private static final int COLUMN=3, QUEUE=8;
    private static final double LEAST=2.2, STALE=20;

    private static final class Card {
        final TrialPackets.Tip tip;
        final String words;
        final double born=now();
        double shown, length;

        Card(TrialPackets.Tip tip) {
            this.tip=tip;
            words=tip.text().getString();
            length=Math.clamp(1.6+words.length()*.045,3,6.5);
        }
    }

    private static final List<Card> CARDS=new ArrayList<>();
    private static double last;

    private HudTips() {}

    private static double now() { return Util.getMeasuringTimeMs()/1000d; }

    static void receive(TrialPackets.Tip tip) {
        var card=new Card(tip);
        if(card.words.isBlank())return;
        for(var old:CARDS)if(old.words.equals(card.words)) {
            old.shown=Math.min(old.shown,.2);
            return;
        }
        boolean battle=CobblemonClient.INSTANCE.getBattle()!=null;
        if(tip.urgent() && !battle)CARDS.removeIf(c->c.tip.urgent());
        int at=CARDS.size();
        if(tip.urgent()) {
            at=0;
            while(at<CARDS.size() && CARDS.get(at).tip.urgent())at++;
        }
        CARDS.add(at,card);
        while(CARDS.size()>QUEUE)CARDS.removeFirst();
    }

    static void clear() { CARDS.clear(); }

    static void render(DrawContext draw,int top) {
        double now=now(),step=Math.clamp(now-last,0,.25);
        last=now;
        CARDS.removeIf(c->c.shown==0 && now-c.born>STALE);
        var client=MinecraftClient.getInstance();
        if(CARDS.isEmpty() || client.options.hudHidden || TrialGuide.isOpen())return;
        boolean battle=CobblemonClient.INSTANCE.getBattle()!=null;
        int width=draw.getScaledWindowWidth(),height=draw.getScaledWindowHeight();
        int most=Math.min(battle?BATTLE_TEXT:FIELD_TEXT,width-TEXT_X-20),y=battle?top:FIELD_Y,drawn=0;
        var done=new ArrayList<Card>();
        HudSprites.begin();
        try {
            for(var card:CARDS) {
                var lines=client.textRenderer.wrapLines(card.tip.text(),most);
                int w=TEXT_X+8+widest(client,lines),h=Math.max(22,11+LINE*lines.size());
                if(drawn>0 && (!battle || drawn>=COLUMN))break;

                if(battle && y+h>height-LOG_CLEAR && (drawn>0 || CinematicDialogue.speaking()))break;
                card(draw,client,card,lines,battle?width-EDGE-w:(width-w)/2,y,w,h);
                y+=h+GAP;
                drawn++;
                card.shown+=step;
                if(card.shown>=(CARDS.size()>drawn?Math.max(LEAST,card.length*.6):card.length))done.add(card);
            }
        } finally {
            HudSprites.end();
        }
        CARDS.removeAll(done);
    }

    private static int widest(MinecraftClient client,List<OrderedText> lines) {
        int w=0;
        for(var line:lines)w=Math.max(w,client.textRenderer.getWidth(line));
        return w;
    }

    private static void card(DrawContext draw,MinecraftClient client,Card card,List<OrderedText> lines,int x,int y,int w,int h) {
        draw.drawGuiTexture(HudSprites.NOTE,x,y,w,h);
        draw.drawGuiTexture(icon(card.tip.icon()),x+6,y+5,12,12);
        int text=y+(h-LINE*lines.size())/2+1;
        for(int i=0;i<lines.size();i++)
            draw.drawTextWithShadow(client.textRenderer,lines.get(i),x+TEXT_X,text+i*LINE,HudSprites.TEXT);
    }

    static Identifier icon(String name) {
        return TrialMod.id("hud/ability/"+(AbilityHud.known(name)?name:"info"));
    }
}
