package dev.nebula.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nebulaclient.json");

    /** Zapisane przez gracza configi, po jednym pliku. */
    static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("nebulaclient-configs");

    static List<String> list() {
        if (!Files.isDirectory(DIR)) return List.of();
        try (Stream<Path> files = Files.list(DIR)) {
            return files.map(f -> f.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .sorted().toList();
        } catch (Exception e) {
            NebulaClient.LOG.warn("Nie odczytano listy configów", e);
            return List.of();
        }
    }

    static void createDir() {
        try {
            Files.createDirectories(DIR);
        } catch (Exception e) {
            NebulaClient.LOG.warn("Nie utworzono folderu configów", e);
        }
    }

    static void create() {
        int i = 1;
        while (Files.exists(DIR.resolve("config-" + i + ".json"))) i++;
        saveProfile("config-" + i);
    }

    static void saveProfile(String name) {
        createDir();
        write(DIR.resolve(name + ".json"));
    }

    static void loadProfile(String name) {
        read(DIR.resolve(name + ".json"));
        save();
    }

    static void delete(String name) {
        try {
            Files.deleteIfExists(DIR.resolve(name + ".json"));
        } catch (Exception e) {
            NebulaClient.LOG.warn("Nie usunięto configu", e);
        }
    }

    public static void save() {
        write(FILE);
    }

    private static void write(Path file) {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            for (Setting s : m.settings) o.addProperty(s.name, s.value);
            root.add(m.name, o);
        }
        for (Hud.Box b : Hud.BOXES) {
            JsonArray a = new JsonArray();
            a.add(b.x);
            a.add(b.y);
            root.add("pos:" + b.module.name, a);
        }
        root.addProperty("theme", Draw.theme);
        JsonArray friends = new JsonArray();
        Tracers.FRIENDS.forEach(friends::add);
        root.add("friends", friends);
        try {
            Files.writeString(file, new Gson().toJson(root));
        } catch (Exception e) {
            NebulaClient.LOG.warn("Nie zapisano configu", e);
        }
    }

    static void load() {
        read(FILE);
    }

    private static void read(Path file) {
        if (!Files.exists(file)) return;
        try {
            JsonObject root = new Gson().fromJson(Files.readString(file), JsonObject.class);
            if (root.has("theme")) {
                Draw.setTheme(Math.floorMod(root.get("theme").getAsInt(), Draw.THEMES.length));
            }
            for (Module m : Modules.ALL) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                m.enabled = o.get("enabled").getAsBoolean();
                m.key = m.category == Module.Category.HUD ? -1 : o.get("key").getAsInt();
                for (Setting s : m.settings) {
                    if (o.has(s.name)) s.value = o.get(s.name).getAsFloat();
                }
            }
            if (root.has("friends")) {
                Tracers.FRIENDS.clear();
                root.getAsJsonArray("friends").forEach(f -> Tracers.FRIENDS.add(f.getAsString()));
            }
            for (Hud.Box b : Hud.BOXES) {
                JsonArray a = root.getAsJsonArray("pos:" + b.module.name);
                if (a == null) continue;
                b.x = a.get(0).getAsInt();
                b.y = a.get(1).getAsInt();
            }
        } catch (Exception e) {
            NebulaClient.LOG.warn("Nie wczytano configu", e);
        }
    }
}
