package zbs.core.weapon;

/** 틱마다 시점에 더할 변화량을 계산한다. 쏜 틱에 튀고, 이후 여러 틱에 걸쳐 복귀한다. */
public final class RecoilState {

    private double kickPitch;
    private double kickYaw;
    private double debtPitch;
    private double debtYaw;
    private int recoverLeft;

    /** @param yawRoll -1~1 사이 난수 */
    public void kick(RecoilSpec spec, boolean aiming, double yawRoll) {
        double factor = aiming ? spec.aimFactor() : 1.0;
        double pitch = -spec.pitchDegrees() * factor;
        double yaw = spec.yawDegrees() * factor * yawRoll;
        kickPitch += pitch;
        kickYaw += yaw;
        debtPitch -= pitch * spec.recoverFactor();
        debtYaw -= yaw * spec.recoverFactor();
        recoverLeft = spec.recoverTicks();
    }

    public boolean idle() {
        return kickPitch == 0 && kickYaw == 0 && recoverLeft == 0;
    }

    public Delta step() {
        if (kickPitch != 0 || kickYaw != 0) {
            Delta delta = new Delta(kickYaw, kickPitch);
            kickPitch = 0;
            kickYaw = 0;
            return delta;
        }
        if (recoverLeft == 0) {
            return Delta.ZERO;
        }
        Delta delta = new Delta(debtYaw / recoverLeft, debtPitch / recoverLeft);
        debtYaw -= delta.yaw();
        debtPitch -= delta.pitch();
        recoverLeft--;
        return delta;
    }

    public record Delta(double yaw, double pitch) {
        public static final Delta ZERO = new Delta(0, 0);
    }
}
