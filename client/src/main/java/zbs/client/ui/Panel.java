package zbs.client.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import zbs.client.Sounds;

/** 마우스로 누르는 화면의 바탕. 게임은 멈추지 않는다. */
abstract class Panel extends Screen {

    private record Button(int x, int y, int width, int height, Runnable action) {
        boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    private final List<Button> buttons = new ArrayList<>();
    private int mouseX;
    private int mouseY;

    Panel(String title) {
        super(Component.literal(title));
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g) {
        buttons.clear();
        mouseX = (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        mouseY = (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        draw(g);
    }

    /** 버튼은 그리면서 함께 놓는다. */
    abstract void draw(GuiGraphicsExtractor g);

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, 0xA6101013);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    boolean hovered(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    void hot(int x, int y, int w, int h, Runnable action) {
        buttons.add(new Button(x, y, w, h, action));
    }

    /** 모서리를 깎은 버튼. chosen이면 노랗게 채운다. */
    void button(Sheet sheet, String label, float x, float y, int w, int h, float size, boolean chosen,
                Runnable action) {
        int left = sheet.guiX(x);
        int top = sheet.guiY(y);
        int wide = sheet.guiSize(w);
        int tall = sheet.guiSize(h);
        boolean over = hovered(left, top, wide, tall);
        sheet.plate(x, y, w, h, chosen ? Theme.YELLOW : over ? Theme.SLATE : Theme.alpha(Theme.INK, 0.86f),
                chosen || over ? Theme.YELLOW : 0x70FFFFFF);
        sheet.write(PixelText.CARD, label, x + w / 2f, y + h / 2f - size * 0.37f, size, 0.5f,
                chosen ? Theme.INK : Theme.WHITE);
        hot(left, top, wide, tall, action);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Button button : List.copyOf(buttons)) {
            if (button.contains(event.x(), event.y())) {
                Sounds.click();
                button.action.run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
