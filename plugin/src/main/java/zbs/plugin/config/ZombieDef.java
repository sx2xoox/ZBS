package zbs.plugin.config;

import org.bukkit.Color;
import org.bukkit.entity.EntityType;
import zbs.core.zombie.ZombieSpec;

/** 좀비 행동 수치에 외형과 울음소리를 붙인 것. 옷 색과 비명은 없으면 null. */
public record ZombieDef(ZombieSpec spec, EntityType entity, double scale, double knockbackResistance,
                        boolean armsRaised, Color chest, Color legs, SoundCue ambient, int ambientInterval,
                        SoundCue alert, SoundCue attack, SoundCue scream) {
}
