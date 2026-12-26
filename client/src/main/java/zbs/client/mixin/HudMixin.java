package zbs.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 조준하면 십자선을 지우고 총의 조준기로 겨눈다. */
@Mixin(Hud.class)
abstract class HudMixin {

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void zbs$hide(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (ZbsClient.control().active() && ZbsClient.control().aimProgress() > 0.4f) {
            info.cancel();
        }
    }
}
