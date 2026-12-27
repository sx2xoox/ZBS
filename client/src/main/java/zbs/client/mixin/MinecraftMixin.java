package zbs.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zbs.client.ZbsClient;

/** 총을 든 동안 좌클릭과 우클릭을 넘겨받고, 드러난 적에게 윤곽을 그린다. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void zbs$fire(CallbackInfoReturnable<Boolean> info) {
        if (ZbsClient.control().active()) {
            ZbsClient.control().clickFire();
            info.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void zbs$noDigging(boolean down, CallbackInfo info) {
        if (ZbsClient.control().active()) {
            info.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void zbs$aim(CallbackInfo info) {
        if (ZbsClient.control().active()) {
            info.cancel();
        }
    }

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void zbs$outline(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (ZbsClient.connected() && ZbsClient.state().outlined(entity.getId())) {
            info.setReturnValue(true);
        }
    }
}
