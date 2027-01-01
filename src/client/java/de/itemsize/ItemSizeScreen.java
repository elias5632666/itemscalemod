package de.itemsize;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.function.Consumer;

public class ItemSizeScreen extends Screen {
    private static final int CELL = 22, SIDE = 150;
    private static final int TEXT = 0xFFF1F3F5, MUTED = 0xFF8B929E;
    private static final String[] TABS = {"Alle", "Angepasst", "Himmel"};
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
    private final Shapes shapes = new Shapes();
    private final Map<Item, ItemStack> stacks = new HashMap<>();
    private long lastFrame = System.nanoTime();
    private float frameSeconds;
    private int tab, scroll, left, top, w, h, cols, rows, mouseX, mouseY;
    private static final int ITEM = 0, GENERAL = 1, PRESETS = 2;
    private int panel = ITEM;
    private boolean confirmReset, confirmDelete;
    private TextFieldWidget search, nameField;
    private String heading = "x16 Essentials";
    private int titleWidth;

    private static final int[][] THEMES = {
            {0xFF43E6B0, 0xFF2F8CFF}, {0xFF4DD0FF, 0xFF5B5BF0}, {0xFFB36BFF, 0xFF5E5CFF}, {0xFFFF6FB5, 0xFF9B5CFF},
            {0xFFFF5F6D, 0xFFB0246E}, {0xFFFFB347, 0xFFFF4F7B}, {0xFFFFE066, 0xFFFF9233}, {0xFFD5DBE5, 0xFF6C768A},
            {0xFFA8FF60, 0xFF12B886}, {0xFF00F5D4, 0xFF9B5DE5}, {0xFF00C6FF, 0xFF0052D4}, {0xFFFF9A9E, 0xFFFF6FD8},
            {0xFFFF4B2B, 0xFF8E0E00}, {0xFFF7971E, 0xFF7B2FF7}, {0xFF30E8BF, 0xFFFF8235}, {0xFFFC466B, 0xFF3F5EFB},
            // ab hier neu in 1.7 (hinten angehängt, damit die gespeicherte Auswahl gleich bleibt)
            {0xFFFF0080, 0xFF7928CA}, {0xFF00DBDE, 0xFFFC00FF}, {0xFFF9D423, 0xFFFF4E50}, {0xFF56CCF2, 0xFF2F80ED},
            {0xFFB4EC51, 0xFF429321}, {0xFFFDBB2D, 0xFF22C1C3}, {0xFFEE9CA7, 0xFF8E54E9}, {0xFF12C2E9, 0xFFF64F59},
            {0xFFFFD700, 0xFFB8860B}, {0xFFE0FFFF, 0xFF4FACFE}, {0xFF7F00FF, 0xFFE100FF}, {0xFF00FF87, 0xFF60EFFF},
            {0xFFFF512F, 0xFFDD2476}, {0xFFFFAFBD, 0xFFFFC3A0}, {0xFF39FF14, 0xFF00B3FF}, {0xFFFF3CAC, 0xFF2BD2FF},
            // neu in 1.8
            {0xFFFF0000, 0xFF2B2B2B}, {0xFF00F5A0, 0xFF00D9F5}, {0xFFF83600, 0xFFF9D423}, {0xFF667EEA, 0xFF764BA2},
            {0xFFFFFFFF, 0xFF5A5F6B}, {0xFFFF9A9E, 0xFFA18CD1}, {0xFF13F1FC, 0xFF0470DC}, {0xFFC6FFDD, 0xFFF7797D},
            {0xFFFC5C7D, 0xFF6A82FB}, {0xFF11998E, 0xFF38EF7D}, {0xFFDA22FF, 0xFF9733EE}, {0xFFFFE259, 0xFFFFA751}};
    private static final String[] SLOTS = {"Design", "Bunt", "Dunkel"};
    private final Map<String, Float> glow = new HashMap<>();

    private static int[] theme() {
        return THEMES[Math.floorMod(Config.data.theme, THEMES.length)];
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int ca = a >>> shift & 255, cb = b >>> shift & 255;
            result |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return result;
    }

    private void round(DrawContext ctx, int x, int y, int bw, int bh, int r, int from, int to, boolean sideways) {
        shapes.draw(ctx, x, y, bw, bh, Math.min(r, bw > 200 && bh > 100 ? 6 : 3), from, to, sideways, false, 1f);
    }

    private int boldWidth(String text) {
        return textRenderer.getWidth(Text.literal(text).formatted(Formatting.BOLD));
    }

    /** Text mit wanderndem Farbverlauf; white hellt die Farben für die Lesbarkeit auf. */
    private void gradientText(DrawContext ctx, String text, int x, int y, float white, boolean bold) {
        double time = System.currentTimeMillis() / 600.0;
        for (int i = 0; i < text.length(); ) {
            int length = Character.charCount(text.codePointAt(i));
            Text letter = bold ? Text.literal(text.substring(i, i + length)).formatted(Formatting.BOLD)
                    : Text.literal(text.substring(i, i + length));
            float t = 0.5f + 0.5f * (float) Math.sin(time - i * 0.45);
            ctx.drawText(textRenderer, letter, x, y, mix(mix(theme()[0], theme()[1], t), 0xFFFFFFFF, white), true);
            x += textRenderer.getWidth(letter);
            i += length;
        }
    }

    public ItemSizeScreen() {
        super(Text.literal("x16 Essentials"));
    }

    @Override
    protected void init() {
        w = Math.min(width - 16, 440);
        h = Math.min(height - 16, 270);
        left = (width - w) / 2;
        top = (height - h) / 2;
        cols = (w - SIDE - 24) / CELL;
        rows = (h - 62) / CELL;
        if (selected == null) {
            ItemStack held = client.player.getMainHandStack();
            selected = held.isEmpty() ? all.get(0) : held.getItem();
        }
        // Auf sehr schmalen Fenstern nur die Kurzform, damit die Suche Platz behält
        heading = "x16 Essentials";
        if (boldWidth(heading) + 16 > cols * CELL - 80) heading = "x16";
        titleWidth = boldWidth(heading) + 16;
        search = new TextFieldWidget(textRenderer, left + 20 + titleWidth, top + 13, cols * CELL - 16 - titleWidth, 12, Text.literal("Suche"));
        search.setDrawsBackground(false);
        search.setPlaceholder(Text.literal("Item suchen..."));
        search.setText(query);
        search.setChangedListener(text -> { query = text; filter(); });
        addDrawableChild(search);
        nameField = new TextFieldWidget(textRenderer, left + w - SIDE + 10, top + 144, SIDE - 28, 12, Text.literal("Preset-Name"));
        nameField.setDrawsBackground(false);
        nameField.setMaxLength(20);
        nameField.setPlaceholder(Text.literal("Preset-Name..."));
        nameField.setText(Config.preset().name);
        nameField.setChangedListener(text -> Config.preset().name = text);
        nameField.visible = panel == PRESETS;
        addDrawableChild(nameField);
        setInitialFocus(search);
        filter();
    }

    private void open(int target) {
        panel = target;
        confirmReset = false;
        confirmDelete = false;
        nameField.visible = panel == PRESETS;
        setFocused(search);
    }

    /** Nach jedem Wechsel: Namensfeld und Item-Liste auf das aktive Preset bringen. */
    private void presetChanged() {
        confirmReset = false;
        confirmDelete = false;
        nameField.setText(Config.preset().name);
        filter();
    }

    private void presets(DrawContext ctx, int x, int bw, int bottom) {
        for (int i = 0; i < Config.data.presets.size(); i++) {
            int index = i;
            String label = textRenderer.trimToWidth(Config.presetName(i), bw - 10);
            button(ctx, x, top + 29 + i * 18, bw, label, i == Config.data.active, () -> {
                Config.select(index);
                presetChanged();
            });
        }
        int half = (bw - 3) / 2;
        boolean full = Config.data.presets.size() >= Config.MAX_PRESETS;
        button(ctx, x, top + 159, half, full ? "Voll" : "Neu", false, () -> {
            Config.addPreset(false);
            presetChanged();
        });
        button(ctx, x + half + 3, top + 159, half, full ? "Voll" : "Kopieren", false, () -> {
            Config.addPreset(true);
            presetChanged();
        });
        String delete = Config.data.presets.size() <= 1 ? "Letztes Preset"
                : confirmDelete ? "Sicher? Nochmal!" : "Preset löschen";
        button(ctx, x, bottom - 39, bw, delete, false, () -> {
            if (Config.data.presets.size() <= 1) return;
            if (confirmDelete) {
                Config.deletePreset();
                presetChanged();
            } else {
                confirmDelete = true;
            }
        });
    }

    private void filter() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        skies = java.util.stream.IntStream.range(0, Skies.ALL.length)
                .filter(i -> Skies.ALL[i].name().toLowerCase(Locale.ROOT).contains(q)).boxed().toList();
        shown = all.stream()
                .filter(i -> tab == 0 || Config.isCustom(i))
                .filter(i -> Config.id(i).contains(q)
                        || new ItemStack(i).getName().getString().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        scroll = 0;
    }

    private static final int SKY = 2;
    private java.util.List<Integer> skies = java.util.List.of();

    private int skyCols() {
        return cols * CELL >= 190 ? 3 : 2;
    }

    private int skyRows() {
        return rows * CELL / 26;
    }

    /** Kacheln mit Vorschau: oben Himmelsfarbe, unten Horizont. */
    private void skyGrid(DrawContext ctx, int mx, int my) {
        int per = skyCols(), tile = cols * CELL / per;
        for (int i = scroll * per; i < Math.min(skies.size(), (scroll + skyRows()) * per); i++) {
            int index = skies.get(i);
            Skies.Sky sky = Skies.ALL[index];
            int x = left + 8 + i % per * tile, y = top + 53 + (i / per - scroll) * 26;
            Area area = new Area(x, y, tile - 3, 23, m -> Config.preset().sky = index, false);
            areas.add(area);
            if (index == Config.preset().sky) round(ctx, x - 1, y - 1, tile - 1, 25, 3, TEXT, TEXT, false);
            round(ctx, x, y, tile - 3, 23, 3, sky.top(), sky.horizon(), false);
            if (sky.stars() > 0.4f) {
                for (int dot = 0; dot < 5; dot++) ctx.fill(x + 7 + dot * 17 % (tile - 14), y + 3 + dot * 3 % 7,
                        x + 8 + dot * 17 % (tile - 14), y + 4 + dot * 3 % 7, 0xC0FFFFFF);
            }
            if (area.has(mx, my)) shapes.draw(ctx, x, y, tile - 3, 23, 3, 0xFFFFFFFF, 0xFFFFFFFF, false, false, 0.2f);
            String label = textRenderer.trimToWidth(sky.name(), tile - 7);
            ctx.drawText(textRenderer, label, x + (tile - 3 - textRenderer.getWidth(label)) / 2, y + 12, 0xFFFFFFFF, true);
        }
    }

    private int maxScroll() {
        if (tab == SKY) return Math.max(0, (skies.size() + skyCols() - 1) / skyCols() - skyRows());
        return Math.max(0, (shown.size() + cols - 1) / cols - rows);
    }

    private void box(DrawContext ctx, int x, int y, int bw, int bh, int color) {
        round(ctx, x, y, bw, bh, bh / 2, color, color, false);
    }

    /** Pille mit Glanz, beim Drüberfahren weich aufleuchtend. */
    private void bubble(DrawContext ctx, int x, int y, int bw, boolean active, boolean over) {
        String key = x + ":" + y;
        float hover = glow.getOrDefault(key, 0f);
        hover += ((over ? 1f : 0f) - hover) * Math.min(1f, frameSeconds * 14f);
        glow.put(key, hover);
        int a = theme()[0], b = theme()[1];
        shapes.draw(ctx, x - 1, y - 1, bw + 2, 19, 4, a, b, true, false, 0.8f * hover);
        round(ctx, x, y, bw, 17, 3, active ? a : mix(0xFF1A1C25, a, 0.10f), active ? b : mix(0xFF1A1C25, b, 0.14f), true);
        if (!active) round(ctx, x + 3, y + 15, bw - 6, 1, 0, a, b, true);
    }

    private void button(DrawContext ctx, int x, int y, int bw, String label, boolean active, Runnable action) {
        Area area = new Area(x, y, bw, 17, mx -> action.run(), false);
        areas.add(area);
        bubble(ctx, x, y, bw, active, area.has(mouseX, mouseY));
        ctx.drawText(textRenderer, label, x + (bw - textRenderer.getWidth(label)) / 2, y + 5, 0xFFFFFFFF, true);
    }

    private void toggle(DrawContext ctx, int x, int y, int bw, String label, boolean on, Runnable action) {
        Area area = new Area(x, y, bw, 17, mx -> action.run(), false);
        areas.add(area);
        bubble(ctx, x, y, bw, false, area.has(mouseX, mouseY));
        ctx.drawText(textRenderer, label, x + 8, y + 5, TEXT, true);
        round(ctx, x + bw - 30, y + 3, 26, 11, 6, on ? theme()[0] : 0xFF454B57, on ? theme()[1] : 0xFF454B57, true);
        round(ctx, x + bw - (on ? 14 : 29), y + 4, 9, 9, 5, 0xFFFFFFFF, 0xFFD9DEE7, false);
    }

    private void slider(DrawContext ctx, int x, int y, int bw, String label, float value, Consumer<Float> set) {
        String number = String.format(Locale.GERMANY, "%.2fx", value);
        gradientText(ctx, label, x, y, 0.45f, false);
        ctx.drawText(textRenderer, number, x + bw - textRenderer.getWidth(number), y, TEXT, false);
        int knob = x + Math.round((value - Config.MIN) / (Config.MAX - Config.MIN) * (bw - 10));
        round(ctx, x, y + 13, bw, 5, 3, 0x60000000, 0x60000000, false);
        ctx.enableScissor(x, y + 13, knob + 6, y + 18);
        round(ctx, x, y + 13, bw, 5, 3, theme()[0], theme()[1], true);
        ctx.disableScissor();
        round(ctx, knob, y + 10, 11, 11, 6, theme()[0], theme()[1], false);
        round(ctx, knob + 2, y + 12, 7, 7, 4, 0xFFFFFFFF, 0xFFE3E8F0, false);
        areas.add(new Area(x, y + 8, bw, 14, mx -> {
            float t = Math.max(0, Math.min(1, (mx - x - 5) / (float) (bw - 10)));
            set.accept(Math.round((Config.MIN + t * (Config.MAX - Config.MIN)) * 20) / 20f);
        }, true));
    }

    private void themes(DrawContext ctx, int x, int y, int bw) {
        gradientText(ctx, "GUI-Design", x, y, 0.45f, false);
        int perRow = 11, step = bw / perRow;
        for (int i = 0; i < THEMES.length; i++) {
            int index = i, sx = x + i % perRow * step, sy = y + 9 + i / perRow * 9;
            if (THEMES[i] == theme()) round(ctx, sx, sy, 12, 9, 2, TEXT, TEXT, false);
            round(ctx, sx + 1, sy + 1, 10, 7, 2, THEMES[i][0], THEMES[i][1], false);
            areas.add(new Area(sx, sy, step, 9, m -> Config.data.theme = index, false));
        }
    }

    private void swatches(DrawContext ctx, int x, int y, int bw, String label, int current, Consumer<Integer> set) {
        gradientText(ctx, label, x, y, 0.45f, false);
        int step = bw / 8;
        for (int i = 0; i < Config.COLORS.length; i++) {
            int index = i, sx = x + i % 8 * step, sy = y + 10 + i / 8 * 11;
            if (i == Math.floorMod(current, Config.COLORS.length)) box(ctx, sx, sy, step - 1, 11, TEXT);
            box(ctx, sx + 2, sy + 2, step - 5, 7, Config.COLORS[i]);
            areas.add(new Area(sx, sy, step, 11, m -> set.accept(index), false));
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        frameSeconds = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        shapes.trim();
        int a = theme()[0], b = theme()[1];
        ctx.fill(0, 0, width, height, 0x90000000);
        round(ctx, left - 3, top, w + 6, h + 5, 6, 0x60000000, 0x60000000, false);
        round(ctx, left - 1, top - 1, w + 2, h + 2, 6, a, b, true);
        float wave = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 900.0);
        shapes.draw(ctx, left - 1, top - 1, w + 2, h + 2, 6, b, a, true, false, wave);
        round(ctx, left, top, w, h, 6, mix(0xFF101117, a, 0.10f), mix(0xFF0B0C11, b, 0.12f), false);
        round(ctx, left + 1, top + 1, w - 2, 110, 6, a & 0xFFFFFF | 0x38000000, a & 0xFFFFFF, false);
        round(ctx, left + w - SIDE - 4, top + 4, SIDE, h - 8, 3, mix(0xF0161821, a, 0.10f), mix(0xF0111219, b, 0.16f), false);
        round(ctx, left + w - SIDE - 4, top + 4, SIDE, 2, 0, a, b, true);
        // Titel mit Akzentbalken, daneben die Suche
        round(ctx, left + 8, top + 9, 3, 16, 1, a, b, false);
        int searchX = left + 12 + titleWidth, searchW = cols * CELL - 4 - titleWidth;
        round(ctx, searchX, top + 8, searchW, 18, 3, 0xFF191B23, 0xFF191B23, false);
        round(ctx, searchX, top + 25, searchW, 1, 0, a, b, true);
        round(ctx, left + 8, top + 49, cols * CELL - 2, 1, 0, a, b, true);
        if (panel == PRESETS) {
            round(ctx, left + w - SIDE + 3, top + 139, SIDE - 14, 18, 9, a, b, true);
            round(ctx, left + w - SIDE + 4, top + 140, SIDE - 16, 16, 8, mix(0xFF14151F, a, 0.12f), mix(0xFF14151F, b, 0.12f), true);
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        if (dragging != null) dragging.action().accept(mx);
        areas.clear();
        super.render(ctx, mx, my, delta);
        gradientText(ctx, heading, left + 16, top + 13, 0.15f, true);

        int tabWidth = cols * CELL / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(ctx, left + 8 + i * tabWidth, top + 31, tabWidth - 3, TABS[i], tab == i,
                    () -> { tab = index; filter(); });
        }

        Item hover = null;
        for (int i = scroll * cols; tab != SKY && i < Math.min(shown.size(), (scroll + rows) * cols); i++) {
            Item item = shown.get(i);
            int x = left + 8 + (i % cols) * CELL, y = top + 52 + (i / cols - scroll) * CELL;
            Area area = new Area(x, y, CELL - 2, CELL - 2, m -> { selected = item; open(ITEM); }, false);
            areas.add(area);
            if (area.has(mx, my)) hover = item;
            if (item == selected) round(ctx, x - 1, y - 1, CELL, CELL, 3, theme()[0], theme()[1], false);
            int style = Math.floorMod(Config.data.slots, SLOTS.length);
            int[] pair = style == 1 ? THEMES[(i % cols + i / cols) % THEMES.length] : theme();
            float strength = style == 2 ? 0.03f : style == 1 ? 0.50f : 0.22f;
            shapes.draw(ctx, x, y, CELL - 2, CELL - 2, 3, mix(0xFF1A1C25, pair[0], strength),
                    mix(0xFF13141B, pair[1], strength), false, false, 1f);
            if (area.has(mx, my)) shapes.draw(ctx, x, y, CELL - 2, CELL - 2, 3, 0xFFFFFFFF, 0xFFFFFFFF, false, false, 0.2f);
            ctx.drawItem(stacks.computeIfAbsent(item, ItemStack::new), x + 2, y + 2);
            if (Config.isCustom(item)) round(ctx, x + CELL - 7, y + 1, 4, 4, 2, theme()[0], theme()[1], true);
        }
        if (tab == SKY) skyGrid(ctx, mx, my);
        if (tab == SKY ? skies.isEmpty() : shown.isEmpty()) ctx.drawText(textRenderer, "Nichts gefunden", left + 10, top + 58, MUTED, false);
        if (maxScroll() > 0) {
            int visible = tab == SKY ? skyRows() : rows;
            int track = rows * CELL - 2, thumb = Math.max(10, track * visible / (visible + maxScroll()));
            round(ctx, left + 10 + cols * CELL, top + 52 + (track - thumb) * scroll / maxScroll(), 3, thumb, 2, theme()[0], theme()[1], false);
        }

        int x = left + w - SIDE + 4, bw = SIDE - 16, half = (bw - 3) / 2, bottom = top + h - 8;
        button(ctx, x, top + 8, 31, "Item", panel == ITEM, () -> open(ITEM));
        button(ctx, x + 34, top + 8, 55, "Allgemein", panel == GENERAL, () -> open(GENERAL));
        button(ctx, x + 92, top + 8, bw - 92, "Presets", panel == PRESETS, () -> open(PRESETS));
        if (panel == PRESETS) {
            presets(ctx, x, bw, bottom);
        } else if (panel == GENERAL) {
            toggle(ctx, x, top + 29, bw, "Mod aktiv", Config.data.enabled,
                    () -> Config.data.enabled = !Config.data.enabled);
            slider(ctx, x, top + 47, bw, "Standardgröße", Config.preset().global, v -> Config.preset().global = v);
            button(ctx, x, top + 66, bw, "Hitbox: " + MARKER[Math.floorMod(Config.preset().marker, 3)], false,
                    () -> Config.preset().marker = (Config.preset().marker + 1) % 3);
            swatches(ctx, x, top + 85, bw, "Hitbox-Farbe", Config.preset().hitColor, i -> Config.preset().hitColor = i);
            themes(ctx, x, top + 118, bw);
            button(ctx, x, Math.min(top + 165, bottom - 57), bw, "Slots: " + SLOTS[Math.floorMod(Config.data.slots, 3)], false,
                    () -> Config.data.slots = (Config.data.slots + 1) % 3);
            button(ctx, x, bottom - 39, bw, confirmReset ? "Sicher? Nochmal!" : "Preset zurücksetzen", false, () -> {
                if (confirmReset) {
                    Config.resetPreset();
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
            gradientText(ctx, name, x + (bw - textRenderer.getWidth(name)) / 2, top + 57, 0.4f, false);
            slider(ctx, x, top + 71, bw, "Größe", Config.scale(current), v -> Config.preset().items.put(id, v));
            float[] presets = {0.5f, 1f, 2f, 3f};
            String[] labels = {"0,5x", "1x", "2x", "3x"};
            for (int i = 0; i < 4; i++) {
                float value = presets[i];
                button(ctx, x + i * (bw + 3) / 4, top + 94, (bw + 3) / 4 - 3, labels[i], false,
                        () -> Config.preset().items.put(id, value));
            }
            boolean on = Config.hitbox(current);
            toggle(ctx, x, top + 114, bw, "Hitbox", on,
                    () -> Config.preset().hitboxes.put(id, !on));
            swatches(ctx, x, top + 135, bw, "Hitbox-Farbe", Config.colorIndex(current), i -> Config.preset().colors.put(id, i));
            button(ctx, x, bottom - 39, bw, "Item zurücksetzen", false, () -> {
                Config.preset().items.remove(id);
                Config.preset().hitboxes.remove(id);
                Config.preset().colors.remove(id);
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
        shapes.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
