package de.itemsize;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class ItemSizeScreen extends Screen {
    private static final int CELL = 20, SIDE = 140, ACCENT = 0xFF4FD1A5;
    private final List<Item> all = Registries.ITEM.stream().filter(i -> i != Items.AIR).toList();
    private List<Item> shown = all;
    private Item selected;
    private String query = "";
    private int left, top, w, h, cols, rows, scroll;
    private int mouseX, mouseY;
    private ScaleSlider itemSlider;

    public ItemSizeScreen() {
        super(Text.literal("Item-Größen"));
    }

    @Override
    protected void init() {
        w = Math.min(width - 20, 400);
        h = Math.min(height - 20, 230);
        left = (width - w) / 2;
        top = (height - h) / 2;
        cols = (w - SIDE - 20) / CELL;
        rows = (h - 56) / CELL;

        if (selected == null) {
            ItemStack held = client.player.getMainHandStack();
            selected = held.isEmpty() ? all.get(0) : held.getItem();
        }

        TextFieldWidget search = new TextFieldWidget(textRenderer, left + 8, top + 24, cols * CELL, 18, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Item suchen..."));
        search.setText(query);
        search.setChangedListener(this::filter);
        addDrawableChild(search);
        setInitialFocus(search);

        int x = left + w - SIDE, bw = SIDE - 8;
        itemSlider = addDrawableChild(new ScaleSlider(x, top + 78, bw, "Größe", Config.scale(selected),
                v -> Config.data.items.put(Config.id(selected), v)));
        addDrawableChild(ButtonWidget.builder(Text.literal("Item zurücksetzen"), b -> {
            Config.data.items.remove(Config.id(selected));
            itemSlider.set(Config.data.global);
        }).dimensions(x, top + 102, bw, 20).build());
        addDrawableChild(new ScaleSlider(x, top + h - 76, bw, "Standard", Config.data.global, v -> {
            Config.data.global = v;
            itemSlider.set(Config.scale(selected));
        }));
        boolean[] confirm = {false};
        addDrawableChild(ButtonWidget.builder(Text.literal("Alle zurücksetzen"), b -> {
            if (!confirm[0]) {
                confirm[0] = true;
                b.setMessage(Text.literal("Wirklich? Nochmal!"));
                return;
            }
            Config.data = new Config.Data();
            clearAndInit();
        }).dimensions(x, top + h - 52, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), b -> close())
                .dimensions(x, top + h - 28, bw, 20).build());
        clampScroll();
    }

    private void filter(String text) {
        query = text;
        String q = text.toLowerCase(Locale.ROOT).trim();
        shown = all.stream().filter(i -> Config.id(i).contains(q)
                || new ItemStack(i).getName().getString().toLowerCase(Locale.ROOT).contains(q)).toList();
        scroll = 0;
    }

    private void clampScroll() {
        int max = Math.max(0, (shown.size() + cols - 1) / cols - rows);
        scroll = Math.max(0, Math.min(scroll, max));
    }

    private int indexAt(double mx, double my) {
        int gx = (int) Math.floor(mx) - left - 8, gy = (int) Math.floor(my) - top - 48;
        if (gx < 0 || gy < 0 || gx >= cols * CELL || gy >= rows * CELL) return -1;
        int index = (scroll + gy / CELL) * cols + gx / CELL;
        return index < shown.size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int i = indexAt(mouseX, mouseY);
        if (i >= 0 && click.button() == 0) {
            selected = shown.get(i);
            itemSlider.set(Config.scale(selected));
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        clampScroll();
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        ctx.fill(left, top, left + w, top + h, 0xE0141619);
        ctx.fill(left, top, left + w, top + 2, ACCENT);
        ctx.fill(left + w - SIDE - 6, top + 8, left + w - SIDE - 5, top + h - 8, 0xFF2C3036);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawTextWithShadow(textRenderer, title, left + 8, top + 10, 0xFFFFFFFF);

        mouseX = mx;
        mouseY = my;
        int hover = indexAt(mx, my);
        for (int i = scroll * cols; i < Math.min(shown.size(), (scroll + rows) * cols); i++) {
            Item item = shown.get(i);
            int x = left + 8 + (i % cols) * CELL, y = top + 48 + (i / cols - scroll) * CELL;
            int color = item == selected ? 0xFF3A6F60 : i == hover ? 0xFF3A3F47 : 0xFF23262B;
            ctx.fill(x, y, x + CELL - 1, y + CELL - 1, color);
            ctx.drawItem(new ItemStack(item), x + 1, y + 1);
            if (Config.data.items.containsKey(Config.id(item))) ctx.fill(x, y + CELL - 3, x + CELL - 1, y + CELL - 1, ACCENT);
        }

        int center = left + w - SIDE / 2 - 4;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(center - 16, top + 14);
        ctx.getMatrices().scale(2f, 2f);
        ctx.drawItem(new ItemStack(selected), 0, 0);
        ctx.getMatrices().popMatrix();
        String name = textRenderer.trimToWidth(new ItemStack(selected).getName().getString(), SIDE - 8);
        ctx.drawCenteredTextWithShadow(textRenderer, name, center, top + 54, 0xFFFFFFFF);
        boolean custom = Config.data.items.containsKey(Config.id(selected));
        ctx.drawCenteredTextWithShadow(textRenderer, custom ? "Eigene Größe" : "Nutzt Standard", center, top + 66, custom ? ACCENT : 0xFF8A9099);

        if (hover >= 0) ctx.drawTooltip(textRenderer, new ItemStack(shown.get(hover)).getName(), mx, my);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static class ScaleSlider extends SliderWidget {
        private final String label;
        private final Consumer<Float> onChange;

        ScaleSlider(int x, int y, int width, String label, float scale, Consumer<Float> onChange) {
            super(x, y, width, 20, Text.empty(), 0);
            this.label = label;
            this.onChange = onChange;
            set(scale);
        }

        private float scale() {
            float raw = Config.MIN + (float) value * (Config.MAX - Config.MIN);
            return Math.round(raw * 20) / 20f;
        }

        void set(float scale) {
            value = Math.max(0, Math.min(1, (scale - Config.MIN) / (Config.MAX - Config.MIN)));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(label + ": " + String.format(Locale.GERMANY, "%.2fx", scale())));
        }

        @Override
        protected void applyValue() {
            onChange.accept(scale());
        }
    }
}
