package dev.empyrean.trial.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.api.types.ElementalTypes;
import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;
import dev.empyrean.trial.client.finale.FinaleClient;
import dev.empyrean.trial.client.finale.TrialGuide;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

public final class AbilityHud {
    static final int SIZE=20, STEP=23, UNDER_BAR=27, TOP=6, CLEAR_SIDE=152, UNDER_TILES=54, TOOLTIP_TEXT=170;
    private static final double FLASH=.7, LABEL=3, GRACE=8;
    private static final Identifier CHIP=TrialMod.id("hud/chip"), RIM=TrialMod.id("hud/chip_rim"),
        TYPES=Identifier.of("cobblemon","textures/gui/types_small.png");
    private static final int COUNT=0xffffffff, SOON=0xffffd66e;
    private static final int TYPE_CELL=18, TYPE_SHEET_WIDTH=324, TYPE_SIZE=12, TYPE_INSET=(SIZE-TYPE_SIZE)/2;

    private static final Set<String> ICONS=Set.of("info","danger","reward","ward","adapt","repeat","heat","flame",
        "calm","undertow","hightide","root","seed","sprout","cleanse","legend","power","wisdom","life","resonance",
        "zenith","inferno","deluge","verdure","unmaking","stagger","mark","heavenfall","verdict","shield","exposed",
        "sun","collapse","open","halo");

    private static UUID battle;
    private static List<TrialPackets.Abilities.Chip> chips=List.of();
    private static final Map<String,Double> LIT=new HashMap<>();
    private static String label;
    private static double labelAt, receivedAt;

    private AbilityHud() {}

    static boolean known(String icon) { return ICONS.contains(icon); }

    private static double now() { return Util.getMeasuringTimeMs()/1000d; }

    static void receive(TrialPackets.Abilities packet) {
        double now=now();
        if(!packet.battle().equals(battle))clear();
        battle=packet.battle();
        receivedAt=now;
        var before=new HashMap<String,TrialPackets.Abilities.Chip>();
        for(var chip:chips)before.put(chip.id(),chip);
        String news=null;
        for(var chip:packet.chips()) {
            var old=before.get(chip.id());

            boolean ticked=old!=null && old.detail().equals(chip.detail()) && (chip.count()==old.count() || chip.count()==old.count()-1);
            if(ticked && !(chip.count()==1 && old.count()!=1))continue;
            LIT.put(chip.id(),now);
            if(news==null || chip.count()==1)news=chip.id();
        }
        chips=packet.chips();
        if(news!=null) {
            label=news;
            labelAt=now;
        }
    }

    static void clear() {
        battle=null;
        chips=List.of();
        LIT.clear();
        label=null;
    }

    static void tick() {
        if(battle==null)return;
        var current=CobblemonClient.INSTANCE.getBattle();

        if(current==null?now()-receivedAt>GRACE:!current.getBattleId().equals(battle))clear();
    }

    static void render(DrawContext draw) {
        var client=MinecraftClient.getInstance();
        var current=CobblemonClient.INSTANCE.getBattle();
        if(chips.isEmpty() || current==null || !current.getBattleId().equals(battle)
                || client.options.hudHidden || TrialGuide.isOpen())return;
        double now=now();
        int width=draw.getScaledWindowWidth(),row=chips.size()*STEP-(STEP-SIZE),x=(width-row)/2;

        int y=row>width-2*CLEAR_SIDE?UNDER_TILES:FinaleClient.solarBattleActive()?UNDER_BAR:TOP;
        int mouseX=-1,mouseY=-1;
        boolean choosing=client.currentScreen instanceof BattleGUI;
        if(choosing) {
            mouseX=(int)(client.mouse.getX()*width/client.getWindow().getWidth());
            mouseY=(int)(client.mouse.getY()*draw.getScaledWindowHeight()/client.getWindow().getHeight());
        }
        TrialPackets.Abilities.Chip pointed=null,named=null;
        int at=x;
        HudSprites.begin();
        try {
            for(var chip:chips) {
                plate(draw,client,chip,at,y,now-LIT.getOrDefault(chip.id(),-99d)<FLASH);
                if(mouseX>=at && mouseX<at+SIZE && mouseY>=y && mouseY<y+SIZE)pointed=chip;
                if(chip.id().equals(label) && now-labelAt<LABEL)named=chip;
                at+=STEP;
            }

            if(pointed!=null) {
                draw.getMatrices().push();
                draw.getMatrices().translate(0,0,200);
                tooltip(draw,client,pointed,width,Math.max(y+SIZE+3,draw.getScaledWindowHeight()/5+14));
                draw.getMatrices().pop();
            }
            else if(named!=null && choosing)draw.drawCenteredTextWithShadow(client.textRenderer,name(named),width/2,y+SIZE+3,HudSprites.TEXT);
        } finally {
            HudSprites.end();
        }
    }

    private static void plate(DrawContext draw,MinecraftClient client,TrialPackets.Abilities.Chip chip,int x,int y,boolean lit) {
        draw.drawGuiTexture(CHIP,x,y,SIZE,SIZE);
        if(lit)draw.drawGuiTexture(RIM,x,y,SIZE,SIZE);
        var type=typed(chip)?ElementalTypes.get(chip.detail()):null;
        int slot=type==null?-1:type.getTextureXMultiplier();
        if(slot>=0 && slot<TYPE_SHEET_WIDTH/TYPE_CELL)
            draw.drawTexture(TYPES,x+TYPE_INSET,y+TYPE_INSET,TYPE_SIZE,TYPE_SIZE,
                (float)(slot*TYPE_CELL),0f,TYPE_CELL,TYPE_CELL,TYPE_SHEET_WIDTH,TYPE_CELL);
        else {
            if(chip.detail().equals("broken"))HudSprites.tint(0x4b4b4b);
            draw.drawGuiTexture(HudTips.icon(chip.id()),x+4,y+4,12,12);
            HudSprites.untint();
        }
        if(chip.count()>=0 && !chip.id().equals("heat")) {
            String count=Integer.toString(chip.count());
            draw.getMatrices().push();
            draw.getMatrices().translate(0,0,50);
            int left=x+SIZE+1-client.textRenderer.getWidth(count);
            draw.fill(left-2,y+SIZE-9,x+SIZE+1,y+SIZE+1,0xff2f2f2f);
            draw.drawText(client.textRenderer,count,left,y+SIZE-8,chip.count()==1?SOON:COUNT,false);
            draw.getMatrices().pop();
        }
    }

    private static boolean typed(TrialPackets.Abilities.Chip chip) {
        return (chip.id().equals("adapt") || chip.id().equals("repeat")) && !chip.detail().isEmpty();
    }

    private static void tooltip(DrawContext draw,MinecraftClient client,TrialPackets.Abilities.Chip chip,int width,int y) {
        var font=client.textRenderer;
        var title=name(chip);
        var lines=font.wrapLines(about(chip),TOOLTIP_TEXT);
        int w=font.getWidth(title);
        for(var line:lines)w=Math.max(w,font.getWidth(line));
        w+=20;
        int x=(width-w)/2;
        HudSprites.note(draw,x,y,w,19+10*lines.size(),0xffd66e);
        draw.drawTextWithShadow(font,title,x+13,y+5,HudSprites.TEXT);
        for(int i=0;i<lines.size();i++)draw.drawTextWithShadow(font,lines.get(i),x+13,y+16+i*10,HudSprites.TEXT);
    }

    static Text name(TrialPackets.Abilities.Chip chip) {
        if(chip.id().equals("legend") && !chip.detail().isEmpty()) {
            String move="cobblemon.move."+chip.detail();
            return Text.translatable("hud.empyrean_trial.invoked",Text.translatable(move));
        }
        String key=title(chip);
        var title=Text.translatable(key);
        if(typed(chip)) {
            var type=ElementalTypes.get(chip.detail());
            if(type!=null)title.append(" (").append(type.getDisplayName()).append(")");
        }
        return title;
    }

    private static Text about(TrialPackets.Abilities.Chip chip) {
        String key=describe(chip);
        return Text.translatable(key);
    }

    private static String title(TrialPackets.Abilities.Chip chip) {
        boolean broken=chip.detail().equals("broken");
        return switch(chip.id()) {
            case "adapt","repeat" -> "phase.empyrean_trial.divine_adaptation";
            case "heat" -> PhaseMechanicsClient.heat(chip.count());
            case "flame" -> "ability.empyrean_trial.flame";
            case "calm" -> "phase.empyrean_trial.calm_tide";
            case "undertow" -> "phase.empyrean_trial.undertow";
            case "hightide" -> "phase.empyrean_trial.high_tide";
            case "root" -> "ability.empyrean_trial.root";
            case "seed" -> "ability.empyrean_trial.seed";
            case "sprout" -> "phase.empyrean_trial.guardian_sprout";
            case "cleanse" -> "ability.empyrean_trial.cleanse";
            case "power" -> broken?"phase.empyrean_trial.power_seal_broken":"ability.empyrean_trial.power";
            case "wisdom" -> broken?"phase.empyrean_trial.wisdom_seal_broken":"ability.empyrean_trial.wisdom";
            case "life" -> broken?"phase.empyrean_trial.life_seal_broken":"ability.empyrean_trial.life";
            case "resonance" -> "ability.empyrean_trial.resonance";
            case "zenith" -> "phase.empyrean_trial.genesis_wheel_zenith";
            case "inferno" -> "phase.empyrean_trial.genesis_wheel_inferno";
            case "deluge" -> "phase.empyrean_trial.genesis_wheel_deluge";
            case "verdure" -> "phase.empyrean_trial.genesis_wheel_verdure";
            case "unmaking" -> "ability.empyrean_trial.unmaking";
            case "stagger" -> "phase.empyrean_trial.origin_is_staggered";
            case "mark" -> "phase.empyrean_trial.space_rend_marked_ally";
            case "heavenfall" -> "phase.empyrean_trial.divine_rite_heavenfall";
            case "verdict" -> "cobblemon.move.solarverdict";
            case "collapse" -> "cobblemon.move.solarcollapse";
            case "shield" -> "ability.empyrean_trial.shield";
            case "exposed" -> "ability.empyrean_trial.exposed";
            case "sun" -> "ability.empyrean_trial.sun";
            case "open" -> "ability.empyrean_trial.open";
            case "halo" -> "ability.empyrean_trial.halo";
            default -> "cobblemon.move.legendarium";
        };
    }

    private static String describe(TrialPackets.Abilities.Chip chip) {
        boolean broken=chip.detail().equals("broken");
        return switch(chip.id()) {
            case "adapt" -> "phase.empyrean_trial.repeated_types_deal_20_less";
            case "repeat" -> "phase.empyrean_trial.repeated_types_deal_35_less";
            case "heat" -> "phase.empyrean_trial.burn_after_2_exposed_turns";
            case "flame" -> "phase.empyrean_trial.sp_atk_rises_every_3";
            case "calm" -> "phase.empyrean_trial.fire_attacks_fizzle";
            case "undertow" -> "phase.empyrean_trial.moves_cost_3_pp";
            case "hightide" -> "phase.empyrean_trial.exposed_pok_mon_take_damage";
            case "seed","sprout" -> "phase.empyrean_trial.a_super_effective_hit_destroys";
            case "power" -> broken?"phase.empyrean_trial.gospel_loses_its_damage_bonus":"phase.empyrean_trial.strong_physical_hits_break_power";
            case "wisdom" -> broken?"phase.empyrean_trial.gospel_loses_its_resistance":"phase.empyrean_trial.strong_special_hits_break_wisdom";
            case "life" -> broken?"phase.empyrean_trial.gospel_loses_its_seal_healing":"phase.empyrean_trial.super_effective_hits_break_life";
            case "zenith" -> "phase.empyrean_trial.hit_with_different_types";
            case "inferno" -> "phase.empyrean_trial.origin_s_physical_attacks_hit";
            case "deluge" -> "phase.empyrean_trial.origin_s_special_attacks_hit";
            case "verdure" -> "phase.empyrean_trial.stagger_origin_to_stop_its";
            case "stagger" -> "phase.empyrean_trial.origin_takes_more_damage_and";
            case "mark" -> "phase.empyrean_trial.switch_the_marked_ally_or";
            case "heavenfall" -> "phase.empyrean_trial.protect_or_stagger_origin";
            case "verdict" -> chip.detail().equals("first")?"solar.empyrean_trial.first_slot_marked_protect_or"
                :chip.detail().equals("second")?"solar.empyrean_trial.second_slot_marked_protect_or":"ability.empyrean_trial.verdict.desc";
            case "legend" -> chip.detail().isEmpty()?"ability.empyrean_trial.legend.desc":"ability.empyrean_trial.legend.now";
            case "root" -> "ability.empyrean_trial.root.desc";
            case "cleanse" -> "ability.empyrean_trial.cleanse.desc";
            case "resonance" -> "ability.empyrean_trial.resonance.desc";
            case "unmaking" -> "phase.empyrean_trial.extra_turn";
            case "collapse" -> "solar.empyrean_trial.interrupt_solar_collapse_with_two";
            case "shield" -> "ability.empyrean_trial.shield.desc";
            case "exposed" -> "ability.empyrean_trial.exposed.desc";
            case "sun" -> "ability.empyrean_trial.sun.desc";
            case "open" -> "ability.empyrean_trial.open.desc";
            default -> "ability.empyrean_trial.halo.desc";
        };
    }
}
