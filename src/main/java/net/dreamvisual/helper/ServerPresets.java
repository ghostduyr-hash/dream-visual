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

import java.util.Locale;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.hud.DynamicIsland;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * A preset for each server: a preset saved "for this server" (Presets -> for this server) is put on by itself when you
 * join that server, so FunTime, HolyWorld and the rest each get their own modules and theme.
 */
public final class ServerPresets extends Module {
    public ServerPresets() {
        super(
                "server_presets",
                "Пресет для сервера",
                "Сам включает пресет, сохранённый для сервера, когда заходишь на него",
                Category.UTILITY,
                true);
    }

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> mc.execute(ServerPresets::joined));
    }

    private static String clean(String address) {
        String a = address == null ? "" : address.trim().toLowerCase(Locale.ROOT);
        if (a.endsWith(":25565")) a = a.substring(0, a.length() - 6);
        return a.startsWith("www.") ? a.substring(4) : a;
    }

    private static void joined() {
        ServerPresets m = net.dreamvisual.core.Modules.SERVER_PRESETS;
        ServerData d = Minecraft.getInstance().getCurrentServer();
        if (m == null || !m.enabled() || d == null || d.ip == null) return;
        String here = clean(d.ip);
        for (Config.Preset p : Config.presets()) {
            if (p.server().isEmpty() || !clean(p.server()).equals(here)) continue;
            if (p.name().equals(Config.activePreset())) return; // on already
            if (Config.loadPreset(p.name())) DynamicIsland.notice(Lang.tr("Пресет для сервера: ") + p.name(), true);
            return;
        }
    }
}
