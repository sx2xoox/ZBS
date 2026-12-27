package zbs.client.ui;

import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import zbs.client.Sounds;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.net.ModMessage.HitKind;

/** 화면 전체에 겹치는 것. 섬광, 종이 조각, 가스, 피격, 조준경, 명중 표시. */
public final class Overlays {

    private static final Identifier VIGNETTE = Identifier.parse("zbs:textures/gui/vignette.png");
    private static final Identifier SCOPE = Identifier.parse("zbs:textures/gui/scope.png");
    private static final int[] PAPERS = {0xFFD97A2B, 0xFFE6E2D3, 0xFFC9A24A, 0xFF7E9AA6, 0xFF8FA468};
    private static final long HIT_MILLIS = 260;

    private long flashEnd;
    private long flashLength = 1;
    private long confettiStart;
    private long confettiEnd;
    private long hurtAt;
    private float hurt;
    private boolean gas;
    private long hitAt;
    private HitKind hitKind = HitKind.BODY;

    public void reset() {
        flashEnd = 0;
        confettiEnd = 0;
        gas = false;
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    public void start(ModMessage.Screen screen) {
        float strength = Math.clamp(screen.strength(), 0, 1);
        switch (screen.effect()) {
            case FLASH -> {
                flashLength = (long) (600 + 2600 * strength);
                flashEnd = Math.max(flashEnd, now() + flashLength);
                Sounds.play("minecraft:block.bell.resonate", strength, 2.0f);
            }
            case CONFETTI -> {
                confettiStart = now();
                confettiEnd = confettiStart + (long) (1200 + 1600 * strength);
                Sounds.play("minecraft:entity.firework_rocket.twinkle", 0.8f, 1.2f);
            }
            case GAS -> gas = strength > 0;
            case HURT -> {
                hurtAt = now();
                hurt = 0.35f + 0.65f * strength;
            }
            case SHAKE -> {
                // 시점은 GunControl이 흔든다.
            }
        }
    }

    public void hit(HitKind kind) {
        // 죽인 표시가 같은 순간의 몸통 명중에 덮이지 않게 한다.
        if (kind.ordinal() >= hitKind.ordinal() || now() - hitAt > 60) {
            hitKind = kind;
            hitAt = now();
        }
    }

    /** 다른 화면 요소보다 먼저 그린다. */
    void under(GuiGraphicsExtractor g, boolean scoped) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (scoped) {
            int x = (w - h) / 2;
            g.fill(0, 0, x, h, 0xFF000000);
            g.fill(x + h, 0, w, h, 0xFF000000);
            g.blit(GuiPipeline.TEXTURED, SCOPE, x, 0, 0, 0, h, h, 1024, 1024, 1024, 1024, -1);
        }
        if (gas) {
            g.fill(0, 0, w, h, 0x3A6B7340);
            edge(g, Theme.alpha(0xFF5C6638, 0.95f));
        }
        float pain = hurt * (1 - (now() - hurtAt) / 420f);
        if (pain > 0) {
            edge(g, Theme.alpha(0xFF7A1F12, pain));
        }
    }

    private static void edge(GuiGraphicsExtractor g, int color) {
        g.blit(GuiPipeline.TEXTURED, VIGNETTE, 0, 0, 0, 0, g.guiWidth(), g.guiHeight(), 256, 256, 256, 256, color);
    }

    /** 십자선 위의 X. */
    void hitMarker(GuiGraphicsExtractor g) {
        long age = now() - hitAt;
        if (hitAt == 0 || age > HIT_MILLIS) {
            return;
        }
        float fade = 1 - (float) age / HIT_MILLIS;
        int color = Theme.alpha(hitKind == HitKind.BODY ? Theme.WHITE : hitKind == HitKind.HEAD ? Theme.YELLOW
                : Theme.RED, fade);
        int inner = 3;
        int outer = hitKind == HitKind.KILL ? 10 : hitKind == HitKind.HEAD ? 8 : 7;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
        pose.rotate((float) Math.PI / 4);
        // 반 칸 두께의 가는 선.
        pose.scale(0.5f, 0.5f);
        int t = hitKind == HitKind.KILL ? 2 : 1;
        for (int i = 0; i < 4; i++) {
            g.fill(inner * 2, -t, outer * 2, t, color);
            pose.rotate((float) Math.PI / 2);
        }
        pose.popMatrix();
    }

    /** 화면을 가리는 것. 화면 표시를 꺼도 그린다. */
    public void over(GuiGraphicsExtractor g) {
        long now = now();
        if (now < confettiEnd) {
            confetti(g, now);
        }
        if (now < flashEnd) {
            float left = (float) (flashEnd - now) / flashLength;
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), Theme.alpha(0xFFFDFDF8, Math.min(1, left * 1.8f)));
        }
    }

    private void confetti(GuiGraphicsExtractor g, long now) {
        Random random = new Random(confettiStart);
        float age = (now - confettiStart) / 1000f;
        float fade = Math.min(1, (confettiEnd - now) / 500f);
        var pose = g.pose();
        for (int i = 0; i < 90; i++) {
            float x = random.nextFloat() * g.guiWidth();
            float y = (random.nextFloat() * 1.3f - 0.4f) * g.guiHeight() + age * (14 + random.nextFloat() * 34);
            float spin = random.nextFloat() * 6 + age * (random.nextFloat() * 4 - 2);
            int w = 7 + random.nextInt(17);
            int h = 5 + random.nextInt(11);
            pose.pushMatrix();
            pose.translate(x + (float) Math.sin(age * 2 + i) * 5, y);
            pose.rotate(spin);
            g.fill(-w / 2, -h / 2, w / 2, h / 2, Theme.alpha(PAPERS[i % PAPERS.length], fade));
            pose.popMatrix();
        }
    }
}
