/*
 * This file is part of Dream Visual, a fork of Arcanic Visuals (https://github.com/arcanic-su/arcanic)
 *
 * Copyright (c) 2026 Arcanic
 *
 * Dream Visual is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Dream Visual is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Dream Visual. If not, see <https://www.gnu.org/licenses/>.
 */
package net.dreamvisual.helper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipFile;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Lunar;
import net.dreamvisual.hud.Toasts;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The in-game catalog: resource packs, shader packs and mods from Modrinth, downloaded while the game runs.
 * A resource pack is switched on at once (the resources reload), a shader pack too when Iris is there. A mod can only
 * be loaded by a fresh start of the game (Fabric loads mods once, at launch): it is put into the mods folder and
 * {@link #restart} starts the game again with the same command line.
 */
public final class Catalog {
    private static final Logger LOGGER = LoggerFactory.getLogger("dreamvisual");
    private static final String API = "https://api.modrinth.com/v2/";
    private static final String GAME = "1.21.11";
    // Modrinth projects the game already has: Fabric API comes from the launcher, the others are nested in this jar
    private static final Set<String> PROVIDED = Set.of(
            "P7dR8mSH", // Fabric API
            "AANobbMI", // Sodium
            "gvQqBUqZ", // Lithium
            "uXXizFIs", // FerriteCore
            "5ZwdcRci", // ImmediatelyFast
            "g96Z4WVZ" // BadOptimizations
            );
    private static final String IRIS = "YL57xq9U";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10L))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Dream Catalog");
        t.setDaemon(true);
        return t;
    });

    /** What the catalog shows. */
    public enum Kind {
        RESOURCEPACK("resourcepack", "minecraft", "Ресурспаки"),
        SHADER("shader", "iris", "Шейдеры"),
        MOD("mod", "fabric", "Моды");
        public final String type, loader, title;

        Kind(String type, String loader, String title) {
            this.type = type;
            this.loader = loader;
            this.title = title;
        }
    }

    /** One project in the results. */
    public record Item(
            String id, String slug, String title, String author, String description, long downloads, String icon) {}

    /** Where an item stands: not here, downloading, here (on or off), or waiting for a restart. */
    public enum State {
        NONE,
        INGAME, // a mod the game already runs: nested in Dream Visual or put there by the launcher
        BUSY,
        OFF,
        ON,
        RESTART,
        FAILED
    }

    private static volatile List<Item> results = List.of();
    private static volatile boolean loading;
    private static volatile String error;
    private static volatile int generation;
    private static final Map<String, State> STATES = new ConcurrentHashMap<>();
    private static final Map<String, String> FILES = new ConcurrentHashMap<>(); // project id -> file name here
    private static final Map<String, Float> PROGRESS = new ConcurrentHashMap<>();
    private static final Map<String, Identifier> ICONS = new ConcurrentHashMap<>();
    private static final Set<String> ICON_ASKED = ConcurrentHashMap.newKeySet();
    private static volatile boolean restartNeeded;

    private Catalog() {}

    public static List<Item> results() {
        return results;
    }

    public static boolean loading() {
        return loading;
    }

    public static String error() {
        return error;
    }

    public static boolean restartNeeded() {
        return restartNeeded;
    }

    /** Mods go to a folder only our own launch reads: Lunar keeps its mods elsewhere and starts the game itself. */
    public static boolean modsSupported() {
        return !Lunar.RUNNING;
    }

    public static float progress(String id) {
        return PROGRESS.getOrDefault(id, 0.0F);
    }

    // ------------------------------------------------------------------ search

    /** Searches Modrinth; the newest search wins. */
    public static void search(Kind kind, String query) {
        int gen = ++generation;
        loading = true;
        error = null;
        WORK.submit(() -> {
            try {
                StringBuilder facets = new StringBuilder("[[\"project_type:" + kind.type + "\"]");
                if (kind != Kind.SHADER)
                    facets.append(",[\"versions:").append(GAME).append("\"]");
                if (kind == Kind.MOD)
                    facets.append(",[\"categories:fabric\"],[\"client_side:required\",\"client_side:optional\"]");
                facets.append(']');
                String url = API + "search?limit=30&index=" + (query.isBlank() ? "downloads" : "relevance") + "&query="
                        + enc(query.trim()) + "&facets=" + enc(facets.toString());
                JsonArray hits = json(url).getAsJsonObject().getAsJsonArray("hits");
                List<Item> list = new ArrayList<>();
                for (JsonElement e : hits) {
                    JsonObject o = e.getAsJsonObject();
                    list.add(new Item(
                            str(o, "project_id"),
                            str(o, "slug"),
                            str(o, "title"),
                            str(o, "author"),
                            str(o, "description"),
                            o.has("downloads") ? o.get("downloads").getAsLong() : 0L,
                            str(o, "icon_url")));
                }
                if (gen != generation) return;
                for (Item it : list) STATES.computeIfAbsent(it.id(), id -> stateOf(kind, it));
                results = list;
            } catch (Exception e) {
                LOGGER.warn("Catalog search failed", e);
                if (gen == generation) error = Lang.tr("Нет связи с Modrinth");
            } finally {
                if (gen == generation) loading = false;
            }
        });
    }

    /** What is on disk for a project, as far as this game knows (remembered from earlier installs). */
    private static State stateOf(Kind kind, Item it) {
        String id = it.id();
        if (kind == Kind.MOD) {
            FabricLoader fl = FabricLoader.getInstance();
            String slug = it.slug();
            if (PROVIDED.contains(id)
                    || (id.equals(IRIS) && fl.isModLoaded("iris"))
                    || (!slug.isEmpty() && (fl.isModLoaded(slug) || fl.isModLoaded(slug.replace('-', '_')))))
                return State.INGAME;
        }
        String file = remembered().getProperty(kind.type + "." + id);
        if (file == null || !Files.exists(folder(kind).resolve(file))) return State.NONE;
        FILES.put(id, file);
        return switch (kind) {
            case RESOURCEPACK ->
                Minecraft.getInstance().options.resourcePacks.contains("file/" + file) ? State.ON : State.OFF;
            case SHADER -> file.equals(irisPack()) ? State.ON : State.OFF;
            case MOD -> State.ON;
        };
    }

    public static State state(String id) {
        return STATES.getOrDefault(id, State.NONE);
    }

    // ------------------------------------------------------------------ install

    /** Downloads the project's newest file for this game and switches it on. */
    public static void install(Kind kind, Item item) {
        if (state(item.id()) == State.BUSY) return;
        STATES.put(item.id(), State.BUSY);
        PROGRESS.put(item.id(), 0.0F);
        WORK.submit(() -> {
            try {
                if (kind == Kind.MOD) {
                    if (installMod(item.id(), item.title(), new LinkedHashSet<>()) == 0) {
                        STATES.put(item.id(), State.ON);
                        toast(item.title() + ": " + Lang.tr("уже есть в игре"));
                        return;
                    }
                    STATES.put(item.id(), State.RESTART);
                    restartNeeded = true;
                    toast(item.title() + ": " + Lang.tr("заработает после перезапуска"));
                    return;
                }
                JsonObject file = newestFile(kind, item.id(), true);
                if (file == null) throw new IllegalStateException("no file for " + GAME);
                Path to = folder(kind).resolve(safeName(str(file, "filename")));
                download(file, to, item.id());
                FILES.put(item.id(), to.getFileName().toString());
                remember(kind.type + "." + item.id(), to.getFileName().toString());
                Minecraft.getInstance().execute(() -> enable(kind, item));
            } catch (Exception e) {
                LOGGER.warn("Catalog install of {} failed", item.title(), e);
                STATES.put(item.id(), State.FAILED);
                toast(item.title() + ": " + Lang.tr("не удалось скачать"));
            }
        });
    }

    /** Switches an installed pack on (main thread). */
    public static void enable(Kind kind, Item item) {
        String file = FILES.get(item.id());
        if (file == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (kind == Kind.RESOURCEPACK) {
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            String id = "file/" + file;
            List<String> on = new ArrayList<>(repo.getSelectedIds());
            on.remove(id);
            on.add(id); // last = on top
            repo.setSelected(on);
            mc.options.updateResourcePacks(repo);
            STATES.put(item.id(), State.ON);
            toast(item.title() + ": " + Lang.tr("включён"));
        } else if (kind == Kind.SHADER) {
            if (!FabricLoader.getInstance().isModLoaded("iris")) {
                // Iris is a mod: it comes with the next start, the pack is chosen for it already
                STATES.put(item.id(), State.BUSY);
                WORK.submit(() -> {
                    try {
                        writeIrisChoice(file, true);
                        installMod(IRIS, "Iris", new LinkedHashSet<>());
                        STATES.put(item.id(), State.RESTART);
                        restartNeeded = true;
                        toast(Lang.tr("Шейдерам нужен Iris: он скачан, перезапусти игру"));
                    } catch (Exception e) {
                        LOGGER.warn("Iris install failed", e);
                        STATES.put(item.id(), State.FAILED);
                    }
                });
                return;
            }
            if (irisApply(file, true)) {
                for (Map.Entry<String, State> e : STATES.entrySet())
                    if (e.getValue() == State.ON
                            && !e.getKey().equals(item.id())
                            && FILES.containsKey(e.getKey())
                            && Files.exists(folder(Kind.SHADER).resolve(FILES.get(e.getKey())))) e.setValue(State.OFF);
                STATES.put(item.id(), State.ON);
                toast(item.title() + ": " + Lang.tr("включён"));
            } else {
                STATES.put(item.id(), State.OFF);
                toast(Lang.tr("Iris не смог включить шейдер"));
            }
        }
    }

    /** Switches a pack off (main thread); a mod is removed, which also takes a restart. */
    public static void disable(Kind kind, Item item) {
        String file = FILES.get(item.id());
        if (file == null) return;
        Minecraft mc = Minecraft.getInstance();
        switch (kind) {
            case RESOURCEPACK -> {
                PackRepository repo = mc.getResourcePackRepository();
                List<String> on = new ArrayList<>(repo.getSelectedIds());
                on.remove("file/" + file);
                repo.setSelected(on);
                mc.options.updateResourcePacks(repo);
                STATES.put(item.id(), State.OFF);
            }
            case SHADER -> {
                irisApply(null, false);
                STATES.put(item.id(), State.OFF);
            }
            case MOD -> {
                Path p = folder(Kind.MOD).resolve(file);
                try {
                    // a loaded jar is locked on Windows: renamed now, gone with the next start
                    Files.move(p, p.resolveSibling(file + ".disabled"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    LOGGER.warn("Could not switch off {}", file, e);
                }
                remember(kind.type + "." + item.id(), null);
                FILES.remove(item.id());
                STATES.put(item.id(), State.NONE);
                restartNeeded = true;
            }
        }
    }

    /** A mod and the mods it needs, unless the game has them already. */
    /** @return how many jars were added to the mods folder */
    private static int installMod(String project, String title, Set<String> seen) throws Exception {
        if (!seen.add(project) || PROVIDED.contains(project)) return 0;
        int added = 0;
        JsonObject version = newestVersion(Kind.MOD, project, false);
        if (version == null) throw new IllegalStateException(title + ": no Fabric build for " + GAME);
        JsonObject file = primary(version);
        Path mods = folder(Kind.MOD);
        Path to = mods.resolve(safeName(str(file, "filename")));
        Path part = mods.resolve(to.getFileName() + ".part");
        download(file, part, project);
        String modId = modId(part);
        if (modId != null && FabricLoader.getInstance().isModLoaded(modId)) {
            Files.deleteIfExists(part); // already in the game (nested here, or in the folder under another name)
        } else {
            Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
            FILES.put(project, to.getFileName().toString());
            remember("mod." + project, to.getFileName().toString());
            added++;
        }
        for (JsonElement d : version.getAsJsonArray("dependencies")) {
            JsonObject o = d.getAsJsonObject();
            if ("required".equals(str(o, "dependency_type"))
                    && o.has("project_id")
                    && !o.get("project_id").isJsonNull())
                added += installMod(o.get("project_id").getAsString(), title, seen);
        }
        return added;
    }

    private static String modId(Path jar) {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var e = z.getEntry("fabric.mod.json");
            if (e == null) return null;
            try (InputStream in = z.getInputStream(e)) {
                return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject()
                        .get("id")
                        .getAsString();
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static JsonObject newestFile(Kind kind, String project, boolean anyVersion) throws Exception {
        JsonObject v = newestVersion(kind, project, anyVersion);
        return v == null ? null : primary(v);
    }

    /** The newest version for this game; packs fall back to any version (most of them still work). */
    private static JsonObject newestVersion(Kind kind, String project, boolean anyVersion) throws Exception {
        String base = API + "project/" + project + "/version?loaders=" + enc("[\"" + kind.loader + "\"]");
        JsonArray vs =
                json(base + "&game_versions=" + enc("[\"" + GAME + "\"]")).getAsJsonArray();
        if (vs.isEmpty() && anyVersion) vs = json(base).getAsJsonArray();
        if (vs.isEmpty() && kind == Kind.SHADER)
            vs = json(API + "project/" + project + "/version").getAsJsonArray();
        return vs.isEmpty() ? null : vs.get(0).getAsJsonObject();
    }

    private static JsonObject primary(JsonObject version) {
        JsonArray files = version.getAsJsonArray("files");
        for (JsonElement f : files) if (f.getAsJsonObject().get("primary").getAsBoolean()) return f.getAsJsonObject();
        return files.get(0).getAsJsonObject();
    }

    private static void download(JsonObject file, Path to, String id) throws Exception {
        Files.createDirectories(to.getParent());
        String sha1 = file.getAsJsonObject("hashes").get("sha1").getAsString();
        long size = file.has("size") ? file.get("size").getAsLong() : 0L;
        HttpRequest req = HttpRequest.newBuilder(URI.create(str(file, "url")))
                .timeout(Duration.ofMinutes(5L))
                .header("User-Agent", "DreamVisual")
                .build();
        HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        Path tmp = to.resolveSibling(to.getFileName() + ".dl");
        try (InputStream in = res.body();
                var out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[64 * 1024];
            long got = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                md.update(buf, 0, n);
                got += n;
                if (size > 0) PROGRESS.put(id, Math.min(1.0F, got / (float) size));
            }
        }
        if (!HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha1)) {
            Files.deleteIfExists(tmp);
            throw new IllegalStateException("checksum mismatch");
        }
        Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
        PROGRESS.put(id, 1.0F);
    }

    // ------------------------------------------------------------------ Iris

    private static String irisPack() {
        try {
            Path p = FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
            if (!Files.exists(p)) return null;
            Properties pr = new Properties();
            try (InputStream in = Files.newInputStream(p)) {
                pr.load(in);
            }
            return "false".equals(pr.getProperty("enableShaders")) ? null : pr.getProperty("shaderPack");
        } catch (Exception e) {
            return null;
        }
    }

    /** Before Iris is installed: its config, so it starts with this pack on. */
    private static void writeIrisChoice(String pack, boolean on) throws Exception {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
        Properties pr = new Properties();
        if (Files.exists(p))
            try (InputStream in = Files.newInputStream(p)) {
                pr.load(in);
            }
        pr.setProperty("shaderPack", pack == null ? "" : pack);
        pr.setProperty("enableShaders", on ? "true" : "false");
        try (var out = Files.newOutputStream(p)) {
            pr.store(out, "This file stores configuration options for Iris, such as the currently active shaderpack");
        }
    }

    /** Iris, through its own config and reload: the same steps its shader pack screen takes. */
    private static boolean irisApply(String pack, boolean on) {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object cfg = iris.getMethod("getIrisConfig").invoke(null);
            if (pack != null)
                cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, on);
            cfg.getClass().getMethod("save").invoke(cfg);
            iris.getMethod("reload").invoke(null);
            return true;
        } catch (Throwable t) {
            LOGGER.warn("Iris shader switch failed", t);
            return false;
        }
    }

    // ------------------------------------------------------------------ restart

    /**
     * Starts the game again with the command line it was started with, once this one has quit: the JVM's own
     * arguments, the class path and the main class with the game's arguments.
     */
    public static boolean restart() {
        try {
            String java = ProcessHandle.current().info().command().orElse(null);
            String cmd = System.getProperty("sun.java.command");
            if (java == null || cmd == null || cmd.isBlank() || Lunar.RUNNING) return false;
            List<String> line = new ArrayList<>();
            line.add(java);
            line.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
            line.add("-cp");
            line.add(System.getProperty("java.class.path"));
            line.addAll(splitCommand(cmd));
            Path dir = FabricLoader.getInstance().getGameDir();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    new ProcessBuilder(line)
                            .directory(dir.toFile())
                            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                            .redirectError(ProcessBuilder.Redirect.DISCARD)
                            .start();
                } catch (Exception e) {
                    LOGGER.error("Restart failed", e);
                }
            }));
            Minecraft.getInstance().stop();
            return true;
        } catch (Exception e) {
            LOGGER.warn("Restart failed", e);
            return false;
        }
    }

    /**
     * "main.Class --key value with spaces --flag": the main class, then each {@code --key} and its value. Values may
     * hold spaces (a folder under a user name with a space), so a value runs up to the next {@code --key}.
     */
    static List<String> splitCommand(String cmd) {
        String[] parts = cmd.trim().split(" ");
        List<String> out = new ArrayList<>();
        out.add(parts[0]);
        StringBuilder value = null;
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i];
            if (p.startsWith("--") && p.length() > 2) {
                if (value != null) out.add(value.toString());
                value = null;
                out.add(p);
            } else if (value == null) {
                value = new StringBuilder(p);
            } else {
                value.append(' ').append(p);
            }
        }
        if (value != null) out.add(value.toString());
        return out;
    }

    // ------------------------------------------------------------------ icons

    /** The project's icon, once it has been fetched (PNG and JPEG; other formats keep the letter). */
    public static Identifier icon(Item item) {
        Identifier id = ICONS.get(item.id());
        if (id != null || item.icon().isEmpty() || !ICON_ASKED.add(item.id())) return id;
        WORK.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(item.icon()))
                        .timeout(Duration.ofSeconds(15L))
                        .header("User-Agent", "DreamVisual")
                        .build();
                byte[] bytes =
                        HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray()).body();
                Minecraft.getInstance().execute(() -> {
                    try {
                        NativeImage img = NativeImage.read(bytes);
                        Identifier loc = Identifier.fromNamespaceAndPath(
                                "dreamvisual", "catalog/" + item.id().toLowerCase());
                        Minecraft.getInstance()
                                .getTextureManager()
                                .register(loc, new DynamicTexture(() -> "catalog " + item.id(), img));
                        ICONS.put(item.id(), loc);
                    } catch (Exception ignored) {
                        // WebP and GIF icons: the card shows the first letter
                    }
                });
            } catch (Exception ignored) {
                // no icon then
            }
        });
        return null;
    }

    // ------------------------------------------------------------------ files

    public static Path folder(Kind kind) {
        Path game = FabricLoader.getInstance().getGameDir();
        return switch (kind) {
            case RESOURCEPACK -> game.resolve("resourcepacks");
            case SHADER -> game.resolve("shaderpacks");
            case MOD -> game.resolve("mods");
        };
    }

    private static Path rememberFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("dreamvisual").resolve("catalog.properties");
    }

    private static synchronized Properties remembered() {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(rememberFile())) {
            p.load(in);
        } catch (Exception ignored) {
            // nothing installed yet
        }
        return p;
    }

    private static synchronized void remember(String key, String file) {
        Properties p = remembered();
        if (file == null) p.remove(key);
        else p.setProperty(key, file);
        try {
            Files.createDirectories(rememberFile().getParent());
            try (var out = Files.newOutputStream(rememberFile())) {
                p.store(out, "Dream Visual catalog: files it installed");
            }
        } catch (Exception e) {
            LOGGER.warn("Catalog could not save its list", e);
        }
    }

    private static String safeName(String name) {
        String n = name.replaceAll("[\\\\/:*?\"<>|]", "_");
        return n.isBlank() ? "download" : n;
    }

    private static JsonElement json(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15L))
                .header("User-Agent", "DreamVisual")
                .header("Accept", "application/json")
                .build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode() + " for " + url);
        return JsonParser.parseString(res.body());
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? "" : e.getAsString();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static void toast(String text) {
        Minecraft.getInstance().execute(() -> Toasts.setting(text, true));
    }
}
