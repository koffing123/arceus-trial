package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.FlightPath;

import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

final class TrialCameraClearance {
    @FunctionalInterface
    interface Sightline {
        double obstruction(Point aim,Point eye);
    }

    private static final double MAX_LIFT=17, MARGIN=.36;
    private int tick=Integer.MIN_VALUE;
    private Point lastEye;
    private double previousLift,lift;

    void reset(){
        tick=Integer.MIN_VALUE;
        lastEye=null;
        previousLift=lift=0;
    }

    Shot frame(Shot shot,int now,float delta,Sightline sightline){
        var aim=shot.target();
        var eye=shot.eye();
        var view=eye.subtract(aim);
        if(now!=tick){
            double step=lastEye==null?0:eye.subtract(lastEye).length();
            double required=requiredLift(aim,eye,0,sightline);
            var flank=new Point(-view.z(),0,view.x()).norm();
            double near=Math.max(requiredLift(aim,eye.add(flank.scale(1.4)),0,sightline),
                requiredLift(aim,eye.add(flank.scale(-1.4)),0,sightline));
            double outer=Math.max(requiredLift(aim,eye.add(flank.scale(3)),0,sightline),
                requiredLift(aim,eye.add(flank.scale(-3)),0,sightline));
            double desired=Math.max(required,Math.max(near*.85,outer*.55));
            if(lastEye==null || now-tick>3 || step>8){
                previousLift=lift=desired;
            }else{
                previousLift=lift;
                lift+=Math.clamp(desired-lift,-.30,.96);
            }
            lastEye=eye;
            tick=now;
        }

        double smooth=previousLift+(lift-previousLift)*FlightPath.clamp(delta);
        double clearance=requiredLift(aim,eye,smooth,sightline);
        var adjusted=eye.add(0,clearance,0);
        double hit=sightline.obstruction(aim,adjusted);
        if(Double.isFinite(hit)){
            var offset=adjusted.subtract(aim);
            if(hit>1.1)adjusted=aim.add(offset.norm().scale(hit-MARGIN));
        }
        return new Shot(adjusted,aim);
    }

    private static double requiredLift(Point aim,Point eye,double low,Sightline sightline){
        if(!Double.isFinite(sightline.obstruction(aim,eye.add(0,low,0))))return low;
        if(Double.isFinite(sightline.obstruction(aim,eye.add(0,MAX_LIFT,0))))return MAX_LIFT;

        double high=MAX_LIFT;
        for(int i=0;i<8;i++){
            double test=(low+high)/2;
            if(Double.isFinite(sightline.obstruction(aim,eye.add(0,test,0))))low=test;
            else high=test;
        }
        return Math.min(MAX_LIFT,high+MARGIN);
    }
}
