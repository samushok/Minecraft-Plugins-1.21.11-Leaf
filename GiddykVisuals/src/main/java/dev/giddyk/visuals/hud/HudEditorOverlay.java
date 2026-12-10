package dev.giddyk.visuals.hud;
/** Editor outlines, labels, centre guide and hint. */
public final class HudEditorOverlay {
 private HudEditorOverlay(){}
 public static void render(HudCanvas c,HudEditorModel m){int sw=c.guiWidth(),sh=c.guiHeight();for(HudElement e:HudElement.values()){int w=m.width(e),h=m.height(e);if(w<=0)continue;int x=m.x(e),y=m.y(e);boolean active=m.dragging()==e;
  HudDraw.dashRect(c,x-2,y-2,w+4,h+4,active?0xFFF0ABFC:0xCCD8B4FE);int tw=c.textWidth(e.label),ly=y>=14?y-12:y+h+4;c.fill(x-3,ly-1,x-3+tw+4,ly+9,0xD914092C);c.text(e.label,x-1,ly,0xFFE9D5FF,true);}
  if(m.snappedCenter())c.fill(sw/2,0,sw/2+1,sh,0x66F0ABFC);String hint="Drag to move   Arrows nudge   R reset   Esc save";int hw=c.textWidth(hint);c.fill(sw/2-hw/2-4,sh-15,sw/2+hw/2+4,sh-3,0xD914092C);c.text(hint,sw/2-hw/2,sh-13,0xFFC4B5FD,false);}
}
