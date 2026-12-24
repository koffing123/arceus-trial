package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.TrialMod;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class FlutePlayerPoseMixin {
    @Inject(method="setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void empyreanFlutePose(LivingEntity entity,float limbAngle,float limbDistance,float age,float yaw,float pitch,
        CallbackInfo callback) {
        if(!(entity instanceof PlayerEntity) || !entity.isUsingItem() || !TrialMod.isFlute(entity.getActiveItem())) return;
        var model=(BipedEntityModel<?>)(Object)this;
        boolean main=entity.getActiveHand()==Hand.MAIN_HAND;
        boolean right=(entity.getMainArm()==Arm.RIGHT)==main;
        float breath=(float)Math.sin(age*.4)*.045f;
        float note=(float)Math.sin(age*.8)*.036f;
        float tilt=Math.max(-.48f,Math.min(.42f,model.head.pitch));
        var lead=right?model.rightArm:model.leftArm;
        var support=right?model.leftArm:model.rightArm;
        float side=right?1f:-1f;
        lead.pitch=-1.34f+tilt*.34f+breath;
        lead.yaw=-side*(.31f+note*.45f);
        lead.roll=side*.055f;
        var unused=main?Hand.OFF_HAND:Hand.MAIN_HAND;
        if(entity.getStackInHand(unused).isEmpty()) {
            support.pitch=-1.24f+tilt*.39f+breath+note;
            support.yaw=side*(.44f+note);
            support.roll=-side*.09f;
        }
    }
}
