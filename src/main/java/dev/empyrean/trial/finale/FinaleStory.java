package dev.empyrean.trial.finale;

import java.util.LinkedHashMap;
import java.util.Map;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import dev.empyrean.trial.OriginRubble;
import dev.empyrean.trial.ArenaLayout;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

public final class FinaleStory {

    static final int RUN_CUT=806;
    static final int HALF_WIDTH=ArenaLayout.HALF_WIDTH;
    static final int OFFSET=ArenaLayout.BACK-FlightPath.EDGE;
    public static final double REVEAL=27.9;
    public static final double TAKEOFF=36.25;
    static final Point PLAYER=new Point(.5,FlightPath.FLOOR+1,-11.5);
    public static final Point ALTAR=new Point(.5,FlightPath.FLOOR+1,12.5);

    private FinaleStory(){}

    static Map<BlockPos,BlockState> capture(ServerPlayerEntity player,int firstRow,int lastRow){
        var world=player.getServerWorld();
        int center=(int)Math.floor((player.getX()+96)/192)*192;

        int offset=OFFSET;
        var stone=Finale.stone("empyrean_glass",Blocks.TUBE_CORAL);
        var ruined=Finale.stone("ruined_marble",Blocks.TUBE_CORAL);
        var pillar=Finale.stone("empyrean_pillar",Blocks.TUBE_CORAL).getBlock();
        var ruinedPillar=Finale.stone("ruined_pillar",Blocks.TUBE_CORAL).getBlock();
        var result=new LinkedHashMap<BlockPos,BlockState>();
        for(int z=firstRow;z<=lastRow;z++){
            for(int x=-HALF_WIDTH;x<=HALF_WIDTH;x++){
                int top=ArenaLayout.columnTop(x,z+offset);
                for(int dy=0;dy<=top;dy++){
                    var pos=new BlockPos(center+x,225+dy,z+offset);
                    var state=world.getBlockState(pos);

                    state=OriginRubble.restoredScar(world,pos,x,225,state,stone,ruined,pillar,ruinedPillar);
                    if(!state.isAir())result.put(new BlockPos(x,FlightPath.FLOOR+dy,z),state);
                }
            }
        }

        for(int z=(int)Math.floor(PLAYER.z());z<=lastRow;z++)
            for(int x=-1;x<=1;x++) result.putIfAbsent(new BlockPos(x,FlightPath.FLOOR,z),OriginRubble.rehearsalStone(ruined,x,z+offset));
        return result;
    }

    public static Point originBody(double t){
        double lift=FlightPath.ease((t-5)/19);
        return ALTAR.add(0,3.2*lift+.12*lift*Math.sin(t*2.3),0);
    }

    static final double CROUCH=35.45;
    public static final double SHOT_A_END=36.95, SHOT_B_END=38.35, SETTLE=39.25, CUT=RUN_CUT/20.0;
    static final double CAP=1.2, VEL=14, ACC=55;

    public static double leapRise(double l){
        if(l<=0)return 0;
        if(l<CAP)return VEL*l+ACC*l*l;
        return VEL*CAP+ACC*CAP*CAP+(VEL+2*ACC*CAP)*(l-CAP);
    }

    static double coil(double t){
        return FlightPath.ease((t-CROUCH)/.8)*(1-FlightPath.ease((t-TAKEOFF)/.07));
    }

    public static Point leapBody(double t){
        double l=Math.max(0,t-TAKEOFF);
        return ALTAR.add(0,1.35-.85*coil(t)+leapRise(l),2.2*Math.min(l,1.5));
    }

    public static float heading(double t){
        double lookBack=FlightPath.ease((t-REVEAL)/2.5);
        double turnAway=FlightPath.ease((t-REVEAL-3.0)/3.2);
        return (float)(143+37*lookBack-180*turnAway);
    }

    public static float leapPitch(double t){
        double l=Math.max(0,t-TAKEOFF);
        return (float)Math.toRadians(-12*coil(t)+62*FlightPath.ease(l/.32)+10*FlightPath.ease((l-.6)/1.5));
    }

    public static Shot camera(double t){
        var opening=new Shot(PLAYER.add(7.2,3,-5),ALTAR.add(0,2,-3));
        double angle=Math.toRadians(-58+40*FlightPath.ease((t-5)/17));
        var orbit=new Shot(ALTAR.add(17*Math.cos(angle),7.5,17*Math.sin(angle)),originBody(Math.min(t,REVEAL)).add(0,3,0));
        var reveal=new Shot(PLAYER.add(5,5,2),originBody(t).mix(leapBody(t),FlightPath.ease((t-REVEAL+.4)/.85)).add(0,3,-1));
        var wide=opening.mix(orbit,FlightPath.ease((t-2)/5)).mix(reveal,FlightPath.ease((t-22)/4));
        if(t<CROUCH)return wide;

        var coil=new Shot(ALTAR.add(7.5,2.2,-10.5),leapBody(t).add(0,1.2,0));
        if(t<TAKEOFF)return wide.mix(coil,FlightPath.ease((t-CROUCH)/.8));
        double l=t-TAKEOFF;
        if(t<SHOT_A_END){

            double tremble=Math.exp(-l*7)*.22*Math.sin(l*61);
            return new Shot(ALTAR.add(4.2,.45+tremble,-7.5),leapBody(t-.07).add(tremble,1.0,0));
        }
        if(t<SHOT_B_END){

            double k=FlightPath.ease((t-SHOT_A_END)/1.4);
            Point body=leapBody(t);
            return new Shot(body.add(5.5-2.5*k,-10-4*k,-6+3*k),body.add(0,3,0));
        }

        Point runTarget=PLAYER.add(0,.8,2.3);
        var run=new Shot(runTarget.add(5.9,2.1,-8.7),runTarget);
        var up=new Shot(PLAYER.add(1.6,1.4,-2.6),leapBody(t));
        return up.mix(run,FlightPath.ease((t-SETTLE)/(CUT-SETTLE)));
    }

    public static double flash(double t){
        return 1-FlightPath.ease(Math.abs(t-REVEAL)/.88);
    }
}
