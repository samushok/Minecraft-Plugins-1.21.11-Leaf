package dev.nextvisuals.hud;
public interface HudItemCanvas extends HudCanvas {
    void item(int invSlot, int x, int y);
    void armorItem(int armorSlot, int x, int y);
}
