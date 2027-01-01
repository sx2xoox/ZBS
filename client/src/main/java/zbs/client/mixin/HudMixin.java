package zbs.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;
import zbs.client.ui.HudView;

/** 바닐라 화면 표시 대신 이 게임의 것을 그린다. */
@Mixin(Hud.class)
abstract class HudMixin {

    @Shadow
    private Component overlayMessageString;

    @Shadow
    private int overlayMessageTime;

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void zbs$draw(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.connected()) {
            HudView.draw(graphics);
            info.cancel();
        }
    }

    @Inject(method = {"extractHotbarAndDecorations", "extractEffects", "extractScoreboardSidebar"},
            at = @At("HEAD"), cancellable = true)
    private void zbs$hide(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.connected()) {
            info.cancel();
        }
    }

    /** 알림 한 줄도 같은 판 위에 쓴다. */
    @Inject(method = "extractOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void zbs$message(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.connected()) {
            if (overlayMessageString != null && overlayMessageTime > 0) {
                HudView.message(graphics, overlayMessageString.getString(), Math.min(1, overlayMessageTime / 15f));
            }
            info.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void zbs$cover(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.connected()) {
            graphics.nextStratum();
            ZbsClient.overlays().over(graphics);
        }
    }
}
