package de.itemsize;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class Config {
    public static final float MIN = 0.1f, MAX = 5.0f;

    public static class Data {
        public float global = 1.0f;
        public boolean enabled = true;
        public int theme = 0;
        public int slots = 0; // 0 Design, 1 Bunt, 2 Dunkel
        public int slots = 0; // 0 Design, 1 Bunt, 2 Dunkel
        public int hitColor = 0; // Index in COLORS
        public int marker = 1; // 0 aus, 1 angepasste, 2 alle
        public Map<String, Float> items = new HashMap<>();
        public Map<String, Boolean> hitboxes = new HashMap<>();
        public Map<String, Integer> colors = new HashMap<>();
    }

    public static final int[] COLORS = {0xFF4FD1A5, 0xFF4DA3FF, 0xFFA97BFF, 0xFFFF6FAE,
            0xFFFF5D5D, 0xFFFFA64D, 0xFFFFD84D, 0xFFFFFFFF};

    private static final Map<Item, String> IDS = new HashMap<>();
    private static final Map<Item, String> IDS = new HashMap<>();
    public static Data data = new Data();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("itemsize.json");

    public static String id(Item item) {
        return IDS.computeIfAbsent(item, i -> Registries.ITEM.getId(i).toString());
    }

    public static float scale(Item item) {
        return data.items.getOrDefault(id(item), data.global);
    }

    public static boolean hitbox(Item item) {
        boolean fallback = data.marker == 2 || data.marker == 1 && data.items.containsKey(id(item));
        return data.hitboxes.getOrDefault(id(item), fallback);
    }

    public static int colorIndex(Item item) {
        return Math.floorMod(data.colors.getOrDefault(id(item), data.hitColor), COLORS.length);
    }

    public static boolean isCustom(Item item) {
        String key = id(item);
        return data.items.containsKey(key) || data.hitboxes.containsKey(key) || data.colors.containsKey(key);
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Data loaded = GSON.fromJson(Files.readString(FILE), Data.class);
            if (loaded != null && loaded.items != null) data = loaded;
        } catch (Exception e) {
            System.err.println("[itemsize] Config konnte nicht geladen werden: " + e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception e) {
            System.err.println("[itemsize] Config konnte nicht gespeichert werden: " + e);
        }
    }
}
