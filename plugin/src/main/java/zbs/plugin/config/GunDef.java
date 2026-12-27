package zbs.plugin.config;

import java.util.List;
import org.bukkit.Material;
import zbs.core.weapon.WeaponSpec;

/**
 * 총 한 정에 모델·소리와 서버만 쓰는 수치를 붙인 것.
 *
 * @param god            예능의 신을 가졌을 때의 총. 없으면 null
 * @param casing         튀어나오는 탄피. 없으면 null
 * @param speed          들고 있을 때 이동 속도 배율
 * @param slam           밀려난 상대가 벽에 부딪힐 때 피해. 0이면 없음
 * @param projectileItem 날아가는 탄의 모양. 즉시 판정이면 null
 */
public record GunDef(WeaponSpec spec, GunDef god, Material casing, double speed, double slam,
                     Material projectileItem, List<SoundCue> fire, List<TimedCue> reload) {

    /** @param at 재장전 진행률(0~1) */
    public record TimedCue(double at, SoundCue cue) {
    }

    public String id() {
        return spec.id();
    }
}
