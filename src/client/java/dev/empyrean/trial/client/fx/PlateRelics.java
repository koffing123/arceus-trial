package dev.empyrean.trial.client.fx;

import static dev.empyrean.trial.client.fx.ChunkFx.*;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import org.joml.Vector3d;

public final class PlateRelics {
    private PlateRelics() {}

    public static void fire(WorldRenderContext ctx,double x,double y,double z,double time,int live){
        var sink=world(ctx,0);
        for(int i=0;i<live;i++){
            double a=i*Math.TAU/3+time*.025;
            var p=new Vector3d(x+6*Math.cos(a),y+3.9+.32*Math.sin(2*a),z+5*Math.sin(a));
            flame(sink,p,time+i*11,1);
        }
    }

    private static void flame(Sink sink,Vector3d p,double time,double k){
        double a=time*.045;
        double lick=.12*Math.sin(time*.24);

        slab(sink,p,1.22*k,.89*k,.93*k,a,0,EMBER);
        slab(sink,p,.92*k,1.24*k,.81*k,a,0,AMBER);
        slab(sink,new Vector3d(p).add(0,-.14*k,0),.65*k,.72*k,1.03*k,a,0,GOLD);
        slab(sink,new Vector3d(p).add(0,-.19*k,0),.32*k,.42*k,1.06*k,a,0,LIGHT);
        for(int side=-1;side<=1;side+=2){
            var flare=new Vector3d(p).add(.33*k*side*Math.cos(a),(.62+lick*side)*k,.33*k*side*Math.sin(a));
            slab(sink,flare,.38*k,(side==1?.88:.54)*k,.48*k,a,-side*.26+lick,side==1?GOLD:AMBER);
            if(side==1)slab(sink,flare.add(.13*k*Math.cos(a),.48*k,.13*k*Math.sin(a)),.22*k,.39*k,.24*k,a,lick,AMBER);
        }
    }

    public static void root(WorldRenderContext ctx,double x,double y,double z,double ticks,boolean grown){
        var sink=world(ctx,0);
        double reach=Math.clamp(ticks/28,0,1)*(grown?6.2:3.6);
        for(int branch=0;branch<5;branch++){
            double a=branch*Math.TAU/5+.48;
            double xx=x,zz=z;
            for(int j=0;j<9 && j*.68<reach;j++){
                double yaw=a+.44*Math.sin(j*1.6+branch);
                double len=Math.min(.68,reach-j*.68);
                double dx=Math.cos(yaw)*len,dz=Math.sin(yaw)*len;
                var p=new Vector3d(xx+dx*.5,y+.055,zz+dz*.5);
                slab(sink,p,len+.11,.12,.23-j*.012,yaw,0,LEAF);
                if((j+branch)%3==1){
                    slab(sink,p.add(.08,.09,0),.52,.11,.26,yaw+1.1,.36,MINT);
                    if(grown)slab(sink,p.add(.04,.1,0),.21,.16,.2,yaw,0,GOLD);
                }
                xx+=dx;zz+=dz;
            }
        }
    }

    public static void lure(Sink sink,Vector3d p,double side,double time,boolean locked){
        var edge=locked?GOLD:SKY;

        for(int s=-1;s<=1;s+=2){
            for(int k=0;k<3;k++){
                var at=new Vector3d(p).add(side*(1.33-k*.33),.045,s*(.31+k*.32));
                slab(sink,at,.42,.052,.35,0,0,edge);
            }
            slab(sink,new Vector3d(p).add(-.44*side,.04,1.38*s),1.55,.06,.18,0,0,edge);
            slab(sink,new Vector3d(p).add(-1.35*side,.04,.91*s),.18,.06,1.07,0,0,LIGHT);
        }
        for(int i=0;i<4;i++)
            slab(sink,new Vector3d(p).add(side*(1.66+i*.31),.045,0),.24,.06,.17,0,0,i%2==0?edge:LIGHT);

        var shaft=new Vector3d(p).add(2.58*side,0,0);
        slab(sink,new Vector3d(shaft).add(0,3,0),.23,4.7,.16,0,0,edge);
        for(int i=0;i<5;i++)for(int s=-1;s<=1;s+=2){
            var leaf=new Vector3d(shaft).add(0,1.4+i*.83,s*.34);
            slab(sink,leaf,.84,.17,.2,Math.PI/2,s*.68,Math.floor(time/4)%5==i?LIGHT:edge);
        }
        flame(sink,new Vector3d(shaft).add(-.44*side,5.92+.13*Math.sin(time*.14),0),time,.74);
    }

    public static void sanctuary(WorldRenderContext ctx,double lane,int count,double age){
        var sink=world(ctx,0);
        for(int pair=1;pair<=count;pair++){
            var skin=pair==1?SKY:pair==2?ROSE:AMBER;
            for(int sign=-1;sign<=1;sign+=2){
                var base=new Vector3d(lane+sign*18.56,226,22.5+12*pair);
                double fill=pair<count?1:Math.clamp(age/16,0,1);
                for(int j=0;j<6;j++){
                    double lift=j*1.15;
                    if(lift>=fill*7)continue;
                    for(int wing=-1;wing<=1;wing+=2){
                        var p=new Vector3d(base).add(0,1.8+lift,.37*wing);
                        slab(sink,p,.93,.20,.24,Math.PI/2,wing*.74,j%2==0?skin:GOLD);
                    }
                }
                if(pair==count && age>=0 && age<19){
                    for(int j=0;j<6;j++){
                        double u=(age-j*.66)/15;
                        if(u<0||u>1)continue;
                        var point=new Vector3d(lane,232,64.5).lerp(new Vector3d(base).add(0,6,0),u);
                        point.y+=Math.sin(Math.PI*u)*5;
                        slab(sink,point,.91-j*.12,.26-j*.034,.26-j*.034,
                            Math.atan2(base.z-64.5,sign*18.56),.65*Math.cos(Math.PI*u),j==0?LIGHT:skin);
                    }
                }
            }
        }
    }

    public static void answer(Sink sink,Vector3d p,double time){flame(sink,p,time,.74);}
}
