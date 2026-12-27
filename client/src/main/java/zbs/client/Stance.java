package zbs.client;

import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * 총을 든 사람의 한 순간의 자세. 총을 먼저 시선에 맞춰 놓고 두 팔을 총에 갖다 댄다. 그래서 총구는 늘 보는 쪽을 향한다.
 *
 * <p>자리는 사람 모델의 좌표(1/16블록)다. x는 왼쪽, y는 아래, z는 뒤가 더하기다.
 *
 * @param gun      총 모델을 놓을 자리. 블록 단위다
 * @param right    오른손이 갈 자리
 * @param left     왼손이 갈 자리
 * @param bodyYaw  몸통을 트는 각도
 * @param lean     몸통을 숙이는 각도
 * @param headRoll 개머리판 쪽으로 고개를 기울이는 각도
 * @param flash    총구 화염의 크기. 보이지 않으면 0
 * @param casings  날아가는 탄피들의 자리
 */
public record Stance(String id, GunMotion motion, Matrix4f gun, Vector3f right, Vector3f left, float bodyYaw,
                     float lean, float headRoll, float flash, float flashAngle, List<Matrix4f> casings) {

    /** 총을 드는 세 가지 방법. */
    enum Carry {
        /** 두 손을 모아 앞으로 곧게 뻗는다. */
        PISTOL(new Vector3f(-1.2f, 3.4f, -8.6f), new Vector3f(-0.4f, 0, -9), 0, 0.10f, 1),
        /** 개머리판을 어깨에 대고 왼발을 내민 자세. */
        SHOULDER(new Vector3f(-3.6f, 4.6f, -6), new Vector3f(-2.4f, 0, -6), 0.5f, 0.20f, 1),
        /** 무거워 가슴 아래로 받쳐 든다. */
        HEAVY(new Vector3f(-4.4f, 7, -4.6f), new Vector3f(-2.8f, 0, -5.4f), 0.62f, 0.24f, 0.7f);

        /** 목에서 잰 손잡이의 자리. 조준할 때의 높이는 조준선이 정한다. */
        final Vector3fc hip;
        final Vector3fc aim;
        final float blade;
        final float cheek;
        /** 반동에 총이 들리는 정도. 무거운 총은 덜 들리고 더 밀린다. */
        final float rise;

        Carry(Vector3fc hip, Vector3fc aim, float blade, float cheek, float rise) {
            this.hip = hip;
            this.aim = aim;
            this.blade = blade;
            this.cheek = cheek;
            this.rise = rise;
        }

        static Carry of(String gun) {
            return gun.startsWith("p9") || gun.equals("fun_slime") || gun.equals("fun_dart") ? PISTOL
                    : gun.startsWith("ml") || gun.equals("d7_heavy") || gun.equals("fun_potato") ? HEAVY : SHOULDER;
        }
    }

    /** 목에서 눈까지의 높이. */
    private static final float EYE = 3.65f;
    /** 어깨에서 주먹까지. 팔은 굽지 않으므로 조금 늘이거나 줄여 닿게 한다. */
    private static final float ARM = 8.6f;
    private static final float LONGEST = 1.24f;
    private static final float SHORTEST = 0.72f;
    private static final float WAIST = 12;
    /** 주먹은 손잡이보다 조금 아래에 둔다. 팔이 굵어 그대로 두면 총을 가린다. */
    private static final float UNDER = 1.5f;

    /**
     * @param look   시선. x는 아래로 숙인 각도, y는 몸에서 오른쪽으로 돌린 각도
     * @param neck   목의 높이
     * @param aim    조준한 정도(0~1)
     * @param shift  반동과 장전으로 총이 밀린 거리. 총에서 본 방향이고 오른쪽, 위, 뒤가 더하기다
     * @param tilt   총을 드는 각도, 왼쪽으로 트는 각도, 눕히는 각도(도)
     */
    static Stance of(String id, GunMotion motion, Look look, float aim, Vector3fc shift, Vector3fc tilt, float flash,
                     float flashAngle, List<Double> ejected) {
        GunRig rig = motion.rig();
        Carry carry = Carry.of(id);
        float bodyYaw = look.yaw + carry.blade;
        float lean = look.pitch * 0.14f;
        Vector3f neck = new Vector3f(0, look.neck, -forward(lean, look.crouch));

        Vector3f sighted = new Vector3f(carry.aim);
        sighted.y = -EYE + (rig.sightLine - rig.right.y()) * rig.worn;
        Vector3f grip = new Vector3f(carry.hip).lerp(sighted, aim).add(-shift.x(), -shift.y(), shift.z());
        Matrix4f gun = new Matrix4f().translate(new Vector3f(neck).div(16)).rotateY(look.yaw).rotateX(look.pitch)
                .translate(grip.div(16)).rotateY((float) Math.toRadians(tilt.y())).rotateX((float) Math.toRadians(-tilt.x()))
                .rotateZ((float) Math.PI + (float) Math.toRadians(tilt.z())).scale(rig.worn)
                .translate(GunRender.point(rig.right).negate());

        Matrix4f palm = new Matrix4f(gun).translate(0, -UNDER / 16 / rig.worn, 0);
        Vector3f right = place(palm, rig.right);
        Vector3f shoulder = shoulder(neck, look, bodyYaw, 1);
        GunMotion.Hand hand = motion.leftHand();
        Vector3f left = place(palm, hand.at());
        if (motion.reload <= 0) {
            // 팔이 닿는 데까지만 총열 아래를 앞으로 잡는다.
            for (float along = 0.95f; along > 0.3f && left.distance(shoulder) > ARM * LONGEST; along -= 0.05f) {
                left = place(palm, new Vector3f(rig.right).lerp(hand.at(), along));
            }
        }
        return new Stance(id, motion, gun, right, left, bodyYaw, lean, -carry.cheek * aim, flash, flashAngle,
                ejected.stream().map(age -> casing(gun, rig, look.yaw, age.floatValue())).toList());
    }

    /** 오른쪽 위로 튀어 떨어지는 탄피. */
    private static Matrix4f casing(Matrix4f gun, GunRig rig, float yaw, float age) {
        return new Matrix4f().translate(gun.transformPosition(GunRender.point(rig.port()))).rotateY(yaw)
                .translate(-1.3f * age, -1.1f * age + 3.6f * age * age, 0.25f * age)
                .rotateXYZ(11 * age, 8 * age, 16 * age).scale(0.5f);
    }

    /** 몸이 보고 서 있는 모습. 각도는 라디안이다. */
    record Look(float pitch, float yaw, float neck, boolean crouch) {
    }

    /** 허리를 축으로 숙일 때 목이 앞으로 나가는 거리. */
    private static float forward(float lean, boolean crouch) {
        float bent = crouch ? 0.5f : 0;
        return WAIST * (float) (Math.sin(bent + lean) - Math.sin(bent));
    }

    /** @param side 왼쪽이면 1, 오른쪽이면 -1. 팔의 가운데는 몸통 끝에서 1만큼 밖이다 */
    private static Vector3f shoulder(Vector3fc neck, Look look, float bodyYaw, int side) {
        return new Vector3f(6 * side, 0, 0).rotateY(bodyYaw).add(neck.x(), (look.crouch ? 3.2f : 0) + 2, neck.z());
    }

    private static Vector3f place(Matrix4f gun, Vector3fc model) {
        return gun.transformPosition(GunRender.point(model)).mul(16);
    }

    /** 바닐라가 정한 자세 위에 덮어쓴다. */
    public void apply(HumanoidModel<?> model, boolean crouch) {
        Vector3f neck = new Vector3f(0, model.head.y, model.head.z - forward(lean, crouch));
        model.head.z = neck.z;
        model.head.zRot = headRoll;
        model.body.z = neck.z;
        model.body.xRot += lean;
        model.body.yRot = bodyYaw;
        Look look = new Look(0, 0, neck.y, crouch);
        reach(model.rightArm, shoulder(neck, look, bodyYaw, -1), right, -1);
        reach(model.leftArm, shoulder(neck, look, bodyYaw, 1), left, 1);
    }

    /** 어깨에서 손 자리로 팔을 뻗는다. */
    private static void reach(ModelPart arm, Vector3f shoulder, Vector3f hand, int side) {
        Vector3f way = new Vector3f(hand).sub(shoulder);
        float length = way.length();
        way.div(length);
        arm.xRot = (float) -Math.acos(way.y);
        arm.yRot = (float) Math.atan2(-way.x, -way.z);
        arm.zRot = 0;
        arm.yScale = Math.clamp(length / ARM, SHORTEST, LONGEST);
        // 팔의 축은 관절에서 1만큼 밖에 있다. 줄여도 남으면 어깨가 뒤로 물러난다.
        Vector3f joint = new Quaternionf().rotationZYX(0, arm.yRot, arm.xRot).transform(new Vector3f(-side, 0, 0))
                .add(shoulder).fma(Math.min(0, length - ARM * SHORTEST), way);
        arm.setPos(joint.x, joint.y, joint.z);
    }
}
