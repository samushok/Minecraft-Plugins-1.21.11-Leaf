package dev.giddyk.visuals;

import dev.giddyk.visuals.hud.*;
import dev.giddyk.visuals.perf.PerfOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Minecraft-facing adapter for the pure Java v4 HUD components. */
public final class HudV4Renderer {
    public static final HudPositions HUD_POS = new HudPositions();
    public static final HudEditorModel HUD_MODEL = new HudEditorModel(HUD_POS);
    private static final EffectTracker EFFECT_TRACKER = new EffectTracker();
    private static final NeonTargetPanel TARGET_PANEL = new NeonTargetPanel();

    private HudV4Renderer() {}

    public static void render(GuiGraphics graphics, boolean editor) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null) return;
        ItemCanvas c = new ItemCanvas(graphics, mc.font);
        int sw = c.guiWidth(), sh = c.guiHeight();
        long now = System.nanoTime();
        int fps = mc.getFps();
        int ping = -1;
        if (mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(me.getUUID());
            if (info != null && info.getLatency() >= 0) ping = info.getLatency();
        }

        List<GlassEffectsPanel.Row> effects = editor ? sampleEffects() : currentEffects(me);
        List<GlassArmorPanel.Row> armor = editor ? sampleArmor() : currentArmor(me);
        NeonTargetPanel.Info target = editor ? sampleTarget() : currentTarget(me);
        String fpsText = fps + " FPS", pingText = (ping < 0 ? "--" : ping) + " ms";
        int textWidth = mc.font.width("GIDDYK") + mc.font.width(" · ") + mc.font.width(fpsText)
                + mc.font.width(" · ") + mc.font.width(pingText);
        HudBox wb = new HudBox(textWidth + 24, 21);
        HudBox eb = GlassEffectsPanel.measure(c, effects);
        HudBox ab = GlassArmorPanel.measure(c, armor);
        HudBox tb = target == null ? new HudBox(0, 0) : targetBox(c, target);
        boolean hotbar = VisualFeatureSettings.enabled("Inventory Hotbar Row");
        HudBox ib = InventoryPanel.measure(hotbar);

        HUD_MODEL.setScreen(sw, sh);
        HUD_MODEL.setSize(HudElement.WATERMARK, wb.w, wb.h);
        HUD_MODEL.setSize(HudElement.EFFECTS, eb.w, eb.h);
        HUD_MODEL.setSize(HudElement.ARMOR, ab.w, ab.h);
        HUD_MODEL.setSize(HudElement.TARGET, tb.w, tb.h);
        HUD_MODEL.setSize(HudElement.INVENTORY, ib.w, ib.h);

        if (editor || VisualFeatureSettings.watermark) {
            int[] p = HUD_POS.toPixels(HudElement.WATERMARK, wb.w, wb.h, sw, sh);
            int cx = p[0] + wb.w / 2;
            if (VisualFeatureSettings.enabled("Watermark Background")) {
                int left = p[0] - 7, top = p[1] - 3;
                graphics.fill(left - 1, top - 1, left + wb.w + 8, top + 27, 0x805B21A8);
                graphics.fill(left, top, left + wb.w + 7, top + 26, 0xB30D0918);
                graphics.fill(left + 3, top, left + wb.w + 4, top + 1, 0xA8555ACF);
            }
            NeonWatermark.render(c, fps, ping, now, cx, p[1]);
        }
        if (eb.w > 0 && (editor || VisualFeatureSettings.enabled("Effects HUD"))) {
            int[] p = HUD_POS.toPixels(HudElement.EFFECTS, eb.w, eb.h, sw, sh);
            GlassEffectsPanel.render(c, effects, p[0], p[1], now, 1f);
        }
        if (ab.w > 0 && (editor || VisualFeatureSettings.enabled("Armor HUD"))) {
            int[] p = HUD_POS.toPixels(HudElement.ARMOR, ab.w, ab.h, sw, sh);
            GlassArmorPanel.render(c, armor, p[0], p[1], now, 1f);
        }
        if (editor || (VisualFeatureSettings.enabled("Inventory HUD") && mc.screen == null)) {
            int[] p = HUD_POS.toPixels(HudElement.INVENTORY, ib.w, ib.h, sw, sh);
            InventoryPanel.render(c, occupiedSlots(me), hotbar, p[0], p[1], now, 1f);
        }
        if (target != null && (editor || VisualFeatureSettings.targeting)) {
            int[] p = HUD_POS.toPixels(HudElement.TARGET, tb.w, tb.h, sw, sh);
            TARGET_PANEL.render(c, target, p[0] + tb.w / 2, p[1], now, 1f);
        } else TARGET_PANEL.reset();

        if (VisualFeatureSettings.enabled("Perf Debug")) PerfOverlay.render(c, GiddykVisualsClient.PERF_STATS, GiddykVisualsClient.PERF_GOV, 4, 4);
        if (editor) HudEditorOverlay.render(c, HUD_MODEL);
    }

    private static HudBox targetBox(HudCanvas c, NeonTargetPanel.Info t) {
        String name=t.name.toUpperCase(java.util.Locale.ROOT);
        String hp=Integer.toString(Math.round(Math.max(0f,t.health)));
        String absorption=Math.round(t.absorption)>0?"+"+Math.round(t.absorption):"";
        int hpW=c.textWidth(hp)+c.textWidth(absorption)+c.textWidth(" HP");
        return new HudBox(Math.max(130,Math.min(200,c.textWidth(name)+hpW+20)),28);
    }

    private static List<GlassEffectsPanel.Row> currentEffects(LocalPlayer p) {
        List<GlassEffectsPanel.Row> rows=new ArrayList<>();
        EFFECT_TRACKER.beginFrame();
        for (MobEffectInstance e:p.getActiveEffects()) {
            String id=e.getEffect().value().getDescriptionId();
            int left=e.isInfiniteDuration()?-1:e.getDuration();
            int max=EFFECT_TRACKER.update(id+"#"+e.getAmplifier(),left);
            String name=e.getEffect().value().getDisplayName().getString();
            if(e.getAmplifier()>0)name+=" "+roman(e.getAmplifier()+1);
            rows.add(new GlassEffectsPanel.Row(name,NeonMath.effectColor(id),left,max));
        }
        EFFECT_TRACKER.endFrame();
        rows.sort(Comparator.comparing(r->r.name));
        return rows;
    }

    private static List<GlassArmorPanel.Row> currentArmor(LocalPlayer p) {
        EquipmentSlot[] slots={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
        List<GlassArmorPanel.Row> rows=new ArrayList<>();
        for(int i=0;i<4;i++){
            ItemStack stack=p.getItemBySlot(slots[i]);
            if(stack.isEmpty()) continue;
            rows.add(new GlassArmorPanel.Row(i,
                    GlassArmorPanel.percent(stack.getMaxDamage(),stack.getDamageValue()),
                    !stack.isDamageableItem()));
        }
        return rows;
    }

    private static boolean[] occupiedSlots(LocalPlayer p) {
        boolean[] occupied=new boolean[36];
        for(int i=0;i<36;i++)occupied[i]=!p.getInventory().getItem(i).isEmpty();
        return occupied;
    }

    private static NeonTargetPanel.Info currentTarget(LocalPlayer me) {
        Entity entity=GiddykVisualsClient.currentHudTarget();
        if(!(entity instanceof LivingEntity le) || (le instanceof net.minecraft.world.entity.player.Player player && player.isInvisible()))return null;
        NeonTargetPanel.Info info=new NeonTargetPanel.Info();
        info.id=le.getId();info.name=le.getDisplayName().getString();info.health=le.getHealth();info.maxHealth=le.getMaxHealth();
        info.absorption=le.getAbsorptionAmount();info.armor=le.getArmorValue();info.distance=me.distanceTo(le);
        info.showDistance=VisualFeatureSettings.targetEspShowDistance;
        return info;
    }

    private static String roman(int n){String[] r={"","I","II","III","IV","V","VI","VII","VIII","IX","X"};return n<r.length?r[n]:String.valueOf(n);}
    private static List<GlassEffectsPanel.Row> sampleEffects(){return List.of(
        new GlassEffectsPanel.Row("Speed II",NeonMath.EFFECT_COLORS[0],1840,2400),
        new GlassEffectsPanel.Row("Strength",NeonMath.EFFECT_COLORS[1],960,1800),
        new GlassEffectsPanel.Row("Regeneration",NeonMath.EFFECT_COLORS[2],500,1200),
        new GlassEffectsPanel.Row("Fire Resistance",NeonMath.EFFECT_COLORS[3],240,1200));}
    private static List<GlassArmorPanel.Row> sampleArmor(){return List.of(
        new GlassArmorPanel.Row(0,86,false),new GlassArmorPanel.Row(1,64,false),
        new GlassArmorPanel.Row(2,41,false),new GlassArmorPanel.Row(3,17,false));}
    private static NeonTargetPanel.Info sampleTarget(){NeonTargetPanel.Info i=new NeonTargetPanel.Info();
        i.id=7;i.name="Target";i.health=16f;i.maxHealth=20f;i.armor=12;i.distance=3.4f;i.showDistance=true;return i;}

    private static final class ItemCanvas implements HudItemCanvas {
        private final GuiGraphics g; private final Font font;
        ItemCanvas(GuiGraphics g,Font font){this.g=g;this.font=font;}
        public void fill(int x1,int y1,int x2,int y2,int color){g.fill(x1,y1,x2,y2,color);}
        public void text(String s,int x,int y,int color,boolean shadow){g.drawString(font,s,x,y,color,shadow);}
        public int textWidth(String s){return font.width(s);}
        public int guiWidth(){return g.guiWidth();}
        public int guiHeight(){return g.guiHeight();}
        public void item(int slot,int x,int y){LocalPlayer p=Minecraft.getInstance().player;if(p==null)return;
            ItemStack stack=p.getInventory().getItem(slot);if(stack.isEmpty())return;
            g.renderItem(stack,x,y);g.renderItemDecorations(font,stack,x,y);}
        public void armorItem(int armorSlot,int x,int y){LocalPlayer p=Minecraft.getInstance().player;if(p==null)return;
            EquipmentSlot slot=switch(armorSlot){case 0->EquipmentSlot.HEAD;case 1->EquipmentSlot.CHEST;case 2->EquipmentSlot.LEGS;default->EquipmentSlot.FEET;};
            ItemStack stack=p.getItemBySlot(slot);if(stack.isEmpty())return;
            g.renderItem(stack,x,y);g.renderItemDecorations(font,stack,x,y);}
    }
}
