package dev.empyrean.trial;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;

final class EmpyreanPillar extends Block {
    private static final BooleanProperty ABOVE=BooleanProperty.of("above");
    private static final BooleanProperty BELOW=BooleanProperty.of("below");

    static final IntProperty PART=IntProperty.of("part",0,9);

    static final IntProperty STYLE=IntProperty.of("style",0,10);

    static int dx(BlockState state) {return state.get(PART)==0?0:(state.get(PART)-1)%3-1;}
    static int dz(BlockState state) {return state.get(PART)==0?0:(state.get(PART)-1)/3-1;}

    private static final VoxelShape SHAFT=createCuboidShape(3,0,3,13,16,13);
    private static final VoxelShape BASE=VoxelShapes.union(SHAFT,createCuboidShape(.5,0,.5,15.5,4,15.5));
    private static final VoxelShape CAPITAL=VoxelShapes.union(SHAFT,createCuboidShape(.5,12.25,.5,15.5,16,15.5));
    private static final VoxelShape SINGLE=VoxelShapes.union(BASE,CAPITAL);

    EmpyreanPillar(AbstractBlock.Settings settings) {
        super(settings);
        setDefaultState(section(false,false).with(ArenaStone.PATINA,ArenaStone.Patina.CLEAN).with(PART,0).with(STYLE,0));
    }

    static int styleFor(int cx,int cz,int dy,int height) {
        int seed=cx*31+cz*977;
        int h=seed*73856093^dy*19349663;
        h=(h^(h>>>13))*0x5bd1e995;
        int k=Integer.remainderUnsigned(h^(h>>>15),100);
        if(dy==1 || dy==height)return k<60?0:k<80?1:k<90?2:3;
        if(dy==2)return 8;
        if(dy==height-1)return 9;
        if(dy==3)return 7;
        if(dy==4)return 10;
        int[][] table={{0,34},{1,18},{2,14},{3,9},{4,6},{5,6},{6,13}};
        for(int[] row:table){ if(k<row[1])return row[0]; k-=row[1]; }
        return 0;
    }

    static BlockState styled(BlockState state,int dx,int z,int dy) {
        if(state.get(PART)==0)return state;
        int cx=dx-dx(state),cz=z-dz(state);
        int height=ArenaLayout.columnTop(cx,cz);
        return height<=0?state:state.with(STYLE,styleFor(cx,cz,dy,height));
    }

    static void reconnect(net.minecraft.server.world.ServerWorld world,BlockPos pos) {
        BlockState state=world.getBlockState(pos);
        if(!state.isOf(TrialMod.PILLAR) || state.get(PART)==0)return;
        BlockState connected=state.with(ABOVE,world.getBlockState(pos.up()).isOf(TrialMod.PILLAR))
            .with(BELOW,world.getBlockState(pos.down()).isOf(TrialMod.PILLAR));
        if(connected!=state)world.setBlockState(pos,connected,Block.NOTIFY_LISTENERS);
    }

    BlockState section(boolean above,boolean below) {
        return getDefaultState().with(ABOVE,above).with(BELOW,below);
    }

    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder) {
        builder.add(ABOVE,BELOW,ArenaStone.PATINA,PART,STYLE);
    }

    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        var world=context.getWorld();
        var pos=context.getBlockPos();
        return section(world.getBlockState(pos.up()).isOf(this),
            world.getBlockState(pos.down()).isOf(this));
    }

    @Override protected BlockState getStateForNeighborUpdate(BlockState state,Direction side,BlockState neighbor,
        WorldAccess world,BlockPos pos,BlockPos neighborPos) {
        if(side==Direction.UP)return state.with(ABOVE,neighbor.isOf(this));
        if(side==Direction.DOWN)return state.with(BELOW,neighbor.isOf(this));
        return state;
    }

    private static VoxelShape slice(int x,int z,double inset,double bottom,double top) {
        return createCuboidShape(x<0?inset:0,bottom,z<0?inset:0,x>0?16-inset:16,top,z>0?16-inset:16);
    }

    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView view,BlockPos pos,ShapeContext context) {
        if(state.get(PART)!=0) {
            int x=dx(state),z=dz(state);
            var shape=slice(x,z,9,0,16);
            if(!state.get(BELOW))shape=VoxelShapes.union(shape,slice(x,z,1.5,0,4));
            if(!state.get(ABOVE))shape=VoxelShapes.union(shape,slice(x,z,1.5,12,16));
            return shape;
        }
        if(state.get(ABOVE))return state.get(BELOW)?SHAFT:BASE;
        return state.get(BELOW)?CAPITAL:SINGLE;
    }
}
