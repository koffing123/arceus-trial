package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.FlightPath;

import dev.empyrean.trial.finale.FlightPath.Point;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

final class FinaleStorm {
    private static final int[] ARENA_FLASHES={29,167,295}, FLIGHT_FLASHES={106,218};
    private static final double SPACING=2.45, FALL_HEIGHT=27;
    private static VertexBuffer drops;

    static int[] flashes(boolean flying){return flying?FLIGHT_FLASHES:ARENA_FLASHES;}

    static float rainStrength(boolean flying,double t){
        return (float)(flying?.94*(1-FlightPath.ease((t-(FlightPath.CLOUDS-.65))/.65)):.94);
    }

    static float flash(boolean flying,double t){
        double light=0;
        for(int tick:flashes(flying)){
            double since=t-tick/20d;
            if(since<0 || since>.43)continue;
            light=Math.max(light, .78*(1-FlightPath.ease(since/.16))+
                .32*Math.max(0,1-Math.abs(since-.25)/.095));
        }
        return (float)(light*rainStrength(flying,t));
    }

    static void rain(Matrix4f view,Matrix4f projection,Point camera,double t,float strength) {
        if(strength<.012f)return;
        var vertices=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        int centerX=(int)Math.floor(camera.x()/SPACING), centerZ=(int)Math.floor(camera.z()/SPACING);
        for(int ix=centerX-8;ix<=centerX+8;ix++)for(int iz=centerZ-8;iz<=centerZ+8;iz++){
            double random=noise(ix,iz,1), offsetZ=noise(ix,iz,2);
            double fall=noise(ix,iz,3)*FALL_HEIGHT-(17.8+5.6*random)*t-camera.y();
            double relativeY=fall-FALL_HEIGHT*Math.floor(fall/FALL_HEIGHT)-FALL_HEIGHT/2;
            double x=(ix+random)*SPACING-camera.x()+relativeY*.12;
            double z=(iz+offsetZ)*SPACING-camera.z()+relativeY*.035;
            double distance=Math.hypot(x,z);
            double fade=FlightPath.ease((distance-.60)/2.1)*(1-FlightPath.ease((distance-14)/9));
            fade*=FlightPath.ease((FALL_HEIGHT/2-Math.abs(relativeY))/1.6);
            int alpha=(int)((77+52*random)*fade*strength);
            if(alpha<4)continue;
            var tip=new Point(x,relativeY,z);
            var tail=tip.add(-.12-.09*random,.62+.88*random,-.055);
            var side=new Point(-z,0,x).norm().scale(.013+.018*offsetZ);
            vertex(vertices,tip.subtract(side),alpha);
            vertex(vertices,tip.add(side),alpha);
            vertex(vertices,tail.add(side.scale(.7)),alpha/6);
            vertex(vertices,tail.subtract(side.scale(.7)),alpha/6);
        }
        var data=vertices.endNullable();
        if(data==null)return;
        if(drops==null)drops=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        drops.bind();
        drops.upload(data);
        drops.draw(view,projection,GameRenderer.getPositionColorProgram());
    }

    private static void vertex(BufferBuilder out,Point p,int alpha){
        out.vertex((float)p.x(),(float)p.y(),(float)p.z()).color(163,188,210,alpha);
    }

    private static double noise(int x,int z,int lane){
        int hash=x*374761393+z*668265263+lane*1181783497;
        hash=(hash^(hash>>>13))*1274126177;
        return ((hash^(hash>>>16))&0x00ffffff)/16777216.0;
    }

    private FinaleStorm(){}
}
