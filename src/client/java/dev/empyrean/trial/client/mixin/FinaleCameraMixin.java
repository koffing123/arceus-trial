package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.finale.FinaleClient;
import dev.empyrean.trial.client.finale.TrialCameraClient;
import dev.empyrean.trial.client.finale.TrialSplitView;
import dev.empyrean.trial.client.fx.CameraShake;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Camera.class)
public abstract class FinaleCameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow private float yaw;
    @Shadow private float pitch;
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow protected abstract void setPos(double x,double y,double z);
    @Shadow @org.spongepowered.asm.mixin.Final private org.joml.Quaternionf rotation;
    @Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f horizontalPlane;
    @Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f verticalPlane;
    @Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f diagonalPlane;
    @Inject(method="update",at=@At("TAIL"))
    private void finale$camera(BlockView world,Entity focused,boolean third,boolean inverse,float delta,CallbackInfo ci){
        var shot=TrialSplitView.shot();
        if(shot==null)shot=FinaleClient.shot(delta);
        if(shot==null)shot=TrialCameraClient.shot(delta);
        TrialCameraClient.cameraShot(TrialSplitView.shot()!=null?null:shot!=null);
        if(shot==null){
            if(TrialCameraClient.leaveBattleCameraAlone())return;

            CameraShake.frame(System.nanoTime()*1e-9);
            float dy=CameraShake.yawOffset(),dp=CameraShake.pitchOffset();
            if(dy!=0 || dp!=0)setRotation(yaw+dy,Math.clamp(pitch+dp,-90f,90f));
            return;
        }
        var d=shot.target().subtract(shot.eye());
        thirdPerson=true;
        setPos(shot.eye().x(),shot.eye().y(),shot.eye().z());
        setRotation((float)Math.toDegrees(Math.atan2(-d.x(),d.z())),
            (float)-Math.toDegrees(Math.atan2(d.y(),Math.hypot(d.x(),d.z()))));

        float roll=TrialSplitView.shot()==null?FinaleClient.cameraRoll():0f;
        if(roll!=0f){
            rotation.rotateZ(-roll);
            horizontalPlane.set(0f,0f,-1f).rotate(rotation);
            verticalPlane.set(0f,1f,0f).rotate(rotation);
            diagonalPlane.set(-1f,0f,0f).rotate(rotation);
        }
    }
}
