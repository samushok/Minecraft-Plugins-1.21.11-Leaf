package dev.giddyk.visuals.hud;

/** The ONLY thing the HUD code needs from Minecraft. Implement it once (see mc-glue/GuiGraphicsCanvas.java). */
public interface HudCanvas {
    /** Fill the rectangle [x1,x2) x [y1,y2) in GUI pixels with an ARGB colour (alpha is honoured). */
    void fill(int x1, int y1, int x2, int y2, int argb);

    /** Draw text with its top-left corner at x,y. */
    void text(String s, int x, int y, int argb, boolean shadow);

    /** Width of the text in GUI pixels (the game font). */
    int textWidth(String s);

    int guiWidth();

    int guiHeight();
}
