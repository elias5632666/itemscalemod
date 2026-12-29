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
        public Map<String, Float> items = new HashMap<>();
    }

    public static Data data = new Data();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("itemsize.json");

    public static String id(Item item) {
        return Registries.ITEM.getId(item).toString();
    }

    public static float scale(Item item) {
        return data.items.getOrDefault(id(item), data.global);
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
