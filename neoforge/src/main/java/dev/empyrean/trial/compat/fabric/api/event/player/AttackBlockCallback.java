package dev.empyrean.trial.compat.fabric.api.event.player;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

public interface AttackBlockCallback {
    Event<AttackBlockCallback> EVENT = new Event<>();
    ActionResult interact(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction);
}
