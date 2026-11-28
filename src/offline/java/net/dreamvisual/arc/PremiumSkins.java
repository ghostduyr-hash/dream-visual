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
package net.dreamvisual.arc;

/**
 * The stand-in of the open-source build: the same calls, nothing behind them. The official client (from the
 * launcher or the ready .jar) has the online part in its place; this build works without accounts, friends,
 * sync and Premium.
 */
public final class PremiumSkins {
    private PremiumSkins() {}

    public static boolean locked(net.dreamvisual.arc.MeleeDesign a0) {
        return false;
    }

    public static boolean ready(net.dreamvisual.arc.MeleeDesign a0) {
        return false;
    }

    private enum Got {
        LOADING,
        READY,
        FAILED
    }

    private record Entry(Got got, long at) {}
}
