package zbs.client.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zbs.client.ZbsClient;

/** 은신한 사람을 아주 지우지 않고 옅은 얼룩으로 남긴다. */
@Mixin(Entity.class)
abstract class CamouflageMixin {

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void zbs$faint(Player viewer, CallbackInfoReturnable<Boolean> info) {
        if (ZbsClient.connected() && (Object) this instanceof Player) {
            info.setReturnValue(false);
        }
    }
}
