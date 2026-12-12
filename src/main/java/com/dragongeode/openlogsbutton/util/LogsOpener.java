package com.dragongeode.openlogsbutton.util;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

public final class LogsOpener {

    private static final Logger LOGGER = LoggerFactory.getLogger("OpenLogsButton/LogsOpener");

    private LogsOpener() { }

    public static Path gameDir() {
        return FabricLoader.getInstance().getGameDir()
                .toAbsolutePath().normalize();
    }

    public static Path openLogsFolder() {
        Path logs = gameDir().resolve("logs");
        return openFolder(logs) ? logs : null;
    }

    public static boolean openFolder(Path folder) {
        Path gameDir = gameDir();
        try {
            if (!Files.isDirectory(folder)) {
                Files.createDirectories(folder);
            }
            Util.getPlatform().openFile(folder.toFile());
            LOGGER.info("Opened the folder: {}", folder);
            return true;
        } catch (Throwable primary) {
            try {
                Util.getPlatform().openFile(gameDir.toFile());
                LOGGER.info("{} unavailable ({}), opened the game directory: {}",
                        folder, primary.toString(), gameDir);
                return true;
            } catch (Throwable fallback) {
                fallback.addSuppressed(primary);
                LOGGER.warn("Open folder: neither {} nor {} could be opened",
                        folder, gameDir, fallback);
                return false;
            }
        }
    }

    public static Path resolveDefaultFolder() {
        String name = LogsSettings.getDefaultFolder();
        if (!isSafeFolderSubpath(name)) {
            name = "logs";
        }
        Path resolved = gameDir().resolve(name).normalize();
        if (!resolved.startsWith(gameDir())) {
            resolved = gameDir().resolve("logs");
        }
        return resolved;
    }

    public static boolean openDefaultFolder() {
        return openFolder(resolveDefaultFolder());
    }

    public static boolean isSafeFolderName(String name) {
        if (name == null || name.isEmpty() || name.length() > 64) return false;
        if (name.equals(".") || name.equals("..")) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '/' || c == '\\' || c == '\u0000' || c == ':' || c < 32) return false;
        }
        return true;
    }

    public static String sanitizeFolderSubpath(String raw) {
        if (raw == null) return "";
        String v;
        try {
            v = raw.strip().replace('\\', '/').replaceAll("/+", "/");
        } catch (Throwable t) {
            return "";
        }
        while (v.startsWith("/")) v = v.substring(1);
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        if (v.isEmpty()) return "";
        if (v.length() > 64) return null;
        StringBuilder out = new StringBuilder();
        for (String seg : v.split("/", -1)) {
            if (seg.isEmpty() || seg.equals(".")) continue;
            if (seg.equals("..")) return null;
            if (!isSafeFolderName(seg)) return null;
            if (out.length() > 0) out.append('/');
            out.append(seg);
        }
        return out.toString();
    }

    public static boolean isSafeFolderSubpath(String name) {
        String clean = sanitizeFolderSubpath(name);
        return clean != null && !clean.isEmpty();
    }

    public static String describeTarget() {
        return resolveDefaultFolder().toString();
    }
}
