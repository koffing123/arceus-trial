package dev.empyrean.trial.client.finale;

import dev.empyrean.trial.finale.Finale;
import dev.empyrean.trial.finale.FlightPath;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.empyrean.trial.finale.FlightPath.Point;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Set;

final class FinaleClouds {
    private static final Identifier ATLAS=Finale.id("textures/sky/cloud_atlas.png");
    private static final double CELL=2.5;
    private static final Point UP=new Point(0,1,0);
    private static final int[][] NORMALS={
        {0,-1,0},{0,1,0},{-1,0,0},{1,0,0},{0,0,-1},{0,0,1}
    };
    private static final int[][][] QUADS={
        {{0,0,0},{1,0,0},{1,0,1},{0,0,1}},
        {{0,1,1},{1,1,1},{1,1,0},{0,1,0}},
        {{0,0,0},{0,0,1},{0,1,1},{0,1,0}},
        {{1,0,1},{1,0,0},{1,1,0},{1,1,1}},
        {{1,0,0},{0,0,0},{0,1,0},{1,1,0}},
        {{0,0,1},{1,0,1},{1,1,1},{0,1,1}}
    };
    private static final double[][] LOWER={
        {-27,100,34,16,2.8,10}, {-14,102,38,9,2.1,8},
        {25,108,23,16,3.5,9}, {33,110,32,12,3.1,13},
        {-17,115,54,13,3,10}, {-27,118,57,10,2.6,8},
        {20,123,49,13,3.4,8}, {25,125,42,10,2.1,6},
        {-26,132,11,16,3.1,10}, {12,132,3,11,3.3,10},
        {-52,101,5,13,2.4,10}, {8,102,67,15,2.9,9},
        {45,104,71,12,2.2,12}, {-12,108,-17,14,2.2,8},
        {44,112,-14,13,2.5,9}, {-47,113,74,16,3.0,13},
        {-64,122,35,15,3.0,8}, {50,125,12,15,2.2,12},
        {64,130,63,14,2.7,9}, {-51,132,-22,12,2.9,12},
        {5,134,92,14,2.7,10}, {-34,136,83,12,2.3,9},
        {-82,137,50,17,2.9,10}, {74,140,24,18,3.0,13}
    };
    private static final double[][] SHELF={
        {-13,143,32,12,3.2,11}, {-6,144.5,27,13,4.0,12},
        {4,145,25,13,3.2,13}, {13,144.5,27,11,3.2,10},
        {2,147.7,35,9,3.0,10}, {20,145.5,31,8,2.2,9},
        {-16,143.5,18,8,3.0,8}, {10,147.5,13,10,2.2,7}
    };
    private static final double[][] TOP={
        {-43,144,41,23,3.6,14}, {-34,146.5,50,16,3.3,12},
        {43,148,29,28,5.5,16}, {26,151.2,21,15,3.0,13},
        {-30,149,-5,23,5.2,19}, {-14,151,-11,16,3.5,14},
        {22,149,68,30,5.5,18}, {0,145,62,19,3.2,12},
        {-35,153,78,21,4.5,14}, {56,150,63,20,4,15},
        {-79,147,20,19,3,12}, {-68,149,68,18,3.3,13},
        {-84,148,105,23,3.6,15}, {-47,150,-36,18,2.8,12},
        {-3,149,-46,20,3.0,10}, {38,151,-35,21,3.3,12},
        {74,153,-7,23,4.2,16}, {84,149,42,19,3.1,11},
        {75,151,93,19,3.1,11}, {17,150,105,22,3.7,12},
        {-24,151,110,17,3.1,11}, {53,148,126,21,3.0,13}
    };
    private static final double[][] HIGH={
        {-29,157,44,9,1.8,6}, {29,164,9,11,2.2,6},
        {-43,166,21,11,2.2,7}, {35,169,59,12,1.9,9},
        {-11,174,67,11,2.0,7}, {-38,180,4,13,2.0,7},
        {44,185,37,14,1.8,8}, {-4,188,-5,10,2.1,7},
        {-28,193,69,14,2.2,9}, {28,198,68,12,1.9,8},
        {42,205,0,14,2.1,10}, {-31,212,14,13,2.4,8},
        {-47,217,51,17,2.1,8}, {17,218,83,13,2.0,9},
        {45,224,60,13,2.0,9}, {-16,228,-10,15,2.1,8}
    };
    private static VertexBuffer lower,stormShelf,litShelf,tops,high,wispMesh;
    private record Cell(int x,int y,int z) {
        Cell neighbor(int[] n){return new Cell(x+n[0],y+n[1],z+n[2]);}
    }

    static void banks(Matrix4f view, Matrix4f projection,Point camera,double t,boolean above) {
        if(t<FlightPath.CATCH+.55)return;
        if(lower==null){
            lower=bake(LOWER,false);
            stormShelf=bake(SHELF,false);
            litShelf=bake(SHELF,true);
            tops=bake(TOP,true);
            high=bake(HIGH,true);
        }
        RenderSystem.setShaderTexture(0,ATLAS);
        double breeze=(t-FlightPath.CLOUDS)*.80;
        if(!above)drawBank(lower,view,projection,camera,breeze,Math.max(-24,Math.min(24,(8.2-t)*4.65)));

        double shelfDrop=(FlightPath.CLOUDS-t)*4.15;
        shelfDrop=Math.max(-21,Math.min(19,shelfDrop));
        drawBank(above?litShelf:stormShelf,view,projection,camera,breeze,shelfDrop);
        if(above) {
            drawBank(tops,view,projection,camera,breeze,Math.max(-38,(FlightPath.CLOUDS-t)*4.9));
            drawBank(high,view,projection,camera,breeze,-(t-FlightPath.CLOUDS)*.95);
        }
    }

    private static void drawBank(VertexBuffer mesh,Matrix4f view,Matrix4f projection,Point camera,double breeze,double drift){
        var local=new Matrix4f(view).translate((float)(breeze-camera.x()),(float)(drift-camera.y()),(float)-camera.z());
        render(mesh,local,projection,false);
    }

    private static VertexBuffer bake(double[][] clouds, boolean sunlight) {
        Set<Cell> cells=new HashSet<>();
        for(double[] p:clouds){
            for(int iy=(int)Math.floor((p[1]-p[4])/CELL);iy<(p[1]+p[4])/CELL;iy++)
                for(int iz=(int)Math.floor((p[2]-p[5])/CELL);iz<(p[2]+p[5])/CELL;iz++)
                    for(int ix=(int)Math.floor((p[0]-p[3])/CELL);ix<(p[0]+p[3])/CELL;ix++){
                        double x=((ix+.5)*CELL-p[0])/p[3], y=((iy+.5)*CELL-p[1])/p[4], z=((iz+.5)*CELL-p[2])/p[5];
                        if(Math.pow(Math.abs(x),3)+Math.pow(Math.abs(y),4)+Math.pow(Math.abs(z),3)<1)
                            cells.add(new Cell(ix,iy,iz));
                    }
        }
        var vertices=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        for(Cell cell:cells){
            for(int i=0;i<NORMALS.length;i++){
                if(cells.contains(cell.neighbor(NORMALS[i])))continue;
                int row=faceTile(i,sunlight,cell);
                for(int k=0;k<4;k++){
                    int[] corner=QUADS[i][k];
                    double px=(cell.x+corner[0])*CELL,py=(cell.y+corner[1])*CELL,pz=(cell.z+corner[2])*CELL;
                    vertices.vertex((float)px,(float)py,(float)pz)
                        .texture(u(row,k==1||k==2),v(row,k>=2));
                }
            }
        }
        var mesh=new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        mesh.upload(vertices.end());
        return mesh;
    }

    private static int faceTile(int face, boolean sunlit, Cell cell){
        if(!sunlit)return switch(face){case 1->1;case 0->3;case 2,5->1;default->2;};
        if(face==1)return 4;
        if(face==0)return cell.y*CELL<145?2:7;
        if(cell.y*CELL<144)return 1;
        return face==2||face==5?5:6;
    }

    static void wisps(Matrix4f view,Matrix4f projection,Point camera,double t,
                      double launchX,double launchY,double launchZ) {
        if(t<2.85||t>34.6)return;
        var vertices=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
        boolean drawn=false;
        for(int i=0;i<95;i++){
            double pass=i<61?2.92+i*.216:16.18+(i-61)*.507;
            double age=t-pass;
            double crossing=1-Math.abs(pass-12.9)/1.95;
            double weight=FlightPath.ease(1-Math.abs(age)/(crossing>.15?1.25:1.02));
            if(weight<.018)continue;
            var cue=FlightPath.camera(pass,launchX,launchY,launchZ);
            var viewDir=cue.target().subtract(cue.eye()).norm();
            var right=viewDir.cross(UP).norm();
            double spread=(pass<15.8?4.0:8.4)+random(i,3)*7.8;
            double across=(i%2==0?1:-1)*spread*(1-.60*Math.max(0,crossing));
            var drifted=cue.eye().add(viewDir.scale(6.2+10.7*random(i,1)))
                .add(right.scale(across)).add(2.8*age,3.2+random(i,2)*5.9-(pass<16?13.2:10.5)*age,-1.7*age);
            var point=drifted.subtract(camera);
            double distance=point.length();
            double opacity=weight*FlightPath.ease((distance-.85)/3)*((pass<16?.36:.24)+.27*Math.max(0,crossing));
            if(opacity<.026)continue;
            var side=point.cross(UP).norm();
            var up=side.cross(point).norm();
            double size=2.4+4.8*random(i,4)+2.6*Math.max(0,crossing);
            int tile=t>=FlightPath.CLOUDS?10+i%2:8+i%2;
            sprite(vertices,point,side.scale(size),up.scale(size*.27),tile,(int)(opacity*255));
            drawn=true;
        }
        var data=vertices.endNullable();
        if(!drawn||data==null)return;
        if(wispMesh==null)wispMesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        wispMesh.bind();
        wispMesh.upload(data);
        RenderSystem.setShaderTexture(0,ATLAS);
        render(wispMesh,view,projection,true);
    }

    private static double random(int index,int salt){
        double wave=Math.sin(index*127.1+salt*311.7)*43758.5453123;
        return wave-Math.floor(wave);
    }

    private static void sprite(BufferBuilder out,Point p,Point s,Point h,int tile,int alpha){
        spriteVertex(out,p.subtract(s).add(h),tile,false,false,alpha);
        spriteVertex(out,p.add(s).add(h),tile,true,false,alpha);
        spriteVertex(out,p.add(s).subtract(h),tile,true,true,alpha);
        spriteVertex(out,p.subtract(s).subtract(h),tile,false,true,alpha);
    }

    private static void spriteVertex(BufferBuilder out,Point p,int tile,boolean maxU,boolean maxV,int alpha){
        out.vertex((float)p.x(),(float)p.y(),(float)p.z())
            .texture(u(tile,maxU),v(tile,maxV)).color(255,255,255,alpha);
    }

    private static float u(int tile,boolean end){return ((tile%8)*32+(end?31.5f:.5f))/256f;}
    private static float v(int tile,boolean end){return ((tile/8)*32+(end?31.5f:.5f))/64f;}
    private static void render(VertexBuffer mesh,Matrix4f view,Matrix4f projection,boolean color){
        mesh.bind();
        mesh.draw(view,projection,color?GameRenderer.getPositionTexColorProgram():GameRenderer.getPositionTexProgram());
    }
    private FinaleClouds(){}
}
