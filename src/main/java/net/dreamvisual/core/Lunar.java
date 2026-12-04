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

import java.lang.management.ManagementFactory;

/**
 * Lunar Client runs Fabric mods through its own add-on (its Genesis boot and a fork of Fabric Loader). Inside it Dream
 * Visual leaves Lunar's own title and server screens alone and opens its menu on Right Ctrl, since Right Shift is
 * Lunar's mod menu.
 */
public final class Lunar {
    private Lunar() {}

    public static final boolean RUNNING = detect();

    private static boolean detect() {
        try {
            ClassLoader sys = ClassLoader.getSystemClassLoader();
            if (sys.getResource("com/moonsworth/lunar/genesis/Genesis.class") != null) return true;
            if (Lunar.class.getClassLoader().getResource("com/moonsworth/lunar/genesis/Genesis.class") != null)
                return true;
        } catch (RuntimeException ignored) {
        }
        try {
            if (System.getProperty("sun.java.command", "").contains("com.moonsworth.lunar")) return true;
            for (String a : ManagementFactory.getRuntimeMXBean().getInputArguments())
                if (a.contains("lunarclient") || a.contains("moonsworth")) return true;
        } catch (RuntimeException | LinkageError ignored) {
        }
        return false;
    }

    private static boolean warned;

    /**
     * The wrong jar for where it runs: the regular one in Lunar carries a second Sodium (and the other performance
     * mods) next to Lunar's own, which costs frames and stutters; the Lunar one elsewhere carries no Sodium at all.
     * Said once, on joining a world.
     */
    public static void warnWrongJar() {
        if (warned) return;
        String msg = null;
        if (RUNNING && !Edition.LUNAR) msg = "Lunar Client: поставь dreamvisual-lunar.jar — этот файл тормозит в Lunar";
        else if (!RUNNING && Edition.LUNAR) msg = "Это версия для Lunar Client — в обычном лаунчере поставь обычную";
        if (msg == null) return;
        warned = true;
        System.err.println("[DreamVisual] " + msg);
        net.dreamvisual.hud.Toasts.setting(Lang.tr(msg), false);
    }

    /** The default key of the Dream menu: Right Shift, or Right Ctrl in Lunar Client. */
    public static int menuKey() {
        return RUNNING ? 345 : 344;
    }
}
