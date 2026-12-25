package zbs.plugin.config;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import zbs.core.weapon.WeaponSpec;

/** 총기 수치에 이름·모델·소리를 붙인 것. */
public record GunDef(WeaponSpec spec, String name, Material material, NamespacedKey model, double aimSlow,
                     Material casing, List<SoundCue> fireSounds, List<TimedCue> reloadSounds) {

    /** @param at 재장전 진행률(0~1) */
    public record TimedCue(double at, SoundCue cue) {
    }
}
