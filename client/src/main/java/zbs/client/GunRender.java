package zbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import zbs.client.GunMotion.Hand;
import zbs.client.GunView.Bit;

/** 손에 든 총을 부품별로 그린다. 손, 노리쇠, 탄창, 조준기, 총구 화염과 탄피까지. */
public final class GunRender {

    private static final int FULL_BRIGHT = 0xF000F0;
    /** 이만큼 조준하면 총에 달린 조준기를 치우고 화면의 조준기에 맡긴다. */
    private static final float SIGHT_GONE = 0.7f;
    private static final ItemStackRenderState STATE = new ItemStackRenderState();
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private final PoseStack stack;
    private final SubmitNodeCollector collector;
    private final ItemDisplayContext context;
    private final int light;

    private final int outline;

    private GunRender(PoseStack stack, SubmitNodeCollector collector, ItemDisplayContext context, int light,
                      int outline) {
        this.stack = stack;
        this.collector = collector;
        this.light = light;
        this.context = context;
        this.outline = outline;
    }

    private static Matrix4f view() {
        return Minecraft.getInstance().gameRenderer.mainCamera().getViewRotationMatrix(new Matrix4f());
    }

    /** @return 그릴 자료가 없으면 false. 그때는 원래대로 그린다 */
    public static boolean submit(PoseStack stack, SubmitNodeCollector collector, boolean rightArm, int light,
                                 GunControl control) {
        GunView view = control.view();
        GunRig rig = view.rig();
        if (rig == null) {
            return false;
        }
        boolean flash = control.flashing();
        int lit = flash ? light & 0xFF0000 | Math.max(light & 0xFFFF, 0xC0) : light;
        new GunRender(stack, collector, rightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND, lit, 0).gun(control, view, rig, rightArm, flash);
        return true;
    }

    /** 남이 든 총. 자세가 정한 자리에 모델을 그대로 놓는다. */
    public static void submit(PoseStack stack, SubmitNodeCollector collector, int light, int outline, Stance stance) {
        stack.pushPose();
        stack.mulPose(stance.gun());
        GunRender render = new GunRender(stack, collector, ItemDisplayContext.NONE, light, outline);
        render.parts(stance.id(), stance.motion(), null, true);
        if (stance.flash() > 0) {
            render.flash(stance.id(), stance.motion().rig(), stance.flashAngle(), stance.flash(), null);
        }
        stack.popPose();
        String casing = stance.id().startsWith("s12") ? "casing_shell" : "casing_brass";
        stance.casings().forEach(at -> render.part(casing, at, null));
    }

    private void gun(GunControl control, GunView view, GunRig rig, boolean rightArm, boolean flash) {
        String id = control.spec().id();
        float aim = control.aimProgress();
        Matrix4f hip = rig.pose(0, rightArm);
        Matrix4f hipBack = new Matrix4f(hip).invert();
        Matrix4f held = rig.pose(aim, rightArm);
        Vector3f pivot = held.transformPosition(point(rig.right));
        Matrix4f pose = view.motion(pivot, aim, rightArm).mul(held);
        stack.pushPose();
        stack.mulPose(pose);

        // 여기부터 모델 좌표. 모델은 스스로 허리 자세를 곱하므로 미리 되돌려 둔다.
        parts(id, view, hipBack, aim < SIGHT_GONE);
        hands(view, rig);
        if (flash) {
            flash(id, rig, view.flashAngle(), view.flashSize(), hipBack);
        }

        Matrix4f eye = view().mul(stack.last().pose());
        stack.popPose();
        loose(view, rig, eye);
    }

    private void parts(String id, GunMotion view, Matrix4f hipBack, boolean sights) {
        GunRig rig = view.rig();
        part(id + "_body", new Matrix4f(), hipBack);
        Matrix4f bolt = bolt(view, rig);
        if (rig.bolt != GunRig.Bolt.NONE) {
            part(id + "_bolt", bolt, hipBack);
        }
        if (rig.sights && sights) {
            part(id + "_sight", rig.slides ? bolt : new Matrix4f(), hipBack);
        }
        if (rig.mag != GunRig.Mag.NONE) {
            float out = view.magazineOut();
            if (out < 0.98f) {
                part(id + "_mag", magazine(view, rig, out), hipBack);
            }
        }
    }

    private void flash(String id, GunRig rig, float angle, float size, Matrix4f hipBack) {
        Vector3f at = point(rig.muzzle);
        Matrix4f turned = new Matrix4f().translate(at).rotateZ(angle).scale(size);
        // 화염 모델은 원점에 있고, 1인칭에서만 모델의 자세가 총구로 옮긴다.
        part(id + "_flash", hipBack == null ? turned : turned.translate(at.negate()), hipBack);
    }

    /** 모델 좌표를 블록 단위로. 모델의 가운데가 원점이다. */
    static Vector3f point(Vector3fc model) {
        return new Vector3f(model).sub(8, 8, 8).div(16);
    }

    private static Matrix4f bolt(GunMotion view, GunRig rig) {
        float slid = view.bolt() * rig.travel / 16;
        Vector3f hinge = point(rig.hinge);
        Matrix4f turned = new Matrix4f().translate(hinge);
        return switch (rig.bolt) {
            case HAMMER -> turned.rotateX((float) Math.toRadians(-38 * (1 - view.bolt()))).translate(hinge.negate());
            case BREAK -> turned.rotateX((float) Math.toRadians(-34 * view.open())).translate(hinge.negate());
            case TURN -> new Matrix4f().translate(0, 0, slid).mul(turned)
                    .rotateZ((float) Math.toRadians(62 * view.handleUp())).translate(hinge.negate());
            default -> new Matrix4f().translate(0, 0, slid);
        };
    }

    private static Matrix4f magazine(GunMotion view, GunRig rig, float out) {
        if (rig.mag == GunRig.Mag.RAM) {
            float[] rod = view.ramrod();
            return new Matrix4f().translate(0, rig.out.y() * rod[0] / 16, (rig.out.z() * rod[0] + 9 * rod[1]) / 16);
        }
        if (rig.mag == GunRig.Mag.CYLINDER) {
            Vector3f axis = point(rig.axis);
            return new Matrix4f().translate(new Vector3f(rig.out).mul(view.open() / 16)).translate(axis)
                    .rotateZ((float) Math.toRadians(view.cylinderTurn() - 24 * view.open())).translate(axis.negate());
        }
        Vector3f grip = point(rig.hold);
        return new Matrix4f().translate(new Vector3f(rig.out).mul(out / 16)).translate(grip)
                .rotateX(0.35f * out).rotateZ(-0.25f * out).translate(grip.negate());
    }

    private void hands(GunView view, GunRig rig) {
        // 팔꿈치는 손에서 일정한 거리에 있다. 총이 길어도 소매가 화면을 가로지르지 않는다.
        Vector3f right = view.rightHand();
        limb("hand_fist", right, new Vector3f(right).add(9, -15, 20), 0.32f);
        Hand left = view.leftHand();
        if (left.seen()) {
            limb(left.grab() ? "hand_fist" : "hand_cup", left.at(), new Vector3f(8 - 13, -13, left.at().z + 22),
                    left.grab() ? 0.1f : 0);
        }
    }

    /** 손과, 손목에서 팔꿈치 쪽으로 뻗은 소매. */
    private void limb(String hand, Vector3f at, Vector3f elbow, float tilt) {
        Vector3f toward = new Vector3f(elbow).sub(at).normalize();
        Matrix4f palm = new Matrix4f().translate(point(at));
        part(hand, new Matrix4f(palm).rotateX(tilt), null);
        Vector3f wrist = new Vector3f(toward).mul(2.0f / 16).add(0, hand.equals("hand_cup") ? -0.6f / 16 : -0.2f / 16, 0);
        part("arm", palm.translate(wrist).rotate(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), toward)), null);
    }

    /** 탄피와 연기. 총을 떠난 뒤에는 총을 따라 움직이지 않는다. */
    private void loose(GunView view, GunRig rig, Matrix4f eye) {
        view.place(eye.transformPosition(point(rig.muzzle)), eye.transformPosition(point(rig.port())),
                eye.transformPosition(point(new Vector3f(rig.hold).add(rig.mag == GunRig.Mag.CYLINDER ? rig.out
                        : new Vector3f()))));
        Matrix4f back = view().invert();
        for (Bit bit : view.bits()) {
            float age = (float) (bit.age / bit.life);
            Matrix4f at = new Matrix4f(back).translate(bit.at);
            stack.pushPose();
            stack.setIdentity();
            if (bit.model.equals("smoke")) {
                stack.mulPose(at.scale(0.035f + 0.13f * age));
                item("smoke_" + Math.min(3, (int) (age * 4)), light);
            } else {
                stack.mulPose(at.rotate(bit.facing).scale(0.42f));
                item(bit.model, light);
            }
            stack.popPose();
        }
    }

    private void part(String model, Matrix4f moved, Matrix4f undo) {
        stack.pushPose();
        stack.mulPose(moved);
        if (undo != null) {
            stack.mulPose(undo);
        }
        item(model, model.endsWith("_flash") ? FULL_BRIGHT : light);
        stack.popPose();
    }

    private void item(String model, int brightness) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack item = STACKS.computeIfAbsent(model, name -> {
            ItemStack made = new ItemStack(Items.IRON_NUGGET);
            made.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("zbs", name));
            return made;
        });
        minecraft.getItemModelResolver().updateForTopItem(STATE, item, context, minecraft.level, minecraft.player, 0);
        STATE.submit(stack, collector, brightness, OverlayTexture.NO_OVERLAY, outline);
    }
}
