package zbs.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zbs.client.ZbsClient;

/** 시야는 조준할 때만 좁아진다. 속도가 바뀌어도 흔들리지 않는다. */
@Mixin(AbstractClientPlayer.class)
abstract class FieldOfViewMixin {

    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void zbs$zoom(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> info) {
        if (ZbsClient.connected() && (Object) this == Minecraft.getInstance().player) {
            info.setReturnValue(ZbsClient.control().fieldOfView());
        }
    }
}
