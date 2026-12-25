package zbs.plugin.config;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.SoundCategory;

/** 소리 하나. 재생할 때마다 피치와 볼륨이 조금씩 달라진다. */
public record SoundCue(String sound, float volume, float pitch, float jitter) {

    public void play(Location at, SoundCategory category) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        float shift = jitter <= 0 ? 0 : random.nextFloat(-jitter, jitter);
        float level = volume * random.nextFloat(0.94f, 1.0f);
        at.getWorld().playSound(at, sound, category, level, Math.clamp(pitch + shift, 0.5f, 2.0f));
    }
}
