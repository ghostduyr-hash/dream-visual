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
package net.dreamvisual.core;

import java.util.Map;

/**
 * The stand-in of the open-source build: the same calls, nothing behind them. The official client (from the
 * launcher or the ready .jar) has the online part in its place; this build works without accounts, friends,
 * sync and Premium.
 */
public final class Sync {
    private Sync() {}

    public static java.util.Map<String, String> look(net.minecraft.world.entity.Entity a0) {
        return java.util.Map.of();
    }

    public static void hidden(boolean a0) {}

    public static java.lang.String[] discordInfo() {
        return new String[] {"", ""};
    }

    public static boolean ours(java.lang.String a0) {
        return false;
    }

    static java.lang.String api() {
        return "";
    }

    public static void pickApi() {}

    static void unreachable() {}

    static boolean canFallBack() {
        return false;
    }

    static java.lang.String token() {
        return "";
    }

    static void setToken(java.lang.String a0) {}

    public static boolean signedIn() {
        return false;
    }

    public static boolean on() {
        return false;
    }

    public static Remote of(java.util.UUID a0) {
        return null;
    }

    public static Remote of(net.minecraft.world.entity.Entity a0) {
        return null;
    }

    public static void tick(net.minecraft.client.Minecraft a0) {}

    public static boolean post(com.google.gson.JsonObject a0) {
        return false;
    }

    static boolean send(com.google.gson.JsonObject a0) {
        return false;
    }

    static void log(java.lang.String a0) {}

    public static void badge(
            net.minecraft.world.entity.Avatar a0, net.minecraft.client.renderer.entity.state.AvatarRenderState a1) {}

    public static record Remote(String emote, String cape, Map<String, String> wear, String title, int titleColor) {
        public String worn(String slot) {
            return this.wear == null ? null : this.wear.get(slot);
        }
    }
}
