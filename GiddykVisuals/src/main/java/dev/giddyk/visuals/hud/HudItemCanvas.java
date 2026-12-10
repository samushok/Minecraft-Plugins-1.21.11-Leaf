package dev.giddyk.visuals.hud;
/** HUD canvas that can also draw an inventory item. */
public interface HudItemCanvas extends HudCanvas {
 /** Draw inventory slot 0..35 at x,y with its count and durability decorations. */
 void item(int invSlot,int x,int y);
}
