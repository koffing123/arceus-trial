package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import dev.empyrean.trial.finale.FlightPath;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerEntityModel.class)
public abstract class FinaleRiderPoseMixin {
    @Inject(method="setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void finale$reach(LivingEntity entity,float limbAngle,float limbAmount,float progress,float yaw,float pitch,CallbackInfo ci){
        double t=FinaleClient.playerPoseTime();
        if(t<0)return;
        var model=(PlayerEntityModel<?>)(Object)this;
        double capture=FinaleClient.capturePose();
        if(capture>=0){
            double up=dev.empyrean.trial.client.finale.CaptureShot.lift(capture);
            pose(model.body,0,0,0);
            pose(model.head,.07-up*.95,-.12,0);
            pose(model.rightArm,-dev.empyrean.trial.client.finale.CaptureShot.arm(capture),0,0);
            pose(model.leftArm,.08+.07*Math.sin(capture*2),0,-.12);
            pose(model.leftLeg,.10,0,-.04);
            pose(model.rightLeg,-.10,0,.04);
            mirror(model.hat,model.head); mirror(model.jacket,model.body);
            mirror(model.rightSleeve,model.rightArm); mirror(model.leftSleeve,model.leftArm);
            mirror(model.rightPants,model.rightLeg); mirror(model.leftPants,model.leftLeg);
            return;
        }
        double gather=FlightPath.ease((t-.31)/.93);
        double grip=FlightPath.grip(t);
        double easeOff=1-FlightPath.release(t);
        double sway=.11*Math.sin(t*3.8)*(1-grip);
        pose(model.body,-.12*easeOff,0,0);
        pose(model.head,(.20+.45*grip)*easeOff,-.12*(1-grip)*easeOff,0);
        pose(model.rightArm,(-.36-1.48*gather+.18*grip+sway)*easeOff,.14*grip*easeOff,(.79-.69*gather)*easeOff);
        pose(model.leftArm,(-.54-1.31*gather+.08*grip-sway)*easeOff,-.15*grip*easeOff,(-.70+.58*gather)*easeOff);
        pose(model.rightLeg,(.28-.78*grip+sway)*easeOff,.09*grip*easeOff,.12*easeOff);
        pose(model.leftLeg,(-.39+.06*grip-sway)*easeOff,-.12*grip*easeOff,-.16*easeOff);
        float planted=FinaleClient.plantedGrip();
        if(planted>0) {
            double palmPitch=Math.atan2(-.52,-.27);
            for(var arm:new ModelPart[]{model.rightArm,model.leftArm}){
                pose(arm,lerp(arm.pitch,palmPitch,planted),
                    lerp(arm.yaw,0,planted),lerp(arm.roll,0,planted));
            }
            pose(model.head,lerp(model.head.pitch,0,planted),0,0);
            pose(model.body,lerp(model.body.pitch,-.14,planted),0,0);
            pose(model.rightLeg,lerp(model.rightLeg.pitch,-.13,planted),0,0);
            pose(model.leftLeg,lerp(model.leftLeg.pitch,.13,planted),0,0);
        }

        var climb=FinaleClient.climbLimbs();
        if(climb!=null) {
            float ride=FinaleClient.climbRide();
            blend(model.rightArm,climb.rightArm(),0,climb.spread(),ride);
            blend(model.leftArm,climb.leftArm(),0,-climb.spread(),ride);
            blend(model.rightLeg,climb.rightLeg(),0,.04,ride);
            blend(model.leftLeg,climb.leftLeg(),0,-.04,ride);
            blend(model.head,climb.head(),0,0,ride);
            blend(model.body,climb.lean(),0,0,ride);
        }
        mirror(model.hat,model.head);
        mirror(model.jacket,model.body);
        mirror(model.rightSleeve,model.rightArm);
        mirror(model.leftSleeve,model.leftArm);
        mirror(model.rightPants,model.rightLeg);
        mirror(model.leftPants,model.leftLeg);
    }

    private static double lerp(double a,double b,float t){return a+(b-a)*t;}

    private static void blend(ModelPart part,double pitch,double yaw,double roll,float ride){
        pose(part,lerp(pitch,part.pitch,ride),lerp(yaw,part.yaw,ride),lerp(roll,part.roll,ride));
    }

    private static void pose(ModelPart part,double pitch,double yaw,double roll){
        part.pitch=(float)pitch;
        part.yaw=(float)yaw;
        part.roll=(float)roll;
    }

    private static void mirror(ModelPart outer,ModelPart inner){
        pose(outer,inner.pitch,inner.yaw,inner.roll);
    }
}
