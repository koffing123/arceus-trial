package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class CaptureShot {
    private CaptureShot(){}
    static double ramp(double t,double from,double to){return FlightPath.ease((t-from)/(to-from));}
    public static double lift(double t){return ramp(t,5.75,7.02);}
    public static double arm(double t){
        return .24+1.28*ramp(t,.34,1.79)-.18*ramp(t,5.13,5.43)+1.64*lift(t)
                +.07*Math.sin((t-7)*8)*ramp(t,6.7,7)* (1-ramp(t,7,7.6));
    }
    static Point feet(Point crater){return crater.add(0,1,-7);}
    static Point hand(Point crater,double t){
        double a=arm(t);
        return feet(crater).add(-.31,1.29-.67*Math.cos(a),.67*Math.sin(a));
    }
    static Point beta(Point crater,double t){
        double p=ramp(t,4.06,5.19);
        return crater.add(0,1.13+.08*Math.sin(t*4),-.75*ramp(t,2.7,4.1))
            .mix(hand(crater,t),p).add(0,.8*Math.sin(Math.PI*p),0);
    }
    static Shot camera(Point crater,double t,Shot own){
        var p=feet(crater);
        var h=hand(crater,t);
        var opening=new Shot(p.add(-3.25,1.87,-2.65),h.mix(crater.add(0,2.9,0),.49));
        var close=new Shot(crater.add(-3.3,2.25,-5.1),crater.add(0,2.48,0));
        var catchShot=new Shot(h.add(-1.52,.36,1.65),h.add(0,0,.10));
        var high=new Shot(p.add(.55,.78,2.02),p.add(-.14,1.43,0));
        return opening.mix(close,ramp(t,1.52,2.6))
            .mix(new Shot(p.add(-3.8,1.85,3.6),beta(crater,t).mix(h,.48)),ramp(t,2.8,4.0))
            .mix(catchShot,ramp(t,4.28,5.21)).mix(high,ramp(t,5.76,6.97))
            .mix(own,ramp(t,7.65,8.18));
    }
}
