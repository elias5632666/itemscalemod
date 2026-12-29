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
import java.util.List;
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

    private static int accent() {
        return Config.COLORS[Math.floorMod(Config.data.theme, Config.COLORS.length)];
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
        // abgerundete Ecken
        ctx.fill(x + 2, y, x + bw - 2, y + bh, color);
        ctx.fill(x, y + 2, x + 2, y + bh - 2, color);
        ctx.fill(x + bw - 2, y + 2, x + bw, y + bh - 2, color);
        ctx.fill(x + 1, y + 1, x + 2, y + bh - 1, color);
        ctx.fill(x + bw - 2, y + 1, x + bw - 1, y + bh - 1, color);
    }

    private void button(DrawContext ctx, int x, int y, int bw, String label, boolean active, Runnable action) {
        Area area = new Area(x, y, bw, 16, mx -> action.run(), false);
        areas.add(area);
        box(ctx, x, y, bw, 16, active ? accent() : area.has(mouseX, mouseY) ? HOVER : CARD);
        ctx.drawText(textRenderer, label, x + (bw - textRenderer.getWidth(label)) / 2, y + 4, active ? BG : TEXT, false);
    }

    private void slider(DrawContext ctx, int x, int y, int bw, String label, float value, Consumer<Float> set) {
        String number = String.format(Locale.GERMANY, "%.2fx", value);
        ctx.drawText(textRenderer, label, x, y, MUTED, false);
        ctx.drawText(textRenderer, number, x + bw - textRenderer.getWidth(number), y, TEXT, false);
        int knob = x + Math.round((value - Config.MIN) / (Config.MAX - Config.MIN) * (bw - 6));
        box(ctx, x, y + 13, bw, 4, CARD);
        ctx.fill(x, y + 13, knob + 3, y + 17, accent());
        box(ctx, knob, y + 10, 6, 10, TEXT);
        areas.add(new Area(x, y + 8, bw, 14, mx -> {
            float t = Math.max(0, Math.min(1, (mx - x - 3) / (float) (bw - 6)));
            set.accept(Math.round((Config.MIN + t * (Config.MAX - Config.MIN)) * 20) / 20f);
        }, true));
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
        box(ctx, left, top, w, h, BG);
        box(ctx, left + w - SIDE - 4, top + 4, SIDE, h - 8, PANEL);
        box(ctx, left + 8, top + 8, cols * CELL, 18, CARD);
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
            if (item == selected) box(ctx, x - 1, y - 1, CELL, CELL, accent());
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
            button(ctx, x, top + 30, bw, Config.data.enabled ? "Mod: AN" : "Mod: AUS", Config.data.enabled,
                    () -> Config.data.enabled = !Config.data.enabled);
            slider(ctx, x, top + 52, bw, "Standardgröße", Config.data.global, v -> Config.data.global = v);
            button(ctx, x, top + 75, bw, "Hitbox: " + MARKER[Math.floorMod(Config.data.marker, 3)], false,
                    () -> Config.data.marker = (Config.data.marker + 1) % 3);
            swatches(ctx, x, top + 97, bw, "Hitbox-Farbe", Config.data.hitColor, i -> Config.data.hitColor = i);
            swatches(ctx, x, top + 126, bw, "GUI-Farbe", Config.data.theme, i -> Config.data.theme = i);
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
            button(ctx, x, top + 114, bw, on ? "Hitbox: AN" : "Hitbox: AUS", on,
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
