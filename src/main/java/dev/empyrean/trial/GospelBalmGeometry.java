package dev.empyrean.trial;

import java.util.ArrayList;
import java.util.List;

public final class GospelBalmGeometry {
    public static final double FLOOR=226.0;
    public static final double JUMP_CLEARANCE=.64;
    public static final double PLAYER_MARGIN=.25;
    public static final double JUMP_CEILING=1.55;
    public static final int AIR_LIMIT=27;
    enum Move { ALLOW, FENCE, RESET }
    public static final double WAVE_SPEED=.60;
    public static final double WAVE_WIDTH=1.42;
    public static final int CHARGE_TICKS=18;
    public static final int WARDS=3;
    public static final int BOSS_HEALTH=270;
    static final int STAGGER_HITS=4;
    static final int GUARDED_TICKS=21;
    static final int SKY_LOCK_TICKS=17;
    static final double GRID_INSET=.16;

    record Rect(double left,double near,double right,double far) {
        static Rect center(double x,double z,double hx,double hz) {
            return new Rect(x-hx,z-hz,x+hx,z+hz);
        }

        double x() {return (left+right)*.5;}
        double z() {return (near+far)*.5;}
        float hx() {return (float)((right-left)*.5);}
        float hz() {return (float)((far-near)*.5);}

        boolean touches(double x,double z,double margin) {
            return x>=left-margin && x<=right+margin && z>=near-margin && z<=far+margin;
        }

        Rect intersection(Rect other) {
            return new Rect(Math.max(left,other.left),Math.max(near,other.near),
                Math.min(right,other.right),Math.min(far,other.far));
        }
    }

    static Rect board(double center) {return new Rect(center-29.5,13,center+29.5,80);}
    static final int GRID_SIDE=6, JUDGMENT_SIDE=5;
    static int waveTicks(Rect board) {
        return 1+(int)Math.ceil((Math.max(board.hx(),board.hz())+WAVE_WIDTH)/WAVE_SPEED);
    }

    static Rect lane(Rect board,boolean crosswise,double offset,double width) {
        return (crosswise?Rect.center(board.x(),board.z()+offset,board.hx(),width)
            :Rect.center(board.x()+offset,board.z(),width,board.hz())).intersection(board);
    }

    static double waveRadius(int age) {return .88+age*WAVE_SPEED;}

    static List<Rect> wave(Rect board,double x,double z,double radius) {
        double inner=Math.max(0,radius-WAVE_WIDTH);
        Rect[] edges={
            new Rect(x-radius,z-radius,x+radius,z-inner),
            new Rect(x-radius,z+inner,x+radius,z+radius),
            new Rect(x-radius,z-inner,x-inner,z+inner),
            new Rect(x+inner,z-inner,x+radius,z+inner)
        };
        var visible=new ArrayList<Rect>(4);
        for(var edge:edges) {
            var region=edge.intersection(board);
            if(region.hx()>0&&region.hz()>0)visible.add(region);
        }
        return visible;
    }

    static Move movement(Rect board,double x,double y,double z,boolean onGround,int airTicks) {
        double above=y-FLOOR;
        if(above<-.24 || above>JUMP_CEILING ||
                above>.21 && (onGround || airTicks>AIR_LIMIT))return Move.RESET;
        return board.touches(x,z,-PLAYER_MARGIN)?Move.ALLOW:Move.FENCE;
    }

    static int healthFloor(int phase,boolean judgment) {
        return switch(phase) {
            case 0 -> BOSS_HEALTH*7/10;
            case 1 -> BOSS_HEALTH*3/10;
            default -> judgment ? 1 : 0;
        };
    }

    static final class Poise {
        private int phase=-1,charged;
        boolean breakOnHit(int current,int health,int amount) {
            if(phase!=current) {
                phase=current;
                charged=0;
            }
            if(amount<balmDamage(1) || charged>=STAGGER_HITS || health-amount<=healthFloor(current,false))
                return false;
            return ++charged==STAGGER_HITS;
        }
        void reset() {phase=-1;charged=0;}
    }

    public static float charge(int ticks) {
        return Math.clamp(ticks/(float)CHARGE_TICKS,0f,1f);
    }

    static int balmDamage(float charge) {return 3+Math.round(15*charge*charge*charge);}

    static int phase(int health) {
        return health<=healthFloor(1,false) ? 2 : health<=healthFloor(0,false) ? 1 : 0;
    }

    static Rect tile(Rect board,int side,int col,int row,double gap) {
        double dx=(board.right-board.left)/side,dz=(board.far-board.near)/side;
        return new Rect(board.left+col*dx+gap,board.near+row*dz+gap,
            board.left+(col+1)*dx-gap,board.near+(row+1)*dz-gap);
    }

    static List<Rect> splitWave(Rect board,double x,double z,double radius,double offset) {
        var regions=new ArrayList<Rect>(6);
        for(var edge:wave(board,x,z,radius)) {
            if(edge.hx()<=edge.hz() || offset+1.8<edge.left || offset-1.8>edge.right) {
                regions.add(edge);
                continue;
            }
            if(edge.left<offset-1.8)regions.add(new Rect(edge.left,edge.near,offset-1.8,edge.far));
            if(edge.right>offset+1.8)regions.add(new Rect(offset+1.8,edge.near,edge.right,edge.far));
        }
        return regions;
    }
    static double balmSpeed(float charge) {return .54+.73*charge;}
    static double balmGravity(float charge) {return .012-.008*charge;}

    private GospelBalmGeometry() {}
}
