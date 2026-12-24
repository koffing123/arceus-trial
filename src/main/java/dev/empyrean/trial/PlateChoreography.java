package dev.empyrean.trial;

public enum PlateChoreography {
    NORMAL_RUSH("arena_plate_move", "extremespeed", TrialPackets.Field.NORMAL, 1.74, 4.25),
    NORMAL_CLAW("arena_plate_move", "shadowclaw", TrialPackets.Field.NORMAL, 2.08, 3.95),
    FIRE_SMASH("arena_fire_move", "earthpower", TrialPackets.Field.FIRE, 2.21, 4.50),
    FIRE_LUNGE("arena_fire_move", "flamethrower", TrialPackets.Field.FIRE, 2.05, 4.35),
    WATER_SURF("arena_water_move", "surf", TrialPackets.Field.WATER, 2.72, 5.10),
    WATER_THUNDER("arena_water_move", "thunder", TrialPackets.Field.WATER, 2.70, 4.65),
    GRASS_VINES("arena_grass_move", "earthpower", TrialPackets.Field.GRASS, 2.49, 4.50),
    GRASS_SWEEP("arena_grass_move", "airslash", TrialPackets.Field.GRASS, 2.31, 4.10);

    private static final PlateChoreography[] MOVES=values();
    public final String phase;
    public final String move;
    public final int field;
    public final double hit;
    public final double length;
    private final String effect;

    PlateChoreography(String phase,String move,int field,double hit,double length) {
        this.phase=phase;
        this.move=move;
        this.field=field;
        this.hit=hit;
        this.length=length;
        effect="arena_staged_"+name().toLowerCase(java.util.Locale.ROOT);
    }

    public String effect() { return effect; }

    public static PlateChoreography select(String phase,String move) {
        for(var entry:MOVES)if(entry.phase.equals(phase)&&entry.move.equals(move))return entry;
        return null;
    }

    public static PlateChoreography byId(int id) {
        return id>=0 && id<MOVES.length ? MOVES[id] : null;
    }
}
