package de.itemsize;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.function.Consumer;

public class ItemSizeScreen extends Screen {
    private static final int CELL = 22, SIDE = 150;
    private static final int BG = 0xF0101216, PANEL = 0xFF181B21, CARD = 0xFF22262E, HOVER = 0xFF2E333D;
    private static final int TEXT = 0xFFF1F3F5, MUTED = 0xFF8B929E;
    private static final String[] TABS = {"Alle", "Blöcke", "Items", "Angepasst"};
    private static final String[] MARKER = {"Aus", "Angepasste", "Alle"};

    private record Area(int x, int y, int w, int h, Consumer<Integer> action, boolean drag) {
        boolean has(int mx, int my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    private final List<Item> all = Registries.ITEM.stream().filter(i -> i != Items.AIR).toList();
    private final List<Area> areas = new ArrayList<>();
    private List<Item> shown = all;
    private Item selected;
    private String query = "";
    private Area dragging;
    private int tab, scroll, left, top, w, h, cols, rows, mouseX, mouseY;
    private boolean confirmReset, general;

    private static final int[][] THEMES = {
            {0xFF43E6B0, 0xFF2F8CFF}, {0xFF4DD0FF, 0xFF5B5BF0}, {0xFFB36BFF, 0xFF5E5CFF}, {0xFFFF6FB5, 0xFF9B5CFF},
            {0xFFFF5F6D, 0xFFB0246E}, {0xFFFFB347, 0xFFFF4F7B}, {0xFFFFE066, 0xFFFF9233}, {0xFFD5DBE5, 0xFF6C768A}};
    private final Map<String, Float> glow = new HashMap<>();

    private static int[] theme() {
        return THEMES[Math.floorMod(Config.data.theme, THEMES.length)];
    }

    private static int accent() {
        return theme()[0];
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int ca = a >>> shift & 255, cb = b >>> shift & 255;
            result |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return result;
    }

    /** Abgerundetes Rechteck mit Farbverlauf von links nach rechts oder von oben nach unten. */
    private void round(DrawContext ctx, int x, int y, int bw, int bh, int r, int from, int to, boolean sideways) {
        r = Math.min(r, Math.min(bw, bh) / 2);
        int length = sideways ? bw : bh;
        for (int i = 0; i < length; i++) {
            int edge = Math.min(i, length - 1 - i), inset = 0;
            if (edge < r) {
                double d = r - edge - 0.5;
                inset = (int) Math.round(r - Math.sqrt(r * r - d * d));
            }
            int color = mix(from, to, length > 1 ? i / (float) (length - 1) : 0);
            if (sideways) ctx.fill(x + i, y + inset, x + i + 1, y + bh - inset, color);
            else ctx.fill(x + inset, y + i, x + bw - inset, y + i + 1, color);
        }
    }

    public ItemSizeScreen() {
        super(Text.literal("Item Size"));
    }

    @Override
    protected void init() {
        w = Math.min(width - 16, 440);
        h = Math.min(height - 16, 250);
        left = (width - w) / 2;
        top = (height - h) / 2;
        cols = (w - SIDE - 24) / CELL;
        rows = (h - 62) / CELL;
        if (selected == null) {
            ItemStack held = client.player.getMainHandStack();
            selected = held.isEmpty() ? all.get(0) : held.getItem();
        }
        TextFieldWidget search = new TextFieldWidget(textRenderer, left + 16, top + 13, cols * CELL - 12, 12, Text.literal("Suche"));
        search.setDrawsBackground(false);
        search.setPlaceholder(Text.literal("Item suchen..."));
        search.setText(query);
        search.setChangedListener(text -> { query = text; filter(); });
        addDrawableChild(search);
        setInitialFocus(search);
        filter();
    }

    private void filter() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        shown = all.stream()
                .filter(i -> tab == 0 || tab == 1 && i instanceof BlockItem || tab == 2 && !(i instanceof BlockItem)
                        || tab == 3 && Config.isCustom(i))
                .filter(i -> Config.id(i).contains(q)
                        || new ItemStack(i).getName().getString().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        scroll = 0;
    }

    private int maxScroll() {
        return Math.max(0, (shown.size() + cols - 1) / cols - rows);
    }

    private void box(DrawContext ctx, int x, int y, int bw, int bh, int color) {
        round(ctx, x, y, bw, bh, 5, color, color, false);
    }

    private void button(DrawContext ctx, int x, int y, int bw, String label, boolean active, Runnable action) {
        Area area = new Area(x, y, bw, 17, mx -> action.run(), false);
        areas.add(area);
        // weiches Einblenden beim Drüberfahren
        String key = x + ":" + y;
        float hover = glow.getOrDefault(key, 0f);
        hover += ((area.has(mouseX, mouseY) ? 1f : 0f) - hover) * 0.25f;
        glow.put(key, hover);
        round(ctx, x - 1, y - 1, bw + 2, 19, 7, mix(0x30FFFFFF, theme()[0], hover),
                mix(0x14FFFFFF, theme()[1], hover), true);
        if (active) {
            round(ctx, x, y, bw, 17, 6, theme()[0], theme()[1], true);
        } else {
            round(ctx, x, y, bw, 17, 6, mix(0xFF2B303B, theme()[0], hover * 0.25f), 0xFF1D2129, false);
        }
        ctx.drawText(textRenderer, label, x + (bw - textRenderer.getWidth(label)) / 2, y + 5, active ? 0xFFFFFFFF : TEXT, active);
    }

    private void toggle(DrawContext ctx, int x, int y, int bw, String label, boolean on, Runnable action) {
        areas.add(new Area(x, y, bw, 17, mx -> action.run(), false));
        round(ctx, x, y, bw, 17, 6, 0xFF2B303B, 0xFF1D2129, false);
        ctx.drawText(textRenderer, label, x + 7, y + 5, TEXT, false);
        round(ctx, x + bw - 30, y + 3, 25, 11, 6, on ? theme()[0] : 0xFF454B57, on ? theme()[1] : 0xFF454B57, true);
        round(ctx, x + bw - (on ? 15 : 29), y + 4, 9, 9, 5, 0xFFFFFFFF, 0xFFD9DEE7, false);
    }

    private void slider(DrawContext ctx, int x, int y, int bw, String label, float value, Consumer<Float> set) {
        String number = String.format(Locale.GERMANY, "%.2fx", value);
        ctx.drawText(textRenderer, label, x, y, MUTED, false);
        ctx.drawText(textRenderer, number, x + bw - textRenderer.getWidth(number), y, TEXT, false);
        int knob = x + Math.round((value - Config.MIN) / (Config.MAX - Config.MIN) * (bw - 10));
        round(ctx, x, y + 13, bw, 5, 3, 0xFF2B303B, 0xFF2B303B, false);
        round(ctx, x, y + 13, knob - x + 6, 5, 3, theme()[0], theme()[1], true);
        round(ctx, knob, y + 10, 11, 11, 6, theme()[0], theme()[1], false);
        round(ctx, knob + 2, y + 12, 7, 7, 4, 0xFFFFFFFF, 0xFFE3E8F0, false);
        areas.add(new Area(x, y + 8, bw, 14, mx -> {
            float t = Math.max(0, Math.min(1, (mx - x - 5) / (float) (bw - 10)));
            set.accept(Math.round((Config.MIN + t * (Config.MAX - Config.MIN)) * 20) / 20f);
        }, true));
    }

    private void themes(DrawContext ctx, int x, int y, int bw) {
        ctx.drawText(textRenderer, "GUI-Design", x, y, MUTED, false);
        int step = bw / THEMES.length;
        for (int i = 0; i < THEMES.length; i++) {
            int index = i, sx = x + i * step;
            if (THEMES[i] == theme()) round(ctx, sx - 1, y + 10, step, 14, 6, TEXT, TEXT, false);
            round(ctx, sx + 1, y + 12, step - 4, 10, 4, THEMES[i][0], THEMES[i][1], false);
            areas.add(new Area(sx, y + 10, step, 14, m -> Config.data.theme = index, false));
        }
    }

    private void swatches(DrawContext ctx, int x, int y, int bw, String label, int current, Consumer<Integer> set) {
        ctx.drawText(textRenderer, label, x, y, MUTED, false);
        int step = bw / Config.COLORS.length;
        for (int i = 0; i < Config.COLORS.length; i++) {
            int index = i, sx = x + i * step;
            if (i == Math.floorMod(current, Config.COLORS.length)) box(ctx, sx - 1, y + 10, step, 14, TEXT);
            box(ctx, sx + 1, y + 12, step - 4, 10, Config.COLORS[i]);
            areas.add(new Area(sx, y + 10, step, 14, m -> set.accept(index), false));
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        int a = theme()[0], b = theme()[1];
        // Schatten, langsam pulsierender Rand, eingefärbter Hintergrund
        round(ctx, left - 4, top - 1, w + 8, h + 8, 12, 0x50000000, 0x50000000, false);
        float wave = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 900.0);
        round(ctx, left - 1, top - 1, w + 2, h + 2, 10, mix(a, b, wave), mix(b, a, wave), true);
        round(ctx, left, top, w, h, 9, mix(0xFF12141B, a, 0.20f), mix(0xFF0D0F15, b, 0.20f), false);
        round(ctx, left + w - SIDE - 4, top + 4, SIDE, h - 8, 8, mix(0xF0181B23, a, 0.10f), mix(0xF0141720, b, 0.14f), false);
        round(ctx, left + 7, top + 7, cols * CELL + 2, 20, 8, a, b, true);
        round(ctx, left + 8, top + 8, cols * CELL, 18, 7, 0xFF171A22, 0xFF171A22, false);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        if (dragging != null) dragging.action().accept(mx);
        areas.clear();
        super.render(ctx, mx, my, delta);

        int tabWidth = cols * CELL / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(ctx, left + 8 + i * tabWidth, top + 31, tabWidth - 3, TABS[i], tab == i,
                    () -> { tab = index; filter(); });
        }

        Item hover = null;
        for (int i = scroll * cols; i < Math.min(shown.size(), (scroll + rows) * cols); i++) {
            Item item = shown.get(i);
            int x = left + 8 + (i % cols) * CELL, y = top + 52 + (i / cols - scroll) * CELL;
            Area area = new Area(x, y, CELL - 2, CELL - 2, m -> { selected = item; general = false; }, false);
            areas.add(area);
            if (area.has(mx, my)) hover = item;
            if (item == selected) round(ctx, x - 1, y - 1, CELL, CELL, 6, theme()[0], theme()[1], false);
            box(ctx, x, y, CELL - 2, CELL - 2, area.has(mx, my) ? HOVER : CARD);
            ctx.drawItem(new ItemStack(item), x + 2, y + 2);
            if (Config.isCustom(item)) box(ctx, x + CELL - 7, y + 1, 4, 4, accent());
        }
        if (shown.isEmpty()) ctx.drawText(textRenderer, "Nichts gefunden", left + 10, top + 58, MUTED, false);
        if (maxScroll() > 0) {
            int track = rows * CELL - 2, thumb = Math.max(10, track * rows / (rows + maxScroll()));
            box(ctx, left + 10 + cols * CELL, top + 52 + (track - thumb) * scroll / maxScroll(), 3, thumb, MUTED);
        }

        int x = left + w - SIDE + 4, bw = SIDE - 16, half = (bw - 3) / 2, bottom = top + h - 8;
        button(ctx, x, top + 8, half, "Item", !general, () -> general = false);
        button(ctx, x + half + 3, top + 8, half, "Allgemein", general, () -> general = true);
        if (general) {
            toggle(ctx, x, top + 30, bw, "Mod aktiv", Config.data.enabled,
                    () -> Config.data.enabled = !Config.data.enabled);
            slider(ctx, x, top + 52, bw, "Standardgröße", Config.data.global, v -> Config.data.global = v);
            button(ctx, x, top + 75, bw, "Hitbox: " + MARKER[Math.floorMod(Config.data.marker, 3)], false,
                    () -> Config.data.marker = (Config.data.marker + 1) % 3);
            swatches(ctx, x, top + 97, bw, "Hitbox-Farbe", Config.data.hitColor, i -> Config.data.hitColor = i);
            themes(ctx, x, top + 126, bw);
            button(ctx, x, bottom - 39, bw, confirmReset ? "Sicher? Nochmal!" : "Alles zurücksetzen", false, () -> {
                if (confirmReset) {
                    Config.data = new Config.Data();
                    filter();
                }
                confirmReset = !confirmReset;
            });
        } else {
            Item current = selected;
            String id = Config.id(current);
            ItemStack stack = new ItemStack(current);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + bw / 2f - 12, top + 29);
            ctx.getMatrices().scale(1.5f, 1.5f);
            ctx.drawItem(stack, 0, 0);
            ctx.getMatrices().popMatrix();
            String name = textRenderer.trimToWidth(stack.getName().getString(), bw);
            ctx.drawCenteredTextWithShadow(textRenderer, name, x + bw / 2, top + 57, TEXT);
            slider(ctx, x, top + 71, bw, "Größe", Config.scale(current), v -> Config.data.items.put(id, v));
            float[] presets = {0.5f, 1f, 2f, 3f};
            String[] labels = {"0,5x", "1x", "2x", "3x"};
            for (int i = 0; i < 4; i++) {
                float value = presets[i];
                button(ctx, x + i * (bw + 3) / 4, top + 94, (bw + 3) / 4 - 3, labels[i], false,
                        () -> Config.data.items.put(id, value));
            }
            boolean on = Config.hitbox(current);
            toggle(ctx, x, top + 114, bw, "Hitbox", on,
                    () -> Config.data.hitboxes.put(id, !on));
            swatches(ctx, x, top + 135, bw, "Hitbox-Farbe", Config.colorIndex(current), i -> Config.data.colors.put(id, i));
            button(ctx, x, bottom - 39, bw, "Item zurücksetzen", false, () -> {
                Config.data.items.remove(id);
                Config.data.hitboxes.remove(id);
                Config.data.colors.remove(id);
            });
        }
        button(ctx, x, bottom - 20, bw, "Fertig", true, this::close);

        if (hover != null) ctx.drawTooltip(textRenderer, new ItemStack(hover).getName(), mx, my);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (Area area : areas) {
                if (area.has(mouseX, mouseY)) {
                    area.action().accept(mouseX);
                    if (area.drag()) dragging = area;
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
