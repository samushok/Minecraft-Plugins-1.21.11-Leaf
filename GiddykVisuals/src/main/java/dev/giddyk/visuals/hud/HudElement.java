package dev.giddyk.visuals.hud;
/** Movable HUD elements; positions are fractions of GUI size. */
public enum HudElement {
 WATERMARK(.5f,.02f,true,"WATERMARK"),
 EFFECTS(.01f,.22f,false,"EFFECTS"),
 ARMOR(.01f,.60f,false,"ARMOR"),
 INVENTORY(.58f,.20f,false,"INVENTORY"),
 TARGET(.5f,.725f,true,"TARGET");
 public final float defFx,defFy; public final boolean centered; public final String label;
 HudElement(float x,float y,boolean centered,String label){this.defFx=x;this.defFy=y;this.centered=centered;this.label=label;}
}
