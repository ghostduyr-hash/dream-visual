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

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The stand-in of the open-source build: the same calls, nothing behind them. The official client (from the
 * launcher or the ready .jar) has the online part in its place; this build works without accounts, friends,
 * sync and Premium.
 */
public final class Social {
    private Social() {}

    public static boolean ready() {
        return false;
    }

    public static java.util.List<Friend> friends() {
        return java.util.List.of();
    }

    public static java.util.List<Request> incoming() {
        return java.util.List.of();
    }

    public static java.util.List<Request> outgoing() {
        return java.util.List.of();
    }

    public static Friend friend(java.lang.String a0) {
        return null;
    }

    public static Friend friendOf(net.minecraft.world.entity.player.Player a0) {
        return null;
    }

    public static Request askedBy(net.minecraft.world.entity.player.Player a0) {
        return null;
    }

    public static Request askedTo(net.minecraft.world.entity.player.Player a0) {
        return null;
    }

    public static boolean showsCoords() {
        return false;
    }

    public static void showCoords(boolean a0) {}

    public static boolean sharesInventory() {
        return false;
    }

    public static void shareInventory(boolean a0) {}

    public static boolean lit(java.lang.String a0) {
        return false;
    }

    public static void light(java.lang.String a0, boolean a1) {}

    public static boolean glows(net.minecraft.world.entity.Entity a0) {
        return false;
    }

    public static boolean anyGlow() {
        return false;
    }

    public static java.lang.String lastNote() {
        return "";
    }

    public static boolean lastNoteGood() {
        return false;
    }

    public static void note(java.lang.String a0, boolean a1) {}

    public static java.lang.String serverHere() {
        return "";
    }

    static void lost() {}

    static boolean handle(java.lang.String a0, com.google.gson.JsonObject a1) {
        return false;
    }

    public static void add(net.minecraft.world.entity.player.Player a0) {}

    public static void add(java.lang.String a0) {}

    public static void accept(java.lang.String a0) {}

    public static void decline(java.lang.String a0) {}

    public static void cancel(java.lang.String a0) {}

    public static void remove(java.lang.String a0) {}

    public static void shareMark(Friend a0) {}

    public static void sharePosition(Friend a0) {}

    public static void sendCrosshair(Friend a0, java.lang.String a1) {}

    public static void askInventory(Friend a0) {}

    public static InventoryView shown(java.lang.String a0) {
        return null;
    }

    public static java.lang.String tracking() {
        return "";
    }

    public static void track(java.lang.String a0) {}

    public static void join(Friend a0) {}

    public static net.minecraft.world.entity.player.PlayerSkin skin(java.lang.String a0, java.util.UUID a1) {
        return null;
    }

    public record Friend(
            String account,
            String name,
            UUID uuid,
            boolean online,
            boolean inWorld,
            String server,
            boolean local,
            String dim,
            Vec3 pos) {
        /** One short line: where the friend is right now. */
        public String status() {
            if (!online) return Lang.tr("Не в сети");
            if (!inWorld) return Lang.tr("В меню игры");
            if (local) return Lang.tr("Одиночная игра");
            return server == null ? Lang.tr("В игре") : server;
        }

        public boolean joinable() {
            return inWorld && !local && server != null && !server.equals(serverHere());
        }

        public boolean near() {
            Minecraft mc = Minecraft.getInstance();
            return inWorld
                    && pos != null
                    && server != null
                    && server.equals(serverHere())
                    && mc.level != null
                    && Objects.equals(dim, mc.level.dimension().identifier().toString());
        }
    }

    public record Request(String account, String name, UUID uuid) {}

    /** A friend's inventory as it came: 36 slots, then the boots up to the helmet, then the off hand. */
    public record InventoryView(String account, String name, List<ItemStack> items, boolean denied, long at) {}
}
