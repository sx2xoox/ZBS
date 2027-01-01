package zbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** 총 한 정의 손 자리와 움직이는 부품, 허리와 조준 자세. 자리는 모델 좌표(1/16블록)다. */
final class GunRig {

    enum Bolt { NONE, SLIDE, PUMP, TURN, HAMMER, BREAK }

    enum Mag { NONE, BOX, CYLINDER, RAM, FREE }

    private static final Map<String, GunRig> CACHE = new HashMap<>();

    final Vector3fc right;
    final Vector3fc left;
    final Vector3fc muzzle;
    /** 왼손을 주먹으로 쥐는지. 아니면 아래에서 받친다. */
    final boolean fist;
    final Bolt bolt;
    final float travel;
    /** 쏜 뒤 손으로 약실을 채우기 시작하는 때(초). 0이면 저절로 채워진다. */
    final float rack;
    final Vector3fc handle;
    /** 공이, 꺾이는 총열, 돌리는 노리쇠가 도는 축. */
    final Vector3fc hinge;
    final Mag mag;
    final Vector3fc out;
    final Vector3fc hold;
    /** 회전 탄창이 도는 축. */
    final Vector3fc axis;
    /** 조준기가 슬라이드와 함께 움직이는지. */
    final boolean slides;
    /** 조준할 때 치울 가늠자나 조준경이 따로 있는지. */
    final boolean sights;

    /** 남이 볼 때의 크기. */
    final float worn;
    /** 조준선의 높이(모델 좌표). */
    final float sightLine;

    private final Hold hip;
    private final Hold aim;

    private GunRig(JsonObject rig, Hold hip, Hold aim, Hold worn) {
        this.worn = worn.scale.y;
        // 1인칭 손은 바닐라가 눈에서 0.52블록 내려 둔다. 조준 자세는 조준선을 그만큼 올려 눈에 맞춘 것이다.
        sightLine = 8 + (0.52f - aim.translation.y) * 16 / aim.scale.y;
        this.hip = hip;
        this.aim = aim;
        right = vector(rig, "right");
        left = vector(rig, "left");
        muzzle = vector(rig, "muzzle");
        fist = rig.get("grip").getAsString().equals("fist");
        bolt = rig.has("bolt") ? Bolt.valueOf(rig.get("bolt").getAsString().toUpperCase()) : Bolt.NONE;
        travel = rig.has("travel") ? rig.get("travel").getAsFloat() : 0;
        rack = rig.has("rack") ? rig.get("rack").getAsFloat() : 0;
        handle = rig.has("handle") ? vector(rig, "handle") : right;
        hinge = rig.has("hinge") ? vector(rig, "hinge") : right;
        mag = rig.has("mag") ? Mag.valueOf(rig.get("mag").getAsString().toUpperCase()) : Mag.NONE;
        out = rig.has("out") ? vector(rig, "out") : new Vector3f();
        hold = rig.has("hold") ? vector(rig, "hold") : left;
        axis = rig.has("axis") ? vector(rig, "axis") : hold;
        slides = rig.has("slides");
        sights = rig.has("sights");
    }

    /** 자료가 없으면 null. */
    static GunRig of(String gun) {
        return CACHE.computeIfAbsent(gun, id -> {
            JsonObject rigs = read("rigs.json");
            JsonObject hip = read("models/item/" + id + ".json");
            JsonObject aim = read("models/item/" + id + "_aim.json");
            return rigs == null || !rigs.has(id) || hip == null || aim == null ? null
                    : new GunRig(rigs.getAsJsonObject(id), Hold.of(hip, "firstperson_righthand"),
                            Hold.of(aim, "firstperson_righthand"), Hold.of(hip, "thirdperson_righthand"));
        });
    }

    private static JsonObject read(String path) {
        var file = Minecraft.getInstance().getResourceManager()
                .getResource(Identifier.fromNamespaceAndPath("zbs", path));
        if (file.isEmpty()) {
            return null;
        }
        try (Reader reader = file.get().openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Vector3f vector(JsonObject from, String key) {
        JsonArray values = from.getAsJsonArray(key);
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }

    /** 탄피가 나오는 자리. */
    Vector3f port() {
        Vector3fc bolted = bolt == Bolt.NONE ? right : handle;
        return new Vector3f(9.2f, Math.max(bolted.y(), 10), bolted.z() - 1);
    }

    /** 허리에서 조준까지 progress만큼 옮긴 자세. */
    Matrix4f pose(float progress, boolean rightArm) {
        return hip.toward(aim, progress).matrix(rightArm);
    }

    private record Hold(Vector3f rotation, Vector3f translation, Vector3f scale) {

        static Hold of(JsonObject model, String place) {
            JsonObject display = model.getAsJsonObject("display").getAsJsonObject(place);
            return new Hold(vector(display, "rotation"), vector(display, "translation").div(16),
                    vector(display, "scale"));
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
