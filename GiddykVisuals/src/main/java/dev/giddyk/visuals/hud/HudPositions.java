package dev.giddyk.visuals.hud;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
/** Position persistence and screen-coordinate conversion for HUD elements. */
public final class HudPositions {
 private final float[] fx=new float[HudElement.values().length],fy=new float[HudElement.values().length];
 public HudPositions(){resetAll();}
 public void resetAll(){for(HudElement e:HudElement.values())reset(e);}
 public void reset(HudElement e){fx[e.ordinal()]=e.defFx;fy[e.ordinal()]=e.defFy;}
 public int[] toPixels(HudElement e,int w,int h,int sw,int sh){
  float ax=fx[e.ordinal()]*sw,ay=fy[e.ordinal()]*sh;
  int x=Math.round(e.centered?ax-w/2f:ax),y=Math.round(ay);
  x=Math.max(0,Math.min(Math.max(0,sw-w),x)); y=Math.max(0,Math.min(Math.max(0,sh-h),y));
  return new int[]{x,y};
 }
 public void setFromPixels(HudElement e,int x,int y,int w,int h,int sw,int sh){
  float ax=e.centered?x+w/2f:x;
  fx[e.ordinal()]=Math.max(0f,Math.min(1f,ax/sw));fy[e.ordinal()]=Math.max(0f,Math.min(1f,y/(float)sh));
 }
 public static String key(HudElement e){String n=e.name().toLowerCase(Locale.ROOT);return "hud"+Character.toUpperCase(n.charAt(0))+n.substring(1);}
 public void save(BiConsumer<String,String> out){for(HudElement e:HudElement.values()){out.accept(key(e)+"X",String.format(Locale.ROOT,"%.4f",fx[e.ordinal()]));out.accept(key(e)+"Y",String.format(Locale.ROOT,"%.4f",fy[e.ordinal()]));}}
 public void load(Function<String,String> in){for(HudElement e:HudElement.values()){fx[e.ordinal()]=parse(in.apply(key(e)+"X"),e.defFx);fy[e.ordinal()]=parse(in.apply(key(e)+"Y"),e.defFy);}}
 private static float parse(String s,float d){if(s==null)return d;try{float v=Float.parseFloat(s.trim());return Float.isNaN(v)?d:Math.max(0f,Math.min(1f,v));}catch(NumberFormatException ex){return d;}}
}
