package dev.empyrean.trial.client;

import dev.empyrean.trial.client.finale.TrialCameraClient;
import dev.empyrean.trial.client.finale.TrialGuide;

import dev.empyrean.trial.PhaseMechanics;
import dev.empyrean.trial.TrialMod;
import dev.empyrean.trial.TrialPackets;

import com.cobblemon.mod.common.client.CobblemonClient;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

public final class PhaseMechanicsClient implements ClientModInitializer {
    private static final String[] HEAT = {"phase.empyrean_trial.normal_heat", "phase.empyrean_trial.scorching", "phase.empyrean_trial.severe_heat", "phase.empyrean_trial.critical_heat", "phase.empyrean_trial.catastrophic"};
    private static final String[] TIDE = {"phase.empyrean_trial.calm_tide", "phase.empyrean_trial.undertow", "phase.empyrean_trial.high_tide"};
    private static final String[] FOREST = {"phase.empyrean_trial.primordial_forest", "phase.empyrean_trial.a_divine_seed_takes_root", "phase.empyrean_trial.guardian_sprout", "phase.empyrean_trial.divine_seed_shattered", "phase.empyrean_trial.guardian_sprout_withered"};
    private static final net.minecraft.util.Identifier WATER = TrialMod.id("textures/effect/primordial_tide.png");
    private static int suns=3;
    private static double tideHeight;
    private static PhaseMechanics.Cue active;
    private static long until;
    private static ClientWorld displayWorld;
    private static DisplayEntity.BlockDisplayEntity seed;
    private static long received;
    private static boolean fieldSeen;
    private static UUID originBattle;
    private static long staggerUntil;
    private static int savedPairs;
    private static TrialClient.PlateField tipField;
    private static int noteBottom;

    private static int noteTop(DrawContext context) {
        return CinematicDialogue.belowBattleLine(context, Math.max(42, context.getScaledWindowHeight() / 4));
    }

    static String heat(int stage) { return HEAT[Math.clamp(stage, 0, HEAT.length - 1)]; }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(PhaseMechanics.Cue.ID, (cue, ctx) ->
            ctx.client().execute(() -> receive(ctx.client(), cue)));
        HudRenderCallback.EVENT.register((context, ticks) -> {
            noteBottom = 0;
            render(context);

            HudTips.render(context, (noteBottom > 0 ? noteBottom : noteTop(context)) + HudTips.GAP);
            AbilityHud.render(context);
        });
        ClientTickEvents.END_CLIENT_TICK.register(PhaseMechanicsClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(PhaseMechanicsClient::renderWater);
    }

    private static void receive(MinecraftClient client, PhaseMechanics.Cue cue) {
        if (client.world == null || !TrialClient.inRealm()) return;
        long now=client.world.getTime();
        if(cue.phase().equals("broken")){until=now;return;}
        if(cue.phase().equals("suns")){
            suns=cue.stage();
            if(suns==0)until=now;
            return;
        }
        if(cue.phase().equals("heat") && cue.stage()==0)suns=3;
        if (active != null && now < until && active.originTip() == PhaseMechanics.OriginTip.HEAVENFALL &&
                cue.originTip() == PhaseMechanics.OriginTip.MARK) return;
        active = cue;
        received = now;
        until = now + 175;
        fieldSeen = TrialClient.plateField() != null;
        var tip = cue.originTip();
        if (tip != null) {
            var battle = CobblemonClient.INSTANCE.getBattle();
            if (battle != null && !battle.getBattleId().equals(originBattle)) {
                originBattle = battle.getBattleId();
                staggerUntil = 0;
            }
            if(tip==PhaseMechanics.OriginTip.START)savedPairs=0;
            if (tip == PhaseMechanics.OriginTip.STAGGER){
                staggerUntil = now + 95;
                if(cue.detail().matches("[1-3]"))savedPairs=Integer.parseInt(cue.detail());
            }
        }
        if (cue.phase().equals("forest")) {
            if (cue.stage() == 1 || cue.stage() == 2) showPlant(client.world, cue);
            else clearPlant();
        } else {
            clearPlant();
        }
        TrialCameraClient.mechanic(cue);
    }

    private static void showPlant(ClientWorld world, PhaseMechanics.Cue cue) {
        clearPlant();
        boolean grown = cue.stage() == 2;
        var model = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        var data = new NbtCompound();
        var block = new NbtCompound();
        block.putString("Name", grown ? "minecraft:flowering_azalea" : "minecraft:oak_sapling");
        data.put("block_state", block);
        model.readNbt(data);
        var field = TrialClient.plateField();
        double floor = field == null ? cue.y() - 1.4 : field.packet().y();
        model.setPosition(cue.x() + 2.2, floor, cue.z() + .75);
        world.addEntity(model);
        displayWorld = world;
        seed = model;
    }

    private static void clearPlant() {
        if (seed != null) seed.discard();
        seed = null;
        displayWorld = null;
    }

    private static void tick(MinecraftClient client) {
        var field = TrialClient.plateField();
        if (field!=tipField) {
            tipField=field;
            if (field!=null && field.packet().kind()==TrialPackets.Field.NORMAL && client.world!=null
                    && (active == null || active.originTip() == null))
                receive(client, new PhaseMechanics.Cue("adapt",0,field.packet().x(),field.packet().y(),field.packet().z()));
        }
        if (active == null) {
            tideHeight = 0;
            return;
        }
        if (TrialGuide.isOpen() && !client.isPaused() && client.world != null && client.world.getTime() < until) {
            until++;
        }
        if (active.originTip() != null) {
            tideHeight = 0;
            var battle = CobblemonClient.INSTANCE.getBattle();
            if (client.world == null || !TrialClient.inRealm() ||
                    (battle == null && (originBattle != null || client.world.getTime() - received > 30)) ||
                    (battle != null && originBattle != null && !originBattle.equals(battle.getBattleId()))) {
                active = null;
                originBattle = null;
                savedPairs=0;
                staggerUntil = 0;
            } else if (battle != null) {
                originBattle = battle.getBattleId();
            }
            return;
        }
        double goal = active.phase().equals("tide") ? switch (active.stage()) {
            case 1 -> 1.10;
            case 2 -> 2.50;
            default -> .13;
        } : 0;
        tideHeight += .14 * (goal - tideHeight);
        boolean inField = TrialClient.plateField() != null;
        fieldSeen |= inField;
        if (client.world == null || !TrialClient.inRealm() ||
            (!inField && (fieldSeen || client.world.getTime() - received > 160)) ||
            (displayWorld != null && displayWorld != client.world)) {
            active = null;
            clearPlant();
        }
    }

    private static void renderWater(WorldRenderContext ctx) {
        var field = TrialClient.plateField();
        var player=MinecraftClient.getInstance().player;
        if(active!=null && active.originTip()!=null && savedPairs>0 && player!=null && ctx.matrixStack()!=null && ctx.consumers()!=null)
            dev.empyrean.trial.client.fx.PlateRelics.sanctuary(ctx,dev.empyrean.trial.ArenaLayout.laneCenter(player.getX()),
                savedPairs,ctx.world().getTime()+ctx.tickCounter().getTickDelta(false)-staggerUntil+95);
        if(active!=null && field!=null && ctx.matrixStack()!=null && ctx.consumers()!=null){
            double time=ctx.world().getTime()+ctx.tickCounter().getTickDelta(false);
            if(active.phase().equals("heat") && field.packet().kind()==TrialPackets.Field.FIRE)
                dev.empyrean.trial.client.fx.PlateRelics.fire(ctx,active.x(),active.y(),active.z(),time,suns);
            if(seed!=null && active.phase().equals("forest"))
                dev.empyrean.trial.client.fx.PlateRelics.root(ctx,seed.getX()+.5,seed.getY(),seed.getZ()+.5,
                    time-received+(active.stage()==2?16:0),active.stage()==2);
        }
        if (active == null || !active.phase().equals("tide") || field == null ||
            field.packet().kind() != TrialPackets.Field.WATER || ctx.matrixStack() == null || ctx.consumers() == null) return;
        var cam = ctx.camera().getPos();
        var matrix = ctx.matrixStack().peek().getPositionMatrix();
        var sink = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(WATER, false));
        var anchor = field.packet();
        double elapsed = ctx.world().getTime() + ctx.tickCounter().getTickDelta(false);
        for (int ix = -8; ix < 8; ix++) for (int iz = -10; iz < 10; iz++) {
            float x = (float)(anchor.x() + ix * 4.2 - cam.x);
            float z = (float)(anchor.z() + iz * 4.1 - cam.z);
            float baseY = (float)(anchor.y() + tideHeight - cam.y);
            for (int i = 0; i < 4; i++) {
                int dx = i < 2 ? 0 : 1;
                int dz = i == 1 || i == 2 ? 1 : 0;
                float y = baseY + (float)(.055 * Math.sin(elapsed * .12 + (ix+dx)*1.15 + (iz+dz)*.54));
                float u = dx == 0 ? .001f : .999f;
                float v = dz == 0 ? .001f : .999f;
                sink.vertex(matrix, x + 4.2f * dx, y, z + 4.1f * dz)
                    .color(255, 255, 255, tideHeight < .35 ? 61 : 90)
                    .texture(u, v).overlay(655360).light(0xe000e0).normal(0, 1, 0);
            }
        }
    }

    private static String tr(String key, Object... args) {
        return net.minecraft.text.Text.translatable(key,args).getString();
    }

    private static void render(DrawContext context) {
        var client = MinecraftClient.getInstance();
        if (active == null || TrialGuide.isOpen() || client.world == null || client.world.getTime() >= until ||
            !TrialClient.inRealm() || context.getScaledWindowWidth() < 232) return;
        int i = active.stage();
        String title;
        String[] lines;
        int accent;
        switch (active.phase()) {
            case "adapt" -> {
                title = tr("phase.empyrean_trial.divine_adaptation");
                accent = 0xffefd28f;
                lines = new String[]{tr("phase.empyrean_trial.repeated_types_deal_20_less"), tr("trial.crack")};
            }
            case "heat" -> {
                if (i < 0 || i >= HEAT.length) return;
                title = tr(HEAT[i]);
                accent = 0xffff9b68;
                lines = new String[]{tr("phase.empyrean_trial.water_attacks_evaporate"), tr("phase.empyrean_trial.burn_after_2_exposed_turns"), tr("trial.quench")};
            }
            case "tide" -> {
                if (i < 0 || i >= TIDE.length) return;
                title = tr(TIDE[i]);
                accent = 0xff84cfff;
                lines = switch (i) {
                    case 1 -> new String[]{tr("phase.empyrean_trial.moves_cost_3_pp"), tr("phase.empyrean_trial.exposed_pok_mon_slow_down")};
                    case 2 -> new String[]{tr("phase.empyrean_trial.water_attacks_strengthen"), tr("trial.shelter")};
                    default -> new String[]{tr("phase.empyrean_trial.fire_attacks_fizzle"), tr("phase.empyrean_trial.normal_pp_use")};
                };
            }
            case "forest" -> {
                if (i < 0 || i >= FOREST.length) return;
                title = tr(FOREST[i]);
                accent = 0xffbcdf7a;
                lines = i == 1 || i == 2 ? new String[]{tr("phase.empyrean_trial.a_super_effective_hit_destroys")} :
                    new String[]{tr("phase.empyrean_trial.grass_moves_hit_harder"), tr("phase.empyrean_trial.arceus_restores_1_16_hp")};
            }
            case "origin" -> {
                var tip = active.originTip();
                if (tip == null) return;
                accent = 0xffd4b7ff;
                String detail = active.detail();
                title = switch (tip) {
                    case START -> tr("phase.empyrean_trial.origin_principle");
                    case ZENITH -> tr("phase.empyrean_trial.genesis_wheel_zenith");
                    case INFERNO -> tr("phase.empyrean_trial.genesis_wheel_inferno");
                    case DELUGE -> tr("phase.empyrean_trial.genesis_wheel_deluge");
                    case VERDURE -> tr("phase.empyrean_trial.genesis_wheel_verdure");
                    case MARK -> detail.isBlank() ? tr("phase.empyrean_trial.space_rend_marked_ally") : tr("hud.empyrean_trial.mark",detail);
                    case STRIKE -> tr("phase.empyrean_trial.space_rend");
                    case STAGGER -> tr("phase.empyrean_trial.origin_is_staggered");
                    case CONVERGENCE -> tr("phase.empyrean_trial.convergence_50_hp");
                    case UNMAKING, COUNTDOWN -> tr("hud.empyrean_trial.unmaking", detail.isBlank() ? "5" : detail);
                    case COLLAPSE -> tr("phase.empyrean_trial.arena_collapse");
                    case HEAVENFALL -> tr("phase.empyrean_trial.divine_rite_heavenfall");
                    case RITEIMPACT -> tr("phase.empyrean_trial.heavenfall_strikes");
                    case RITECANCEL -> tr("phase.empyrean_trial.heavenfall_interrupted");
                    case INVOCATION -> tr("hud.empyrean_trial.invoked",detail);
                    case COUNCIL -> switch (detail) {
                        case "power" -> tr("phase.empyrean_trial.power_seal_broken");
                        case "wisdom" -> tr("phase.empyrean_trial.wisdom_seal_broken");
                        case "life" -> tr("phase.empyrean_trial.life_seal_broken");
                        case "expired" -> tr("phase.empyrean_trial.the_council_disperses");
                        default -> tr("phase.empyrean_trial.council_of_legends");
                    };
                };
                lines = switch (tip) {
                    case START -> detail.equals("solo") ?
                        new String[]{tr("phase.empyrean_trial.alternate_attack_types"), tr("phase.empyrean_trial.use_protect_against_heavenfall")} :
                        new String[]{tr("phase.empyrean_trial.repeated_types_deal_35_less"), tr("phase.empyrean_trial.hit_with_two_different_types")};
                    case ZENITH -> detail.equals("solo") ?
                        new String[]{tr("phase.empyrean_trial.vary_attack_types_to_bypass")} :
                        new String[]{tr("phase.empyrean_trial.both_allies_can_break_its"), tr("phase.empyrean_trial.hit_with_different_types")};
                    case INFERNO -> new String[]{tr("phase.empyrean_trial.origin_s_physical_attacks_hit")};
                    case DELUGE -> new String[]{tr("phase.empyrean_trial.origin_s_special_attacks_hit")};
                    case VERDURE -> new String[]{tr("phase.empyrean_trial.stagger_origin_to_stop_its")};
                    case MARK -> new String[]{tr("phase.empyrean_trial.switch_the_marked_ally_or")};
                    case STRIKE -> new String[]{tr("phase.empyrean_trial.the_mark_dealt_damage")};
                    case STAGGER -> new String[]{tr("phase.empyrean_trial.origin_takes_more_damage_and")};
                    case CONVERGENCE -> new String[]{tr("phase.empyrean_trial.origin_returns_at_normal_size")};
                    case UNMAKING, COUNTDOWN -> new String[]{tr("phase.empyrean_trial.no_heal"),tr("phase.empyrean_trial.extra_turn")};
                    case COLLAPSE -> new String[]{tr("phase.empyrean_trial.your_active_pok_mon_take"), tr("phase.empyrean_trial.beat_origin_before_it_repeats")};
                    case HEAVENFALL -> new String[]{tr("phase.empyrean_trial.meteor_strike_on_the_next"), tr("phase.empyrean_trial.protect_or_stagger_origin")};
                    case RITEIMPACT -> new String[]{tr("phase.empyrean_trial.unprotected_allies_take_damage")};
                    case RITECANCEL -> new String[]{tr("phase.empyrean_trial.stagger_stopped_the_meteors")};
                    case INVOCATION -> new String[]{tr("phase.empyrean_trial.gospel_will_use_this_move")};
                    case COUNCIL -> switch (detail) {
                        case "power" -> new String[]{tr("phase.empyrean_trial.gospel_loses_its_damage_bonus")};
                        case "wisdom" -> new String[]{tr("phase.empyrean_trial.gospel_loses_its_resistance")};
                        case "life" -> new String[]{tr("phase.empyrean_trial.gospel_loses_its_seal_healing")};
                        case "expired" -> new String[]{tr("phase.empyrean_trial.gospel_no_longer_has_its")};
                        default -> new String[]{tr("phase.empyrean_trial.strong_physical_hits_break_power"), tr("phase.empyrean_trial.strong_special_hits_break_wisdom"), tr("phase.empyrean_trial.super_effective_hits_break_life")};
                    };
                };
                if (tip != PhaseMechanics.OriginTip.STAGGER && client.world.getTime() < staggerUntil) {
                    lines = java.util.Arrays.copyOf(lines, lines.length + 1);
                    lines[lines.length - 1] = tr("phase.empyrean_trial.origin_is_staggered_327");
                }
            }
            default -> { return; }
        }
        var font = client.textRenderer;
        int maxWidth = Math.max(108, Math.min(204, context.getScaledWindowWidth() / 2 - 20));
        var wrapped = new java.util.ArrayList<net.minecraft.text.OrderedText>();
        for (String line : lines) wrapped.addAll(font.wrapLines(net.minecraft.text.Text.literal(line), maxWidth));
        int width = font.getWidth(title);
        for (var line : wrapped) width = Math.max(width, font.getWidth(line));

        int panelW = width + 20, panelH = 19 + 10 * wrapped.size();
        int x = context.getScaledWindowWidth() - 6 - panelW, y = noteTop(context);
        noteBottom = y + panelH;
        HudSprites.begin();
        try {
            HudSprites.note(context, x, y, panelW, panelH, accent);
            context.drawTextWithShadow(font, title, x + 13, y + 5, HudSprites.TEXT);
            for (int line = 0; line < wrapped.size(); line++)
                context.drawTextWithShadow(font, wrapped.get(line), x + 13, y + 16 + line * 10, HudSprites.TEXT);
        } finally {
            HudSprites.end();
        }
    }
}
