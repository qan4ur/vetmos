package io.github.qan4ur.vetmos.config;

import com.google.gson.*;
import io.github.qan4ur.vetmos.Vetmos;
import io.github.qan4ur.vetmos.hud.HudManager;
import io.github.qan4ur.vetmos.hud.HudModule;
import io.github.qan4ur.vetmos.hud.HudPosition;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/**
 * Settings storage with profiles.
 * <pre>
 *   &lt;game dir&gt;/vetmos/state.json            current profile, first-launch flag
 *   &lt;game dir&gt;/vetmos/profiles/&lt;name&gt;.json    one file per profile (modules + HUD positions)
 * </pre>
 */
public final class ConfigManager {
    public static final String DEFAULT_PROFILE = "default";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getGameDir().resolve("vetmos");
    private static final Path PROFILES = DIR.resolve("profiles");
    private static final Path STATE = DIR.resolve("state.json");
    private static final Path LEGACY = DIR.resolve("config.json");

    private static String currentProfile = DEFAULT_PROFILE;
    private static boolean welcomeShown;

    private static boolean dirty;
    private static boolean loading;
    private static int ticksSinceDirty;

    private ConfigManager() {}

    public static Path dir() {
        return DIR;
    }

    // ---------------------------------------------------------------- dirty / autosave

    public static void markDirty() {
        if (loading) return;
        dirty = true;
        ticksSinceDirty = 0;
    }

    /** Saves a second after the last change. */
    public static void tick() {
        if (!dirty) return;
        if (++ticksSinceDirty >= 20) save();
    }

    // ---------------------------------------------------------------- startup

    public static void load() {
        readState();
        migrateLegacy();
        if (!Files.exists(DIR.resolve("starter-profiles-v1"))) {
            installStarter("Чистый PvP", Set.of("target-hud", "custom-crosshair", "hit-particles", "armor-hud", "zoom"));
            installStarter("Минимум HUD", Set.of("custom-crosshair", "fps-hud"));
            if (profileExists("Чистый PvP") && profileExists("Минимум HUD")) {
                try { Files.createFile(DIR.resolve("starter-profiles-v1")); }
                catch (IOException e) { Vetmos.LOG.warn("Could not record starter profiles", e); }
            }
        }
        Path bundles = DIR.resolve("starter-profiles-v2");
        if (!Files.exists(bundles)) {
            installStarter("Eclipse", Set.of("custom-hotbar", "custom-totem", "hit-particles", "hit-sounds", "target-render",
                "target-hud", "custom-crosshair", "armor-hud", "particle-control", "zoom", "low-fire", "low-shield"));
            installStarter("Graphite", Set.of("info-bar", "item-physics", "ambient-dust", "trails", "landing-ring", "zoom", "marker-hud"));
            if (profileExists("Eclipse") && profileExists("Graphite")) {
                try { Files.createFile(bundles); }
                catch (IOException e) { Vetmos.LOG.warn("Could not record new presets", e); }
            }
        }
        JsonObject root = read(profileFile(currentProfile));
        apply(root);
    }

    private static void installStarter(String name, Set<String> enabled) {
        if (profileExists(name)) return;
        JsonObject root = defaultsJson();
        JsonObject modules = root.getAsJsonObject("modules");
        for (Module module : ModuleManager.all()) {
            if (module.category != io.github.qan4ur.vetmos.module.Category.CLIENT)
                modules.getAsJsonObject(module.name).addProperty("enabled", enabled.contains(module.name));
        }
        if ("Eclipse".equals(name)) {
            JsonObject hits = modules.getAsJsonObject("hit-particles").getAsJsonObject("settings");
            hits.addProperty("particle", "SHARDS");
            hits.addProperty("crit-particle", "STARS");
            hits.addProperty("amount", 26);
            hits.addProperty("crit-amount", 42);
        }
        if ("Graphite".equals(name))
            modules.getAsJsonObject("interface").getAsJsonObject("settings").addProperty("style", "GRAPHITE");
        write(profileFile(name), root);
    }

    public static void save() {
        dirty = false;
        write(profileFile(currentProfile), toJson());
        writeState();
    }

    // ---------------------------------------------------------------- first launch

    public static boolean isWelcomeShown() {
        return welcomeShown;
    }

    public static void setWelcomeShown(boolean shown) {
        welcomeShown = shown;
        writeState();
    }

    // ---------------------------------------------------------------- profiles

    public static String currentProfile() {
        return currentProfile;
    }

    /** Profile names sorted alphabetically (the current one is always included). */
    public static List<String> listProfiles() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.add(currentProfile);
        if (Files.isDirectory(PROFILES)) {
            try (Stream<Path> files = Files.list(PROFILES)) {
                files.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> {
                        String n = p.getFileName().toString();
                        names.add(n.substring(0, n.length() - 5));
                    });
            } catch (IOException e) {
                Vetmos.LOG.error("Could not list profiles", e);
            }
        }
        return new ArrayList<>(names);
    }

    public static boolean isValidProfileName(String name) {
        return name != null && name.matches("[A-Za-z0-9А-Яа-яЁё_\\- ]{1,32}") && !name.isBlank();
    }

    public static boolean profileExists(String name) {
        return Files.exists(profileFile(name));
    }

    public static Map<String, HudPosition> previewLayout(String name) {
        Map<String, HudPosition> layout = new LinkedHashMap<>();
        if (!isValidProfileName(name)) return layout;
        JsonObject root = name.equals(currentProfile) ? toJson() : read(profileFile(name));
        if (root == null || !root.has("modules") || !root.get("modules").isJsonObject()) return layout;
        JsonObject modules = root.getAsJsonObject("modules");
        JsonObject hud = root.has("hud") && root.get("hud").isJsonObject() ? root.getAsJsonObject("hud") : new JsonObject();
        for (Module module : HudManager.hudModules()) {
            JsonElement entry = modules.get(module.name);
            if (entry == null || !entry.isJsonObject()) continue;
            JsonElement enabled = entry.getAsJsonObject().get("enabled");
            if (enabled == null || !enabled.isJsonPrimitive() || !enabled.getAsBoolean()) continue;
            HudPosition fallback = ((HudModule) module).defaultHudPosition();
            JsonElement saved = hud.get(module.name);
            layout.put(module.name, saved != null && saved.isJsonObject() ? HudPosition.fromJson(saved.getAsJsonObject(), fallback) : fallback);
        }
        return layout;
    }

    /**
     * Saves the current profile and switches to another one. A profile that doesn't exist yet is created as a copy of
     * the current settings.
     */
    public static boolean switchProfile(String name) {
        if (!isValidProfileName(name)) return false;
        save();
        boolean existed = profileExists(name);
        currentProfile = name.trim();
        if (existed) apply(read(profileFile(currentProfile)));
        save();
        return true;
    }

    /** Creates a new profile: a copy of the current settings, or all defaults. Does not switch to it. */
    public static boolean createProfile(String name, boolean copyCurrent) {
        if (!isValidProfileName(name) || profileExists(name)) return false;
        save();
        JsonObject json = copyCurrent ? toJson() : defaultsJson();
        write(profileFile(name.trim()), json);
        return true;
    }

    /** Deletes a profile (not the current one). */
    public static boolean deleteProfile(String name) {
        if (!isValidProfileName(name) || name.trim().equalsIgnoreCase(currentProfile)) return false;
        try {
            if (!Files.deleteIfExists(profileFile(name))) return false;
            servers.values().removeIf(profile -> profile.equalsIgnoreCase(name));
            writeState();
            return true;
        } catch (IOException e) {
            Vetmos.LOG.error("Could not delete profile {}", name, e);
            return false;
        }
    }

    private static final Set<String> favorites = new LinkedHashSet<>();
    private static final Map<String, String> servers = new HashMap<>();
    private static String previousProfile;

    public static boolean favorite(String id) { return favorites.contains(id); }

    public static void toggleFavorite(String id) {
        if (!favorites.remove(id)) favorites.add(id);
        markDirty();
    }

    private static String server() {
        var entry = net.minecraft.client.MinecraftClient.getInstance().getCurrentServerEntry();
        return entry == null ? null : entry.address.toLowerCase(Locale.ROOT);
    }

    public static boolean bindServer(boolean bind) {
        String address = server();
        if (address == null) return false;
        if (bind) servers.put(address, currentProfile);
        else servers.remove(address);
        writeState();
        return true;
    }

    public static void joinServer() {
        String target = servers.get(server());
        if (target != null && !target.equals(currentProfile) && profileExists(target)) {
            previousProfile = currentProfile;
            switchProfile(target);
        }
    }

    public static void leaveServer() {
        String old = previousProfile;
        previousProfile = null;
        if (old != null && profileExists(old)) switchProfile(old);
    }

    // ---------------------------------------------------------------- internals

    private static Path profileFile(String name) {
        return PROFILES.resolve(name.trim() + ".json");
    }

    private static JsonObject read(Path file) {
        if (!Files.exists(file)) return null;
        try {
            return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            Vetmos.LOG.error("Could not read {}, using defaults", file, e);
            return null;
        }
    }

    private static void write(Path file, JsonElement json) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(json), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Vetmos.LOG.error("Could not save {}", file, e);
        }
    }

    private static void readState() {
        JsonObject state = read(STATE);
        if (state == null) return;
        if (state.has("profile") && isValidProfileName(state.get("profile").getAsString())) currentProfile = state.get("profile").getAsString();
        if (state.get("favorites") instanceof JsonArray ids)
            for (JsonElement id : ids) if (id.isJsonPrimitive()) favorites.add(id.getAsString());
        if (state.get("servers") instanceof JsonObject bindings)
            bindings.entrySet().forEach(e -> {
                if (e.getValue().isJsonPrimitive() && isValidProfileName(e.getValue().getAsString()))
                    servers.put(e.getKey(), e.getValue().getAsString());
            });
        if (state.has("welcomeShown")) welcomeShown = state.get("welcomeShown").getAsBoolean();
    }

    private static void writeState() {
        JsonObject state = new JsonObject();
        state.addProperty("profile", currentProfile);
        state.addProperty("welcomeShown", welcomeShown);
        state.add("favorites", GSON.toJsonTree(favorites));
        state.add("servers", GSON.toJsonTree(servers));
        write(STATE, state);
    }

    /** 1.0.0 stored everything in vetmos/config.json — becomes the "default" profile. */
    private static void migrateLegacy() {
        if (!Files.exists(LEGACY) || Files.exists(profileFile(DEFAULT_PROFILE))) return;
        try {
            Files.createDirectories(PROFILES);
            Files.move(LEGACY, profileFile(DEFAULT_PROFILE));
            welcomeShown = true; // existing user
            Vetmos.LOG.info("Moved vetmos/config.json to profile '{}'", DEFAULT_PROFILE);
        } catch (IOException e) {
            Vetmos.LOG.error("Could not migrate {}", LEGACY, e);
        }
    }

    // Earlier versions serialized two settings to the same member. Preserve the
    // last-written colour and recover a switch/label if a manually edited value survived.
    private static void splitLegacyKeys(String id, JsonObject settings) {
        switch (id) {
            case "combo-counter" -> {
                split(settings, "background", "show-background");
                split(settings, "label", "label-mode");
            }
            case "crosshair-hp-indicator" -> split(settings, "low-health-color", "highlight-low-health");
            case "target-hud" -> split(settings, "absorption", "show-absorption");
            case "custom-crosshair" -> {
                split(settings, "target-color", "use-target-color");
                if (!settings.has("crosshair-outline") && settings.has("outline"))
                    settings.add("crosshair-outline", settings.get("outline"));
            }
        }
    }

    private static void split(JsonObject data, String key, String separate) {
        if (data.has(separate) || !(data.get(key) instanceof JsonPrimitive value)) return;
        if (value.isBoolean() || (key.equals("label") && value.isString() && value.getAsString().matches("[A-Z_]+")))
            data.add(separate, data.remove(key));
    }

    /** Applies a profile JSON (null = all defaults) to the modules and the HUD. */
    private static void apply(JsonObject root) {
        loading = true;
        try {
            JsonObject modules = root != null && root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
            for (Module module : ModuleManager.all()) {
                JsonObject m = modules.has(module.name) ? modules.getAsJsonObject(module.name) : null;
                if (m != null && m.get("settings") instanceof JsonObject values) splitLegacyKeys(module.name, values);
                for (Setting<?> setting : module.getSettings()) {
                    if (m != null && m.has("settings") && m.getAsJsonObject("settings").has(setting.name)) {
                        try {
                            setting.fromJson(m.getAsJsonObject("settings").get(setting.name));
                        } catch (RuntimeException e) {
                            Vetmos.LOG.warn("Bad value for {}.{}", module.name, setting.name);
                            setting.reset();
                        }
                    } else {
                        setting.reset();
                    }
                }
                module.setKey(m != null && m.has("key") ? m.get("key").getAsInt() : module.getDefaultKey());
                module.setEnabled(m != null && m.has("enabled") ? m.get("enabled").getAsBoolean() : module.isEnabledByDefault());
            }

            JsonObject hud = root != null && root.has("hud") ? root.getAsJsonObject("hud") : new JsonObject();
            for (Module module : HudManager.hudModules()) {
                HudPosition def = ((HudModule) module).defaultHudPosition();
                HudPosition pos = hud.has(module.name) ? HudPosition.fromJson(hud.getAsJsonObject(module.name), def) : def.copy();
                if (currentProfile.equals("Чистый PvP") && module.name.equals("target-hud") && !pos.locked
                    && pos.anchorX == HudPosition.AnchorX.CENTER && pos.anchorY == HudPosition.AnchorY.CENTER
                    && pos.x == 0 && pos.y == 60) pos = def.copy();
                HudManager.positions().put(module.name, pos);
            }

            io.github.qan4ur.vetmos.macro.MacroManager.fromJson(root != null && root.has("macros") ? root.getAsJsonArray("macros") : null);
        } finally {
            loading = false;
            dirty = false;
        }
    }

    private static JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 2);

        JsonObject modules = new JsonObject();
        for (Module module : ModuleManager.all()) {
            JsonObject m = new JsonObject();
            m.addProperty("enabled", module.isEnabled());
            m.addProperty("key", module.getKey());
            JsonObject s = new JsonObject();
            for (Setting<?> setting : module.getSettings()) s.add(setting.name, setting.toJson());
            m.add("settings", s);
            modules.add(module.name, m);
        }
        root.add("modules", modules);

        JsonObject hud = new JsonObject();
        for (Module module : HudManager.hudModules()) hud.add(module.name, HudManager.getPosition(module).toJson());
        root.add("hud", hud);
        root.add("macros", io.github.qan4ur.vetmos.macro.MacroManager.toJson());
        return root;
    }

    /** JSON of a profile with every module at defaults (modules enabled by default stay enabled). */
    private static JsonObject defaultsJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 2);
        JsonObject modules = new JsonObject();
        for (Module module : ModuleManager.all()) {
            JsonObject m = new JsonObject();
            m.addProperty("enabled", module.isEnabledByDefault());
            m.addProperty("key", module.getDefaultKey());
            JsonObject s = new JsonObject();
            for (Setting<?> setting : module.getSettings()) {
                Object current = setting.get();
                resetQuiet(setting);
                s.add(setting.name, setting.toJson());
                restoreQuiet(setting, current);
            }
            m.add("settings", s);
            modules.add(module.name, m);
        }
        root.add("modules", modules);
        JsonObject hud = new JsonObject();
        for (Module module : HudManager.hudModules()) hud.add(module.name, ((HudModule) module).defaultHudPosition().toJson());
        root.add("hud", hud);
        return root;
    }

    private static void resetQuiet(Setting<?> setting) {
        boolean l = loading;
        loading = true;
        setting.reset();
        loading = l;
    }

    @SuppressWarnings("unchecked")
    private static <T> void restoreQuiet(Setting<T> setting, Object value) {
        boolean l = loading;
        loading = true;
        setting.set((T) value);
        loading = l;
    }
}
