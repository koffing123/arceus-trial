package dev.empyrean.trial.client.mixin;

import dev.empyrean.trial.client.GospelBalmClient;
import dev.empyrean.trial.client.TrialClient;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class GospelBalmHeldMixin {
    @Shadow
    private void renderArmHoldingItem(MatrixStack matrices,VertexConsumerProvider consumers,int light,
            float equipProgress,float swingProgress,Arm arm) { throw new AssertionError(); }

    @Inject(method="renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at=@At("HEAD"),cancellable=true)
    private void showBalm(AbstractClientPlayerEntity player,float delta,float pitch,Hand hand,float swing,
            ItemStack stack,float equip,MatrixStack matrices,VertexConsumerProvider consumers,int light,CallbackInfo ci) {
        if(!TrialClient.balmActive())return;
        if(hand==Hand.MAIN_HAND) {
            var arm=player.getMainArm();
            if(!player.isInvisible()) {
                matrices.push();
                try {
                    renderArmHoldingItem(matrices,consumers,light,.04f,0,arm);
                } finally {
                    matrices.pop();
                }
            }
            GospelBalmClient.renderHeld(matrices,consumers,arm==Arm.RIGHT,delta);
        }
        ci.cancel();
    }
}
