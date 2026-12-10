package dev.giddyk.visuals.hud;
public enum HudElement {
 WATERMARK(.5f,.02f,true,"WATERMARK"),EFFECTS(.01f,.22f,false,"EFFECTS"),ARMOR(.01f,.60f,false,"ARMOR"),INVENTORY(.58f,.20f,false,"INVENTORY"),TARGET(.5f,.725f,true,"TARGET");
 public final float defFx,defFy;public final boolean centered;public final String label;
 HudElement(float x,float y,boolean c,String l){defFx=x;defFy=y;centered=c;label=l;}
}