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

/**
 * The stand-in of the open-source build: the same calls, nothing behind them. The official client (from the
 * launcher or the ready .jar) has the online part in its place; this build works without accounts, friends,
 * sync and Premium.
 */
public final class DreamAccount {
    private DreamAccount() {}

    public static State state() {
        return State.SIGNED_OUT;
    }

    public static java.lang.String name() {
        return "";
    }

    public static boolean premium() {
        return false;
    }

    public static java.lang.String planName() {
        return "";
    }

    public static java.lang.String tier() {
        return "";
    }

    public static java.lang.String note() {
        return "";
    }

    public static boolean noteBad() {
        return false;
    }

    static java.lang.String savedToken() {
        return "";
    }

    static void tick() {}

    public static void refresh() {}

    static <T> java.util.concurrent.CompletableFuture<java.net.http.HttpResponse<T>> send(
            java.lang.String a0,
            java.lang.String a1,
            byte[] a2,
            java.lang.String a3,
            java.lang.String a4,
            boolean a5,
            int a6,
            java.net.http.HttpResponse.BodyHandler<T> a7) {
        return java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("offline build"));
    }

    public static java.util.concurrent.CompletableFuture<com.google.gson.JsonObject> json(
            java.lang.String a0, java.lang.String a1, com.google.gson.JsonObject a2) {
        return java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("offline build"));
    }

    public static java.lang.String refusal() {
        return "";
    }

    public static void signIn() {}

    public static void signOut() {}

    public static java.util.concurrent.CompletableFuture<byte[]> premiumFile(java.lang.String a0) {
        return java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("offline build"));
    }

    public static java.util.concurrent.CompletableFuture<byte[]> accountFile(java.lang.String a0) {
        return java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("offline build"));
    }

    public enum State {
        SIGNED_OUT,
        WAITING,
        LOADING,
        SIGNED_IN
    }
}
