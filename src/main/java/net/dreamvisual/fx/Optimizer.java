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
package net.dreamvisual.fx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.server.level.ParticleStatus;

public final class Optimizer extends Module {
    public static final String WEAK = "Слабый ПК";
    public static final String MEDIUM = "Средний ПК";
    public static final String STRONG = "Мощный ПК";

    // the three kinds of computer; the names before 1.18.2 still load
    public final Setting.Mode profile = this.add(new Setting.Mode("profile", "Компьютер", MEDIUM, WEAK, MEDIUM, STRONG)
            .alias("Ультра", WEAK)
            .alias("Максимум FPS", WEAK)
            .alias("Баланс", MEDIUM));
    public final Setting.Num distance =
            this.add(new Setting.Num("distance", "Дальность прорисовки", 6.0, 2.0, 16.0, 1.0, " чанков")
                    .showIf(this::notStrong));
    public final Setting.Bool particles =
            this.add(new Setting.Bool("particles", "Меньше частиц", true).showIf(this::notStrong));
    public final Setting.Bool effects =
            this.add(new Setting.Bool("effects", "Упростить эффекты Dream Visual", true).showIf(this::notStrong));
    public final Setting.Bool strip = this.add(
            new Setting.Bool("strip", "Выключить визуальные функции", false).showIf(() -> this.profile.is(WEAK)));
    public final Setting.Bool unlock = this.add(new Setting.Bool("unlock", "Снять ограничение FPS", true));
    private String applied;
    private static final String MODULES = "_modules";

    public Optimizer() {
        super(
                "optimizer",
                "Оптимайзер",
                "Поднимает FPS под твой компьютер: слабый, средний или мощный. Выключишь — всё вернётся как было.",
                Category.WORLD,
                true);
    }

    private boolean notStrong() {
        return !this.profile.is(STRONG);
    }

    public static boolean lowEffects() {
        Optimizer o = Modules.OPTIMIZER;
        return o != null && o.enabled() && o.notStrong() && o.effects.on();
    }

    /** At start-up: the mods that read their settings only then get every speed-up of theirs on. */
    public static void startup() {
        if (Modules.OPTIMIZER != null && Modules.OPTIMIZER.enabled())
            ModTuning.startupFiles(
                    Minecraft.getInstance().gameDirectory.toPath().resolve("config"));
    }

    private static <T> Slot slot(final OptionInstance<T> o, final Function<String, T> parse) {
        return new Slot() {
            public String get() {
                T v = o.get();
                String text;
                if (v instanceof Enum<?> e) {
                    text = e.name();
                } else {
                    text = String.valueOf(v);
                }

                return text;
            }

            public void set(String v) {
                o.set(parse.apply(v));
            }
        };
    }

    private static Map<String, Slot> slots() {
        Options o = Minecraft.getInstance().options;
        Map<String, Slot> m = new LinkedHashMap<>();
        m.put("renderDistance", slot(o.renderDistance(), Integer::valueOf));
        m.put("simulationDistance", slot(o.simulationDistance(), Integer::valueOf));
        m.put("entityDistanceScaling", slot(o.entityDistanceScaling(), Double::valueOf));
        m.put("cloudStatus", slot(o.cloudStatus(), CloudStatus::valueOf));
        m.put("particles", slot(o.particles(), ParticleStatus::valueOf));
        m.put("entityShadows", slot(o.entityShadows(), Boolean::valueOf));
        m.put("ambientOcclusion", slot(o.ambientOcclusion(), Boolean::valueOf));
        m.put("biomeBlendRadius", slot(o.biomeBlendRadius(), Integer::valueOf));
        m.put("improvedTransparency", slot(o.improvedTransparency(), Boolean::valueOf));
        m.put("cutoutLeaves", slot(o.cutoutLeaves(), Boolean::valueOf));
        m.put("vignette", slot(o.vignette(), Boolean::valueOf));
        m.put("chunkSectionFadeInTime", slot(o.chunkSectionFadeInTime(), Double::valueOf));
        m.put("prioritizeChunkUpdates", slot(o.prioritizeChunkUpdates(), PrioritizeChunkUpdates::valueOf));
        m.put("menuBackgroundBlurriness", slot(o.menuBackgroundBlurriness(), Integer::valueOf));
        m.put("mipmapLevels", slot(o.mipmapLevels(), Integer::valueOf));
        m.put("bobView", slot(o.bobView(), Boolean::valueOf));
        m.put("screenEffectScale", slot(o.screenEffectScale(), Double::valueOf));
        m.put("fovEffectScale", slot(o.fovEffectScale(), Double::valueOf));
        m.put("enableVsync", slot(o.enableVsync(), Boolean::valueOf));
        m.put("framerateLimit", slot(o.framerateLimit(), Integer::valueOf));
        // and the performance mods: Sodium, ZakoOpt, Entity Culling
        ModTuning.slots(m);
        return m;
    }

    private static File backupFile() {
        return new File(Minecraft.getInstance().gameDirectory, "config/dream-optimizer.json");
    }

    /**
     * What each kind of computer gets. Weak: everything that costs, down to the bone. Medium: the heavy parts off, the
     * look kept. Strong: the picture as it is, only the waste removed (chunk rebuilds that stall a frame, the FPS cap,
     * the far simulation, fancy clouds). A setting is never raised above what the player had.
     */
    private Map<String, String> wanted(Map<String, String> before) {
        boolean weak = this.profile.is(WEAK);
        boolean strong = this.profile.is(STRONG);
        Map<String, String> w = new LinkedHashMap<>();
        int had = parse(before.get("renderDistance"), 12);
        int sim = parse(before.get("simulationDistance"), 12);
        int blend = parse(before.get("biomeBlendRadius"), 2);
        if (!strong) {
            int dist = weak ? this.distance.i() : Math.max(this.distance.i(), 8);
            w.put("renderDistance", String.valueOf(Math.max(2, Math.min(had, dist))));
        }
        w.put("simulationDistance", String.valueOf(Math.max(5, Math.min(sim, weak ? 5 : strong ? 10 : 8))));
        w.put("cloudStatus", weak ? "OFF" : "FAST");
        w.put("prioritizeChunkUpdates", "NONE");
        w.put("biomeBlendRadius", String.valueOf(Math.min(blend, weak ? 0 : strong ? 2 : 1)));
        if (!strong) {
            w.put("entityDistanceScaling", weak ? "0.5" : "0.75");
            if (this.particles.on() || weak) w.put("particles", weak ? "MINIMAL" : "DECREASED");
            w.put("entityShadows", "false");
            w.put("improvedTransparency", "false");
            w.put("cutoutLeaves", "true");
            w.put("ambientOcclusion", weak ? "false" : "true");
        }
        if (weak) {
            w.put("mipmapLevels", "0");
            w.put("vignette", "false");
            w.put("chunkSectionFadeInTime", "0.0");
            w.put("menuBackgroundBlurriness", "0");
        }
        if (this.unlock.on()) {
            w.put("enableVsync", "false");
            w.put("framerateLimit", "260");
        }
        ModTuning.wanted(this.profile.get(), w);
        return w;
    }

    private static int parse(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (RuntimeException e) {
            return def;
        }
    }

    /** Weak computer with the visual functions switched off as well. */
    public boolean ultra() {
        return this.profile.is(WEAK) && this.strip.on();
    }

    private static boolean visual(Module m) {
        return m != Modules.OPTIMIZER
                && m != Modules.KILLSOUND
                && m != Modules.HITSOUND
                && m != Modules.NOTIFY
                && m.category != Category.HUD;
    }

    private void visuals(Map<String, String> before) throws IOException {
        if (this.enabled() && this.ultra()) {
            if (!before.containsKey("_modules")) {
                StringBuilder on = new StringBuilder();

                for (Module m : Modules.ALL) {
                    if (visual(m) && m.enabled()) {
                        on.append(on.length() > 0 ? "," : "").append(m.id);
                    }
                }

                before.put("_modules", on.toString());
                write(before);
            }

            for (Module m : Modules.ALL) {
                if (visual(m) && m.enabled()) {
                    m.setEnabled(false);
                }
            }
        } else if (before.containsKey("_modules")) {
            Set<String> ids = new HashSet(Arrays.asList(((String) before.remove("_modules")).split(",")));

            for (Module m : Modules.ALL) {
                if (ids.contains(m.id) && !m.enabled()) {
                    m.setEnabled(true);
                }
            }

            write(before);
        }

        Config.dirty();
    }

    private static void write(Map<String, String> before) throws IOException {
        JsonObject o = new JsonObject();
        before.forEach(o::addProperty);
        File f = backupFile();
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), o.toString(), StandardCharsets.UTF_8);
    }

    private String signature() {
        return this.profile.get() + "|" + this.distance.i() + "|" + this.particles.on() + "|" + this.unlock.on() + "|"
                + this.strip.on();
    }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && mc.level != null) {
            String now = this.signature();
            if (!now.equals(this.applied)) {
                this.apply();
                this.applied = now;
            }
        }
    }

    protected void onDisable() {
        this.restore();
        this.applied = null;
    }

    private void apply() {
        try {
            Map<String, Slot> slots = slots();
            Map<String, String> before = readBackup();
            if (before == null) {
                before = new LinkedHashMap<>();

                for (Map.Entry<String, Slot> e : slots.entrySet()) {
                    before.put(e.getKey(), ((Slot) e.getValue()).get());
                }

                write(before);
            }

            for (Map.Entry<String, Slot> e : slots.entrySet()) {
                before.putIfAbsent(e.getKey(), ((Slot) e.getValue()).get());
            }

            this.visuals(before);
            Map<String, String> want = this.wanted(before);
            Set<String> changed = new HashSet<>();

            for (Map.Entry<String, Slot> e : slots.entrySet()) {
                String v = (String) want.getOrDefault(e.getKey(), before.get(e.getKey()));
                if (v != null && !v.equals(((Slot) e.getValue()).get())) {
                    try {
                        ((Slot) e.getValue()).set(v);
                        changed.add(e.getKey());
                    } catch (RuntimeException ex) {
                        System.err.println("[DreamVisual] optimizer " + e.getKey() + ": " + ex);
                    }
                }
            }
            ModTuning.commit(changed);
        } catch (Exception e) {
            System.err.println("[DreamVisual] optimizer: " + e);
        }
    }

    private void restore() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options == null) {
                return;
            }

            Map<String, String> before = readBackup();
            if (before == null) {
                return;
            }

            Map<String, Slot> slots = slots();
            if (before.containsKey("_modules")) {
                Set<String> ids =
                        new HashSet(Arrays.asList(before.get("_modules").split(",")));

                for (Module m : Modules.ALL) {
                    if (ids.contains(m.id) && !m.enabled()) {
                        m.setEnabled(true);
                    }
                }

                Config.dirty();
            }

            Set<String> changed = new HashSet<>();
            for (Map.Entry<String, String> e : before.entrySet()) {
                Slot s = (Slot) slots.get(e.getKey());
                if (s != null && !e.getValue().equals(s.get())) {
                    try {
                        s.set(e.getValue());
                        changed.add(e.getKey());
                    } catch (RuntimeException ex) {
                        System.err.println("[DreamVisual] optimizer " + e.getKey() + ": " + ex);
                    }
                }
            }

            ModTuning.commit(changed);
            Files.deleteIfExists(backupFile().toPath());
            mc.options.save();
        } catch (Exception e) {
            System.err.println("[DreamVisual] optimizer: " + e);
        }
    }

    private static Map<String, String> readBackup() {
        File f = backupFile();
        if (!f.isFile()) {
            return null;
        } else {
            try {
                JsonObject o = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8))
                        .getAsJsonObject();
                Map<String, String> m = new LinkedHashMap<>();

                for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                    m.put(e.getKey(), ((JsonElement) e.getValue()).getAsString());
                }

                return m;
            } catch (Exception e) {
                return null;
            }
        }
    }

    interface Slot {
        String get();

        void set(String value);
    }
}
