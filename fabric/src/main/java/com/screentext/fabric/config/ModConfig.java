package com.screentext.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.screentext.storage.TextStorage;
import net.fabricmc.loader.api.FabricLoader;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Сохраняет настройки мода.
 *
 * Структура файлов:
 *   config/screentextmod/global.json         — глобальные настройки (цвет, размер, позиция, ssave флаги)
 *   config/screentextmod/worlds/MyWorld.json — текст и секундомер для каждого мира/сервера
 */
public class ModConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance()
        .getConfigDir().resolve("screentextmod");
    private static final Path GLOBAL_PATH = CONFIG_DIR.resolve("global.json");
    private static final Path WORLDS_DIR  = CONFIG_DIR.resolve("worlds");

    // Текущий активный мир/сервер
    private static String currentWorldKey = null;

    // ─── Структуры данных ─────────────────────────────────

    public static class GlobalData {
        public boolean saveText        = true;
        public boolean saveStopwatch   = true;
        public int     textColor       = 0xFFFFFFFF;
        public float   textScale       = 1.0f;
        public boolean showBackground  = true;
        public String  position        = "TOP_CENTER";
    }

    public static class WorldData {
        public String  displayText      = "";
        public long    timerEndMs       = -1;
        public boolean showCountdown    = false;
        public boolean stopwatchRunning = false;
        public long    stopwatchFrozenMs = 0;
        public long    stopwatchStartMs  = 0;
    }

    private static GlobalData global = new GlobalData();
    private static WorldData  world  = new WorldData();

    // ─── Установка текущего мира ──────────────────────────

    /**
     * Вызывается при входе в мир.
     * @param worldKey — имя мира (одиночная) или IP (мультиплеер)
     */
    public static void onWorldJoin(String worldKey) {
        currentWorldKey = sanitizeKey(worldKey);
        loadGlobal();
        loadWorld();
        applyToStorage();
    }

    /**
     * Вызывается при выходе из мира.
     */
    public static void onWorldLeave() {
        if (!global.saveText) TextStorage.clear();
        if (!global.saveStopwatch) TextStorage.resetStopwatch();
        saveGlobal();
        saveWorld();
        currentWorldKey = null;
    }

    // ─── Загрузка ─────────────────────────────────────────

    public static void loadGlobal() {
        try { Files.createDirectories(CONFIG_DIR); } catch (Exception ignored) {}
        if (!GLOBAL_PATH.toFile().exists()) { global = new GlobalData(); saveGlobal(); return; }
        try (Reader r = new FileReader(GLOBAL_PATH.toFile())) {
            GlobalData loaded = GSON.fromJson(r, GlobalData.class);
            if (loaded != null) global = loaded;
        } catch (Exception e) {
            global = new GlobalData();
        }
    }

    private static void loadWorld() {
        if (currentWorldKey == null) return;
        try { Files.createDirectories(WORLDS_DIR); } catch (Exception ignored) {}
        Path path = WORLDS_DIR.resolve(currentWorldKey + ".json");
        if (!path.toFile().exists()) { world = new WorldData(); return; }
        try (Reader r = new FileReader(path.toFile())) {
            WorldData loaded = GSON.fromJson(r, WorldData.class);
            if (loaded != null) world = loaded;
        } catch (Exception e) {
            world = new WorldData();
        }
    }

    // ─── Сохранение ───────────────────────────────────────

    public static void saveGlobal() {
        global.textColor      = TextStorage.textColor;
        global.textScale      = TextStorage.textScale;
        global.showBackground = TextStorage.showBackground;
        global.position       = TextStorage.position.name();
        try { Files.createDirectories(CONFIG_DIR); } catch (Exception ignored) {}
        try (Writer w = new FileWriter(GLOBAL_PATH.toFile())) {
            GSON.toJson(global, w);
        } catch (Exception e) {
            System.err.println("[ScreenTextMod] Failed to save global config: " + e.getMessage());
        }
    }

    public static void saveWorld() {
        if (currentWorldKey == null) return;
        if (global.saveText) {
            world.displayText   = TextStorage.displayText;
            world.timerEndMs    = TextStorage.timerEndMs;
            world.showCountdown = TextStorage.showCountdown;
        }
        if (global.saveStopwatch) {
            world.stopwatchRunning  = TextStorage.stopwatchRunning;
            world.stopwatchFrozenMs = TextStorage.stopwatchFrozenMs;
            world.stopwatchStartMs  = TextStorage.stopwatchStartMs;
        }
        try { Files.createDirectories(WORLDS_DIR); } catch (Exception ignored) {}
        Path path = WORLDS_DIR.resolve(currentWorldKey + ".json");
        try (Writer w = new FileWriter(path.toFile())) {
            GSON.toJson(world, w);
        } catch (Exception e) {
            System.err.println("[ScreenTextMod] Failed to save world config: " + e.getMessage());
        }
    }

    /** Сохранить всё (глобальное + мир) */
    public static void save() {
        saveGlobal();
        saveWorld();
    }

    // ─── Применение к TextStorage ─────────────────────────

    private static void applyToStorage() {
        TextStorage.textColor      = global.textColor;
        TextStorage.textScale      = global.textScale;
        TextStorage.showBackground = global.showBackground;
        try {
            TextStorage.position = TextStorage.Position.valueOf(global.position);
        } catch (Exception e) {
            TextStorage.position = TextStorage.Position.TOP_CENTER;
        }

        if (global.saveText) {
            TextStorage.displayText   = world.displayText != null ? world.displayText : "";
            TextStorage.showCountdown = world.showCountdown;
            if (world.timerEndMs > System.currentTimeMillis()) {
                TextStorage.timerEndMs = world.timerEndMs;
            }
        }

        if (global.saveStopwatch) {
            TextStorage.stopwatchFrozenMs = world.stopwatchFrozenMs;
            TextStorage.stopwatchStartMs  = world.stopwatchStartMs;
            TextStorage.stopwatchRunning  = false; // после перезапуска всегда на паузе
        }
    }

    // ─── Утилиты ──────────────────────────────────────────

    /** Убираем из имени мира символы которые нельзя в имени файла */
    private static String sanitizeKey(String key) {
        return key.replaceAll("[^a-zA-Z0-9_\\-.]", "_");
    }

    // ─── Геттеры/сеттеры ──────────────────────────────────

    public static boolean isSaveText()      { return global.saveText; }
    public static boolean isSaveStopwatch() { return global.saveStopwatch; }

    public static void setSaveText(boolean v)      { global.saveText = v;      saveGlobal(); }
    public static void setSaveStopwatch(boolean v) { global.saveStopwatch = v; saveGlobal(); }
}
