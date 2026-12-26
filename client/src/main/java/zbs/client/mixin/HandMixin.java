package zbs.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.AimPose;
import zbs.client.ZbsClient;

/** 손에 든 총을 그리기 직전에 조준 자세와 밀림을 더한다. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandMixin {

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void zbs$aim(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks,
                         float xRot, InteractionHand hand, float attack, ItemStack item, float inverseArmHeight,
                         PoseStack stack, SubmitNodeCollector collector, int light, CallbackInfo info) {
        var control = ZbsClient.control();
        if (hand == InteractionHand.MAIN_HAND && control.active() && control.gun(item) != null) {
            AimPose.apply(stack, item, player.avatarRenderState.mainArm == HumanoidArm.RIGHT, control.aimProgress(),
                    control.push());
        }
    }
}
