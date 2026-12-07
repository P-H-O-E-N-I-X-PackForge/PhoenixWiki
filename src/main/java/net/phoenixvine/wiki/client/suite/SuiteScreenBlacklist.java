package net.phoenixvine.wiki.client.suite;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.phoenixvine.wiki.PhoenixWiki;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Screens the suite HUD bar stays off, listed in {@code config/phoenix_wiki/screen_blacklist.json}. An entry is a mod
 * id ({@code "ae2"}), a screen class ({@code "dev.emi.emi.screen.RecipeScreen"}) or a package ending in {@code .*}
 * ({@code "appeng.client.gui.*"}). The file is read again when it changes.
 */
public final class SuiteScreenBlacklist {

    private SuiteScreenBlacklist() {}

    private static final long CHECK_MS = 1000L;
    private static final List<String> ENTRIES = new ArrayList<>();
    private static final Set<String> LOGGED = new HashSet<>();
    private static FileTime loadedAt;
    private static long nextCheck;

    public static boolean matches(Screen screen) {
        refresh();
        Class<?> type = screen.getClass();
        String name = type.getName();
        // a mod jar's module is named after its mod id
        String modId = type.getModule().getName();
        if (LOGGED.add(name)) {
            PhoenixWiki.LOGGER.info("[PhoenixWiki] Screen opened: {} (mod {})", name, modId);
        }
        for (String entry : ENTRIES) {
            if (entry.endsWith(".*")) {
                if (name.startsWith(entry.substring(0, entry.length() - 1))) return true;
            } else if (entry.equals(name) || entry.equals(modId)) {
                return true;
            }
        }
        return false;
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/phoenix_wiki/screen_blacklist.json");
    }

    private static void refresh() {
        long now = System.currentTimeMillis();
        if (now < nextCheck) return;
        nextCheck = now + CHECK_MS;

        Path file = file();
        try {
            if (!Files.exists(file)) writeDefault(file);
            FileTime modified = Files.getLastModifiedTime(file);
            if (modified.equals(loadedAt)) return;
            loadedAt = modified;

            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            List<String> read = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("screens")) read.add(e.getAsString().trim());
            ENTRIES.clear();
            ENTRIES.addAll(read);
        } catch (IOException | RuntimeException e) {
            // keep the last good list, and leave the broken file for the author to fix
            PhoenixWiki.LOGGER.warn("[PhoenixWiki] Failed to load {}: {}", file, e.getMessage());
        }
    }

    private static void writeDefault(Path file) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("_help",
                "Screens the suite HUD buttons stay off: a mod id, a screen class name, or a package ending in .*");
        root.add("screens", new Gson().toJsonTree(List.of()));
        Files.createDirectories(file.getParent());
        Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
    }
}
