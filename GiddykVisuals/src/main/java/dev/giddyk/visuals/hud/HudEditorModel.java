package dev.giddyk.visuals.hud;
/** Pure drag logic for the HUD editor. */
public final class HudEditorModel {
 private final HudPositions pos;private int screenW=1,screenH=1;private final int[]bw=new int[HudElement.values().length],bh=new int[HudElement.values().length];
 private HudElement dragging;private int grabDx,grabDy;private boolean snappedCenter;
 public HudEditorModel(HudPositions p){pos=p;}public void setScreen(int w,int h){screenW=Math.max(1,w);screenH=Math.max(1,h);}
 public void setSize(HudElement e,int w,int h){bw[e.ordinal()]=w;bh[e.ordinal()]=h;}public int width(HudElement e){return bw[e.ordinal()];}public int height(HudElement e){return bh[e.ordinal()];}
 public int x(HudElement e){return pos.toPixels(e,bw[e.ordinal()],bh[e.ordinal()],screenW,screenH)[0];}public int y(HudElement e){return pos.toPixels(e,bw[e.ordinal()],bh[e.ordinal()],screenW,screenH)[1];}
 public HudElement dragging(){return dragging;}public boolean snappedCenter(){return snappedCenter;}
 public HudElement hit(int mx,int my){HudElement[]a=HudElement.values();for(int i=a.length-1;i>=0;i--){HudElement e=a[i];if(bw[i]<=0)continue;int x=x(e),y=y(e);if(mx>=x-2&&mx<x+bw[i]+2&&my>=y-2&&my<y+bh[i]+2)return e;}return null;}
 public boolean press(int mx,int my){HudElement e=hit(mx,my);if(e==null)return false;dragging=e;grabDx=mx-x(e);grabDy=my-y(e);return true;}
 public void drag(int mx,int my){if(dragging==null)return;int i=dragging.ordinal(),nx=mx-grabDx,ny=my-grabDy;snappedCenter=false;
  if(dragging.centered&&Math.abs(nx+bw[i]/2-screenW/2)<=3){nx=screenW/2-bw[i]/2;snappedCenter=true;}
  nx=Math.max(0,Math.min(Math.max(0,screenW-bw[i]),nx));ny=Math.max(0,Math.min(Math.max(0,screenH-bh[i]),ny));pos.setFromPixels(dragging,nx,ny,bw[i],bh[i],screenW,screenH);}
 public void release(){dragging=null;snappedCenter=false;}
 public void nudge(HudElement e,int dx,int dy){int i=e.ordinal(),nx=Math.max(0,Math.min(Math.max(0,screenW-bw[i]),x(e)+dx)),ny=Math.max(0,Math.min(Math.max(0,screenH-bh[i]),y(e)+dy));pos.setFromPixels(e,nx,ny,bw[i],bh[i],screenW,screenH);}
 public void reset(HudElement e){pos.reset(e);}
}
