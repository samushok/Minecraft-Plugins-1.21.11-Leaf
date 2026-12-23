package dev.nextvisuals;

import dev.nextvisuals.perf.QualityGovernor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Custom compact neon settings menu. All switches write to the existing VisualFeatureSettings. */
public final class NextVisualsMenuScreen extends Screen {
    private enum Tab { COMBAT("БОЙ"), VISUAL("ВИЗУАЛ"), HUD("HUD"), OPTIMIZATION("OPT"), CAMERA("КАМЕРА"), LOADOUTS("LOADOUTS");
        final String label; Tab(String label) { this.label = label; }
    }
    private record Entry(String feature, String title, String subtitle, boolean special) {}
    private static final Entry[][] ENTRIES = {
        {
            new Entry("Target ESP", "Target ESP", "Подсветка и панель выбранной цели", false),
            new Entry("Entity ESP", "Entity ESP", "Отображение других сущностей", false),
            new Entry("Retarget On Hit", "Retarget On Hit", "Переключать цель на атакующего", false),
            new Entry("Hit Effects", "Hit Effects", "Частицы при попадании", false),
            new Entry("Hit Sound", "Hit Sound", "Звуковой отклик попадания", false),
            new Entry("Kill Effect", "Kill Effect", "Эффект после устранения цели", false),
            new Entry("Magic Circle", "Magic Circle", "Магический круг под игроками", false),
            new Entry("Orbs", "Orbs", "Парящие визуальные сферы", false),
            new Entry("Helix", "Helix", "Спиральный визуальный эффект", false)
        },
        {
            new Entry("China Hat", "China Hat", "Косметическая модель над игроком", false),
            new Entry("Custom Hand", "Custom Hand", "Изменённый вид руки", false),
            new Entry("Cape", "Cape", "Косметический плащ", false),
            new Entry("Fullbright", "Fullbright", "Повышенная яркость мира", false),
            new Entry("Jump Circles", "Jump Circles", "Круги при приземлении", false),
            new Entry("Trails", "Trails", "След за движением игрока", false),
            new Entry("Block Highlight", "Block Highlight", "Подсветка выбранного блока", false),
            new Entry("World Fog", "World Fog", "Настройка визуального тумана", false),
            new Entry("Screen Tint", "Screen Tint", "Цветовой эффект поверх экрана", false)
        },
        {
            new Entry("Watermark", "Neon Watermark", "Плашка NextVisuals с FPS и ping", false),
            new Entry("Watermark Background", "Watermark Background", "Фон неоновой плашки", false),
            new Entry("Effects HUD", "Effects HUD", "Таймеры эффектов зелий", false),
            new Entry("Armor HUD", "Armor HUD", "Прочность надетой брони", false),
            new Entry("Inventory HUD", "Inventory HUD", "Инвентарь на экране", false),
            new Entry("Inventory Hotbar Row", "Inventory Hotbar Row", "Дополнительная строка хотбара", false),
            new Entry("Edit HUD Positions", "Edit HUD Positions", "Перемещение HUD-элементов", true)
        },
        {
            new Entry("Auto Chat", "Auto Chat", "Настрой сообщения и интервал отправки", true),
            new Entry("Performance Mode", "Performance Mode", "AUTO / HIGH / MEDIUM / LOW / MINIMAL", true),
            new Entry("Target FPS", "Target FPS", "Цель FPS для адаптивного AUTO", true),
            new Entry("Particle Budget", "Particle Budget", "Максимум активных частиц: 20 / 40 / 60", true),
            new Entry("Reduce Hit Particles", "Reduce Hit Particles", "Уменьшает частицы попаданий вдвое", false),
            new Entry("Orbs", "Orbs", "Отключи сферы для меньшей нагрузки", false),
            new Entry("Helix", "Helix", "Отключи спираль для меньшей нагрузки", false),
            new Entry("Magic Circle", "Magic Circle", "Отключи круги для меньшей нагрузки", false),
            new Entry("Trails", "Trails", "Отключи следы для меньшей нагрузки", false),
            new Entry("Jump Circles", "Jump Circles", "Отключи круги прыжка для меньшей нагрузки", false),
            new Entry("Entity ESP", "Entity ESP", "ESP реже обновляется на низком качестве", false),
            new Entry("Perf Debug", "Performance Debug", "Показатели производительности", false),
            new Entry("Current Quality", "Current Quality", "Фактический уровень детализации", true)
        },
        {
            new Entry("FreeLook", "FreeLook", "Свободный обзор камеры", false),
            new Entry("FreeLook Smooth Return", "FreeLook Smooth Return", "Плавный возврат камеры", false)
        },
        {
            new Entry("Open Loadouts", "LOADOUTS", "Сохранить / сравнить / применить инвентарь", true)
        },
    };

    private final Screen parent;
    private Tab tab = Tab.COMBAT;
    private int scroll, hover = -1;
    private int panelX, panelY, panelW, panelH, contentX, contentW, listY, visibleRows;

    public NextVisualsMenuScreen(Screen parent) {
        super(Component.literal("NextVisuals"));
        this.parent = parent;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        layout();
        g.fill(0, 0, width, height, 0x99050210);
        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xAA8054E8);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20B0818);
        g.fill(panelX + 1, panelY + 1, panelX + 3, panelY + panelH - 1, 0xFFB66CFF);
        g.fill(panelX + 92, panelY + 7, panelX + 93, panelY + panelH - 7, 0xFF39275E);
        drawCentered(g, "N E X T", panelX + 46, panelY + 12, 0xFFF0ABFC);
        drawCentered(g, "V I S U A L S", panelX + 46, panelY + 24, 0xFFBDA4FF);
        g.fill(panelX + 18, panelY + 38, panelX + 74, panelY + 40, 0xFF8054E8);

        for (int i = 0; i < Tab.values().length; i++) {
            int y = panelY + 49 + i * 25;
            boolean active = tab.ordinal() == i;
            g.fill(panelX + 8, y, panelX + 85, y + 20, active ? 0xFF39205F : 0x402B1A49);
            if (active) {
                g.fill(panelX + 8, y, panelX + 11, y + 20, 0xFFE0A4FF);
                g.fill(panelX + 11, y, panelX + 85, y + 1, 0xFF9C6BFF);
            }
            drawCentered(g, Tab.values()[i].label, panelX + 46, y + 6, active ? 0xFFFFFFFF : 0xFFB5A4D7);
            int enabled = 0, total = 0;
            for (Entry e : ENTRIES[i]) if (!e.special) { total++; if (VisualFeatureSettings.enabled(e.feature)) enabled++; }
            g.drawString(font, enabled + "/" + total, panelX + 69, y + 6, active ? 0xFFDCC7FF : 0xFF76649E, false);
        }
        g.fill(panelX + 8, panelY + panelH - 27, panelX + 85, panelY + panelH - 11, 0xFF24163D);
        drawCentered(g, "ESC  CLOSE", panelX + 46, panelY + panelH - 22, 0xFFBCA9E5);
        g.drawString(font, tab.label, contentX + 9, panelY + 10, 0xFFF5F3FF, true);
        g.drawString(font, "NextVisuals  /  Settings", contentX + 9, panelY + 22, 0xFF9D8BC8, false);
        g.fill(contentX + 8, panelY + 36, contentX + contentW - 8, panelY + 37, 0xFF39275E);

        Entry[] entries = ENTRIES[tab.ordinal()];
        hover = -1;
        for (int i = 0; i < visibleRows && i + scroll < entries.length; i++) {
            int index = i + scroll, y = listY + i * 26;
            Entry e = entries[index];
            boolean over = mouseX >= contentX + 5 && mouseX < contentX + contentW - 5 && mouseY >= y && mouseY < y + 25;
            if (over) hover = index;
            if (over) g.fill(contentX + 5, y, contentX + contentW - 5, y + 25, 0x553F2870);
            g.drawString(font, e.title, contentX + 12, y + 4, e.special ? 0xFFE9D5FF : 0xFFF5F3FF, true);
            g.drawString(font, e.subtitle, contentX + 12, y + 15, 0xFF9D8BC8, false);
            if (e.special) drawSpecialValue(g, e, contentX + contentW - 48, y + 7);
            else drawToggle(g, contentX + contentW - 39, y + 7, VisualFeatureSettings.enabled(e.feature), over);
            if (i < visibleRows - 1) g.fill(contentX + 10, y + 25, contentX + contentW - 10, y + 26, 0x332E2158);
        }
        if (entries.length > visibleRows) drawCentered(g, (scroll + 1) + "-" + Math.min(entries.length, scroll + visibleRows) + " / " + entries.length,
                contentX + contentW / 2, panelY + panelH - 15, 0xFF8E7ABF);
        super.render(g, mouseX, mouseY, delta);
    }

    private void drawSpecialValue(GuiGraphics g, Entry e, int x, int y) {
        String value = e.feature.equals("Auto Chat") ? (VisualFeatureSettings.autoChatEnabled ? "ON" : "OFF")
                : e.feature.equals("Performance Mode")
                ? QualityGovernor.Preset.values()[Math.max(0, Math.min(4, VisualFeatureSettings.performancePreset))].name()
                : e.feature.equals("Target FPS") ? VisualFeatureSettings.performanceTargetFps + " FPS"
                : e.feature.equals("Particle Budget") ? VisualFeatureSettings.optimizationParticleBudget + " MAX"
                : e.feature.equals("Current Quality") ? NextVisualsClient.Q.level.name() : "OPEN";
        g.drawString(font, value, x - font.width(value) / 2 + 24, y, 0xFFDCC7FF, true);
    }

    private void drawToggle(GuiGraphics g, int x, int y, boolean on, boolean over) {
        g.fill(x, y, x + 28, y + 12, on ? (over ? 0xFFB56CFF : 0xFF8054E8) : 0xFF34284C);
        g.fill(x + 1, y + 1, x + 27, y + 11, on ? 0xFF6D43C5 : 0xFF211A31);
        int knob = on ? x + 17 : x + 3;
        g.fill(knob, y + 2, knob + 8, y + 10, on ? 0xFFF5DFFF : 0xFF8E83A8);
    }

    private void drawCentered(GuiGraphics g, String value, int centerX, int y, int color) {
        g.drawString(font, value, centerX - font.width(value) / 2, y, color, false);
    }

    private void layout() {
        panelW = Math.max(250, Math.min(370, width - 16));
        panelH = Math.max(150, Math.min(244, height - 16));
        panelX = (width - panelW) / 2; panelY = (height - panelH) / 2;
        contentX = panelX + 94; contentW = panelW - 98; listY = panelY + 42;
        visibleRows = Math.max(1, (panelH - 68) / 26);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, ENTRIES[tab.ordinal()].length - visibleRows)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        layout();
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0 && mx >= panelX + 8 && mx < panelX + 85) {
            for (int i = 0; i < Tab.values().length; i++) {
                int y = panelY + 49 + i * 25;
                if (my >= y && my < y + 20) { tab = Tab.values()[i]; scroll = 0; return true; }
            }
        }
        if (mx >= contentX + 5 && mx < contentX + contentW - 5 && my >= listY) {
            int row = (my - listY) / 26 + scroll;
            Entry[] entries = ENTRIES[tab.ordinal()];
            if (row >= 0 && row < entries.length && (my - listY) % 26 < 25) {
                Entry e = entries[row];
                if (e.special) {
                    if (e.feature.equals("Edit HUD Positions")) minecraft.setScreen(new HudEditorScreen(this));
                    else if (e.feature.equals("Open Loadouts")) { if (minecraft.player != null && minecraft.player.containerMenu == minecraft.player.inventoryMenu) minecraft.setScreen(new LoadoutScreen(this)); else if (minecraft.player != null) minecraft.player.displayClientMessage(Component.literal("Close the open container before using Loadouts"), true); }
                    else if (e.feature.equals("Auto Chat")) minecraft.setScreen(new AutoChatScreen(this));
                    else if (e.feature.equals("Performance Mode")) {
                        VisualFeatureSettings.performancePreset = (VisualFeatureSettings.performancePreset + 1) % QualityGovernor.Preset.values().length;
                        NextVisualsClient.PERF_GOV.setPreset(QualityGovernor.Preset.values()[VisualFeatureSettings.performancePreset]);
                        NextVisualsClient.Q = NextVisualsClient.PERF_GOV.quality();
                        dev.nextvisuals.hud.HudDraw.gradientStep = NextVisualsClient.Q.gradientStep;
                        VisualFeatureSettings.save();
                    } else if (e.feature.equals("Target FPS")) {
                        int[] rates = {60, 90, 120, 144}; int at = 0;
                        for (int i = 0; i < rates.length; i++) if (rates[i] == VisualFeatureSettings.performanceTargetFps) at = i;
                        VisualFeatureSettings.performanceTargetFps = rates[(at + 1) % rates.length];
                        NextVisualsClient.PERF_GOV.setTargetFps(VisualFeatureSettings.performanceTargetFps);
                        VisualFeatureSettings.save();
                    } else if (e.feature.equals("Particle Budget")) {
                        int[] budgets = {20, 40, 60}; int at = 0;
                        for (int i = 0; i < budgets.length; i++) if (budgets[i] == VisualFeatureSettings.optimizationParticleBudget) at = i;
                        VisualFeatureSettings.optimizationParticleBudget = budgets[(at + 1) % budgets.length];
                        VisualFeatureSettings.save();
                    }
                    return true;
                }
                if (event.button() == 1) {
                    Screen settings = NextVisualsScreen.createSettingsScreen(this, e.feature);
                    if (settings != null) minecraft.setScreen(settings);
                    else { int style = VisualFeatureSettings.cycleStyle(e.feature); if (style >= 0) VisualFeatureSettings.save(); }
                    return true;
                }
                boolean value = !VisualFeatureSettings.enabled(e.feature);
                VisualFeatureSettings.setEnabled(e.feature, value);
                VisualFeatureSettings.save();
                NextVisualsClient.notifyToggle(e.feature, value);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= contentX && mouseX < contentX + contentW) { scroll += scrollY > 0 ? -1 : 1; layout(); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_TAB) { tab = Tab.values()[(tab.ordinal() + 1) % Tab.values().length]; scroll = 0; return true; }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (event.key() == GLFW.GLFW_KEY_DOWN) { scroll++; layout(); return true; }
        if (event.key() == GLFW.GLFW_KEY_UP) { scroll--; layout(); return true; }
        return super.keyPressed(event);
    }

    @Override public void onClose() { VisualFeatureSettings.save(); if (minecraft != null) minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}