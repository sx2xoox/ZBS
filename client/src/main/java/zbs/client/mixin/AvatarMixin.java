package zbs.client.mixin;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 총을 든 사람을 그리기 전에 그 사람의 자세를 정해 둔다. */
@Mixin(AvatarRenderer.class)
abstract class AvatarMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void zbs$stance(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo info) {
        if (ZbsClient.connected()) {
            ZbsClient.bearers().extract(entity, state);
        }
    }
}
