package dev.giddyk.visuals;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class GiddykVisualsScreen extends Screen {
    public GiddykVisualsScreen() {
        super(Component.literal("Giddyk Visuals"));
    }

    @Override
    protected void init() {
        int buttonWidth = 220;
        int buttonHeight = 20;
        int x = (this.width - buttonWidth) / 2;
        int firstY = Math.max(48, this.height / 2 - 82);
        int gap = 25;

        addToggle("Particles", () -> VisualFeatureSettings.particles,
                value -> VisualFeatureSettings.particles = value, x, firstY);
        addToggle("Trails", () -> VisualFeatureSettings.trails,
                value -> VisualFeatureSettings.trails = value, x, firstY + gap);
        addToggle("Ambience", () -> VisualFeatureSettings.ambience,
                value -> VisualFeatureSettings.ambience = value, x, firstY + gap * 2);
        addToggle("Jump Circles", () -> VisualFeatureSettings.jumpCircles,
                value -> VisualFeatureSettings.jumpCircles = value, x, firstY + gap * 3);
        addToggle("Chin Hat", () -> VisualFeatureSettings.chinHat,
                value -> VisualFeatureSettings.chinHat = value, x, firstY + gap * 4);
        addToggle("Cape Trail (Elytra)", () -> VisualFeatureSettings.capeTrail,
                value -> VisualFeatureSettings.capeTrail = value, x, firstY + gap * 5);
        addToggle("Targeting HUD", () -> VisualFeatureSettings.targeting,
                value -> VisualFeatureSettings.targeting = value, x, firstY + gap * 6);

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x, firstY + gap * 7 + 4, buttonWidth, buttonHeight)
                .build());
    }

    private void addToggle(String label, BooleanSupplier getter, Consumer<Boolean> setter, int x, int y) {
        Button button = Button.builder(toggleLabel(label, getter.getAsBoolean()), pressed -> {
                    boolean enabled = !getter.getAsBoolean();
                    setter.accept(enabled);
                    VisualFeatureSettings.save();
                    pressed.setMessage(toggleLabel(label, enabled));
                    GiddykVisualsClient.notifyToggle(label, enabled);
                })
                .bounds(x, y, 220, 20)
                .build();
        addRenderableWidget(button);
    }

    private static Component toggleLabel(String label, boolean enabled) {
        return Component.literal(label + ": " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0xD90A0F1B);
        int panelWidth = 270;
        int panelHeight = 310;
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - panelHeight) / 2;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xEE151D2D);
        graphics.fill(left, top, left + panelWidth, top + 2, 0xFF71D8FF);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, top + 14, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, "Right Ctrl  |  Client-side visual settings",
                this.width / 2, top + 31, 0xFF9AAAC2);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }
}
