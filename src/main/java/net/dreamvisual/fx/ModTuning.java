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

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

/**
 * The Optimizer's hand on the performance mods: for the kind of computer chosen it sets Sodium, ZakoOpt and Entity
 * Culling while the game runs (each setting a slot, so switching the Optimizer off puts the player's own values back),
 * and makes sure ImmediatelyFast and BadOptimizations, which read their settings only at start-up, have every speed-up
 * on for the next start. Everything goes through reflection: a mod that is missing (Lunar Client brings other builds,
 * a player removed one) is simply skipped.
 */
final class ModTuning {
    private ModTuning() {}

    // ------------------------------------------------------------------ slots

    /** A public field of a mod's settings object, read and written as text. */
    private static Optimizer.Slot field(Supplier<Object> owner, String name) throws ReflectiveOperationException {
        Object probe = owner.get();
        if (probe == null) throw new NoSuchFieldException(name);
        Field f = probe.getClass().getField(name);
        return new Optimizer.Slot() {
            public String get() {
                try {
                    Object v = f.get(owner.get());
                    return v instanceof Enum<?> e ? e.name() : String.valueOf(v);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }

            @SuppressWarnings({"unchecked", "rawtypes"})
            public void set(String v) {
                try {
                    Class<?> t = f.getType();
                    Object o = owner.get();
                    if (t == boolean.class) f.setBoolean(o, Boolean.parseBoolean(v));
                    else if (t == int.class) f.setInt(o, Integer.parseInt(v));
                    else if (t.isEnum()) f.set(o, Enum.valueOf((Class) t, v));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }

    private static Object sodium(String group) {
        try {
            Object opts = Class.forName("net.caffeinemc.mods.sodium.client.SodiumClientMod")
                    .getMethod("options")
                    .invoke(null);
            return opts.getClass().getField(group).get(opts);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static Object zako() {
        try {
            return Class.forName("zako.opt.ZakoOptConfig").getField("values").get(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static Object cullingMod() {
        try {
            return Class.forName("dev.tr7zw.entityculling.EntityCullingModBase")
                    .getField("instance")
                    .get(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static Object culling() {
        Object mod = cullingMod();
        try {
            return mod == null ? null : mod.getClass().getField("config").get(mod);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static void put(Map<String, Optimizer.Slot> m, String key, Supplier<Object> owner, String name) {
        try {
            m.put(key, field(owner, name));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // the mod or this setting of it is not there
        }
    }

    static final String[] SODIUM_PERFORMANCE = {
        "chunkBuildDeferMode",
        "quadSplittingMode",
        "animateOnlyVisibleTextures",
        "useEntityCulling",
        "useFogOcclusion",
        "useBlockFaceCulling",
        "useNoErrorGLContext"
    };
    static final String[] ZAKO = {
        "itemLod",
        "itemLodDistance",
        "entityLod",
        "entityLodDistance",
        "playerLod",
        "entityAnimFreeze",
        "entityAnimDistance",
        "itemSingleCopy",
        "particleLod",
        "particlePhysics",
        "spawnerCull",
        "spawnerDistance"
    };

    /** The mods' settings the Optimizer looks after, next to the game's own. */
    static void slots(Map<String, Optimizer.Slot> m) {
        for (String f : SODIUM_PERFORMANCE) put(m, "sodium." + f, () -> sodium("performance"), f);
        put(m, "sodium.improvedFluidShaping", () -> sodium("quality"), "improvedFluidShaping");
        put(m, "sodium.hiddenFluidCulling", () -> sodium("quality"), "hiddenFluidCulling");
        put(m, "sodium.useAdvancedStagingBuffers", () -> sodium("advanced"), "useAdvancedStagingBuffers");
        for (String f : ZAKO) put(m, "zako." + f, ModTuning::zako, f);
        put(m, "culling.tracingDistance", ModTuning::culling, "tracingDistance");
        put(m, "culling.tickCulling", ModTuning::culling, "tickCulling");
    }

    /**
     * What each kind of computer gets from the mods. Weak: far mobs and items drawn simply, far players too, far
     * animation 20 times a second, chunk rebuilds never stall a frame. Medium: mobs and items simplified far off, players
     * always whole. Strong: only what costs nothing to see.
     */
    static void wanted(String profile, Map<String, String> w) {
        boolean weak = Optimizer.WEAK.equals(profile);
        boolean strong = Optimizer.STRONG.equals(profile);
        // Sodium: every culling on, textures animate only on screen, no GL error checks
        for (String f : new String[] {
            "animateOnlyVisibleTextures",
            "useEntityCulling",
            "useFogOcclusion",
            "useBlockFaceCulling",
            "useNoErrorGLContext"
        }) w.put("sodium." + f, "true");
        w.put("sodium.hiddenFluidCulling", "true");
        w.put("sodium.useAdvancedStagingBuffers", "true");
        if (!strong) {
            w.put("sodium.chunkBuildDeferMode", "ALWAYS");
            w.put("sodium.quadSplittingMode", weak ? "OFF" : "SAFE");
            w.put("sodium.improvedFluidShaping", "false");
        }
        // ZakoOpt: level of detail for what is far away
        w.put("zako.itemLod", "true");
        w.put("zako.itemLodDistance", weak ? "6" : "8");
        w.put("zako.entityLod", "true");
        w.put("zako.entityLodDistance", weak ? "24" : strong ? "35" : "32");
        w.put("zako.playerLod", weak ? "true" : "false");
        w.put("zako.entityAnimFreeze", weak ? "true" : "false");
        w.put("zako.entityAnimDistance", "16");
        w.put("zako.itemSingleCopy", weak ? "true" : "false");
        w.put("zako.particleLod", "true");
        w.put("zako.particlePhysics", "true");
        w.put("zako.spawnerCull", "true");
        w.put("zako.spawnerDistance", weak ? "12" : "16");
        // Entity Culling: how far it traces what is hidden behind walls (the tracing costs processor time)
        w.put("culling.tracingDistance", weak ? "64" : strong ? "128" : "96");
        w.put("culling.tickCulling", "true");
    }

    /** After slots changed: each mod saves its settings, and Sodium rebuilds the world if the change needs it. */
    static void commit(Set<String> changed) {
        if (changed.isEmpty()) return;
        System.out.println("[DreamVisual] optimizer set: " + String.join(", ", new java.util.TreeSet<>(changed)));
        if (changed.stream().anyMatch(k -> k.startsWith("sodium."))) {
            try {
                Class<?> opts = Class.forName("net.caffeinemc.mods.sodium.client.gui.SodiumOptions");
                Object o = Class.forName("net.caffeinemc.mods.sodium.client.SodiumClientMod")
                        .getMethod("options")
                        .invoke(null);
                opts.getMethod("writeToDisk", opts).invoke(null, o);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                System.err.println("[DreamVisual] optimizer: Sodium settings not saved: " + e);
            }
            boolean rebuild = changed.contains("sodium.chunkBuildDeferMode")
                    || changed.contains("sodium.quadSplittingMode")
                    || changed.contains("sodium.improvedFluidShaping")
                    || changed.contains("sodium.hiddenFluidCulling");
            Minecraft mc = Minecraft.getInstance();
            if (rebuild && mc.levelRenderer != null && mc.level != null) mc.levelRenderer.allChanged();
        }
        if (changed.stream().anyMatch(k -> k.startsWith("zako."))) {
            try {
                Class<?> c = Class.forName("zako.opt.ZakoOptConfig");
                c.getMethod("refresh").invoke(null);
                c.getMethod("save").invoke(null);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                System.err.println("[DreamVisual] optimizer: ZakoOpt settings not saved: " + e);
            }
        }
        if (changed.stream().anyMatch(k -> k.startsWith("culling."))) {
            try {
                Object mod = cullingMod();
                if (mod != null) mod.getClass().getMethod("writeConfig").invoke(mod);
            } catch (ReflectiveOperationException | RuntimeException e) {
                System.err.println("[DreamVisual] optimizer: Entity Culling settings not saved: " + e);
            }
        }
    }

    // ------------------------------------------------------------------ the start-up only mods

    private static final String[] IMMEDIATELY_FAST = {
        "enhanced_batching",
        "font_atlas_resizing",
        "map_atlas_generation",
        "skip_text_translucency_sorting",
        "fast_text_lookup",
        "avoid_redundant_framebuffer_switching"
    };

    /**
     * ImmediatelyFast and BadOptimizations read their settings once, before Dream Visual starts: every speed-up of
     * theirs that a player (or another mod) switched off is switched on in their files, for the next start.
     */
    static void startupFiles(Path config) {
        try {
            Path f = config.resolve("immediatelyfast.json");
            if (Files.isRegularFile(f)) {
                String s = Files.readString(f, StandardCharsets.UTF_8);
                String t = s;
                for (String k : IMMEDIATELY_FAST) t = t.replace("\"" + k + "\": false", "\"" + k + "\": true");
                if (!t.equals(s)) Files.writeString(f, t, StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            System.err.println("[DreamVisual] optimizer: immediatelyfast.json: " + e);
        }
        try {
            Path f = config.resolve("badoptimizations.txt");
            if (Files.isRegularFile(f)) {
                String s = Files.readString(f, StandardCharsets.UTF_8);
                String t = s.replaceAll("(?m)^(enable_[a-z_]+): false\\s*$", "$1: true");
                if (!t.equals(s)) Files.writeString(f, t, StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            System.err.println("[DreamVisual] optimizer: badoptimizations.txt: " + e);
        }
    }
}
