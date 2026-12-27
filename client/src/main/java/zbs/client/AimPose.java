package zbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 총을 허리 자세에서 눈앞까지 이어서 옮긴다. 두 자세는 리소스팩의 모델 파일에서 읽는다. */
public final class AimPose {

    private static final Map<Identifier, AimPose> CACHE = new HashMap<>();

    private final Hold hip;
    private final Hold aim;

    private AimPose(Hold hip, Hold aim) {
        this.hip = hip;
        this.aim = aim;
    }

    /** 모델이 스스로 허리 자세를 적용하므로, 그 앞에 차이만큼을 곱한다. */
    public static void apply(PoseStack stack, ItemStack item, boolean rightArm, GunControl control) {
        float progress = control.aimProgress();
        float push = control.push();
        // 손에서 밀리는 양은 조준 중에 줄여 조준기가 눈에 닿지 않게 한다.
        stack.translate(0, 0.012f * push, (0.075f - 0.035f * progress) * push);
        float lowered = control.lowered();
        if (lowered > 0) {
            // 장전하거나 꺼낼 때는 총구를 들고 옆으로 눕혀 탄창 쪽을 보인다.
            float side = rightArm ? 1 : -1;
            float shove = (float) Math.sin(control.reloadProgress() * Math.PI * 4) * 0.02f * lowered;
            stack.translate(-0.10f * side * lowered, -0.20f * lowered + shove, 0.06f * lowered);
            stack.mulPose(new Matrix4f().rotateZ(0.5f * side * lowered).rotateX(0.35f * lowered));
        }
        Identifier model = item.get(DataComponents.ITEM_MODEL);
        AimPose pose = model == null || progress <= 0 ? null : find(model);
        if (pose != null) {
            Matrix4f back = pose.hip.matrix(rightArm).invert();
            stack.mulPose(pose.hip.toward(pose.aim, progress).matrix(rightArm).mul(back));
        }
    }

    private static AimPose find(Identifier model) {
        AimPose known = CACHE.get(model);
        if (known == null) {
            known = Hold.read(model, "").flatMap(hip -> Hold.read(model, "_aim").map(aim -> new AimPose(hip, aim)))
                    .orElse(null);
            // 팩이 아직 안 왔으면 다음에 다시 찾는다.
            if (known != null) {
                CACHE.put(model, known);
            }
        }
        return known;
    }

    private record Hold(Vector3f rotation, Vector3f translation, Vector3f scale) {

        static Optional<Hold> read(Identifier model, String suffix) {
            Identifier file = Identifier.fromNamespaceAndPath(model.getNamespace(),
                    "models/item/" + model.getPath() + suffix + ".json");
            return Minecraft.getInstance().getResourceManager().getResource(file).map(resource -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject display = JsonParser.parseReader(reader).getAsJsonObject()
                            .getAsJsonObject("display").getAsJsonObject("firstperson_righthand");
                    return new Hold(vector(display, "rotation"), vector(display, "translation").div(16),
                            vector(display, "scale"));
                } catch (IOException | RuntimeException e) {
                    return null;
                }
            });
        }

        private static Vector3f vector(JsonObject display, String key) {
            JsonArray values = display.getAsJsonArray(key);
            return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
        }

        Hold toward(Hold other, float progress) {
            return new Hold(new Vector3f(rotation).lerp(other.rotation, progress),
                    new Vector3f(translation).lerp(other.translation, progress),
                    new Vector3f(scale).lerp(other.scale, progress));
        }

        Matrix4f matrix(boolean rightArm) {
            float side = rightArm ? 1 : -1;
            return new Matrix4f().translate(translation.x * side, translation.y, translation.z)
                    .rotateXYZ((float) Math.toRadians(rotation.x), (float) Math.toRadians(rotation.y) * side,
                            (float) Math.toRadians(rotation.z) * side)
                    .scale(scale);
        }
    }
}
