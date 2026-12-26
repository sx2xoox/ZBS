package zbs.core.weapon;

/** 화면 프레임마다 나눠 적용하는 반동. 짧게 튀어 오르고, 사격이 멎으면 천천히 돌아온다. */
public final class SmoothRecoil {

    private static final double KICK_SECONDS = 0.018;
    private static final double SETTLE_SECONDS = 0.07;

    private double kickPitch;
    private double kickYaw;
    private double debtPitch;
    private double debtYaw;
    private double recoverSeconds = 1;
    private double sinceShot = Double.MAX_VALUE;

    /** @param yawRoll -1~1 사이 난수 */
    public void kick(RecoilSpec spec, boolean aiming, double yawRoll) {
        double factor = aiming ? spec.aimFactor() : 1.0;
        double pitch = -spec.pitchDegrees() * factor;
        double yaw = spec.yawDegrees() * factor * yawRoll;
        kickPitch += pitch;
        kickYaw += yaw;
        debtPitch -= pitch * spec.recoverFactor();
        debtYaw -= yaw * spec.recoverFactor();
        recoverSeconds = spec.recoverTicks() / 20.0;
        sinceShot = 0;
    }

    /** @param seconds 지난 프레임부터 흐른 시간 */
    public RecoilState.Delta step(double seconds) {
        double kicked = 1 - Math.exp(-seconds / KICK_SECONDS);
        double pitch = kickPitch * kicked;
        double yaw = kickYaw * kicked;
        kickPitch -= pitch;
        kickYaw -= yaw;
        sinceShot += seconds;
        if (sinceShot > SETTLE_SECONDS) {
            double recovered = 1 - Math.exp(-seconds * 3 / recoverSeconds);
            pitch += debtPitch * recovered;
            yaw += debtYaw * recovered;
            debtPitch -= debtPitch * recovered;
            debtYaw -= debtYaw * recovered;
        }
        return new RecoilState.Delta(yaw, pitch);
    }
}
