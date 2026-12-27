package zbs.client.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 마우스 이동을 시점에 더하는 자리에서 반동도 함께 더한다. 프레임마다 한 번 불린다. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {

    @Unique
    private long zbs$lastFrame = System.nanoTime();

    @Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
    private void zbs$recoil(CallbackInfo info) {
        long now = System.nanoTime();
        ZbsClient.frame((now - zbs$lastFrame) / 1e9);
        zbs$lastFrame = now;
    }

    /** 확대한 만큼 감도를 낮춰 화면에서 움직이는 거리를 같게 한다. */
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void zbs$sensitivity(LocalPlayer player, double x, double y) {
        double scale = ZbsClient.connected() ? ZbsClient.control().fieldOfView() : 1;
        player.turn(x * scale, y * scale);
    }
}
