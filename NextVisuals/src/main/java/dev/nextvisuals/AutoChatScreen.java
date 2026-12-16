package dev.nextvisuals;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Configuration screen for the optional rotating auto-chat feature. */
public final class AutoChatScreen extends Screen {
    private final Screen parent;
    private final EditBox[] messages = new EditBox[5];
    private EditBox minSeconds, maxSeconds;
    private Button toggleButton;

    public AutoChatScreen(Screen parent) {
        super(Component.literal("NextVisuals Auto Chat"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = Math.max(12, (width - 330) / 2);
        int top = Math.max(12, (height - 230) / 2);
        int fieldWidth = Math.min(330, width - 24);
        toggleButton = addRenderableWidget(Button.builder(
                Component.literal("Auto Chat: " + (VisualFeatureSettings.autoChatEnabled ? "ON" : "OFF")),
                b -> {
                    VisualFeatureSettings.autoChatEnabled = !VisualFeatureSettings.autoChatEnabled;
                    b.setMessage(Component.literal("Auto Chat: " + (VisualFeatureSettings.autoChatEnabled ? "ON" : "OFF")));
                    VisualFeatureSettings.save();
                }).bounds(left, top + 20, fieldWidth, 20).build());
        minSeconds = addRenderableWidget(new EditBox(font, left + 88, top + 48, 62, 18, Component.literal("Min")));
        maxSeconds = addRenderableWidget(new EditBox(font, left + 225, top + 48, 62, 18, Component.literal("Max")));
        minSeconds.setMaxLength(3);
        maxSeconds.setMaxLength(3);
        minSeconds.setValue(Integer.toString(VisualFeatureSettings.autoChatMinSeconds));
        maxSeconds.setValue(Integer.toString(VisualFeatureSettings.autoChatMaxSeconds));
        for (int i = 0; i < messages.length; i++) {
            messages[i] = addRenderableWidget(new EditBox(font, left, top + 91 + i * 22, fieldWidth, 18,
                    Component.literal("Message " + (i + 1))));
            messages[i].setMaxLength(256);
            messages[i].setValue(VisualFeatureSettings.autoChatMessages[i]);
        }
        addRenderableWidget(Button.builder(Component.literal("SAVE"), b -> saveAndClose())
                .bounds(left, top + 205, fieldWidth, 20).build());
        if (messages.length > 0) messages[0].setFocused(true);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xE6050410);
        int left = Math.max(12, (width - 330) / 2);
        int top = Math.max(12, (height - 230) / 2);
        graphics.drawCenteredString(font, "N E X T  V I S U A L S  /  AUTO CHAT", width / 2, top, 0xFFF0ABFC);
        graphics.drawString(font, "Interval (seconds)", left, top + 53, 0xFFDCC7FF, false);
        graphics.drawString(font, "to", left + 190, top + 53, 0xFFBDA4FF, false);
        graphics.drawString(font, "Up to 5 messages. Lines rotate in order; /command sends a command.", left, top + 75, 0xFF9D8BC8, false);
        super.render(graphics, mouseX, mouseY, delta);
    }

    private void saveAndClose() {
        try {
            int min = Integer.parseInt(minSeconds.getValue().trim());
            int max = Integer.parseInt(maxSeconds.getValue().trim());
            VisualFeatureSettings.autoChatMinSeconds = Math.max(10, Math.min(300, min));
            VisualFeatureSettings.autoChatMaxSeconds = Math.max(VisualFeatureSettings.autoChatMinSeconds,
                    Math.min(300, max));
        } catch (NumberFormatException ignored) {
            VisualFeatureSettings.autoChatMinSeconds = 30;
            VisualFeatureSettings.autoChatMaxSeconds = 40;
        }
        for (int i = 0; i < messages.length; i++) {
            VisualFeatureSettings.autoChatMessages[i] = messages[i].getValue().trim();
        }
        VisualFeatureSettings.save();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            saveAndClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { saveAndClose(); }
    @Override
    public boolean isPauseScreen() { return false; }
}