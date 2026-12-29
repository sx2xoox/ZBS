package zbs.client.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zbs.client.ZbsClient;

/** 배경 음악을 끈다. 발소리를 가린다. */
@Mixin(MusicManager.class)
abstract class MusicMixin {

    @Shadow
    private SoundInstance currentMusic;

    @Shadow
    public abstract void stopPlaying();

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void zbs$mute(CallbackInfo info) {
        if (ZbsClient.connected()) {
            if (currentMusic != null) {
                stopPlaying();
            }
            info.cancel();
        }
    }
}
