package de.itemsize;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class Config {
    public static final float MIN = 0.1f, MAX = 5.0f;

    public static final int MAX_PRESETS = 6;

    /** Alles, was sich von Preset zu Preset unterscheidet. */
    public static class Preset {
        public String name = "";
        public float global = 1.0f;
        public int hitColor = 0; // Index in COLORS
        public int marker = 1; // 0 aus, 1 angepasste, 2 alle
        public int sky = 0; // Index in Skies.ALL
        public Map<String, Float> items = new HashMap<>();
        public Map<String, Boolean> hitboxes = new HashMap<>();
        public Map<String, Integer> colors = new HashMap<>();
    }

    /** Gilt für alle Presets gemeinsam. */
    public static class Data {
        public boolean enabled = true;
        public int theme = 0;
        public int slots = 0; // 0 Design, 1 Bunt, 2 Dunkel
        public int active = 0;
        public List<Preset> presets = new ArrayList<>();
    }

    public static final int[] COLORS = {0xFF4FD1A5, 0xFF4DA3FF, 0xFFA97BFF, 0xFFFF6FAE,
            0xFFFF5D5D, 0xFFFFA64D, 0xFFFFD84D, 0xFFFFFFFF,
            0xFF00E5FF, 0xFF2962FF, 0xFF7C4DFF, 0xFFE040FB, 0xFFB71C1C, 0xFF76FF03, 0xFF8D6E63, 0xFF111111};

    private static final Map<Item, String> IDS = new HashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("itemsize.json");
    private static final Path BACKUP = FILE.resolveSibling("itemsize.json.bak");
    public static Data data = defaults();

    public static String id(Item item) {
        return IDS.computeIfAbsent(item, i -> Registries.ITEM.getId(i).toString());
    }

    public static Preset preset() {
        return data.presets.get(data.active);
    }

    public static String presetName(int index) {
        String name = data.presets.get(index).name.trim();
        return name.isEmpty() ? "Preset " + (index + 1) : name;
    }

    public static void select(int index) {
        data.active = Math.max(0, Math.min(data.presets.size() - 1, index));
    }

    /** Neues Preset, entweder leer oder als Kopie des aktiven. Wird direkt ausgewählt. */
    public static void addPreset(boolean copy) {
        if (data.presets.size() >= MAX_PRESETS) return;
        Preset added = copy ? GSON.fromJson(GSON.toJson(preset()), Preset.class) : new Preset();
        String name = copy ? presetName(data.active) + " Kopie" : "Preset " + (data.presets.size() + 1);
        added.name = name.substring(0, Math.min(name.length(), 20));
        data.presets.add(added);
        data.active = data.presets.size() - 1;
    }

    public static void deletePreset() {
        if (data.presets.size() <= 1) return;
        data.presets.remove(data.active);
        select(data.active);
    }

    public static void resetPreset() {
        Preset fresh = new Preset();
        fresh.name = preset().name;
        data.presets.set(data.active, fresh);
    }

    private static Preset named(String name) {
        Preset preset = new Preset();
        preset.name = name;
        return preset;
    }

    private static Data defaults() {
        Data fresh = new Data();
        for (int i = 1; i <= 3; i++) fresh.presets.add(named("Preset " + i));
        return fresh;
    }

    public static float scale(Item item) {
        return preset().items.getOrDefault(id(item), preset().global);
    }

    public static boolean hitbox(Item item) {
        Preset p = preset();
        boolean fallback = p.marker == 2 || p.marker == 1 && p.items.containsKey(id(item));
        return p.hitboxes.getOrDefault(id(item), fallback);
    }

    public static int colorIndex(Item item) {
        return Math.floorMod(preset().colors.getOrDefault(id(item), preset().hitColor), COLORS.length);
    }

    public static boolean isCustom(Item item) {
        String key = id(item);
        Preset p = preset();
        return p.items.containsKey(key) || p.hitboxes.containsKey(key) || p.colors.containsKey(key);
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            Data loaded = GSON.fromJson(json, Data.class);
            if (!json.has("presets")) {
                // Config bis Version 1.4: die alten Einstellungen werden zu Preset 1
                Files.copy(FILE, BACKUP, StandardCopyOption.REPLACE_EXISTING);
                Preset old = GSON.fromJson(json, Preset.class);
                old.name = "Preset 1";
                loaded.presets = new ArrayList<>(List.of(old, named("Preset 2"), named("Preset 3")));
            }
            repair(loaded);
            data = loaded;
        } catch (Exception e) {
            System.err.println("[x16essentials] Config konnte nicht geladen werden: " + e);
        }
    }

    /** Fängt von Hand bearbeitete oder unvollständige Dateien ab. */
    private static void repair(Data d) {
        if (d.presets == null) d.presets = new ArrayList<>();
        d.presets.removeIf(Objects::isNull);
        if (d.presets.isEmpty()) d.presets.add(named("Preset 1"));
        while (d.presets.size() > MAX_PRESETS) d.presets.remove(d.presets.size() - 1);
        for (Preset p : d.presets) {
            if (p.name == null) p.name = "";
            if (p.items == null) p.items = new HashMap<>();
            if (p.hitboxes == null) p.hitboxes = new HashMap<>();
            if (p.colors == null) p.colors = new HashMap<>();
        }
        d.active = Math.max(0, Math.min(d.presets.size() - 1, d.active));
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception e) {
            System.err.println("[x16essentials] Config konnte nicht gespeichert werden: " + e);
        }
    }
}
