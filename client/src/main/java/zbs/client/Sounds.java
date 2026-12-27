package zbs.client;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import zbs.core.net.ModMessage.Cue;
import zbs.core.net.ModMessage.HitKind;

/** 나에게만 들리는 소리. */
public final class Sounds {

    private Sounds() {
    }

    static void play(Cue cue) {
        double shift = ThreadLocalRandom.current().nextDouble(-1, 1) * cue.jitter();
        // 멀리 들리라고 키운 음량이라 바로 옆에서는 1로 자른다.
        play(cue.sound(), Math.min(1, cue.volume()), (float) (cue.pitch() + shift));
    }

    public static void play(String sound, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(Identifier.parse(sound),
                SoundSource.PLAYERS, volume, pitch, RandomSource.create(), false, 0, Attenuation.NONE, 0, 0, 0,
                true));
    }

    /** 몸은 틱, 머리는 쨍, 죽이면 쿵. */
    static void hit(HitKind kind) {
        switch (kind) {
            case BODY -> play("minecraft:block.note_block.hat", 0.8f, 1.7f);
            case HEAD -> {
                play("minecraft:block.note_block.bell", 0.55f, 2.0f);
                play("minecraft:block.anvil.land", 0.22f, 2.0f);
            }
            case KILL -> {
                play("minecraft:block.note_block.basedrum", 1.0f, 0.55f);
                play("minecraft:entity.iron_golem.damage", 0.6f, 0.7f);
            }
        }
    }

    public static void click() {
        play("minecraft:ui.button.click", 0.25f, 1.3f);
    }
}
