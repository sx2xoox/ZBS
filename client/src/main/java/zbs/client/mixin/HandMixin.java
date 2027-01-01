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
import zbs.client.GunRender;
import zbs.client.ZbsClient;

/** 맨손은 그리지 않는다. 손에 든 총은 통째로 그리는 대신 부품별로 움직여 그린다. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void zbs$scope(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks,
                           float xRot, InteractionHand hand, float attack, ItemStack item, float inverseArmHeight,
                           PoseStack stack, SubmitNodeCollector collector, int light, CallbackInfo info) {
        if (ZbsClient.connected() && item.isEmpty()) {
            info.cancel();
        }
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"), cancellable = true)
    private void zbs$gun(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks,
                         float xRot, InteractionHand hand, float attack, ItemStack item, float inverseArmHeight,
                         PoseStack stack, SubmitNodeCollector collector, int light, CallbackInfo info) {
        var control = ZbsClient.control();
        if (hand == InteractionHand.MAIN_HAND && control.active() && control.holds(item)
                && GunRender.submit(stack, collector, player.avatarRenderState.mainArm == HumanoidArm.RIGHT, light,
                        control)) {
            // 원래 그리던 것 대신이므로 이 메서드가 열어 둔 자세를 닫고 끝낸다.
            stack.popPose();
            info.cancel();
        }
    }
}
