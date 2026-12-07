package dev.giddyk.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import dev.giddyk.visuals.hud.GuiGraphicsCanvas;
import dev.giddyk.visuals.hud.HudCanvas;
import dev.giddyk.visuals.hud.NeonTargetPanel;
import dev.giddyk.visuals.hud.NeonWatermark;

/** Drag-and-drop editor for the two HUD panels only. */
public final class HudPositionScreen extends Screen {
    private enum Panel { NONE, WATERMARK, TARGET }
    private final Screen parent;
    private final NeonTargetPanel targetPreview = new NeonTargetPanel();
    private Panel dragging = Panel.NONE;
    private int dragOffsetX;
    private int dragOffsetY;

    public HudPositionScreen(Screen parent) {
        super(Component.literal("HUD Position Editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int buttonY = this.height - 30;
        addRenderableWidget(Button.builder(Component.literal("Reset positions"), b -> resetPositions())
                .bounds(this.width / 2 - 112, buttonY, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                .bounds(this.width / 2 + 4, buttonY, 108, 20).build());
    }

    private int watermarkX() {
        return VisualFeatureSettings.watermarkPositionX < 0 ? width / 2
                : clampX(VisualFeatureSettings.watermarkPositionX);
    }

    private int watermarkY() {
        return VisualFeatureSettings.watermarkPositionY < 0 ? 9
                : clampY(VisualFeatureSettings.watermarkPositionY);
    }

    private int targetX() {
        return VisualFeatureSettings.targetPanelPositionX < 0 ? width / 2
                : clampX(VisualFeatureSettings.targetPanelPositionX);
    }

    private int targetY() {
        return VisualFeatureSettings.targetPanelPositionY < 0 ? height - 74
                : clampY(VisualFeatureSettings.targetPanelPositionY);
    }

    private int clampX(int value) {
        return Math.max(0, Math.min(Math.max(0, width - 1), value));
    }

    private int clampY(int value) {
        return Math.max(0, Math.min(Math.max(0, height - 1), value));
    }

    private void resetPositions() {
        VisualFeatureSettings.watermarkPositionX = -1;
        VisualFeatureSettings.watermarkPositionY = -1;
        VisualFeatureSettings.targetPanelPositionX = -1;
        VisualFeatureSettings.targetPanelPositionY = -1;
        VisualFeatureSettings.save();
    }

    private int watermarkWidth() {
        String separator = " · ";
        int textWidth = font.width("GIDDYK") + font.width(separator)
                + font.width("144 FPS") + font.width(separator) + font.width("28 ms");
        return textWidth + 24 + 14;
    }

    private int watermarkTop() {
        return watermarkY() - 3;
    }

    private int watermarkBottom() {
        return watermarkY() + 25;
    }

    private int watermarkLeft() {
        return watermarkX() - watermarkWidth() / 2;
    }

    private int targetPanelWidth() {
        int hpWidth = font.width("20") + font.width("") + font.width(" HP");
        return Math.max(130, Math.min(200, font.width("TRAINING DUMMY") + hpWidth + 20));
    }

    private int targetLeft() {
        return targetX() - targetPanelWidth() / 2;
    }

    private int targetTop() {
        return targetY();
    }

    private int targetBottom() {
        return targetY() + 30;
    }

    private void outline(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top, left + 1, bottom, color);
        graphics.fill(right - 1, top, right, bottom, color);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xB9081018);
        graphics.fill(12, 12, width - 12, height - 42, 0x65121C28);
        graphics.drawCenteredString(font, "HUD POSITION EDITOR", width / 2, 18, 0xFFF5F3FF);
        graphics.drawCenteredString(font, "Drag a panel with LEFT MOUSE BUTTON • Positions save automatically",
                width / 2, 32, 0xFF9FC9D1);

        Minecraft client = Minecraft.getInstance();
        HudCanvas canvas = new GuiGraphicsCanvas(graphics, font);
        int wx = watermarkX(), wy = watermarkY();
        if (VisualFeatureSettings.enabled("Watermark Background")) {
            int left = wx - watermarkWidth() / 2;
            graphics.fill(left - 1, wy - 4, left + watermarkWidth() + 1, wy + 26, 0x805B21A8);
            graphics.fill(left, wy - 3, left + watermarkWidth(), wy + 25, 0xB30D0918);
            graphics.fill(left + 3, wy - 3, left + watermarkWidth() - 3, wy - 2, 0xA8555ACF);
        }
        NeonWatermark.render(canvas, 144, 28, System.nanoTime(), wx, wy);

        NeonTargetPanel.Info info = new NeonTargetPanel.Info();
        info.id = -9001;
        info.name = "Training Dummy";
        info.health = 15.0f;
        info.maxHealth = 20.0f;
        info.armor = 20;
        info.distance = 4.2f;
        info.showDistance = true;
        targetPreview.render(canvas, info, targetX(), targetY(), System.nanoTime(), 1.0f);

        if (dragging == Panel.WATERMARK) {
            outline(graphics, watermarkLeft() - 3, watermarkTop() - 2,
                    watermarkLeft() + watermarkWidth() + 3, watermarkBottom() + 2, 0xFF63E8DD);
        } else {
            outline(graphics, watermarkLeft() - 3, watermarkTop() - 2,
                    watermarkLeft() + watermarkWidth() + 3, watermarkBottom() + 2, 0xAA9C8BFF);
        }
        if (dragging == Panel.TARGET) {
            outline(graphics, targetLeft() - 3, targetTop() - 2,
                    targetLeft() + targetPanelWidth() + 3, targetBottom() + 2, 0xFF63E8DD);
        } else {
            outline(graphics, targetLeft() - 3, targetTop() - 2,
                    targetLeft() + targetPanelWidth() + 3, targetBottom() + 2, 0xAA9C8BFF);
        }

        graphics.drawCenteredString(font, "WATERMARK", watermarkX(), Math.max(0, watermarkTop() - 12), 0xFFBDA7FF);
        graphics.drawCenteredString(font, "TARGET PANEL", targetX(), Math.min(height - 52, targetBottom() + 5), 0xFFBDA7FF);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0) return false;

        int mouseX = (int) event.x();
        int mouseY = (int) event.y();
        if (mouseX >= watermarkLeft() - 3 && mouseX <= watermarkLeft() + watermarkWidth() + 3
                && mouseY >= watermarkTop() - 2 && mouseY <= watermarkBottom() + 2) {
            dragging = Panel.WATERMARK;
            dragOffsetX = mouseX - watermarkX();
            dragOffsetY = mouseY - watermarkY();
            return true;
        }
        if (mouseX >= targetLeft() - 3 && mouseX <= targetLeft() + targetPanelWidth() + 3
                && mouseY >= targetTop() - 2 && mouseY <= targetBottom() + 2) {
            dragging = Panel.TARGET;
            dragOffsetX = mouseX - targetX();
            dragOffsetY = mouseY - targetY();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging == Panel.NONE || button != 0) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        int x = clampX((int) Math.round(mouseX) - dragOffsetX);
        int y = clampY((int) Math.round(mouseY) - dragOffsetY);
        if (dragging == Panel.WATERMARK) {
            VisualFeatureSettings.watermarkPositionX = x;
            VisualFeatureSettings.watermarkPositionY = y;
        } else {
            VisualFeatureSettings.targetPanelPositionX = x;
            VisualFeatureSettings.targetPanelPositionY = y;
        }
        VisualFeatureSettings.save();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) dragging = Panel.NONE;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        VisualFeatureSettings.save();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }
}
