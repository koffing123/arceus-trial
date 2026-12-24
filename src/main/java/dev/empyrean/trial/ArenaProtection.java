package dev.empyrean.trial;

import dev.empyrean.trial.finale.Finale;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.item.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public final class ArenaProtection {
    private ArenaProtection() {}

    private static final String HELD = "empyrean_arena_hold";

    public static boolean arena(World world) {
        var key = world.getRegistryKey();
        return key.equals(TrialMod.REALM) || key.equals(Finale.STAGE);
    }

    public static boolean exempt(PlayerEntity player) {
        return player.getAbilities().creativeMode && player.hasPermissionLevel(2);
    }

    public static boolean denies(PlayerEntity player, World world) {
        return arena(world) && !exempt(player) && !player.isSpectator();
    }

    static boolean changesBlocks(Item item) {
        return item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem
            || item instanceof FireChargeItem || item instanceof BoneMealItem || item instanceof MiningToolItem
            || item instanceof ShearsItem || item instanceof HoneycombItem || item instanceof BrushItem
            || item instanceof EndCrystalItem || item instanceof DecorationItem || item instanceof ArmorStandItem
            || item instanceof MinecartItem || item instanceof BoatItem;

    }

    static boolean fixture(Entity entity) {
        return entity instanceof AbstractDecorationEntity || entity instanceof ArmorStandEntity
            || entity instanceof EndCrystalEntity || entity instanceof VehicleEntity;
    }

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> !denies(player, world));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) ->
            denies(player, world) ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
            denies(player, world) && !EmpyreanWaystone.is(world.getBlockState(hit.getBlockPos()))
                && changesBlocks(player.getStackInHand(hand).getItem()) ? ActionResult.FAIL : ActionResult.PASS);
        UseItemCallback.EVENT.register((player, world, hand) -> {
            var stack = player.getStackInHand(hand);
            var item = stack.getItem();
            boolean placesInAir = item instanceof BucketItem || item instanceof BoatItem;
            return denies(player, world) && placesInAir ? TypedActionResult.fail(stack) : TypedActionResult.pass(stack);
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            denies(player, world) && fixture(entity) ? ActionResult.FAIL : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            denies(player, world) && fixture(entity) ? ActionResult.FAIL : ActionResult.PASS);
        ServerTickEvents.END_SERVER_TICK.register(ArenaProtection::tick);
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            var abilities = player.getAbilities();
            if (denies(player, player.getWorld())) {

                if (abilities.allowModifyWorld) {
                    abilities.allowModifyWorld = false;
                    player.sendAbilitiesUpdate();
                }
                player.addCommandTag(HELD);
            } else if (player.getCommandTags().contains(HELD)) {
                player.removeCommandTag(HELD);
                boolean normal = !player.interactionManager.getGameMode().isBlockBreakingRestricted();
                if (abilities.allowModifyWorld != normal) {
                    abilities.allowModifyWorld = normal;
                    player.sendAbilitiesUpdate();
                }
            }
        }
    }

}
