package dev.nextvisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Loadout side panel rendered beside the player's vanilla inventory.
 * Inventory changes are sent as ordinary InventoryMenu pickup clicks.
 */
public final class LoadoutInventoryPanel {
    private static final int PANEL_W = 152, PANEL_H = 166, GAP = 6;
    private static final int[] REAL = new int[41];
    private static final Path FILE = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("nextvisuals-loadouts.txt");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Map<String, Saved> SAVED = new LinkedHashMap<>();
    private static int selected = -1, scroll;
    private static String notice = "";
    private static int panelX, panelY;
    private static boolean opened;
    private static List<Move> activeMoves = List.of();
    private static int activeMoveIndex;
    private static int applyDelayTicks;

    static {
        for (int i = 0; i < 9; i++) REAL[i] = 36 + i;
        for (int i = 9; i <= 35; i++) REAL[i] = i;
        REAL[36] = 45;
        REAL[37] = 8;  // boots
        REAL[38] = 7;  // leggings
        REAL[39] = 6;  // chestplate
        REAL[40] = 5;  // helmet
        load();
    }

    private LoadoutInventoryPanel() {}

    private record StackData(String id, String data, int count) {
        String key() { return id + "::" + data; }
        boolean empty() { return id.isEmpty() || count <= 0; }
    }
    private record Saved(String name, String at, StackData[] slots) {}
    private record Move(int from, int to, int amount) {}

    public static void open() {
        opened = true;
        if (selected < 0 && !SAVED.isEmpty()) selected = 0;
    }

    public static void close() {
        opened = false;
        if (!activeMoves.isEmpty()) {
            activeMoves = List.of();
            activeMoveIndex = 0;
            applyDelayTicks = 0;
            notice = "Apply cancelled";
        }
    }

    private static String identity(ItemStack stack) {
        if (stack.isEmpty()) return "";
        String patch = String.valueOf(stack.getComponentsPatch());
        // Ignore durability while preserving custom names, lore, enchantments and server components.
        patch = patch.replaceAll("minecraft:damage(?:=>|=)[^,}]+,?", "");
        return patch;
    }

    private static StackData[] capture() {
        StackData[] out = new StackData[41];
        Arrays.fill(out, new StackData("", "", 0));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return out;
        InventoryMenu menu = mc.player.inventoryMenu;
        for (int i = 0; i < 41; i++) {
            ItemStack stack = menu.slots.get(REAL[i]).getItem();
            if (!stack.isEmpty()) {
                out[i] = new StackData(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                        identity(stack), stack.getCount());
            }
        }
        return out;
    }

    private static void load() {
        SAVED.clear();
        try {
            if (!Files.exists(FILE)) return;
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                String[] p = line.split("\\|", -1);
                if (p.length != 43) continue;
                String name = dec(p[0]), at = dec(p[1]);
                StackData[] slots = new StackData[41];
                boolean valid = true;
                for (int i = 0; i < 41; i++) {
                    if (p[i + 2].equals("-")) {
                        slots[i] = new StackData("", "", 0);
                    } else {
                        String[] v = p[i + 2].split("\\.", -1);
                        if (v.length != 3) { valid = false; break; }
                        try { slots[i] = new StackData(dec(v[0]), dec(v[1]), Integer.parseInt(v[2])); }
                        catch (RuntimeException badLine) { valid = false; break; }
                    }
                }
                if (valid) SAVED.put(name, new Saved(name, at, slots));
            }
        } catch (Exception e) {
            NextVisualsClient.LOGGER.error("Could not read NextVisuals loadouts", e);
        }
    }

    private static String enc(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
    private static String dec(String s) {
        return new String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8);
    }
    private static void persist() {
        try {
            Files.createDirectories(FILE.getParent());
            List<String> lines = new ArrayList<>();
            for (Saved saved : SAVED.values()) {
                StringBuilder line = new StringBuilder(enc(saved.name)).append('|').append(enc(saved.at));
                for (StackData slot : saved.slots) {
                    line.append('|').append(slot.empty() ? "-" : enc(slot.id) + "." + enc(slot.data) + "." + slot.count);
                }
                lines.add(line.toString());
            }
            Files.write(FILE, lines, StandardCharsets.UTF_8);
        } catch (Exception e) {
            NextVisualsClient.LOGGER.error("Could not save NextVisuals loadouts", e);
            notice = "Could not save loadouts";
        }
    }

    private static int maxStack(StackData stack) {
        try {
            return BuiltInRegistries.ITEM.get(net.minecraft.resources.Identifier.parse(stack.id))
                    .map(holder -> holder.value().getDefaultMaxStackSize()).orElse(64);
        } catch (Exception ignored) {
            return 64;
        }
    }

    private static List<Move> plan(StackData[] target, StackData[] current) {
        StackData[] simulated = current.clone();
        int[] counts = new int[41];
        for (int i = 0; i < 41; i++) counts[i] = simulated[i].count;
        List<Move> moves = new ArrayList<>();

        // First evacuate items that occupy a slot reserved for a different target item.
        for (int source = 0; source < 41; source++) {
            if (target[source].empty() || simulated[source].empty()
                    || target[source].key().equals(simulated[source].key())) continue;
            StackData wrong = simulated[source];
            int left = counts[source];

            for (int dest = 0; dest < 41 && left > 0; dest++) {
                if (dest == source || simulated[dest].empty()
                        || !simulated[dest].key().equals(wrong.key())
                        || (!target[dest].empty() && !target[dest].key().equals(wrong.key()))) continue;
                int amount = Math.min(left, Math.max(0, maxStack(wrong) - counts[dest]));
                if (amount > 0) {
                    moves.add(new Move(source, dest, amount));
                    counts[dest] += amount;
                    left -= amount;
                }
            }
            for (int dest = 0; dest < 41 && left > 0; dest++) {
                if (dest == source || !simulated[dest].empty()) continue;
                if (!target[dest].empty() && !target[dest].key().equals(wrong.key())) continue;
                int amount = Math.min(left, maxStack(wrong));
                if (amount > 0) {
                    moves.add(new Move(source, dest, amount));
                    simulated[dest] = wrong;
                    counts[dest] = amount;
                    left -= amount;
                }
            }
            counts[source] = left;
            if (left == 0) simulated[source] = new StackData("", "", 0);
        }

        // Then fill each target stack from matching items elsewhere in the inventory.
        for (int dest = 0; dest < 41; dest++) {
            if (target[dest].empty()) continue;
            if (!simulated[dest].empty() && !simulated[dest].key().equals(target[dest].key())) continue;
            int have = !simulated[dest].empty() ? counts[dest] : 0;
            int need = Math.max(0, target[dest].count - have);
            for (int source = 0; source < 41 && need > 0; source++) {
                if (source == dest || simulated[source].empty()
                        || !simulated[source].key().equals(target[dest].key())) continue;
                int amount = Math.min(need, counts[source]);
                if (amount <= 0) continue;
                moves.add(new Move(source, dest, amount));
                counts[source] -= amount;
                if (counts[source] == 0) simulated[source] = new StackData("", "", 0);
                if (simulated[dest].empty()) simulated[dest] = target[dest];
                counts[dest] += amount;
                need -= amount;
            }
        }
        return moves;
    }

    private static void apply(Saved target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null
                || mc.player.containerMenu != mc.player.inventoryMenu) {
            notice = "Open your own inventory first";
            return;
        }
        InventoryMenu menu = mc.player.inventoryMenu;
        if (!menu.getCarried().isEmpty()) {
            notice = "Empty your cursor first";
            return;
        }
        if (!activeMoves.isEmpty()) {
            notice = "Apply is already running";
            return;
        }
        activeMoves = plan(target.slots, capture());
        activeMoveIndex = 0;
        applyDelayTicks = 0;
        if (activeMoves.isEmpty()) {
            notice = "Already matches this loadout";
        } else {
            notice = "Applying: 0/" + activeMoves.size();
        }
    }

    /** Executes one planned transfer every two client ticks (approximately 100 ms). */
    public static void tickApply() {
        if (activeMoves.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened || mc.player == null || mc.gameMode == null
                || mc.player.containerMenu != mc.player.inventoryMenu
                || !mc.player.inventoryMenu.getCarried().isEmpty()) {
            activeMoves = List.of();
            activeMoveIndex = 0;
            applyDelayTicks = 0;
            notice = "Apply cancelled";
            return;
        }
        if (applyDelayTicks > 0) {
            applyDelayTicks--;
            return;
        }

        Move move = activeMoves.get(activeMoveIndex);
        InventoryMenu menu = mc.player.inventoryMenu;
        int from = REAL[move.from], to = REAL[move.to];
        mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, mc.player);
        for (int i = 0; i < move.amount; i++) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, to, 1, ClickType.PICKUP, mc.player);
        }
        if (!menu.getCarried().isEmpty()) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, mc.player);
        }

        activeMoveIndex++;
        if (activeMoveIndex >= activeMoves.size()) {
            int completed = activeMoves.size();
            activeMoves = List.of();
            activeMoveIndex = 0;
            applyDelayTicks = 0;
            notice = "Apply complete: " + completed + " moves";
        } else {
            notice = "Applying: " + activeMoveIndex + "/" + activeMoves.size();
            applyDelayTicks = 2;
        }
    }

    private static Map<String, Integer> missing(Saved target) {
        Map<String, Integer> have = new HashMap<>(), wanted = new LinkedHashMap<>();
        for (StackData stack : capture()) if (!stack.empty()) have.merge(stack.key(), stack.count, Integer::sum);
        for (StackData stack : target.slots) if (!stack.empty()) wanted.merge(stack.key(), stack.count, Integer::sum);
        Map<String, Integer> result = new LinkedHashMap<>();
        for (var entry : wanted.entrySet()) {
            int absent = entry.getValue() - have.getOrDefault(entry.getKey(), 0);
            if (absent > 0) result.put(entry.getKey(), absent);
        }
        return result;
    }

    private static int completeness(Saved target) {
        Map<String, Integer> have = new HashMap<>();
        for (StackData stack : capture()) if (!stack.empty()) have.merge(stack.key(), stack.count, Integer::sum);
        int total = 0, present = 0;
        Map<String, Integer> wanted = new HashMap<>();
        for (StackData stack : target.slots) if (!stack.empty()) wanted.merge(stack.key(), stack.count, Integer::sum);
        for (var entry : wanted.entrySet()) {
            total += entry.getValue();
            present += Math.min(entry.getValue(), have.getOrDefault(entry.getKey(), 0));
        }
        return total == 0 ? 100 : Math.min(100, present * 100 / total);
    }

    private static String itemLabel(String key) {
        int split = key.indexOf("::");
        String id = split < 0 ? key : key.substring(0, split);
        int colon = id.indexOf(':');
        if (colon >= 0) id = id.substring(colon + 1);
        return Arrays.stream(id.split("_")).map(part -> part.isEmpty() ? part
                : Character.toUpperCase(part.charAt(0)) + part.substring(1))
                .reduce((a, b) -> a + " " + b).orElse(id);
    }

    private static void layout(int screenW, int screenH, int left, int top, int invW) {
        int right = left + invW + GAP;
        panelX = right + PANEL_W <= screenW - 4 ? right : left - GAP - PANEL_W;
        panelX = Math.max(4, Math.min(screenW - PANEL_W - 4, panelX));
        panelY = Math.max(4, Math.min(screenH - PANEL_H - 4, top));
    }

    public static void render(GuiGraphics g, Font font, int screenW, int screenH,
                              int left, int top, int invW, int mouseX, int mouseY) {
        if (!opened) open();
        if (Minecraft.getInstance().player == null
                || Minecraft.getInstance().player.containerMenu != Minecraft.getInstance().player.inventoryMenu) return;
        layout(screenW, screenH, left, top, invW);
        int x = panelX, y = panelY;
        g.fill(x - 2, y - 2, x + PANEL_W + 2, y + PANEL_H + 2, 0xFF8D55E8);
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF20B0818);
        g.fill(x + 1, y + 1, x + PANEL_W - 1, y + 2, 0xFFD8A4FF);
        g.fill(x + 1, y + PANEL_H - 2, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF6334A8);
        g.fill(x + 1, y + 1, x + 2, y + PANEL_H - 1, 0xFFB56CFF);
        g.fill(x + PANEL_W - 2, y + 1, x + PANEL_W - 1, y + PANEL_H - 1, 0xFF6334A8);

        g.drawString(font, "L", x + 8, y + 7, 0xFFFFD7FF, true);
        g.drawString(font, "LOADOUTS", x + 20, y + 7, 0xFFF1C8FF, true);
        g.drawString(font, "INVENTORY PRESETS", x + 8, y + 19, 0xFF9E83C7, false);
        g.fill(x + 8, y + 30, x + PANEL_W - 8, y + 31, 0xFF49306C);

        int first = scroll, rowY = y + 35, rowH = 19, visible = 3;
        List<Saved> list = new ArrayList<>(SAVED.values());
        for (int i = 0; i < visible && first + i < list.size(); i++) {
            int index = first + i, ry = rowY + i * rowH;
            Saved saved = list.get(index);
            boolean active = index == selected;
            if (active) {
                g.fill(x + 6, ry, x + PANEL_W - 6, ry + 17, 0xAA59318A);
                g.fill(x + 6, ry, x + 8, ry + 17, 0xFFE6B6FF);
            } else {
                g.fill(x + 6, ry, x + PANEL_W - 6, ry + 17, 0x55261B3A);
            }
            drawRing(g, x + 17, ry + 8, completeness(saved));
            String name = saved.name.length() > 15 ? saved.name.substring(0, 14) + "…" : saved.name;
            g.drawString(font, name, x + 29, ry + 5, active ? 0xFFFFFFFF : 0xFFD7C6EF, true);
        }
        if (list.isEmpty()) g.drawString(font, "No saved loadouts", x + 9, rowY + 5, 0xFF9D8BC8, false);

        g.fill(x + 8, y + 94, x + PANEL_W - 8, y + 95, 0xFF39264F);
        String summary = "Select a loadout";
        if (selected >= 0 && selected < list.size()) {
            Map<String, Integer> absent = missing(list.get(selected));
            if (absent.isEmpty()) summary = "Complete  •  nothing missing";
            else {
                var firstMissing = absent.entrySet().iterator().next();
                summary = "Missing: x" + firstMissing.getValue() + " " + itemLabel(firstMissing.getKey());
                if (absent.size() > 1) summary += " +" + (absent.size() - 1) + " types";
            }
        }
        drawFit(g, font, summary, x + 8, y + 101, PANEL_W - 16, 0xFFE8D5FF);
        if (!notice.isEmpty()) drawFit(g, font, notice, x + 8, y + 113, PANEL_W - 16, 0xFFBCA3DF);

        button(g, font, x + 7, y + 126, 67, 17, "Save As", true);
        button(g, font, x + 78, y + 126, 67, 17, "Apply", selected >= 0 && selected < list.size());
        button(g, font, x + 7, y + 146, 67, 17, "Overwrite", selected >= 0 && selected < list.size());
        button(g, font, x + 78, y + 146, 67, 17, "Delete", selected >= 0 && selected < list.size());
        if (mouseX >= x && mouseX < x + PANEL_W && mouseY >= y && mouseY < y + PANEL_H) {
            g.fill(mouseX - 1, mouseY - 1, mouseX + 2, mouseY + 2, 0x99F0C8FF);
        }
    }

    private static void drawRing(GuiGraphics g, int cx, int cy, int percent) {
        int lit = Math.max(0, Math.min(12, (percent * 12 + 99) / 100));
        int[][] points = {{0,-5},{3,-4},{5,-1},{5,2},{3,5},{0,6},{-3,5},{-5,2},{-5,-1},{-3,-4},{-1,-5},{1,5}};
        for (int i = 0; i < 12; i++) {
            int color = i < lit ? 0xFFE6B6FF : 0xFF55436C;
            g.fill(cx + points[i][0], cy + points[i][1], cx + points[i][0] + 2, cy + points[i][1] + 2, color);
        }
    }

    private static void button(GuiGraphics g, Font font, int x, int y, int w, int h, String label, boolean enabled) {
        g.fill(x, y, x + w, y + h, enabled ? 0xFF55317D : 0xFF241A36);
        g.fill(x, y, x + w, y + 1, enabled ? 0xFFE0B4FF : 0xFF60477C);
        g.drawCenteredString(font, label, x + w / 2, y + 5, enabled ? 0xFFFFFFFF : 0xFF796B91);
    }

    private static void drawFit(GuiGraphics g, Font font, String value, int x, int y, int max, int color) {
        String text = value;
        while (!text.isEmpty() && font.width(text) > max) text = text.substring(0, text.length() - 1);
        if (!text.equals(value) && text.length() > 2) text = text.substring(0, text.length() - 1) + "…";
        g.drawString(font, text, x, y, color, false);
    }

    public static boolean mouseClicked(double mx, double my, int button) {
        if (!opened || button != 0 || mx < panelX || mx >= panelX + PANEL_W
                || my < panelY || my >= panelY + PANEL_H) return false;
        int x = panelX, y = panelY;
        List<String> names = new ArrayList<>(SAVED.keySet());
        if (my >= y + 35 && my < y + 92) {
            int row = (int) ((my - (y + 35)) / 19) + scroll;
            if (row >= 0 && row < names.size()) selected = row;
            return true;
        }
        if (my >= y + 126 && my < y + 164) {
            if (mx >= x + 7 && mx < x + 74 && my < y + 144) {
                String name = "Loadout " + (SAVED.size() + 1);
                int suffix = 2;
                while (SAVED.containsKey(name)) name = "Loadout " + (SAVED.size() + suffix++);
                SAVED.put(name, new Saved(name, DATE.format(LocalDateTime.now()), capture()));
                persist();
                selected = new ArrayList<>(SAVED.keySet()).indexOf(name);
                notice = "Saved " + name;
                return true;
            }
            if (selected >= 0 && selected < names.size()) {
                String name = names.get(selected);
                if (mx >= x + 78 && mx < x + 145 && my < y + 144) {
                    apply(SAVED.get(name));
                    return true;
                }
                if (mx >= x + 7 && mx < x + 74 && my >= y + 146) {
                    SAVED.put(name, new Saved(name, DATE.format(LocalDateTime.now()), capture()));
                    persist();
                    notice = "Overwritten " + name;
                    return true;
                }
                if (mx >= x + 78 && mx < x + 145 && my >= y + 146) {
                    SAVED.remove(name);
                    persist();
                    selected = Math.min(selected, SAVED.size() - 1);
                    notice = "Deleted " + name;
                    return true;
                }
            }
            return true;
        }
        return true;
    }

    public static boolean mouseScrolled(double mx, double my, double delta) {
        if (!opened || mx < panelX || mx >= panelX + PANEL_W || my < panelY + 34 || my >= panelY + 94) return false;
        int max = Math.max(0, SAVED.size() - 3);
        scroll = Math.max(0, Math.min(max, scroll + (delta < 0 ? 1 : -1)));
        return true;
    }
}
