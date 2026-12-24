package dev.empyrean.trial;

public final class ArenaLayout {

    public static final int LANE_WIDTH = 192;

    public static final int ARENA_Y = 225;

    public static final int BOSS_Z = 64, CHALLENGER_Z = 34;

    public static final double FIELD_Z = 46.5;
    public static final double WAVE_TICKS = .82;

    public static final int ENTRY_Y = 185, ENTRY_Z = -44;

    public static final int HALF_WIDTH = 34, FRONT = 5, BACK = 87, PILLAR_HEIGHT = 28;
    public static final int LANDING = FRONT - 5, MID = (FRONT + BACK) / 2;

    public static int columnTop(int dx,int z) {
        int x=Math.abs(dx);
        if(Math.abs(x-9)<=1 && Math.abs(z-9)<=1)return 20;
        if(Math.abs(x-19)<=1 && (Math.abs(z-11)<=1 || Math.abs(z-81)<=1))return 24;
        if(Math.abs(x-20)<=1 && z>=21 && z<=71 && (z-21)%12<=2)return 20;
        if(Math.abs(x-31)<=1 && z>=15 && z<=77 && (z-15)%12<=2)
            return z<=17 || z>=75 ? PILLAR_HEIGHT : 24;
        return 0;
    }

    private ArenaLayout() {}

    public static double laneCenter(double x) {
        return Math.floor((x + LANE_WIDTH / 2.0) / LANE_WIDTH) * LANE_WIDTH + .5;
    }

    public static double laneCenter(int slot) {
        return (double)slot * LANE_WIDTH + .5;
    }
}
