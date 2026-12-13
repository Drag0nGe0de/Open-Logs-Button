package com.dragongeode.openlogsbutton.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

public final class LogsSettings {

    private static final Logger LOGGER =
            LoggerFactory.getLogger("OpenLogsButton/LogsSettings");

    public static final String DEFAULT_HOVER_TEXT = "Open Logs Folder";

    public static String defaultFolder = "logs";
    public static String hoverText = DEFAULT_HOVER_TEXT;
    public static boolean shiftClickOpen = true;

    private static boolean loaded = false;

    private LogsSettings() { }

    private static Path configFile() {
        try {
            return net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getGameDir().resolve("config")
                    .resolve("open-logs-button.json");
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path path = configFile();
        if (path == null || !Files.exists(path)) return;
        try {
            JsonObject root = new Gson().fromJson(Files.readString(path), JsonObject.class);
            if (root == null) return;
            String folder = optString(root, "defaultFolder");
            if (folder != null && LogsOpener.isSafeFolderSubpath(folder)) {
                defaultFolder = folder;
            }
            String text = optString(root, "hoverText");
            if (text != null && !text.isBlank()) {
                hoverText = text.length() > 64 ? text.substring(0, 64) : text;
            }
            Boolean open = optBool(root, "shiftClickOpen");
            if (open != null) shiftClickOpen = open;
        } catch (Throwable t) {
            LOGGER.warn("settings load failed - defaults kept", t);
        }
    }

    private static String optString(JsonObject root, String key) {
        try {
            if (!root.has(key) || root.get(key).isJsonNull()) return null;
            return root.get(key).getAsString();
        } catch (Throwable t) {
            LOGGER.debug("settings key '{}' is not a string - ignored", key);
            return null;
        }
    }

    private static Boolean optBool(JsonObject root, String key) {
        try {
            if (!root.has(key) || root.get(key).isJsonNull()) return null;
            return root.get(key).getAsBoolean();
        } catch (Throwable t) {
            LOGGER.debug("settings key '{}' is not a boolean - ignored", key);
            return null;
        }
    }

    private static synchronized void save() {
        Path path = configFile();
        if (path == null) return;
        try {
            JsonObject root = new JsonObject();
            root.addProperty("defaultFolder", getDefaultFolder());
            root.addProperty("hoverText", getHoverText());
            root.addProperty("shiftClickOpen", shiftClickOpen);
            Files.createDirectories(path.getParent());
            Files.writeString(path, new Gson().toJson(root));
        } catch (Throwable t) {
            LOGGER.warn("settings save failed", t);
        }
    }

    public static String getDefaultFolder() {
        ensureLoaded();
        return (defaultFolder == null || defaultFolder.isBlank()
                || !LogsOpener.isSafeFolderSubpath(defaultFolder))
                ? "logs" : defaultFolder;
    }

    public static void setDefaultFolder(String name) {
        ensureLoaded();
        if (name == null) return;
        String clean = LogsOpener.sanitizeFolderSubpath(name);
        if (clean == null || clean.isEmpty()) return;
        defaultFolder = clean;
        save();
    }

    public static String getHoverText() {
        ensureLoaded();
        return (hoverText == null || hoverText.isBlank())
                ? DEFAULT_HOVER_TEXT : hoverText;
    }

    public static void setHoverText(String text) {
        ensureLoaded();
        if (text == null) return;
        String t = text.strip();
        if (t.isBlank()) t = DEFAULT_HOVER_TEXT;
        if (t.length() > 64) t = t.substring(0, 64);
        hoverText = t;
        save();
    }

    public static void setShiftClickOpen(boolean open) {
        ensureLoaded();
        shiftClickOpen = open;
        save();
    }

    public static boolean isShiftClickOpen() {
        ensureLoaded();
        return shiftClickOpen;
    }
}
