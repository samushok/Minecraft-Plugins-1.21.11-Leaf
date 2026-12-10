package dev.giddyk.visuals;

import dev.giddyk.visuals.hud.HudEditorModel;
import dev.giddyk.visuals.hud.HudElement;
import dev.giddyk.visuals.hud.HudEditorOverlay;
import dev.giddyk.visuals.hud.GuiGraphicsCanvas;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Drag-and-drop editor for watermark, effects, armor, inventory and target HUD panels. */
public final class HudEditorScreen extends Screen {
    private final Screen parent;
    private HudElement selected;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD Position Editor"));
        this.parent = parent;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xB9081018);
        HudV4Renderer.render(graphics, true);
        HudEditorOverlay.render(new GuiGraphicsCanvas(graphics, font), HudV4Renderer.HUD_MODEL);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0) return false;
        HudEditorModel model = HudV4Renderer.HUD_MODEL;
        if (model.press((int) event.x(), (int) event.y())) {
            selected = model.dragging();
            return true;
        }
        selected = null;
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() != 0 || HudV4Renderer.HUD_MODEL.dragging() == null)
            return super.mouseDragged(event, dragX, dragY);
        HudV4Renderer.HUD_MODEL.drag((int) event.x(), (int) event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) HudV4Renderer.HUD_MODEL.release();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        HudEditorModel model = HudV4Renderer.HUD_MODEL;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            if (selected == null) HudV4Renderer.HUD_POS.resetAll();
            else model.reset(selected);
            return true;
        }
        if (selected != null) {
            int step = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
            if (key == GLFW.GLFW_KEY_LEFT) model.nudge(selected, -step, 0);
            else if (key == GLFW.GLFW_KEY_RIGHT) model.nudge(selected, step, 0);
            else if (key == GLFW.GLFW_KEY_UP) model.nudge(selected, 0, -step);
            else if (key == GLFW.GLFW_KEY_DOWN) model.nudge(selected, 0, step);
            else return super.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        VisualFeatureSettings.save();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
