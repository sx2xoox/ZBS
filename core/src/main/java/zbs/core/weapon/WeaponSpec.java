package zbs.core.weapon;

/**
 * 총 한 정의 수치. 피해는 체력 100 기준, 시간은 틱, 각도는 도, 거리는 블록이다.
 *
 * @param burst      BURST에서 한 번 당길 때 나가는 발 수. 나머지는 1
 * @param burstGap   점사 안에서의 발 간격
 * @param zoom       조준할 때 시야 배율
 * @param scope      조준하면 조준경 화면을 띄운다
 * @param quiet      소음기. 총성이 멀리 가지 않고 탄 궤적이 보이지 않는다
 * @param smoke      하얀 화약 연기를 뿜는다
 * @param confetti   가까이 맞으면 종이 조각이 시야를 가린다
 * @param knockback  맞은 상대를 밀어내는 세기
 * @param projectile 날아가는 탄. 즉시 판정이면 null
 */
public record WeaponSpec(String id, WeaponClass type, String name, int magazine, FireMode mode, int burst,
                         double interval, double burstGap, int pellets, double damage, double headMultiplier,
                         double range, double falloffStart, double falloffMin, double spreadHip, double spreadAim,
                         double movingFactor, ReloadStyle reloadStyle, int reloadTicks, RecoilSpec recoil,
                         double aimSlow, double zoom, boolean scope, boolean quiet, boolean smoke, boolean confetti,
                         double knockback, Projectile projectile) {

    public enum FireMode { SEMI, AUTO, BURST }

    public enum ReloadStyle { MAGAZINE, SINGLE }

    /**
     * @param speed   틱당 이동 거리
     * @param gravity 틱마다 줄어드는 상승 속도
     * @param bounces 벽에 튕기는 횟수
     * @param radius  터질 때 피해가 닿는 거리. 0이면 터지지 않는다
     */
    public record Projectile(double speed, double gravity, int bounces, double radius) {
    }

    public WeaponSpec {
        if (magazine < 1 || pellets < 1 || burst < 1 || reloadTicks < 1) {
            throw new IllegalArgumentException("탄창·발 수·재장전은 1 이상이어야 함");
        }
        if (interval < 1 || mode == FireMode.BURST && (burst < 2 || burstGap < 1)) {
            throw new IllegalArgumentException("발사 간격은 1틱 이상, 점사는 2발 이상이어야 함");
        }
        if (damage < 0 || range <= 0 || falloffStart > range || falloffMin < 0 || falloffMin > 1) {
            throw new IllegalArgumentException("피해나 사거리 값이 잘못됨");
        }
        if (aimSlow < 0 || aimSlow >= 1 || zoom < 1) {
            throw new IllegalArgumentException("aim-slow는 0 이상 1 미만, zoom은 1 이상이어야 함");
        }
    }
}
