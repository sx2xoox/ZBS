package zbs.client.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import zbs.client.Sounds;
import zbs.client.ui.Theme.Face;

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
        g.fill(0, 0, width, height, 0x99101210);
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

    void button(GuiGraphicsExtractor g, String label, int x, int y, int w, int h, boolean chosen, Runnable action) {
        boolean over = hovered(x, y, w, h);
        g.fill(x, y, x + w, y + h, chosen ? Theme.ORANGE : over ? Theme.OLIVE : Theme.IRON_LIGHT);
        Theme.centered(g, Face.UI, label, x + w / 2, y + (h - 7) / 2, chosen ? Theme.IRON : Theme.PAPER);
        hot(x, y, w, h, action);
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
