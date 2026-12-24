package dev.empyrean.trial;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;

final class RuinedMarble extends Block {
    RuinedMarble(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(ArenaStone.TILE,0).with(ArenaStone.TURN,0));
    }

    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder) {
        builder.add(ArenaStone.TILE,ArenaStone.TURN);
    }
}
