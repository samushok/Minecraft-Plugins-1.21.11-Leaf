package dev.giddyk.visuals;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;

public final class GiddykVisualsScreen extends Screen {
    public GiddykVisualsScreen() {
        super(Component.literal("Giddyk Visuals"));
    }

    @Override
    protected void init() {
        int panelWidth = 390;
        int left = (this.width - panelWidth) / 2;
        int top = Math.max(18, (this.height - 266) / 2);
        int toggleX = left + 20;
        int styleX = left + 250;
        int y = top + 57;
        int row = 25;

        addToggle("Particles", () -> VisualFeatureSettings.particles,
                value -> VisualFeatureSettings.particles = value, toggleX, y);
        addStyle(() -> VisualFeatureSettings.particlesStyle,
                value -> VisualFeatureSettings.particlesStyle = value, styleX, y, "Neon diamonds / Crit shards / Enchanted stars / Electric / Firework / Soul flame / Sparkles / Notes / Heavy impact");

        addToggle("Trails", () -> VisualFeatureSettings.trails,
                value -> VisualFeatureSettings.trails = value, toggleX, y + row);
        addStyle(() -> VisualFeatureSettings.trailsStyle,
                value -> VisualFeatureSettings.trailsStyle = value, styleX, y + row, "ORANGE / AQUA / BLUE");

        addToggle("Ambience", () -> VisualFeatureSettings.ambience,
                value -> VisualFeatureSettings.ambience = value, toggleX, y + row * 2);
        addStyle(() -> VisualFeatureSettings.ambienceStyle,
                value -> VisualFeatureSettings.ambienceStyle = value, styleX, y + row * 2, "RED / PINK / LIME");

        addToggle("Jump Circles", () -> VisualFeatureSettings.jumpCircles,
                value -> VisualFeatureSettings.jumpCircles = value, toggleX, y + row * 3);
        addStyle(() -> VisualFeatureSettings.jumpCirclesStyle,
                value -> VisualFeatureSettings.jumpCirclesStyle = value, styleX, y + row * 3, "BLUE / CYAN / VIOLET");

        addToggle("Chin Hat", () -> VisualFeatureSettings.chinHat,
                value -> VisualFeatureSettings.chinHat = value, toggleX, y + row * 4);
        addStyle(() -> VisualFeatureSettings.chinHatStyle,
                value -> VisualFeatureSettings.chinHatStyle = value, styleX, y + row * 4, "UMBRELLA / CAP / LIGHT");

        addToggle("Cape", () -> VisualFeatureSettings.cape,
                value -> VisualFeatureSettings.cape = value, toggleX, y + row * 5);

        addToggle("Targeting Highlight", () -> VisualFeatureSettings.targeting,
                value -> VisualFeatureSettings.targeting = value, toggleX, y + row * 6);
        addStyle(() -> VisualFeatureSettings.targetingStyle,
                value -> VisualFeatureSettings.targetingStyle = value, styleX, y + row * 6, "CYAN / PINK / BLUE");

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + 20, y + row * 7 + 5, panelWidth - 40, 20).build());
    }

    private void addToggle(String label, BooleanSupplier getter, Consumer<Boolean> setter, int x, int y) {
        addRenderableWidget(Button.builder(toggleLabel(label, getter.getAsBoolean()), button -> {
            boolean enabled = !getter.getAsBoolean();
            setter.accept(enabled);
            VisualFeatureSettings.save();
            button.setMessage(toggleLabel(label, enabled));
            GiddykVisualsClient.notifyToggle(label, enabled);
        }).bounds(x, y, 210, 20).build());
    }

    private void addStyle(IntSupplier getter, IntConsumer setter, int x, int y, String variants) {
        addRenderableWidget(Button.builder(styleLabel(getter.getAsInt()), button -> {
            int next = (getter.getAsInt() + 1) % 3;
            setter.accept(next);
            VisualFeatureSettings.save();
            button.setMessage(styleLabel(next));
        }).bounds(x, y, 120, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(variants)))
                .build());
    }

    private static Component styleLabel(int style) {
        return Component.literal("Style " + (style + 1) + "  ›");
    }

    private static Component toggleLabel(String label, boolean enabled) {
        return Component.literal(label + ": " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0xD9080C16);
        int panelWidth = 390, panelHeight = 266;
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - panelHeight) / 2;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0182030);
        graphics.fill(left, top, left + panelWidth, top + 3, 0xFF58DDF4);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, top + 15, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, "Original-style effects  •  Right Ctrl",
                this.width / 2, top + 33, 0xFF9FB6CA);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(null);
    }
}
