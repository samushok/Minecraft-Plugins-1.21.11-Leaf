package dev.giddyk.visuals.hud;
/** Shared drawing helpers for glass panels and the editor. */
public final class HudDraw {
 private HudDraw(){}
 public static boolean blinkOn(long n){return(n/400_000_000L)%2==0;}
 public static void glowText(HudCanvas c,String s,int x,int y,int argb,float alpha){
  if(s.isEmpty())return;int glow=NeonMath.mulAlpha(0x40A855F7,alpha);int[][]o={{-1,0},{1,0},{0,-1},{0,1}};
  for(int[]p:o)c.text(s,x+p[0],y+p[1],glow,false);c.text(s,x,y,NeonMath.mulAlpha(argb,alpha),true);
 }
 private static int inset(int row,int h){int d=Math.min(row,h-1-row);return d==0?2:(d==1?1:0);}
 public static void glassCard(HudCanvas c,int x,int y,int w,int h,float alpha){
  c.fill(x-2,y-2,x+w+2,y+h+2,NeonMath.mulAlpha(0x0C8B5CF6,alpha));c.fill(x-1,y-1,x+w+1,y+h+1,NeonMath.mulAlpha(0x188B5CF6,alpha));
  int border=NeonMath.mulAlpha(0x6BA78BFA,alpha),bg=NeonMath.mulAlpha(0xBD14092C,alpha);
  for(int row=0;row<h;row++){int ins=inset(row,h),ox0=x+ins,ox1=x+w-ins,yy=y+row;if(row==0||row==h-1){c.fill(ox0,yy,ox1,yy+1,border);continue;}
   int ii=inset(row-1,h-2),ix0=x+1+ii,ix1=x+w-1-ii;if(ix0>ox0)c.fill(ox0,yy,ix0,yy+1,border);if(ox1>ix1)c.fill(ix1,yy,ox1,yy+1,border);c.fill(ix0,yy,ix1,yy+1,bg);}
 }
 public static void mask(HudCanvas c,int x,int y,String[]m,int argb){for(int r=0;r<m.length;r++){String row=m[r];int run=-1;for(int i=0;i<=row.length();i++){boolean on=i<row.length()&&row.charAt(i)=='#';if(on&&run<0)run=i;if(!on&&run>=0){c.fill(x+run,y+r,x+i,y+r+1,argb);run=-1;}}}}
 public static void diamond(HudCanvas c,int x,int y,int argb){int[]ws={1,3,5,7,5,3,1};for(int r=0;r<7;r++){int w=ws[r];c.fill(x+3-w/2,y+r,x+3-w/2+w,y+r+1,argb);}}
 public static void bar(HudCanvas c,int x,int y,int w,float frac,boolean low,long nanos,float alpha){
  c.fill(x,y,x+w,y+2,NeonMath.mulAlpha(0x33C4B5FD,alpha));int fw=Math.round(w*Math.max(0f,Math.min(1f,frac)));if(fw<=0)return;
  c.fill(x-1,y-1,x+fw+1,y+3,NeonMath.mulAlpha(0x20A855F7,alpha));if(low){c.fill(x,y,x+fw,y+2,NeonMath.mulAlpha(0xFFF0ABFC,alpha));return;}
  float ph=NeonMath.phase(nanos);for(int i=0;i<fw;i++){float u=(i/(float)Math.max(1,fw)+ph)%1f;c.fill(x+i,y,x+i+1,y+2,NeonMath.mulAlpha(NeonMath.neon(u),alpha));}
 }
 public static void dashRect(HudCanvas c,int x,int y,int w,int h,int argb){
  for(int i=0;i<w;i+=5){int e=Math.min(i+3,w);c.fill(x+i,y,x+e,y+1,argb);c.fill(x+i,y+h-1,x+e,y+h,argb);}
  for(int j=0;j<h;j+=5){int e=Math.min(j+3,h);c.fill(x,y+j,x+1,y+e,argb);c.fill(x+w-1,y+j,x+w,y+e,argb);}
 }
}
