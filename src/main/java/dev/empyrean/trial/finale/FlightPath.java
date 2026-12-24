package dev.empyrean.trial.finale;

public final class FlightPath {
    public static final int FLOOR = 86, EDGE = 24;
    public static final double CATCH = 1.85, REVEAL = 3.65, HIGH_SHOT = 6.9, CLOUDS = 13.6,
        BEAMS = 15, ORBIT_END = BEAMS+4, LAND = 36, END = 42;

    public record Point(double x,double y,double z) {
        public Point add(double x,double y,double z){ return new Point(this.x+x,this.y+y,this.z+z); }
        public Point add(Point p){ return add(p.x,p.y,p.z); }
        public Point subtract(Point p){ return add(-p.x,-p.y,-p.z); }
        public Point scale(double factor){ return new Point(x*factor,y*factor,z*factor); }
        public Point mix(Point p,double u){ return add(p.subtract(this).scale(u)); }
        public double length(){ return Math.sqrt(x*x+y*y+z*z); }
        public Point norm(){ return scale(1/Math.max(length(),1e-8)); }
        public Point cross(Point p){ return new Point(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x); }
    }

    public record Shot(Point eye,Point target) {
        public Shot mix(Shot other,double factor) {
            return new Shot(eye.mix(other.eye,factor),target.mix(other.target,factor));
        }
    }

    private static final Point UP=new Point(0,1,0);
    public static double clamp(double x){ return Math.max(0,Math.min(1,x)); }
    public static double ease(double x){ double u=clamp(x); return u*u*u*(10+u*(6*u-15)); }

    public static Point empyrean(double t) {
        double climb=Math.min(Math.max(t,0),36);
        double settle=ease((t-32)/4);
        return new Point(0,FLOOR+11+4.08*climb+4.8*settle,34-.8*Math.sin(climb*.34)*(1-settle)-10*settle);
    }

    public static Point freeFall(double t,double launchX,double launchY,double launchZ) {
        double u=clamp(t/CATCH);
        return new Point(launchX+.40*u*u,launchY+3.7*u-14.1*u*u,launchZ+8.6*u+1.5*u*u);
    }

    private static Point spiral(double t) {
        double slide=t-CATCH;
        double angle=-1.38+.59*slide+.12*Math.sin(.29*slide);
        double dodge=ease((t-BEAMS)/2.4)*(1-ease((t-29)/3));
        double weave=Math.sin((t-BEAMS)*1.34);
        double radius=12.3+2.15*dodge*weave;
        double gap=19.4-13.7*ease((t-3.3)/5.5);
        return empyrean(t).add(radius*Math.cos(angle),-gap-3.0*dodge*Math.sin((t-BEAMS)*1.34-.84),radius*Math.sin(angle));
    }

    public static Point ray(double t,double launchX,double launchY,double launchZ) {
        var catchPoint=freeFall(CATCH,launchX,launchY,launchZ).add(.9,-2.6,2.6);
        var riseVelocity=spiral(CATCH+.01).subtract(spiral(CATCH-.01)).scale(50).add(0,4.3,0);
        if(t<CATCH) {
            var diveStart=catchPoint.add(-10,-19,-8.5);
            return hermite(diveStart,new Point(3,8,2),catchPoint,riseVelocity,t/CATCH,CATCH);
        }
        double elapsed=t-CATCH;
        var courseOffset=catchPoint.subtract(spiral(CATCH)).scale(1-ease(elapsed/6.85));
        double pullUp=4.3*elapsed*(1-ease(elapsed/5.8));
        var climb=spiral(t).add(courseOffset).add(0,pullUp,0);
        var flyPast=landing().add((t-LAND)*1.05,1.9+(t-LAND)*1.35,(t-LAND)*6.0);
        return climb.mix(flyPast,ease((t-30.4)/5.4));
    }

    private static Point hermite(Point a,Point av,Point b,Point bv,double u,double duration) {
        double uu=u*u,uuu=uu*u;
        return a.scale(2*uuu-3*uu+1).add(av.scale(duration*(uuu-2*uu+u)))
            .add(b.scale(3*uu-2*uuu)).add(bv.scale(duration*(uuu-uu)));
    }

    public static Point direction(double t,double x,double y,double z) {
        return ray(t+.12,x,y,z).subtract(ray(t-.12,x,y,z)).norm();
    }

    public static double bank(double t) {
        double spiral=ease((t-CATCH)/3)*(1-ease((t-31)/4));
        double dodge=ease((t-BEAMS)/2)*(1-ease((t-30)/3));
        return .12*ease(t/CATCH)*(1-ease((t-CATCH)/1.2))+.20*spiral
            +.25*dodge*Math.sin((t-BEAMS)*1.34-.5);
    }

    public static double grip(double t){ return ease((t-(CATCH-.45))/.45); }
    public static double release(double t){ return ease((t-(LAND-1.25))/1.25); }

    public static Point rider(double t,double launchX,double launchY,double launchZ) {
        if(t>=LAND)return landing();
        var approach=freeFall(t,launchX,launchY,launchZ);
        var dragon=ray(t,launchX,launchY,launchZ).add(0,1.2,0)
            .subtract(direction(t,launchX,launchY,launchZ).scale(1.35));
        return approach.mix(dragon,grip(t)).mix(landing(),release(t));
    }

    public static Point landing(){ return new Point(0,FLOOR+165,41); }

    public static Shot camera(double t,double x,double y,double z) {
        var fall=freeFall(t,x,y,z);
        var launchTarget=new Point(x,y+.8,z+2.3);
        var run=new Shot(launchTarget.add(5.9,2.1,-8.7),launchTarget);
        var rear=new Shot(fall.add(2.9,5.1,-8),fall.add(0,.10,2.8));
        if(t<CATCH-.3)return run.mix(rear,ease(t/.29));

        var ray=ray(t,x,y,z);
        var god=empyrean(t);
        var bearing=direction(t,x,y,z);
        var flat=new Point(bearing.x,0,bearing.z).norm();
        var side=flat.cross(UP);
        var aim=ray.add(bearing.scale(3.5)).add(0,2.2,0);
        var eye=ray.subtract(flat.scale(11)).add(side.scale(8.0)).add(0,1.2,0);
        double pursuit=ease((t-REVEAL)/2);
        var tracking=new Shot(eye.mix(ray.mix(god,.30).add(side.scale(14)).subtract(flat.scale(13)).add(0,-1.7,0),pursuit),
            aim.mix(ray.mix(god,.56).add(0,6.3,0),pursuit));
        if(t<HIGH_SHOT) {
            double pickup=grip(t);
            var center=fall.mix(ray.add(bearing.scale(1.3)).add(0,2,0),pickup);
            var rescue=new Shot(center.add(2.9+6*pickup,5.1+3.3*pickup,-8-5*pickup),
                center.add(0,.4,2.2*(1-pickup)));
            return rescue.mix(tracking,ease((t-(CATCH+.24))/2.2));
        }
        if(t<HIGH_SHOT+4) {
            var two=ray.mix(god,.58).add(0,5.4,0);
            double drift=(t-HIGH_SHOT)/4;
            return new Shot(two.add(26-5*drift,27,31+4*drift),two);
        }
        if(t>=BEAMS && t<ORBIT_END) {
            double az=.50+2*Math.PI*(t-BEAMS)/4;
            var center=god.add(0,9.1,0);
            return new Shot(center.add(31*Math.cos(az),0,31*Math.sin(az)),center);
        }
        double after=ease((t-ORBIT_END)/1.4);
        var chaseAim=ray.mix(god,.43).add(0,3.2,0);
        var chase=new Shot(chaseAim.add(side.scale(16)).subtract(flat.scale(13)).add(0,3.8,0),chaseAim);
        tracking=tracking.mix(chase,after);
        var landing=landing();
        return tracking.mix(new Shot(landing.add(15,8,19),landing.add(0,3,-7.0)),ease((t-33)/3));
    }

    private FlightPath() {}
}
