package zbs.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.Bearers;
import zbs.client.GunRender;
import zbs.client.Stance;

/** 남이 든 총은 손에 붙이지 않고 자세가 정한 자리에 부품별로 그린다. */
@Mixin(ItemInHandLayer.class)
abstract class HeldGunMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void zbs$gun(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
                         PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
        Stance stance = state.getData(Bearers.STANCE);
        if (stance != null && arm == state.mainArm && !item.isEmpty()) {
            GunRender.submit(pose, collector, light, state.outlineColor, stance);
            info.cancel();
        }
    }
}
