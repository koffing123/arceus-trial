package dev.empyrean.trial.compat.fabric.api.event.player;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;

public interface UseBlockCallback {
    Event<UseBlockCallback> EVENT = new Event<>();
    ActionResult interact(PlayerEntity player, World world, Hand hand, BlockHitResult hit);
}
