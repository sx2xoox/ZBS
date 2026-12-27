package zbs.client.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.Bearers;
import zbs.client.Stance;

/** 총을 든 사람의 팔과 상체를 총에 맞춘다. 조끼도 같은 모델을 쓰므로 함께 따라간다. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void zbs$hold(HumanoidRenderState state, CallbackInfo info) {
        Stance stance = state.getData(Bearers.STANCE);
        if (stance != null) {
            stance.apply((HumanoidModel<?>) (Object) this, state.isCrouching);
        }
    }
}
