package dev.giddyk.visuals.hud;

/** Colour and animation helpers shared by the HUD pieces. Pure Java, no Minecraft classes. */
public final class NeonMath {
    private NeonMath() {}
    public static final int[] NEON = {0xFF6366F1, 0xFFA855F7, 0xFFF0ABFC, 0xFFA855F7, 0xFF6366F1};
    public static int lerpColor(int a, int b, float t) {
        int ar=(a>>16)&255, ag=(a>>8)&255, ab=a&255, br=(b>>16)&255, bg=(b>>8)&255, bb=b&255;
        int r=(int)(ar+(br-ar)*t), g=(int)(ag+(bg-ag)*t), bl=(int)(ab+(bb-ab)*t);
        return 0xFF000000|(r<<16)|(g<<8)|bl;
    }
    public static int neon(float u) { float p=u*(NEON.length-1); int i=Math.min((int)p,NEON.length-2); return lerpColor(NEON[i],NEON[i+1],p-i); }
    public static float phase(long nanos) { return (nanos%2_500_000_000L)/2.5e9f; }
    public static int mulAlpha(int argb,float k) { int a=(int)(((argb>>>24)&255)*Math.max(0f,Math.min(1f,k))); return (a<<24)|(argb&0xFFFFFF); }
    public static final int[] EFFECT_COLORS={0xFFA855F7,0xFF6366F1,0xFFF0ABFC,0xFF8B5CF6};
    public static int effectColor(String key){int h=key==null?0:key.hashCode();return EFFECT_COLORS[Math.floorMod(h,EFFECT_COLORS.length)];}
    public static String formatTicks(int ticks){if(ticks<0)return "--";int s=(ticks+19)/20;if(s>=3600){int h=s/3600,m=(s%3600)/60;return h+":"+(m<10?"0":"")+m;}int m=s/60,ss=s%60;return m+":"+(ss<10?"0":"")+ss;}
}
