package dev.empyrean.trial;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class IntroChamber {
    private static final int LANE_WIDTH=192;
    private static final int OFFSET_X=67;
    static final int FLOOR=120;
    static final double SPAWN_Z=-1540.5;
    public static final double ORB_Z=SPAWN_Z+6.5;
    public static final double ORB_Y=FLOOR+3.06;

    private IntroChamber() {}

    public static double centerX(double laneX) {
        return laneX+OFFSET_X;
    }

    public static double laneFor(double x) {
        return Math.floor((x+LANE_WIDTH/2d)/LANE_WIDTH)*LANE_WIDTH+.5;
    }

    public static boolean contains(Entity actor,double laneX) {
        return contains(actor.getX(),actor.getY(),actor.getZ(),laneX);
    }

    public static boolean contains(double x,double y,double z,double laneX) {
        return Math.abs(x-centerX(laneX))<2.4 && Math.abs(z-SPAWN_Z)<2.4 && y>=FLOOR+.5 && y<FLOOR+8;
    }

    static void enter(ServerWorld world,ServerPlayerEntity player,double laneX) {
        int x=(int)Math.floor(centerX(laneX)),z=(int)Math.floor(SPAWN_Z);
        var barrier=Blocks.BARRIER.getDefaultState();
        for(var spot:BlockPos.iterate(x-2,FLOOR,z-2,x+2,FLOOR,z+2)) {
            if(world.getBlockState(spot)!=barrier)world.setBlockState(spot.toImmutable(),barrier,2);
        }
        player.setVelocity(0,0,0);
        player.teleport(world,centerX(laneX),FLOOR+1,SPAWN_Z,0,-4);
        player.fallDistance=0;
    }

    static void removeLegacy(ServerWorld world,double laneX) {
        int center=(int)Math.floor(centerX(laneX));
        var wall=Blocks.BLACK_CONCRETE.getDefaultState();
        if(world.getBlockState(new BlockPos(center-10,231,-38))!=wall)return;
        var volume=BlockPos.iterate(center-10,231,-38,center+10,243,-16);

        for(var spot:volume) {
            if(legacyShell(spot,center) && world.getBlockState(spot)!=wall)return;
        }
        var air=Blocks.AIR.getDefaultState();
        for(var spot:volume) {
            if(legacyShell(spot,center))world.setBlockState(spot.toImmutable(),air,2);
        }
    }

    static boolean legacyShell(BlockPos spot,int center) {
        int y=spot.getY(),z=spot.getZ();
        return y==231 || y==243 || Math.abs(spot.getX()-center)==10 || z==-38 || z==-16;
    }
}
