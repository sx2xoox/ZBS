package zbs.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 접속자 목록 자리에는 증강이 적힌 명단이 뜬다. */
@Mixin(PlayerTabOverlay.class)
abstract class TabListMixin {

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void zbs$hide(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.connected()) {
            info.cancel();
        }
    }
}
