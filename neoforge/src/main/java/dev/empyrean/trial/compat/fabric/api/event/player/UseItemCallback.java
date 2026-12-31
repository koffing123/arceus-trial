package dev.empyrean.trial.compat.fabric.api.event.player;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public interface UseItemCallback {
    Event<UseItemCallback> EVENT = new Event<>();
    TypedActionResult<ItemStack> interact(PlayerEntity player, World world, Hand hand);
}
