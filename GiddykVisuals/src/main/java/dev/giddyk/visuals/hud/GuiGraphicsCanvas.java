package dev.giddyk.visuals.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The ONLY Minecraft-touching class of the HUD. Mojang names below.
 * If the project uses Yarn names: GuiGraphics = DrawContext, Font = TextRenderer,
 * g.fill(x1,y1,x2,y2,c) = context.fill(...), g.drawString(font,s,x,y,c,shadow) = context.drawText(textRenderer,s,x,y,c,shadow),
 * font.width(s) = textRenderer.getWidth(s), g.guiWidth() = context.getScaledWindowWidth(), g.guiHeight() = context.getScaledWindowHeight().
 * Adapt ONLY these five one-line methods. Do not touch NeonWatermark / NeonTargetPanel / NeonMath.
 */
public final class GuiGraphicsCanvas implements HudCanvas {
    private final GuiGraphics g;
    private final Font font;

    public GuiGraphicsCanvas(GuiGraphics g, Font font) {
        this.g = g;
        this.font = font;
    }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String s, int x, int y, int argb, boolean shadow) { g.drawString(font, s, x, y, argb, shadow); }
    @Override public int textWidth(String s) { return font.width(s); }
    @Override public int guiWidth() { return g.guiWidth(); }
    @Override public int guiHeight() { return g.guiHeight(); }
}
