package dev.giddyk.visuals;

import net.minecraft.client.gui.GuiGraphics;
import dev.giddyk.visuals.hud.HudDraw;
import dev.giddyk.visuals.perf.QualityGovernor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class GiddykVisualsScreen extends Screen {
    // Only features with working render/event handlers are exposed as toggles.
    private static final String[][] COLUMNS = {
            {"China Hat", "Custom Hand", "Cape", "FreeLook", "FreeLook Smooth Return"},
            {"Fullbright", "Jump Circles", "Trails", "Block Highlight", "World Fog"},
            {"Hit Effects", "Hit Sound", "Kill Effect", "Retarget On Hit"},
            {"Target ESP", "Entity ESP", "Magic Circle", "Orbs", "Helix"},
            {"Screen Tint", "Watermark", "Watermark Background", "Effects HUD", "Armor HUD", "Inventory HUD", "Inventory Hotbar Row"}
    };
    private static final String[] HEADERS = {"Visual", "World", "Combat", "Targeting", "HUD"};
    private static final int GAP = 7;
    private int columnWidth;
    private int rowHeight;
    private int panelTop;

    public GiddykVisualsScreen() {
        super(Component.literal("Giddyk Visuals"));
    }

    @Override
    protected void init() {
        columnWidth = Math.min(124, Math.max(50, (this.width - 28 - GAP * 4) / 5));
        int maxRows = java.util.Arrays.stream(COLUMNS).mapToInt(column -> column.length).max().orElse(10);
        rowHeight = Math.max(13, Math.min(19, (this.height - 104) / maxRows));
        int panelHeight = 25 + rowHeight * maxRows + 5;
        panelTop = Math.max(22, (this.height - panelHeight) / 2);
        int perfWidth = 142;
        int perfGap = 8;
        int perfLeft = this.width / 2 - (perfWidth * 3 + perfGap * 2) / 2;
        addRenderableWidget(Button.builder(performanceModeText(), b -> {
            VisualFeatureSettings.performancePreset = (VisualFeatureSettings.performancePreset + 1) % 5;
            GiddykVisualsClient.PERF_GOV.setPreset(
                    QualityGovernor.Preset.values()[VisualFeatureSettings.performancePreset]);
            GiddykVisualsClient.Q = GiddykVisualsClient.PERF_GOV.quality();
            HudDraw.gradientStep = GiddykVisualsClient.Q.gradientStep;
            VisualFeatureSettings.save();
            b.setMessage(performanceModeText());
        }).bounds(perfLeft, this.height - 54, perfWidth, 20).build());
        addRenderableWidget(Button.builder(performanceTargetText(), b -> {
            int[] rates = {60, 90, 120, 144};
            int at = 0;
            for (int i = 0; i < rates.length; i++) if (rates[i] == VisualFeatureSettings.performanceTargetFps) at = i;
            VisualFeatureSettings.performanceTargetFps = rates[(at + 1) % rates.length];
            GiddykVisualsClient.PERF_GOV.setTargetFps(VisualFeatureSettings.performanceTargetFps);
            VisualFeatureSettings.save();
            b.setMessage(performanceTargetText());
        }).bounds(perfLeft + perfWidth + perfGap, this.height - 54, perfWidth, 20).build());
        addRenderableWidget(Button.builder(performanceDebugText(), b -> {
            boolean enabled = !VisualFeatureSettings.enabled("Perf Debug");
            VisualFeatureSettings.setEnabled("Perf Debug", enabled);
            VisualFeatureSettings.save();
            b.setMessage(performanceDebugText());
        }).bounds(perfLeft + (perfWidth + perfGap) * 2, this.height - 54, perfWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("EDIT HUD POSITIONS"),
                b -> this.minecraft.setScreen(new HudEditorScreen(this)))
                .bounds(this.width / 2 - 86, this.height - 27, 172, 20).build());
    }

    private static Component performanceModeText() {
        var preset = GiddykVisualsClient.PERF_GOV.preset();
        return Component.literal("Performance: " + preset.name() +
                (preset == QualityGovernor.Preset.AUTO
                        ? " (" + GiddykVisualsClient.PERF_GOV.level().name() + ")" : ""));
    }

    private static Component performanceTargetText() {
        return Component.literal("Target: " + VisualFeatureSettings.performanceTargetFps + " FPS");
    }

    private static Component performanceDebugText() {
        return Component.literal("Debug HUD: " +
                (VisualFeatureSettings.enabled("Perf Debug") ? "ON" : "OFF"));
    }

    private int totalWidth() {
        return columnWidth * 5 + GAP * 4;
    }

    private int left() {
        return (this.width - totalWidth()) / 2;
    }

    private String fit(String value, int maxWidth) {
        String result = value;
        while (!result.isEmpty() && this.font.width(result) > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        if (!result.equals(value) && result.length() > 1) result = result.substring(0, result.length() - 1) + "…";
        return result;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, this.width, this.height, 0x26000000);
        graphics.drawString(this.font, "GUI", 12, 8, 0xFFFFFFFF);
        graphics.drawString(this.font, "GIDDYK VISUALS  /  LEFT CLICK: ENABLE  •  RIGHT CLICK: OPTIONS", 12, 19, 0xFF63DAD4);

        int startX = left();
        for (int column = 0; column < COLUMNS.length; column++) {
            int x = startX + column * (columnWidth + GAP);
            int columnBottom = panelTop + 25 + rowHeight * COLUMNS[column].length + 5;
            graphics.fill(x - 1, panelTop - 1, x + columnWidth + 1, columnBottom + 1, 0x7058D5D0);
            graphics.fill(x, panelTop, x + columnWidth, columnBottom, 0xB5091115);
            graphics.fill(x, panelTop, x + columnWidth, panelTop + 22, 0xC91B292D);
            graphics.fill(x, panelTop + 21, x + columnWidth, panelTop + 22, 0xFF52CBC6);
            graphics.drawString(this.font, HEADERS[column], x + 7, panelTop + 7, 0xFFFFFFFF);

            for (int row = 0; row < COLUMNS[column].length; row++) {
                int y = panelTop + 25 + row * rowHeight;
                boolean hovered = mouseX >= x && mouseX < x + columnWidth
                        && mouseY >= y && mouseY < y + rowHeight;
                if (hovered) graphics.fill(x + 2, y, x + columnWidth - 2, y + rowHeight, 0x553B9F9C);
                String feature = COLUMNS[column][row];
                boolean enabled = VisualFeatureSettings.enabled(feature);
                int labelColor = enabled ? 0xFFF0FFFF : 0xFFB7C5C8;
                graphics.drawString(this.font, fit(feature, columnWidth - 24), x + 6, y + 3, labelColor);
                String mark = enabled ? "✓" : "·";
                graphics.drawString(this.font, mark, x + columnWidth - 13, y + 3,
                        enabled ? 0xFF55E0C7 : 0xFF76898C);
            }
        }
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int startX = left();
        if (button == 0 || button == 1) {
            for (int column = 0; column < COLUMNS.length; column++) {
                int x = startX + column * (columnWidth + GAP);
                if (mouseX < x || mouseX >= x + columnWidth
                        || mouseY < panelTop + 25
                        || mouseY >= panelTop + 25 + rowHeight * COLUMNS[column].length) continue;
                int row = (int) ((mouseY - (panelTop + 25)) / rowHeight);
                if (row < 0 || row >= COLUMNS[column].length) return true;
                String feature = COLUMNS[column][row];
                if (button == 1 && "China Hat".equals(feature)) {
                    this.minecraft.setScreen(new ChinaHatSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Custom Hand".equals(feature)) {
                    this.minecraft.setScreen(new CustomHandSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Target ESP".equals(feature)) {
                    this.minecraft.setScreen(new TargetEspSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Entity ESP".equals(feature)) {
                    this.minecraft.setScreen(new EntityEspSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Hit Effects".equals(feature)) {
                    this.minecraft.setScreen(new HitParticlesSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Trails".equals(feature)) {
                    this.minecraft.setScreen(new TrailsSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Jump Circles".equals(feature)) {
                    this.minecraft.setScreen(new JumpCircleSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Block Highlight".equals(feature)) {
                    this.minecraft.setScreen(new BlockHighlightSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Screen Tint".equals(feature)) {
                    this.minecraft.setScreen(new ColorOverlaySettingsScreen(this));
                    return true;
                }
                if (button == 1 && "Fullbright".equals(feature)) {
                    this.minecraft.setScreen(new FullbrightSettingsScreen(this));
                    return true;
                }
                if (button == 1 && "World Fog".equals(feature)) {
                    this.minecraft.setScreen(new WorldFogSettingsScreen(this));
                    return true;
                }
                if (button == 1) {
                    int style = VisualFeatureSettings.cycleStyle(feature);
                    if (style >= 0) {
                        VisualFeatureSettings.save();
                        int styleCount = VisualFeatureSettings.styleCount(feature);
                        this.minecraft.player.displayClientMessage(
                                Component.literal(feature + " style: " + (style + 1) + " / " + styleCount), true);
                        return true;
                    }
                }
                boolean enabled = !VisualFeatureSettings.enabled(feature);
                VisualFeatureSettings.setEnabled(feature, enabled);
                VisualFeatureSettings.save();
                GiddykVisualsClient.notifyToggle(feature, enabled);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        VisualFeatureSettings.save();
        if (this.minecraft != null) this.minecraft.setScreen(null);
    }

    /** Opens one of the existing detailed feature settings pages from the custom menu. */
    public static Screen createSettingsScreen(Screen parent, String feature) {
        return switch (feature) {
            case "China Hat" -> new ChinaHatSettingsScreen(parent);
            case "Custom Hand" -> new CustomHandSettingsScreen(parent);
            case "Target ESP" -> new TargetEspSettingsScreen(parent);
            case "Entity ESP" -> new EntityEspSettingsScreen(parent);
            case "Hit Effects" -> new HitParticlesSettingsScreen(parent);
            case "Trails" -> new TrailsSettingsScreen(parent);
            case "Jump Circles" -> new JumpCircleSettingsScreen(parent);
            case "Block Highlight" -> new BlockHighlightSettingsScreen(parent);
            case "Screen Tint" -> new ColorOverlaySettingsScreen(parent);
            case "Fullbright" -> new FullbrightSettingsScreen(parent);
            case "World Fog" -> new WorldFogSettingsScreen(parent);
            default -> null;
        };
    }

    private static final class ChinaHatSettingsScreen extends Screen {
        private final Screen parent;
        private ChinaHatSettingsScreen(Screen parent) {
            super(Component.literal("China Hat"));
            this.parent = parent;
        }
        @Override
        protected void init() {
            int x = this.width / 2 - 110;
            int y = this.height / 2 - 42;
            addRenderableWidget(Button.builder(styleText(), b -> {
                VisualFeatureSettings.chinHatStyle = (VisualFeatureSettings.chinHatStyle + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(styleText());
            }).bounds(x, y, 220, 20).build());
            addRenderableWidget(Button.builder(scaleText(), b -> {
                VisualFeatureSettings.chinHatScale += 0.1;
                if (VisualFeatureSettings.chinHatScale > 1.5) VisualFeatureSettings.chinHatScale = 0.65;
                VisualFeatureSettings.save();
                b.setMessage(scaleText());
            }).bounds(x, y + 26, 220, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 56, 220, 20).build());
        }
        private static Component styleText() {
            return Component.literal("Hat Design / Color: " +
                    new String[]{"Pulse Red Umbrella", "Hot Pink Cap", "Rose Pearl Umbrella", "Pulse Red Umbrella+"}[VisualFeatureSettings.chinHatStyle]);
        }
        private static Component scaleText() {
            return Component.literal(String.format(java.util.Locale.ROOT, "Hat Size: %.2fx", VisualFeatureSettings.chinHatScale));
        }
        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, this.width, this.height, 0xA0081015);
            g.drawCenteredString(this.font, "PULSE HAT CUSTOMIZER", this.width / 2, this.height / 2 - 70, 0xFFB99CFF);
            g.drawCenteredString(this.font, "Pulse red / hot pink finish • four style slots", this.width / 2, this.height / 2 - 56, 0xFFD2C6F4);
            super.render(g, mx, my, delta);
        }
        @Override
        public void onClose() {
            VisualFeatureSettings.save();
            this.minecraft.setScreen(parent);
        }
    }

    private static final class TargetEspSettingsScreen extends Screen {
        private final Screen parent;
        private Button durationButton;
        private Button colorButton;
        private Button boxButton;
        private Button distanceButton;

        private TargetEspSettingsScreen(Screen parent) {
            super(Component.literal("Target ESP"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            int x = this.width / 2 - 105;
            int y = this.height / 2 - 58;
            durationButton = addRenderableWidget(Button.builder(durationText(), b -> {
                VisualFeatureSettings.targetEspDurationSeconds =
                        VisualFeatureSettings.targetEspDurationSeconds % 30 + 1;
                VisualFeatureSettings.save();
                b.setMessage(durationText());
            }).bounds(x, y, 210, 20).build());
            colorButton = addRenderableWidget(Button.builder(colorText(), b -> {
                VisualFeatureSettings.targetEspColor = (VisualFeatureSettings.targetEspColor + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(colorText());
            }).bounds(x, y + 26, 210, 20).build());
            boxButton = addRenderableWidget(Button.builder(boxText(), b -> {
                VisualFeatureSettings.targetEspShowBox = !VisualFeatureSettings.targetEspShowBox;
                VisualFeatureSettings.save();
                b.setMessage(boxText());
            }).bounds(x, y + 52, 210, 20).build());
            distanceButton = addRenderableWidget(Button.builder(distanceText(), b -> {
                VisualFeatureSettings.targetEspShowDistance = !VisualFeatureSettings.targetEspShowDistance;
                VisualFeatureSettings.save();
                b.setMessage(distanceText());
            }).bounds(x, y + 78, 210, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 108, 210, 20).build());
        }

        private static Component durationText() {
            return Component.literal("Display Time: " + VisualFeatureSettings.targetEspDurationSeconds + "s");
        }
        private static Component colorText() {
            return Component.literal("ESP Color: " + new String[]{"Cyan", "Pink", "Blue", "Rainbow"}[VisualFeatureSettings.targetEspColor]);
        }
        private static Component boxText() {
            return Component.literal("Bounding Box: " + (VisualFeatureSettings.targetEspShowBox ? "ON" : "OFF"));
        }
        private static Component distanceText() {
            return Component.literal("Show Distance: " + (VisualFeatureSettings.targetEspShowDistance ? "ON" : "OFF"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            graphics.fill(0, 0, this.width, this.height, 0xA9091118);
            int x = this.width / 2 - 120, y = this.height / 2 - 82;
            graphics.fill(x, y, x + 240, y + 174, 0xE5101B22);
            graphics.fill(x, y, x + 240, y + 3, 0xFF52CBC6);
            graphics.drawCenteredString(this.font, "TARGET RENDER SETTINGS", this.width / 2, y + 13, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "Right-click Target ESP to open", this.width / 2, y + 29, 0xFF9FB6CA);
            super.render(graphics, mouseX, mouseY, delta);
        }
    }

    private static final class HitParticlesSettingsScreen extends Screen {
        private final Screen parent;
        private boolean criticalProfile;

        private HitParticlesSettingsScreen(Screen parent) {
            super(Component.literal("Hit Effects"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            int x = width / 2 - 115;
            int y = height / 2 - 100;
            int step = 20;
            addRenderableWidget(Button.builder(profileText(), b -> {
                criticalProfile = !criticalProfile;
                b.setMessage(profileText());
                rebuildWidgets();
            }).bounds(x, y, 230, 18).build());
            addRenderableWidget(Button.builder(styleText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleStyle =
                        (VisualFeatureSettings.criticalParticleStyle + 1) % 10;
                else VisualFeatureSettings.particlesStyle = (VisualFeatureSettings.particlesStyle + 1) % 10;
                VisualFeatureSettings.save(); b.setMessage(styleText());
            }).bounds(x, y + step, 230, 18).build());
            addRenderableWidget(Button.builder(countText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleCount =
                        nextInt(VisualFeatureSettings.criticalParticleCount, 8, 60, 4);
                else VisualFeatureSettings.hitParticleCount =
                        nextInt(VisualFeatureSettings.hitParticleCount, 8, 60, 4);
                VisualFeatureSettings.save(); b.setMessage(countText());
            }).bounds(x, y + step * 2, 230, 18).build());
            addRenderableWidget(Button.builder(speedText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleSpeed =
                        nextDouble(VisualFeatureSettings.criticalParticleSpeed, 0.25, 3.0, 0.25);
                else VisualFeatureSettings.hitParticleSpeed =
                        nextDouble(VisualFeatureSettings.hitParticleSpeed, 0.25, 3.0, 0.25);
                VisualFeatureSettings.save(); b.setMessage(speedText());
            }).bounds(x, y + step * 3, 230, 18).build());
            addRenderableWidget(Button.builder(colorText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleColor =
                        (VisualFeatureSettings.criticalParticleColor + 1) % 8;
                else VisualFeatureSettings.hitParticleColor =
                        (VisualFeatureSettings.hitParticleColor + 1) % 8;
                VisualFeatureSettings.save(); b.setMessage(colorText());
            }).bounds(x, y + step * 4, 230, 18).build());
            addRenderableWidget(Button.builder(scaleText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleScale =
                        nextDouble(VisualFeatureSettings.criticalParticleScale, 0.5, 2.5, 0.25);
                else VisualFeatureSettings.particleScale =
                        nextDouble(VisualFeatureSettings.particleScale, 0.5, 2.5, 0.25);
                VisualFeatureSettings.save(); b.setMessage(scaleText());
            }).bounds(x, y + step * 5, 230, 18).build());
            addRenderableWidget(Button.builder(spreadText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleSpread =
                        nextDouble(VisualFeatureSettings.criticalParticleSpread, 0.25, 3.0, 0.25);
                else VisualFeatureSettings.hitParticleSpread =
                        nextDouble(VisualFeatureSettings.hitParticleSpread, 0.25, 3.0, 0.25);
                VisualFeatureSettings.save(); b.setMessage(spreadText());
            }).bounds(x, y + step * 6, 230, 18).build());
            addRenderableWidget(Button.builder(lifetimeText(), b -> {
                if (criticalProfile) VisualFeatureSettings.criticalParticleLifetimeScale =
                        nextDouble(VisualFeatureSettings.criticalParticleLifetimeScale, 0.5, 2.5, 0.25);
                else VisualFeatureSettings.particleLifetimeScale =
                        nextDouble(VisualFeatureSettings.particleLifetimeScale, 0.5, 2.5, 0.25);
                VisualFeatureSettings.save(); b.setMessage(lifetimeText());
            }).bounds(x, y + step * 7, 230, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Done"),
                    b -> this.minecraft.setScreen(parent)).bounds(x, y + step * 8, 230, 18).build());
        }

        private static int nextInt(int value, int min, int max, int step) {
            int next = value + step;
            return next > max ? min : next;
        }

        private static double nextDouble(double value, double min, double max, double step) {
            double next = Math.round((value + step) * 100.0) / 100.0;
            return next > max + 0.001 ? min : next;
        }

        private Component profileText() {
            return Component.literal("Profile: " + (criticalProfile ? "CRITICAL HIT" : "NORMAL HIT")
                    + "  •  click to switch");
        }

        private Component styleText() {
            String[] styles = {"Star", "Prism", "Glyph", "Shard", "Spark", "Ring", "Diamond",
                    "Cross", "Pixel", "Flare"};
            int style = criticalProfile ? VisualFeatureSettings.criticalParticleStyle
                    : VisualFeatureSettings.particlesStyle;
            return Component.literal("Style: " + styles[Math.floorMod(style, styles.length)]);
        }

        private Component countText() {
            return Component.literal("Particle Count: " + (criticalProfile
                    ? VisualFeatureSettings.criticalParticleCount : VisualFeatureSettings.hitParticleCount));
        }

        private Component speedText() {
            double speed = criticalProfile ? VisualFeatureSettings.criticalParticleSpeed
                    : VisualFeatureSettings.hitParticleSpeed;
            return Component.literal(String.format(java.util.Locale.ROOT, "Speed: %.2fx", speed));
        }

        private Component colorText() {
            String[] colors = {"Violet", "Cyan", "Pink", "Rainbow", "Blue", "Orange", "Red", "White"};
            int color = criticalProfile ? VisualFeatureSettings.criticalParticleColor
                    : VisualFeatureSettings.hitParticleColor;
            return Component.literal("Color: " + colors[Math.floorMod(color, colors.length)]);
        }

        private Component scaleText() {
            double scale = criticalProfile ? VisualFeatureSettings.criticalParticleScale
                    : VisualFeatureSettings.particleScale;
            return Component.literal(String.format(java.util.Locale.ROOT, "Size: %.2fx", scale));
        }

        private Component spreadText() {
            double spread = criticalProfile ? VisualFeatureSettings.criticalParticleSpread
                    : VisualFeatureSettings.hitParticleSpread;
            return Component.literal(String.format(java.util.Locale.ROOT, "Spread: %.2fx", spread));
        }

        private Component lifetimeText() {
            double lifetime = criticalProfile ? VisualFeatureSettings.criticalParticleLifetimeScale
                    : VisualFeatureSettings.particleLifetimeScale;
            return Component.literal(String.format(java.util.Locale.ROOT, "Lifetime: %.2fx", lifetime));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float d) {
            g.fill(0, 0, width, height, 0xA9091118);
            int x = width / 2 - 132, y = height / 2 - 116;
            g.fill(x, y, x + 264, y + 210, 0xE5101B22);
            g.fill(x, y, x + 264, y + 3, 0xFF9A68FF);
            g.drawCenteredString(font, "GIDDYK HIT EFFECTS", width / 2, y + 10, 0xFFFFFFFF);
            g.drawCenteredString(font, "Two fully independent new-particle profiles", width / 2,
                    y + 24, 0xFFB9A7D9);
            super.render(g, mx, my, d);
        }
    }

    private static final class TrailsSettingsScreen extends Screen {
        private final Screen parent;
        private TrailsSettingsScreen(Screen parent){super(Component.literal("Trails"));this.parent=parent;}
        @Override protected void init(){
            int x=width/2-110,y=height/2-58;
            addRenderableWidget(Button.builder(styleText(),b->{VisualFeatureSettings.trailsStyle=(VisualFeatureSettings.trailsStyle+1)%6;VisualFeatureSettings.save();b.setMessage(styleText());}).bounds(x,y,220,20).build());
            addRenderableWidget(Button.builder(widthText(),b->{VisualFeatureSettings.trailWidth+=0.10;if(VisualFeatureSettings.trailWidth>1.6)VisualFeatureSettings.trailWidth=0.15;VisualFeatureSettings.save();b.setMessage(widthText());}).bounds(x,y+24,220,20).build());
            addRenderableWidget(Button.builder(timeText(),b->{VisualFeatureSettings.trailLifetimeMillis+=400;if(VisualFeatureSettings.trailLifetimeMillis>5000)VisualFeatureSettings.trailLifetimeMillis=600;VisualFeatureSettings.save();b.setMessage(timeText());}).bounds(x,y+48,220,20).build());
            addRenderableWidget(Button.builder(opacityText(),b->{VisualFeatureSettings.trailOpacity+=10;if(VisualFeatureSettings.trailOpacity>100)VisualFeatureSettings.trailOpacity=20;VisualFeatureSettings.save();b.setMessage(opacityText());}).bounds(x,y+72,220,20).build());
            addRenderableWidget(Button.builder(glowText(),b->{VisualFeatureSettings.trailGlow+=10;if(VisualFeatureSettings.trailGlow>100)VisualFeatureSettings.trailGlow=0;VisualFeatureSettings.save();b.setMessage(glowText());}).bounds(x,y+96,220,20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"),b->this.minecraft.setScreen(parent)).bounds(x,y+124,220,20).build());
        }
        private static Component styleText(){return Component.literal("Style: "+new String[]{"Ribbon","Amber","Blue","Rainbow","Pulse","Gradient"}[VisualFeatureSettings.trailsStyle]);}
        private static Component widthText(){return Component.literal(String.format(java.util.Locale.ROOT,"Ribbon Width: %.2f",VisualFeatureSettings.trailWidth));}
        private static Component timeText(){return Component.literal("Fade Time: "+VisualFeatureSettings.trailLifetimeMillis+" ms");}
        private static Component opacityText(){return Component.literal("Opacity: "+VisualFeatureSettings.trailOpacity+"%");}
        private static Component glowText(){return Component.literal("Outer Glow: "+VisualFeatureSettings.trailGlow+"%");}
        @Override public void render(GuiGraphics g,int mx,int my,float d){
            g.fill(0,0,width,height,0xA9091118);int x=width/2-130,y=height/2-82;
            g.fill(x,y,x+260,y+190,0xE5101B22);g.fill(x,y,x+260,y+3,0xFF52CBC6);
            g.drawCenteredString(font,"MOTION RIBBON SETTINGS",width/2,y+13,0xFFFFFFFF);
            g.drawCenteredString(font,"Smoothed, tapered and time-faded",width/2,y+29,0xFF9FB6CA);
            super.render(g,mx,my,d);
        }
    }

    private static final class JumpCircleSettingsScreen extends Screen {
        private final Screen parent;
        private JumpCircleSettingsScreen(Screen parent) {
            super(Component.literal("Jump Circles"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            int x = width / 2 - 112;
            int y = height / 2 - 108;
            int step = 20;
            addRenderableWidget(Button.builder(styleText(), b -> {
                VisualFeatureSettings.jumpCirclesStyle = (VisualFeatureSettings.jumpCirclesStyle + 1) % 4;
                VisualFeatureSettings.save(); b.setMessage(styleText());
            }).bounds(x, y, 224, 18).build());
            addRenderableWidget(Button.builder(scaleText(), b -> {
                VisualFeatureSettings.jumpCircleScale += 0.25;
                if (VisualFeatureSettings.jumpCircleScale > 2.0) VisualFeatureSettings.jumpCircleScale = 0.5;
                VisualFeatureSettings.save(); b.setMessage(scaleText());
            }).bounds(x, y + step, 224, 18).build());
            addRenderableWidget(Button.builder(timeText(), b -> {
                VisualFeatureSettings.jumpCircleDurationMillis += 150;
                if (VisualFeatureSettings.jumpCircleDurationMillis > 1800) VisualFeatureSettings.jumpCircleDurationMillis = 300;
                VisualFeatureSettings.save(); b.setMessage(timeText());
            }).bounds(x, y + step * 2, 224, 18).build());
            addRenderableWidget(Button.builder(patternText(), b -> {
                VisualFeatureSettings.jumpCirclePattern = (VisualFeatureSettings.jumpCirclePattern + 1) % 5;
                VisualFeatureSettings.save(); b.setMessage(patternText());
            }).bounds(x, y + step * 3, 224, 18).build());
            addRenderableWidget(Button.builder(glowText(), b -> {
                VisualFeatureSettings.jumpCircleGlow += 20;
                if (VisualFeatureSettings.jumpCircleGlow > 100) VisualFeatureSettings.jumpCircleGlow = 0;
                VisualFeatureSettings.save(); b.setMessage(glowText());
            }).bounds(x, y + step * 4, 224, 18).build());
            addRenderableWidget(Button.builder(thicknessText(), b -> {
                VisualFeatureSettings.jumpCircleThickness += 0.25;
                if (VisualFeatureSettings.jumpCircleThickness > 2.5) VisualFeatureSettings.jumpCircleThickness = 0.5;
                VisualFeatureSettings.save(); b.setMessage(thicknessText());
            }).bounds(x, y + step * 5, 224, 18).build());
            addRenderableWidget(Button.builder(innerText(), b -> {
                VisualFeatureSettings.jumpCircleInnerRing = !VisualFeatureSettings.jumpCircleInnerRing;
                VisualFeatureSettings.save(); b.setMessage(innerText());
            }).bounds(x, y + step * 6, 224, 18).build());
            addRenderableWidget(Button.builder(starsText(), b -> {
                VisualFeatureSettings.jumpCircleStars = !VisualFeatureSettings.jumpCircleStars;
                VisualFeatureSettings.save(); b.setMessage(starsText());
            }).bounds(x, y + step * 7, 224, 18).build());
            addRenderableWidget(Button.builder(countText(), b -> {
                VisualFeatureSettings.jumpCircleStarCount += 2;
                if (VisualFeatureSettings.jumpCircleStarCount > 24) VisualFeatureSettings.jumpCircleStarCount = 4;
                VisualFeatureSettings.save(); b.setMessage(countText());
            }).bounds(x, y + step * 8, 224, 18).build());
            addRenderableWidget(Button.builder(spreadText(), b -> {
                VisualFeatureSettings.jumpCircleStarSpread += 0.25;
                if (VisualFeatureSettings.jumpCircleStarSpread > 2.5) VisualFeatureSettings.jumpCircleStarSpread = 0.5;
                VisualFeatureSettings.save(); b.setMessage(spreadText());
            }).bounds(x, y + step * 9, 224, 18).build());
            addRenderableWidget(Button.builder(starSizeText(), b -> {
                VisualFeatureSettings.jumpCircleStarSize += 0.25;
                if (VisualFeatureSettings.jumpCircleStarSize > 2.0) VisualFeatureSettings.jumpCircleStarSize = 0.5;
                VisualFeatureSettings.save(); b.setMessage(starSizeText());
            }).bounds(x, y + step * 10, 224, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + step * 11, 224, 18).build());
        }

        private static Component styleText() {
            return Component.literal("Ring Color: " + new String[]{"Cyan", "Blue", "Pink", "White"}[VisualFeatureSettings.jumpCirclesStyle]);
        }
        private static Component scaleText() {
            return Component.literal(String.format(java.util.Locale.ROOT, "Radius: %.2fx", VisualFeatureSettings.jumpCircleScale));
        }
        private static Component timeText() {
            return Component.literal("Ring Lifetime: " + VisualFeatureSettings.jumpCircleDurationMillis + " ms");
        }
        private static Component patternText() {
            return Component.literal("Design: " + new String[]{"Classic", "Double Halo", "Orbit Arcs", "Pulse", "Minimal"}[VisualFeatureSettings.jumpCirclePattern]);
        }
        private static Component glowText() {
            return Component.literal("Glow Strength: " + VisualFeatureSettings.jumpCircleGlow + "%");
        }
        private static Component thicknessText() {
            return Component.literal(String.format(java.util.Locale.ROOT, "Ring Thickness: %.2fx", VisualFeatureSettings.jumpCircleThickness));
        }
        private static Component innerText() {
            return Component.literal("Inner Ring: " + (VisualFeatureSettings.jumpCircleInnerRing ? "ON" : "OFF"));
        }
        private static Component starsText() {
            return Component.literal("Ground Stars: " + (VisualFeatureSettings.jumpCircleStars ? "ON" : "OFF"));
        }
        private static Component countText() {
            return Component.literal("Star Count: " + VisualFeatureSettings.jumpCircleStarCount);
        }
        private static Component spreadText() {
            return Component.literal(String.format(java.util.Locale.ROOT, "Star Spread: %.2fx", VisualFeatureSettings.jumpCircleStarSpread));
        }
        private static Component starSizeText() {
            return Component.literal(String.format(java.util.Locale.ROOT, "Star Size: %.2fx", VisualFeatureSettings.jumpCircleStarSize));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA9091118);
            int x = width / 2 - 138, y = height / 2 - 136;
            g.fill(x, y, x + 276, y + 272, 0xE5101B22);
            g.fill(x, y, x + 276, y + 3, 0xFF52CBC6);
            g.drawCenteredString(font, "LANDING RING SETTINGS", width / 2, y + 9, 0xFFFFFFFF);
            g.drawCenteredString(font, "Ground-locked ring • independent star controls", width / 2, y + 23, 0xFF9FB6CA);
            super.render(g, mx, my, delta);
        }
    }

    private static final class BlockHighlightSettingsScreen extends Screen {
        private final Screen parent;

        private BlockHighlightSettingsScreen(Screen parent) {
            super(Component.literal("Block Highlight"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            int x = this.width / 2 - 110;
            int y = this.height / 2 - 62;
            addRenderableWidget(Button.builder(colorText(), b -> {
                VisualFeatureSettings.blockHighlightColor =
                        (VisualFeatureSettings.blockHighlightColor + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(colorText());
            }).bounds(x, y, 220, 20).build());
            addRenderableWidget(Button.builder(fillText(), b -> {
                VisualFeatureSettings.blockHighlightFill = !VisualFeatureSettings.blockHighlightFill;
                VisualFeatureSettings.save();
                b.setMessage(fillText());
            }).bounds(x, y + 24, 220, 20).build());
            addRenderableWidget(Button.builder(opacityText(), b -> {
                VisualFeatureSettings.blockHighlightOpacity += 5;
                if (VisualFeatureSettings.blockHighlightOpacity > 40) {
                    VisualFeatureSettings.blockHighlightOpacity = 5;
                }
                VisualFeatureSettings.save();
                b.setMessage(opacityText());
            }).bounds(x, y + 48, 220, 20).build());
            addRenderableWidget(Button.builder(outlineText(), b -> {
                VisualFeatureSettings.blockHighlightOutlineWidth =
                        VisualFeatureSettings.blockHighlightOutlineWidth % 4 + 1;
                VisualFeatureSettings.save();
                b.setMessage(outlineText());
            }).bounds(x, y + 72, 220, 20).build());
            addRenderableWidget(Button.builder(glowText(), b -> {
                VisualFeatureSettings.blockHighlightInnerGlow =
                        !VisualFeatureSettings.blockHighlightInnerGlow;
                VisualFeatureSettings.save();
                b.setMessage(glowText());
            }).bounds(x, y + 96, 220, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 124, 220, 20).build());
        }

        private static Component colorText() {
            return Component.literal("Palette: "
                    + new String[]{"Cyan", "Pink", "Blue", "Rainbow"}[VisualFeatureSettings.blockHighlightColor]);
        }
        private static Component fillText() {
            return Component.literal("Face Fill: "
                    + (VisualFeatureSettings.blockHighlightFill ? "ON" : "OFF"));
        }
        private static Component opacityText() {
            return Component.literal("Fill Opacity: " + VisualFeatureSettings.blockHighlightOpacity + "/40");
        }
        private static Component outlineText() {
            return Component.literal("Outline Width: " + VisualFeatureSettings.blockHighlightOutlineWidth);
        }
        private static Component glowText() {
            return Component.literal("Inner Glow: "
                    + (VisualFeatureSettings.blockHighlightInnerGlow ? "ON" : "OFF"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            graphics.fill(0, 0, this.width, this.height, 0xA9091118);
            int x = this.width / 2 - 132, y = this.height / 2 - 91;
            graphics.fill(x, y, x + 264, y + 188, 0xE5101B22);
            graphics.fill(x, y, x + 264, y + 3, 0xFF52CBC6);
            graphics.drawCenteredString(this.font, "SELECTED FACE HIGHLIGHT",
                    this.width / 2, y + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "Translucent face fill + crisp neon border",
                    this.width / 2, y + 27, 0xFF9FB6CA);
            super.render(graphics, mouseX, mouseY, delta);
        }
    }


    private static final class EntityEspSettingsScreen extends Screen {
        private final Screen parent;
        private EntityEspSettingsScreen(Screen parent){super(Component.literal("Universal Entity ESP"));this.parent=parent;}
        @Override protected void init(){
            int x=width/2-110,y=height/2-90;
            addRenderableWidget(Button.builder(colorText(),b->{VisualFeatureSettings.entityEspColor=(VisualFeatureSettings.entityEspColor+1)%4;VisualFeatureSettings.targetEspColor=VisualFeatureSettings.entityEspColor;VisualFeatureSettings.save();b.setMessage(colorText());}).bounds(x,y,220,18).build());
            addRenderableWidget(Button.builder(rangeText(),b->{VisualFeatureSettings.entityEspRange+=8;if(VisualFeatureSettings.entityEspRange>64)VisualFeatureSettings.entityEspRange=8;VisualFeatureSettings.save();b.setMessage(rangeText());}).bounds(x,y+21,220,18).build());
            addRenderableWidget(Button.builder(fillText(),b->{VisualFeatureSettings.entityEspOpacity+=4;if(VisualFeatureSettings.entityEspOpacity>20)VisualFeatureSettings.entityEspOpacity=0;VisualFeatureSettings.save();b.setMessage(fillText());}).bounds(x,y+42,220,18).build());
            addRenderableWidget(Button.builder(outlineText(),b->{VisualFeatureSettings.entityEspOutlineWidth=VisualFeatureSettings.entityEspOutlineWidth%4+1;VisualFeatureSettings.save();b.setMessage(outlineText());}).bounds(x,y+63,220,18).build());
            addRenderableWidget(Button.builder(auraText(),b->{VisualFeatureSettings.targetAuraEnabled=!VisualFeatureSettings.targetAuraEnabled;VisualFeatureSettings.save();b.setMessage(auraText());}).bounds(x,y+84,220,18).build());
            addRenderableWidget(Button.builder(densityText(),b->{VisualFeatureSettings.targetAuraDensity+=2;if(VisualFeatureSettings.targetAuraDensity>32)VisualFeatureSettings.targetAuraDensity=6;VisualFeatureSettings.save();b.setMessage(densityText());}).bounds(x,y+105,220,18).build());
            addRenderableWidget(Button.builder(sizeText(),b->{VisualFeatureSettings.targetAuraScale+=0.25;if(VisualFeatureSettings.targetAuraScale>2.0)VisualFeatureSettings.targetAuraScale=0.5;VisualFeatureSettings.save();b.setMessage(sizeText());}).bounds(x,y+126,220,18).build());
            addRenderableWidget(Button.builder(Component.literal("Done"),b->this.minecraft.setScreen(parent)).bounds(x,y+150,220,18).build());
        }
        private static Component colorText(){return Component.literal("ESP Color: "+new String[]{"Cyan","Pink","Blue","Rainbow"}[VisualFeatureSettings.entityEspColor]);}
        private static Component rangeText(){return Component.literal("ESP Range: "+VisualFeatureSettings.entityEspRange+" blocks");}
        private static Component fillText(){return Component.literal("Box Fill: "+VisualFeatureSettings.entityEspOpacity+"/20");}
        private static Component outlineText(){return Component.literal("Outline Width: "+VisualFeatureSettings.entityEspOutlineWidth);}
        private static Component auraText(){return Component.literal("Selected Target Aura: "+(VisualFeatureSettings.targetAuraEnabled?"ON":"OFF"));}
        private static Component densityText(){return Component.literal("Aura Star Count: "+VisualFeatureSettings.targetAuraDensity);}
        private static Component sizeText(){return Component.literal(String.format(java.util.Locale.ROOT,"Target Aura Size: %.2fx",VisualFeatureSettings.targetAuraScale));}
        @Override public void render(GuiGraphics g,int mx,int my,float d){
            g.fill(0,0,width,height,0xA9091118);int x=width/2-132,y=height/2-115;
            g.fill(x,y,x+264,y+224,0xE5101B22);g.fill(x,y,x+264,y+3,0xFF52CBC6);
            g.drawCenteredString(font,"UNIVERSAL ESP + SELECTED AURA",width/2,y+12,0xFFFFFFFF);
            g.drawCenteredString(font,"Entity boxes + a clean geometry aura on the target",width/2,y+28,0xFF9FB6CA);
            super.render(g,mx,my,d);
        }
    }


    private static final class ColorOverlaySettingsScreen extends Screen {
        private final Screen parent;
        private ColorOverlaySettingsScreen(Screen parent) {
            super(Component.literal("Screen Tint"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            int x = width / 2 - 110;
            int y = height / 2 - 42;
            addRenderableWidget(Button.builder(paletteText(), b -> {
                VisualFeatureSettings.ambienceStyle = (VisualFeatureSettings.ambienceStyle + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(paletteText());
            }).bounds(x, y, 220, 20).build());
            addRenderableWidget(Button.builder(opacityText(), b -> {
                VisualFeatureSettings.ambienceOpacity += 5;
                if (VisualFeatureSettings.ambienceOpacity > 80) VisualFeatureSettings.ambienceOpacity = 0;
                VisualFeatureSettings.save();
                b.setMessage(opacityText());
            }).bounds(x, y + 26, 220, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 56, 220, 20).build());
        }

        private static Component paletteText() {
            return Component.literal("Tint Palette: " +
                    new String[]{"Pulse Rose", "Hot Pink / Red", "Violet", "Ice Blue"}[VisualFeatureSettings.ambienceStyle]);
        }
        private static Component opacityText() {
            return Component.literal("Overlay Opacity: " + VisualFeatureSettings.ambienceOpacity + "%");
        }
        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA0081015);
            g.drawCenteredString(font, "COLOR OVERLAY CUSTOMIZER", width / 2, height / 2 - 70, 0xFFFF8DB8);
            g.drawCenteredString(font, "Choose a tint and control its strength", width / 2, height / 2 - 56, 0xFFD2C6F4);
            super.render(g, mx, my, delta);
        }
        @Override
        public void onClose() {
            VisualFeatureSettings.save();
            this.minecraft.setScreen(parent);
        }
    }


    private static final class CustomHandSettingsScreen extends Screen {
        private final Screen parent;
        private CustomHandSettingsScreen(Screen parent) {
            super(Component.literal("Custom Hand"));
            this.parent = parent;
        }
        @Override
        protected void init() {
            int x = width / 2 - 112;
            int y = height / 2 - 46;
            addRenderableWidget(Button.builder(styleText(), b -> {
                VisualFeatureSettings.customHandStyle =
                        (VisualFeatureSettings.customHandStyle + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(styleText());
            }).bounds(x, y, 224, 20).build());
            addRenderableWidget(Button.builder(scaleText(), b -> {
                VisualFeatureSettings.customHandScale += 5;
                if (VisualFeatureSettings.customHandScale > 125) {
                    VisualFeatureSettings.customHandScale = 75;
                }
                VisualFeatureSettings.save();
                b.setMessage(scaleText());
            }).bounds(x, y + 26, 224, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 56, 224, 20).build());
        }
        private static Component styleText() {
            return Component.literal("Hand Shape: " +
                    new String[]{"Balanced", "Slim", "Wide", "Long"}[VisualFeatureSettings.customHandStyle]);
        }
        private static Component scaleText() {
            return Component.literal("Hand Size: " + VisualFeatureSettings.customHandScale + "%");
        }
        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA0081015);
            g.drawCenteredString(font, "CUSTOM HAND", width / 2, height / 2 - 70, 0xFFFF8DB8);
            g.drawCenteredString(font, "First-person arm shape and size presets", width / 2, height / 2 - 56, 0xFFD2C6F4);
            super.render(g, mx, my, delta);
        }
        @Override
        public void onClose() {
            VisualFeatureSettings.save();
            this.minecraft.setScreen(parent);
        }
    }


    private static final class FullbrightSettingsScreen extends Screen {
        private final Screen parent;
        private FullbrightSettingsScreen(Screen parent) {
            super(Component.literal("Fullbright"));
            this.parent = parent;
        }
        @Override
        protected void init() {
            int x = width / 2 - 110;
            int y = height / 2 - 42;
            addRenderableWidget(Button.builder(strengthText(), b -> {
                VisualFeatureSettings.fullbrightStrength += 10;
                if (VisualFeatureSettings.fullbrightStrength > 100) VisualFeatureSettings.fullbrightStrength = 10;
                VisualFeatureSettings.save();
                b.setMessage(strengthText());
            }).bounds(x, y, 220, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 30, 220, 20).build());
        }
        private static Component strengthText() {
            return Component.literal("Brightness Strength: " + VisualFeatureSettings.fullbrightStrength + "%");
        }
        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA0081015);
            g.drawCenteredString(font, "FULLBRIGHT SETTINGS", width / 2, height / 2 - 70, 0xFFFF8DB8);
            g.drawCenteredString(font, "Client-side lightmap boost for caves and night", width / 2, height / 2 - 56, 0xFFD2C6F4);
            super.render(g, mx, my, delta);
        }
        @Override
        public void onClose() {
            VisualFeatureSettings.save();
            this.minecraft.setScreen(parent);
        }
    }


    private static final class WorldFogSettingsScreen extends Screen {
        private final Screen parent;
        private WorldFogSettingsScreen(Screen parent) {
            super(Component.literal("World Fog Customizer"));
            this.parent = parent;
        }
        @Override
        protected void init() {
            int x = width / 2 - 110;
            int y = height / 2 - 42;
            addRenderableWidget(Button.builder(paletteText(), b -> {
                VisualFeatureSettings.worldFogStyle = (VisualFeatureSettings.worldFogStyle + 1) % 4;
                VisualFeatureSettings.save();
                b.setMessage(paletteText());
            }).bounds(x, y, 220, 20).build());
            addRenderableWidget(Button.builder(strengthText(), b -> {
                VisualFeatureSettings.worldFogStrength += 10;
                if (VisualFeatureSettings.worldFogStrength > 100) VisualFeatureSettings.worldFogStrength = 0;
                VisualFeatureSettings.save();
                b.setMessage(strengthText());
            }).bounds(x, y + 26, 220, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.minecraft.setScreen(parent))
                    .bounds(x, y + 56, 220, 20).build());
        }
        private static Component paletteText() {
            return Component.literal("Fog Palette: " +
                    new String[]{"Pulse Rose", "Hot Pink / Red", "Violet", "Ice Blue"}[VisualFeatureSettings.worldFogStyle]);
        }
        private static Component strengthText() {
            return Component.literal("Fog Color Strength: " + VisualFeatureSettings.worldFogStrength + "%");
        }
        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xA0081015);
            g.drawCenteredString(font, "WORLD FOG CUSTOMIZER", width / 2, height / 2 - 70, 0xFFFF8DB8);
            g.drawCenteredString(font, "Changes actual world fog, not a HUD overlay", width / 2, height / 2 - 56, 0xFFD2C6F4);
            super.render(g, mx, my, delta);
        }
        @Override
        public void onClose() {
            VisualFeatureSettings.save();
            this.minecraft.setScreen(parent);
        }
    }

}
