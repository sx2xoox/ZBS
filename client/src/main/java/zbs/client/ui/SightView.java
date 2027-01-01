package zbs.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import zbs.client.GunControl;
import zbs.client.GunView;
import zbs.client.ZbsClient;
import zbs.core.weapon.WeaponSpec;

/**
 * 총 종류별 조준기. 그림은 tools/build_reticles.py가 시안 좌표로 만든다.
 *
 * <p>한가운데 점은 언제나 탄이 나가는 곳이고, 바깥 틀만 총을 따라 흔들린다.
 */
final class SightView {

    /** 저격 틀은 시안보다 크게 그려 안쪽 시야를 넓힌다. */
    private static final float SCOPE_SIZE = 1.35f;

    /** 산탄이라 퍼짐대로 그리면 종이폭죽만 유독 크다. */
    private static final float POPPER_SIZE = 0.75f;

    /** 가운데 점의 배율. 1080p에서 지름이 5픽셀쯤이라 80블록 밖의 머리보다 작다. */
    private static final float AIMED = 0.34f;
    private static final float HIP = 0.3f;

    private final GuiGraphicsExtractor g;
    private final GunControl control;
    private final WeaponSpec spec;
    private final Sheet middle;
    /** 눈금선. 막탄이면 붉은색, 적이 걸리면 노란색, 평소에는 흰색. */
    private final int line;
    /** 바깥 틀. 적이 걸려도 노란 기운만 살짝 돈다. */
    private final int rim;
    /** 쏜 직후 1에서 0으로. */
    private final float kick;

    private SightView(GuiGraphicsExtractor g, GunControl control) {
        this.g = g;
        this.control = control;
        spec = control.spec();
        middle = Sheet.at(g, 0.5f, 0.5f);
        line = control.lastRound() ? Theme.VERMILION : control.onTarget() ? Theme.SIGNAL : Theme.PAPER;
        rim = control.lastRound() ? Theme.VERMILION
                : control.onTarget() ? Theme.blend(Theme.PAPER, Theme.SIGNAL, 0.35f) : Theme.PAPER;
        float fresh = control.view().fresh();
        kick = fresh * fresh * (3 - 2 * fresh);
    }

    static void draw(GuiGraphicsExtractor g, GunControl control) {
        SightView view = new SightView(g, control);
        float aim = control.aimProgress();
        if (control.reloadProgress() > 0) {
            view.reload();
        } else if (aim < 0.45f) {
            view.hip(1 - aim / 0.45f);
        }
        float shown = Math.clamp((aim - 0.3f) / 0.6f, 0, 1);
        if (shown > 0) {
            view.aimed(shown);
        }
    }

    private String kind() {
        return spec.id().substring(0, spec.id().indexOf('_'));
    }

    // ── 정조준

    private void aimed(float shown) {
        GunView view = control.view();
        // 틀은 총을 따라 밀리고, 조준하는 동안 살짝 큰 데서 제 크기로 맞춰진다.
        float size = (1.14f - 0.14f * shown) * (1 + 0.035f * kick);
        float x = Math.clamp(view.frameX(), -26, 26);
        float y = Math.clamp(view.frameY(), -34, 34);
        switch (kind()) {
            case "s12" -> bracket(x, y, size, shown);
            case "d7" -> scope(x, y, size * SCOPE_SIZE, shown);
            case "ml" -> vee(x, y, size, shown);
            case "fun" -> symbol(x, y, size, shown);
            default -> holo(x, y, size, shown);
        }
    }

    private void frame(String name, float x, float y, int w, int h, float size, int color, float shown) {
        middle.spin("sight-" + name, x, y, w, h, 0, size, Theme.alpha(color, shown));
    }

    /** 탄이 맞을 자리. */
    private void point(float size, int color, float shown) {
        frame("dot-ink", 0, 0, 16, 16, size, -1, shown);
        frame("dot", 0, 0, 16, 16, size, color, shown);
    }

    private void holo(float x, float y, float size, float shown) {
        frame("holo-ink", x, y, 272, 240, size, -1, shown);
        frame("holo-line", x, y, 320, 288, size, rim, shown);
        double left = (double) control.roundsLeft() / spec.magazine();
        arches(x, y, 166 * size, size, left, left <= 0.25 ? Theme.VERMILION : Theme.SIGNAL, shown);
        arms(50 + 14 * kick, 1, shown);
        point(AIMED, dot(Theme.SIGNAL), shown);
    }

    /** 양옆의 잔탄 아치. 아래에서 위로 찬다. */
    private void arches(float x, float y, float apart, float size, double filled, int color, float shown) {
        for (int side = -1; side <= 1; side += 2) {
            boolean mirror = side > 0;
            middle.push(x + side * apart, y);
            g.pose().scale(size, size);
            Sheet local = middle.here();
            local.slice("sight-holo-gauge", -22, -92, 44, 184, 0, 1, true, mirror, Theme.alpha(color, shown));
            // 아치의 위아래 여백은 빼고 채운다.
            float top = 0.035f + 0.93f * (1 - (float) Math.clamp(filled, 0, 1));
            local.slice("sight-holo-fill", -22, -92, 44, 184, top, 1, true, mirror, Theme.alpha(color, shown));
            middle.pop();
        }
    }

    private void arms(float gap, float size, float shown) {
        for (int i = 0; i < 4; i++) {
            float dx = i == 1 ? -gap : i == 3 ? gap : 0;
            float dy = i == 0 ? -gap : i == 2 ? gap : 0;
            middle.spin("sight-holo-arm", dx, dy, 16, 64, -90 * i, size, Theme.alpha(line, shown));
        }
    }

    private int dot(int calm) {
        return control.lastRound() ? Theme.VERMILION : calm;
    }

    private void bracket(float x, float y, float size, float shown) {
        frame("bracket-ink", x, y, 380, 240, size, -1, shown);
        frame("bracket-line", x, y, 390, 276, size, rim, shown);
        // 맞히면 X가 확 벌어졌다 모인다.
        float hit = ZbsClient.overlays().hitFresh();
        cross(19 + 9 * kick + 7 * hit, 1 + 0.35f * hit, shown * (0.82f + 0.18f * hit));
        float low = y + 103 * size;
        float left = (float) control.roundsLeft() / spec.magazine();
        frame("shell-ends", x, low, 176, 28, size, Theme.SIGNAL, shown);
        middle.slice("sight-shell-bar", x - 88, low - 6, 176, 12, 0, 1, false, false, Theme.alpha(Theme.HOLLOW, shown));
        middle.slice("sight-shell-bar", x - 88, low - 6, 176, 12, 0, 0.02f + 0.96f * left, false, false,
                Theme.alpha(Theme.SIGNAL, shown));
        // 가운데 눈금은 반동만큼 양옆으로 벌어졌다 돌아온다.
        int tick = Theme.alpha(Theme.SIGNAL, shown);
        middle.fill(x - 1, low - 13, 2, 10, tick);
        for (int side = -1; side <= 1; side += 2) {
            middle.fill(x + side * (42 + 30 * kick) - 1, low - 9, 2, 6, tick);
        }
    }

    private void cross(float gap, float size, float shown) {
        for (int i = 0; i < 4; i++) {
            float dx = i == 0 || i == 3 ? gap : -gap;
            float dy = i < 2 ? -gap : gap;
            middle.spin("sight-stroke", dx, dy, 28, 8, i % 2 == 0 ? -45 : 45, size, Theme.alpha(Theme.VERMILION, shown));
        }
    }

    private void scope(float x, float y, float size, float shown) {
        frame("scope-ink", x, y, 400, 352, size, -1, shown);
        frame("scope-line", x, y, 372, 324, size, rim, shown);
        float mil = SCOPE_SIZE * (1 + 0.05f * kick);
        frame("scope-mil", 0, 0, 256, 212, mil, line, shown);
        frame("scope-drop", 0, 0, 180, 212, mil, Theme.SIGNAL, shown);
        point(AIMED, Theme.VERMILION, shown);
        int distance = control.distance();
        middle.bare(PixelText.HEAVY, distance < 0 ? "- m" : distance + "m", 62, 122, 24, 0,
                Theme.alpha(control.onTarget() ? Theme.SIGNAL : Theme.PAPER, shown));
    }

    private void vee(float x, float y, float size, float shown) {
        // 가늠자는 총에, 가늠쇠 끝은 맞을 자리에 붙어 있다.
        frame("vee-ink", x, y, 236, 212, size, -1, shown * 0.7f);
        frame("vee-line", x, y, 360, 212, size, rim, shown);
        frame("vee-post", 0, 0, 32, 104, 1, line, shown);
        boolean loaded = control.roundsLeft() > 0;
        charge(x, y, size, loaded ? 1 : 0, loaded ? 1 : 0, shown);
    }

    /** 화승총의 두 단 장전 띠. 노란 화약이 먼저 차고 붉은 탄이 이어진다. */
    private void charge(float x, float y, float size, float powder, float load, float shown) {
        middle.push(x, y);
        g.pose().scale(size, size);
        Sheet local = middle.here();
        for (int step = 0; step < 2; step++) {
            String name = step == 0 ? "sight-vee-powder" : "sight-vee-load";
            int color = step == 0 ? Theme.SIGNAL : Theme.VERMILION;
            // 띠가 놓인 가로 범위. 화약 -131~39, 탄 41~131
            float from = step == 0 ? 0.03f : 0.64f;
            float to = step == 0 ? 0.645f : 0.98f;
            float filled = step == 0 ? powder : load;
            local.slice(name, -140, -182, 280, 364, 0, 1, false, false, Theme.alpha(Theme.HOLLOW, shown));
            local.slice(name, -140, -182, 280, 364, from, from + (to - from) * filled, false, false,
                    Theme.alpha(color, shown));
        }
        middle.pop();
    }

    private void symbol(float x, float y, float size, float shown) {
        frame(spec.id().replace('_', '-'), x * 0.5f, y * 0.5f, 148, 148, size * (1 + 0.10f * kick), line, shown);
        point(AIMED, dot(Theme.SIGNAL), shown);
    }

    // ── 허리에서 쏠 때. 벌어진 만큼 탄이 퍼진다

    private void hip(float shown) {
        double half = Math.toRadians(Minecraft.getInstance().gameRenderer.mainCamera().getFov() / 2);
        float spread = (float) (Math.tan(Math.toRadians(control.spread())) / Math.tan(half) * Sheet.HEIGHT / 2);
        float gap = Math.max(5, spread) + 7 * kick;
        switch (kind()) {
            case "s12" -> {
                float wide = Math.max(20, gap);
                middle.image("sight-hip-bracket", -wide - 8, -24, 16, 48, false, false, Theme.alpha(line, shown));
                middle.image("sight-hip-bracket", wide - 8, -24, 16, 48, true, false, Theme.alpha(line, shown));
                float hit = ZbsClient.overlays().hitFresh();
                cross(8 + 5 * hit, 0.42f + 0.2f * hit, shown);
            }
            case "d7" -> {
                hipArms("sight-hip-mil", 12, 24, gap + 12, shown);
                point(HIP, Theme.VERMILION, shown);
            }
            case "ml" -> {
                frame("hip-vee", 0, 15, 48, 32, 1, line, shown);
                int color = Theme.alpha(line, shown);
                float wide = Math.max(26, gap);
                middle.fill(-wide - 12, -1, 12, 2, color);
                middle.fill(wide, -1, 12, 2, color);
            }
            case "fun" -> {
                float wide = Math.max(0.22f, gap / 58) * (spec.id().equals("fun_popper") ? POPPER_SIZE : 1);
                frame(spec.id().replace('_', '-'), 0, 0, 148, 148, wide, line, shown);
                point(HIP, dot(Theme.SIGNAL), shown);
            }
            default -> {
                hipArms("sight-hip-arm", 8, 16, gap + 8, shown);
                point(HIP, dot(Theme.SIGNAL), shown);
            }
        }
    }

    private void hipArms(String name, int w, int h, float gap, float shown) {
        for (int i = 0; i < 4; i++) {
            float dx = i == 1 ? -gap : i == 3 ? gap : 0;
            float dy = i == 0 ? -gap : i == 2 ? gap : 0;
            middle.spin(name, dx, dy, w, h, -90 * i, 1, Theme.alpha(line, shown));
        }
    }

    /** 장전하는 동안 조준선 둘레의 아치가 차오른다. */
    private void reload() {
        float done = (float) control.reloadProgress();
        point(HIP, Theme.PAPER, 0.8f);
        if (kind().equals("ml")) {
            // 화약을 붓고, 이어서 탄을 다진다.
            charge(0, -28, 0.6f, Math.min(1, done / 0.6f), Math.clamp((done - 0.6f) / 0.4f, 0, 1), 1);
        } else {
            arches(0, 0, 84, 0.62f, done, Theme.SIGNAL, 1);
        }
    }
}
