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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.minecraft.client.Minecraft;

/**
 * Up to 1.18.2 an Optimizer function lowered the game's own graphics settings and kept the player's ones in
 * config/dream-optimizer.json. Performance now comes from real mods in the modpack (Sodium, ZakoOpt and the rest), so
 * the function is gone. The lowered settings stay as they are, now plain Minecraft settings the player can raise in
 * Video Settings, so nobody loses FPS on the update; only the Dream Visual functions it switched off come back, once,
 * and its note is removed.
 */
public final class LegacyOptimizer {
    private LegacyOptimizer() {}

    public static void restore(Minecraft mc) {
        Path file = mc.gameDirectory.toPath().resolve("config").resolve("dream-optimizer.json");
        if (!Files.isRegularFile(file)) return;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonElement mods = o.get("_modules");
            if (mods != null && !mods.getAsString().isEmpty()) {
                Set<String> ids = new HashSet<>(Arrays.asList(mods.getAsString().split(",")));
                for (Module m : Modules.ALL) if (ids.contains(m.id) && !m.enabled()) m.setEnabled(true);
                Config.dirty();
            }
            Files.deleteIfExists(file);
            System.out.println("[DreamVisual] the old Optimizer is gone; its graphics settings are kept");
        } catch (Exception e) {
            System.err.println("[DreamVisual] old optimizer: " + e);
        }
    }
}
