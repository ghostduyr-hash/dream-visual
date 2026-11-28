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

/**
 * The stand-in of the open-source build: the same calls, nothing behind them. The official client (from the
 * launcher or the ready .jar) has the online part in its place; this build works without accounts, friends,
 * sync and Premium.
 */
public final class ArcChat {
    private ArcChat() {}

    public static boolean known() {
        return false;
    }

    public static boolean premium() {
        return false;
    }

    public static java.util.List<Group> groups() {
        return java.util.List.of();
    }

    public static java.lang.String me() {
        return "";
    }

    public static java.util.List<Message> history(java.lang.String a0) {
        return java.util.List.of();
    }

    public static int unread(java.lang.String a0) {
        return 0;
    }

    public static int unreadAll() {
        return 0;
    }

    public static void read(java.lang.String a0) {}

    public static java.lang.String note() {
        return "";
    }

    public static Group group(java.lang.String a0) {
        return null;
    }

    public static void demo() {}

    public static void open() {}

    public static void load(java.lang.String a0) {}

    public static boolean send(java.lang.String a0, java.lang.String a1) {
        return false;
    }

    public static void newGroup(java.lang.String a0, java.util.List<java.lang.String> a1) {}

    public static void leave(java.lang.String a0) {}

    public static void add(java.lang.String a0, java.lang.String a1) {}

    public static void kick(java.lang.String a0, java.lang.String a1) {}

    public static boolean fromGameChat(java.lang.String a0) {
        return false;
    }

    static boolean handle(java.lang.String a0, com.google.gson.JsonObject a1) {
        return false;
    }

    public record Member(String account, String name) {}

    public record Group(String id, String name, String owner, List<Member> members) {}

    public record Message(String account, String name, String text, long at) {}
}
