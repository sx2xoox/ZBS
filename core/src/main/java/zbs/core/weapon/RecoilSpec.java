package zbs.core.weapon;

/**
 * @param pitchDegrees  발당 위로 튀는 각도
 * @param yawDegrees    발당 좌우로 흔들리는 최대 각도
 * @param recoverTicks  복귀에 걸리는 틱
 * @param recoverFactor 튄 각도 중 되돌아오는 비율(0~1). 나머지는 플레이어가 직접 눌러야 한다.
 * @param aimFactor     조준 시 반동 배율
 */
public record RecoilSpec(double pitchDegrees, double yawDegrees, int recoverTicks, double recoverFactor,
                         double aimFactor) {

    public RecoilSpec {
        if (pitchDegrees < 0 || yawDegrees < 0 || recoverTicks < 1 || recoverFactor < 0 || recoverFactor > 1
                || aimFactor < 0) {
            throw new IllegalArgumentException("반동 값이 잘못됨: pitch " + pitchDegrees + ", yaw " + yawDegrees
                    + ", recover-ticks " + recoverTicks + ", recover-factor " + recoverFactor
                    + ", aim-factor " + aimFactor);
        }
    }
}
