package dev.empyrean.trial.compat.fabric.api.event.player;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class PlayerBlockBreakEvents {
    public interface Before { boolean beforeBlockBreak(World world, PlayerEntity player, BlockPos pos, BlockState state, BlockEntity entity); }
    public static final Event<Before> BEFORE = new Event<>();
}
