package dev.empyrean.trial;

public enum ArenaImpact {
    JUDGMENT(TrialPackets.Field.NORMAL,"judgment",1.55,"judgment",13,false),
    RUSH(PlateChoreography.NORMAL_RUSH,"extreme_speed",6,false),
    CLAW(PlateChoreography.NORMAL_CLAW,"shadow_claw",8,false),
    RECOVER(TrialPackets.Field.NORMAL,"recover",1.96,"recover",12,true),
    FIRE_LUNGE(PlateChoreography.FIRE_LUNGE,"flamethrower",13,false),
    FIRE_SMASH(PlateChoreography.FIRE_SMASH,"earth_power",9,true),
    SOLAR_BEAM(TrialPackets.Field.FIRE,"solarbeam",2.45,"solar_beam",17,false),
    ERUPTION(TrialPackets.Field.FIRE,"eruption",2.21,"eruption",12,false),
    SURF(PlateChoreography.WATER_SURF,"surf",18,false),
    ICE_BEAM(TrialPackets.Field.WATER,"icebeam",2.30,"ice_beam",11,false),
    THUNDER(PlateChoreography.WATER_THUNDER,"thunder",10,false),
    CALM_MIND(TrialPackets.Field.WATER,"calmmind",2.00,"calm_mind",12,true),
    ENERGY_BALL(TrialPackets.Field.GRASS,"energyball",2.86,"energy_ball",11,false),
    VINES(PlateChoreography.GRASS_VINES,"vines",9,false),
    AIR_SLASH(PlateChoreography.GRASS_SWEEP,"air_slash",10,false),
    GIGA_DRAIN(TrialPackets.Field.GRASS,"gigadrain",2.00,"giga_drain",16,false);

    private static final ArenaImpact[] CUES=values();
    public final int phase;
    final String move;
    public final String cue;
    public final int delay;

    public final int leadTicks;
    public final boolean caster;

    ArenaImpact(int phase,String move,double impact,String cue,int leadTicks,boolean caster) {
        this.phase=phase;
        this.move=move;
        this.cue="arena_impact_"+cue;
        this.delay=(int)Math.round(20*impact);
        if(leadTicks<0 || leadTicks>delay)throw new IllegalArgumentException(cue);
        this.leadTicks=leadTicks;
        this.caster=caster;
    }

    ArenaImpact(PlateChoreography timing,String sound,int leadTicks,boolean caster) {
        this(timing.field,timing.move,timing.hit,sound,leadTicks,caster);
    }

    static String castForMove(String fallback,String move) {
        return "gigadrain".equals(move) ? "challenge_focus" : fallback;
    }

    static ArenaImpact find(int field,String move) {
        for(var impact:CUES)if(impact.phase==field&&impact.move.equals(move))return impact;
        return null;
    }

    public static ArenaImpact fromId(int id) { return id>=0&&id<CUES.length?CUES[id]:null; }
}
