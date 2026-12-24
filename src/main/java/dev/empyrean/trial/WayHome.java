package dev.empyrean.trial;

public final class WayHome {
    private WayHome() {}

    public enum Phase {

        ORB, HALL, SCENE, BALM,
        PLATES, GOSPEL, ORIGIN,

        ASCENT, SUMMIT, ESCAPE, COURT,

        TEST
    }

    public enum End { WON, LOST, LEFT, DIED, DISCONNECTED }

    public enum Next {

        HOME,

        RESUME
    }

    public enum Point {

        STARTED,

        SAVED,

        BED_OR_SPAWN
    }

    public static Next next(Phase phase,End end,boolean rewardsOwed) {
        if(end==End.WON || end==End.LOST || end==End.LEFT)return Next.HOME;

        if(rewardsOwed && (phase==Phase.ESCAPE || phase==Phase.COURT))return Next.RESUME;
        if(end==End.DIED)return Next.HOME;
        return switch(phase) {
            case ORB, HALL, SCENE, BALM -> Next.RESUME;
            default -> Next.HOME;
        };
    }

    public static Point point(String startedIn,String savedIn) {
        if(startedIn!=null && !isTrial(startedIn))return Point.STARTED;
        return "minecraft:overworld".equals(savedIn)?Point.SAVED:Point.BED_OR_SPAWN;
    }

    public static boolean isTrial(String dimension) {
        return "empyrean_trial:empyrean".equals(dimension) || "empyrean_finale:stage".equals(dimension);
    }

    public static boolean keepsAscent(Phase phase,End end) {
        return end!=End.WON && (phase==Phase.ASCENT || phase==Phase.SUMMIT);
    }
}
