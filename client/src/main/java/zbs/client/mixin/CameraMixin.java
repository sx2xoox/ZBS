package zbs.client.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import zbs.client.ZbsClient;

/** 쏘거나 폭발에 휩쓸리면 화면이 살짝 기운다. 한가운데는 움직이지 않는다. */
@Mixin(Camera.class)
abstract class CameraMixin {

    @ModifyArg(method = "setRotation", index = 2, at = @At(value = "INVOKE",
            target = "Lorg/joml/Quaternionf;rotationYXZ(FFF)Lorg/joml/Quaternionf;", remap = false))
    private float zbs$lean(float none) {
        return ZbsClient.connected() ? (float) Math.toRadians(ZbsClient.control().view().lean()) : none;
    }
}
