package dev.empyrean.trial;

import java.util.List;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.text.Text;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

public final class EmpyreanWaystone extends Block {
    public static final DirectionProperty FACING=HorizontalFacingBlock.FACING;
    private static final VoxelShape PLINTH=VoxelShapes.union(createCuboidShape(1,0,1,15,3,15),
        createCuboidShape(3,3,4,13,5,12));
    private static final VoxelShape ALONG_X=VoxelShapes.union(PLINTH,createCuboidShape(2,5,6,14,16,10)).simplify();
    private static final VoxelShape ALONG_Z=VoxelShapes.union(createCuboidShape(1,0,1,15,3,15),
        createCuboidShape(4,3,3,12,5,13),createCuboidShape(6,5,2,10,16,14)).simplify();

    EmpyreanWaystone() {
        super(AbstractBlock.Settings.create().mapColor(MapColor.OFF_WHITE).strength(2.5f,6)
            .sounds(BlockSoundGroup.CALCITE).luminance(state->7).nonOpaque());
        setDefaultState(getStateManager().getDefaultState().with(FACING,Direction.NORTH));
    }

    public static BlockState placed() { return TrialMod.WAYSTONE.getDefaultState().with(FACING,Direction.WEST); }

    public static boolean is(BlockState state) { return state.isOf(TrialMod.WAYSTONE) || state.isOf(Blocks.LODESTONE); }

    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder) { builder.add(FACING); }

    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(FACING,context.getHorizontalPlayerFacing().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state,BlockRotation rotation) {
        return state.with(FACING,rotation.rotate(state.get(FACING)));
    }

    @Override protected BlockState mirror(BlockState state,BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView view,BlockPos pos,ShapeContext context) {
        return state.get(FACING).getAxis()==Direction.Axis.Z?ALONG_X:ALONG_Z;
    }

    @Override public void appendTooltip(ItemStack stack,Item.TooltipContext context,List<Text> lines,TooltipType type) {
        lines.add(Text.translatable("tooltip.empyrean_trial.empyrean_waystone").formatted(Formatting.GRAY));
    }
}
