package zbs.client.mixin;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 제작법과 채팅 안내 같은 바닐라 알림을 막는다. 처치 기록 자리를 가린다. */
@Mixin(ToastManager.class)
abstract class ToastMixin {

    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void zbs$mute(Toast toast, CallbackInfo info) {
        if (ZbsClient.connected()) {
            info.cancel();
        }
    }
}
