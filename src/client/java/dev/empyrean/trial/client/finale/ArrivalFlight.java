package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.ArenaLayout;
import dev.empyrean.trial.Trials;
import dev.empyrean.trial.client.TrialClient;
import dev.empyrean.trial.finale.Climb;
import dev.empyrean.trial.finale.FlightPath;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

final class ArrivalFlight {
    static final Point FEET = new Point(0, ArenaLayout.ENTRY_Y + 1, ArenaLayout.ENTRY_Z - 4.5);

    private static final Point HOVER = FEET.add(-Climb.HALF_WIDTH-Climb.CHEST, -1.61, -4.85);
    private static final double APPROACH = 5.55;
    private static int ticks;

    static boolean active() {
        return TrialClient.phase()==Trials.ARRIVAL && TrialClient.inRealm() && MinecraftClient.getInstance().player!=null;
    }

    static double lane() {
        return ArenaLayout.laneCenter(MinecraftClient.getInstance().player.getX());
    }

    static boolean tick(MinecraftClient client) {
        if(!active()) {
            boolean ended=ticks>0;
            ticks=0;
            return ended;
        }
        if(!client.isPaused()) {
            if(++ticks==8)EscapeAudio.play(EscapeAudio.WHOOSH,.45f,.78f);
            if(ticks==116)EscapeAudio.play(EscapeAudio.GRAB,.45f,1.15f);
            if(ticks==147)EscapeAudio.play(EscapeAudio.LAND,.65f,.95f);
            if(ticks==151)EscapeAudio.play(EscapeAudio.WHOOSH,.35f,1.14f);
        }
        return false;
    }

    static double time(float delta) { return (ticks+delta)/20d; }
    static double dismount(double t) {

        if(t<6.82)return Climb.D_RELEASE+(t-5.8)*(Climb.D_LOW-Climb.D_RELEASE)/1.02;
        if(t<7.36)return Climb.D_LOW+(t-6.82)*(Climb.D_LAND-Climb.D_LOW)/.54;
        return Climb.D_LAND+(t-7.36)*1.12;
    }

    static Point root(double t) {
        if(t<APPROACH) {
            double u=1-t/APPROACH;
            return HOVER.add(-18*u*u*u,-43*u*u*u,-48*u*u);
        }
        double d=Math.max(0,t-7.5);
        return HOVER.add(-10*d*d,12*d*d+.10*Math.sin((t-APPROACH)*2.5),8*d*d);
    }

    static Point direction(double t) {
        double u=Math.max(0,1-t/APPROACH), d=FlightPath.ease((t-7.5)/.9);
        return new Point(54*u-90*d,129*u+7+108*d,96).norm();
    }

    static Shot camera(float delta) {
        double t=time(delta);
        Point at=root(t);
        double turn=FlightPath.ease((t-1.8)/2.9);
        double dock=FlightPath.ease((t-4.6)/1.35);
        double land=FlightPath.ease((t-6.35)/1.34);

        Point eye=at.add(19,11,-12).mix(at.add(4,9,-3),turn)
            .mix(FEET.add(3.48,6.2,-1.8),dock)
            .mix(FEET.add(2.5,2.25,-4.25),land);
        Point focus=at.add(direction(t).scale(3.05)).add(0,5.35,0)
            .mix(FEET.add(-.5,4.08,-1.55),dock)
            .mix(FEET.add(0,1.25,.3),land);
        return new Shot(eye.add(lane(),0,0),focus.add(lane(),0,0));
    }

    static void frame(DrawContext draw,float delta) {
        int w=draw.getScaledWindowWidth(),h=draw.getScaledWindowHeight(),bar=Math.max(6,h/14);
        draw.fill(0,0,w,bar,0xff070a14);
        draw.fill(0,h-bar,w,h,0xff070a14);
        double t=time(delta);
        double fade=Math.max(1-FlightPath.ease((t-.12)/.65),FlightPath.ease((t-8.05)/.46));
        if(fade>.01)draw.fill(0,0,w,h,((int)(255*fade)<<24)|0xfff4d4);
    }
}
