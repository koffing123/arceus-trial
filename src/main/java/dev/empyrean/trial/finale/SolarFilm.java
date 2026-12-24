package dev.empyrean.trial.finale;

import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class SolarFilm {
    public static final Point SUN=new Point(-16,353,18);
    public static final Point FOCUS=new Point(11,351,22);
    public static final Point EARTH=new Point(26,349,26);
    public static final Point EARTH_RAY=new Point(-44,372,17);
    public static final Point SKY_RAY=new Point(-8,306,15);
    public static final Point IMPACT=new Point(0,SolarBattle.Y,SolarBattle.ALLY_Z);

    public static final double BEAM_REACH=240, EARTH_RADIUS=8.5;
    public static final Point SUN_SHOT=new Point(23,-19,-19).norm();
    public static Point earthRayStart(){ return EARTH.add(EARTH_RAY.subtract(EARTH).norm().scale(BEAM_REACH)); }
    public static Point skyRayStart(){ return IMPACT.add(SKY_RAY.subtract(IMPACT).norm().scale(BEAM_REACH)); }
    public static final double ORBIT_START=1.30, RELEASE=4.85, EARTH_CUT=5.23, ORBIT_END=6.62, HIT=7.10, END=9.8;
    public static final Shot BATTLE=new Shot(new Point(22,260,54),new Point(0,257,32));

    public static final double FRACTURE=3.10, RETURN=4.25, BREAK_END=5.80;

    public static Shot intercept(double t){
        if(t<ORBIT_START)return camera(t);
        if(t<RETURN){
            var start=camera(ORBIT_START);
            var focus=new Shot(FOCUS.add(17,13,34),FOCUS.mix(SUN,.33));
            var drift=new Shot(FOCUS.add(24,16,42),FOCUS.mix(SUN,.2));
            return start.mix(focus,FlightPath.ease((t-ORBIT_START)/1.8))
                .mix(drift,FlightPath.ease((t-FRACTURE-.1)/1.05));
        }
        return new Shot(new Point(10,256,42),new Point(0,257,SolarBattle.FOE_Z))
            .mix(BATTLE,FlightPath.ease((t-RETURN)/(BREAK_END-RETURN)));
    }

    public static double interceptFlash(double t){
        return Math.max(pulse(t,ORBIT_START,.20)*.72,Math.max(pulse(t,FRACTURE,.15)*.60,pulse(t,RETURN,.17)*.78));
    }

    public static boolean inOrbit(double t){ return t>=ORBIT_START && t<ORBIT_END; }

    public static Shot camera(double t){
        if(t<ORBIT_START){
            var lock=new Shot(new Point(17,268,48),new Point(0,252,36));
            var rise=new Shot(new Point(30,291,72),new Point(0,273,28));
            return BATTLE.mix(lock,FlightPath.ease(t/.55)).mix(rise,FlightPath.ease((t-.48)/.82));
        }
        if(t<EARTH_CUT){
            double pullback=FlightPath.ease((t-ORBIT_START)/2.45);
            double turn=FlightPath.ease((t-2.8)/2.4);
            var close=new Shot(new Point(-10,365,43),SUN.mix(FOCUS,.12));
            var wide=new Shot(new Point(27,374,78),SUN.mix(FOCUS,.52+.10*turn));
            return close.mix(wide,pullback);
        }
        if(t<ORBIT_END){
            double a=FlightPath.ease((t-EARTH_CUT)/(ORBIT_END-EARTH_CUT));
            return new Shot(new Point(7+13*a,368-5*a,83-7*a),new Point(2+14*a,353,24));
        }
        if(t<HIT+.92){
            double shake=Math.exp(-Math.max(0,t-HIT)*8)*Math.sin(t*52)*.48*FlightPath.ease((t-HIT)/.035);
            var impact=new Shot(new Point(31+shake,272-shake,59),new Point(0,263+shake,34));
            return impact;
        }
        double swing=FlightPath.ease((t-HIT-.92)/1.0);
        var sweep=new Shot(new Point(27-8*swing,270,65),new Point(0,258,34));
        return sweep.mix(BATTLE,FlightPath.ease((t-8.70)/(END-8.70)));
    }

    public static double flash(double t){
        return Math.max(pulse(t,ORBIT_START,.22),Math.max(pulse(t,ORBIT_END,.13),pulse(t,HIT,.22)))*.82;
    }

    private static double pulse(double t,double at,double length){
        return 1-FlightPath.ease(Math.abs(t-at)/length);
    }
}
