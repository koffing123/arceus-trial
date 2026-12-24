package dev.empyrean.trial;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class Island {
    private Island(){}
    public static final int DEPTH=22;

    public static int courtDepth(int x, int z) {

        double a=Math.abs(x)/(ArenaLayout.HALF_WIDTH+1.0);
        double b=Math.abs(z-ArenaLayout.MID)/(ArenaLayout.BACK-ArenaLayout.MID+1.0);
        double r=Math.sqrt(Math.hypot(a*a,b*b));
        int ridge=Math.floorMod(x*31+z*17+x*z*7,5)-2;
        return Math.clamp(3+(int)(18*Math.pow(Math.max(0,1-r),1.45))+ridge,1,DEPTH);
    }

    public static int depth(int x,int z,int rx,int rz) {
        double r=Math.hypot(x/(double)rx,z/(double)rz);
        if(r>1.05)return 0;
        int ridge=Math.floorMod(x*31+z*17+x*z*7,5)-2;
        return Math.clamp(3+(int)(18*Math.pow(Math.max(0,1-r),1.45))+ridge,1,DEPTH);
    }

    public static void column(ServerWorld world,int x,int y,int z,int depth,boolean clear){
        var pos=new BlockPos.Mutable();
        int vein=Math.floorMod(x*73+z*41+x*z,11);
        for(int d=1;d<=depth;d++){
            pos.set(x,y-d,z);
            BlockState state=(clear?Blocks.AIR:d<=2?vein<3?Blocks.CALCITE:Blocks.DIORITE:
                (d+vein/4)%6==0?Blocks.TUFF:d>11?Blocks.DEEPSLATE:vein<4?Blocks.ANDESITE:Blocks.STONE).getDefaultState();
            if(clear || world.isAir(pos))world.setBlockState(pos,state,2);
        }
    }
}
