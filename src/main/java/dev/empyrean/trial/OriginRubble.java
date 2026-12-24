package dev.empyrean.trial;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class OriginRubble {
    private OriginRubble(){}

    static int fractureHeight(int cx,int cz){
        int top=ArenaLayout.columnTop(cx,cz);
        int fracture=Math.floorMod(17*cx+11*cz,19);
        if(OriginFinale.openCorner(cx,cz,ArenaLayout.BACK))return 4;
        return Math.min(top,fracture<10 ? 6+2*(fracture%4) : 16+2*(fracture%6));
    }

    public static BlockState brokenCourse(Block ruinedPillar,int x,int z,int dy){
        int u=ArenaLayout.columnTop(x-1,z)==0?-1:ArenaLayout.columnTop(x+1,z)==0?1:0;
        int v=ArenaLayout.columnTop(x,z-1)==0?-1:ArenaLayout.columnTop(x,z+1)==0?1:0;
        int height=fractureHeight(x-u,z-v);
        if(dy>height)return net.minecraft.block.Blocks.AIR.getDefaultState();
        if(!(ruinedPillar instanceof EmpyreanPillar rubble))return ruinedPillar.getDefaultState();
        return EmpyreanPillar.styled(rubble.section(dy<height,dy>1).with(EmpyreanPillar.PART,5+u+3*v),x,z,dy);
    }

    public static BlockState stump(Block ruinedPillar,int cx,int cz,int u,int v,int dy,int height){
        if(!(ruinedPillar instanceof EmpyreanPillar rubble))return ruinedPillar.getDefaultState();
        return rubble.section(dy<height,dy>1).with(EmpyreanPillar.PART,5+u+3*v)
            .with(EmpyreanPillar.STYLE,EmpyreanPillar.styleFor(cx,cz,dy,height));
    }

    static BlockState cracked(BlockState original, BlockState broken) {
        if (!original.contains(ArenaStone.TILE) || !broken.contains(ArenaStone.TILE)) return broken;
        return broken.with(ArenaStone.TILE,original.get(ArenaStone.TILE))
                     .with(ArenaStone.TURN,original.get(ArenaStone.TURN));
    }

    public static BlockState rehearsalStone(BlockState broken,int x,int z) {
        return broken.contains(ArenaStone.TILE) ? ArenaStone.inlaid(broken,x,z) : broken;
    }

    public static BlockState restoredScar(ServerWorld world,BlockPos pos,int dx,int floor,
            BlockState state,BlockState marble,BlockState ruined,Block pillar,Block ruinedPillar){
        int z=pos.getZ();
        if(z<ArenaLayout.FRONT || Math.abs(dx)>ArenaLayout.HALF_WIDTH)return state;
        int scar=Math.floorMod(z*19+dx*13+(z/4)*(dx/3)*7,31);
        boolean rift=Math.abs(dx-(z-48)/3)<2 || Math.abs(dx+(z-49)/3)<2;
        if(pos.getY()==floor && state.isOf(marble.getBlock()) && scar<(rift?24:7))return cracked(state,ruined);
        if(pos.getY()>floor && state.isOf(pillar) && state.get(EmpyreanPillar.PART)!=0)
            return brokenCourse(ruinedPillar,dx,z,pos.getY()-floor);
        if(pos.getY()>floor && scar%3==1 && state.isOf(pillar) && state.get(EmpyreanPillar.PART)==0 && ruinedPillar instanceof EmpyreanPillar rubble){
            var above=world.getBlockState(pos.up());
            var below=world.getBlockState(pos.down());
            return rubble.section(above.isOf(pillar)||above.isOf(rubble),
                below.isOf(pillar)||below.isOf(rubble)).with(EmpyreanPillar.PART,state.get(EmpyreanPillar.PART));
        }
        return state;
    }
}
