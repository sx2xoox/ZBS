package zbs.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zbs.client.ZbsClient;

/** 서버의 감속을 기다리지 않고 누르는 즉시 시야를 좁힌다. */
@Mixin(AbstractClientPlayer.class)
abstract class FieldOfViewMixin {

    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void zbs$zoom(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> info) {
        var control = ZbsClient.control();
        if ((Object) this == Minecraft.getInstance().player && control.aiming() && control.active()) {
            var gun = control.gun(Minecraft.getInstance().player.getMainHandItem());
            info.setReturnValue((float) (1 - gun.aimSlow() / 2));
        }
    }
}
