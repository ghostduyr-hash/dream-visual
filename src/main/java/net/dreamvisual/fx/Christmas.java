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

import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;

/**
 * Merry Christmas: the Dream Visual look for the holidays. The logo puts on a Santa hat, the menus get a snowy night
 * with fir trees, presents, a string of bulbs and tinsel across the top and falling snow, the Click GUI gets snow on its
 * edge, and the interface turns Christmas green and red. Every Dream screen draws it from here ({@code gui.XmasDecor}).
 */
public final class Christmas extends Module {
    public static final String GREEN = "Зелёная";
    public static final String MULTI = "Разноцветная";
    public static final String WARM = "Тёплая";

    public final Setting.Mode lights = this.add(new Setting.Mode("lights", "Гирлянда", GREEN, GREEN, MULTI, WARM));
    public final Setting.Bool menu = this.add(new Setting.Bool("menu", "Ёлки, подарки и снег в меню", true));
    public final Setting.Bool gui = this.add(new Setting.Bool("gui", "Снег на Click GUI", true));
    public final Setting.Bool colours = this.add(new Setting.Bool("colours", "Новогодние цвета интерфейса", true));

    private static final int[] MULTI_COLOURS = {0xFFFF3B3B, 0xFF39E65A, 0xFFFFC62E, 0xFF3D8BFF, 0xFFFF7AD9};

    public Christmas() {
        super(
                "christmas",
                "Merry Christmas",
                "Новогодний Dream Visual: лого в шапке Санты, ёлки, подарки, гирлянды, мишура и снег в меню и"
                        + " Click GUI, зелёно-красные цвета интерфейса.",
                Category.VISUALS,
                true);
        instance = this;
    }

    /** The one instance, kept here so the theme can ask without loading the module list. */
    private static Christmas instance;

    private static Christmas self() {
        return instance;
    }

    public static boolean on() {
        Christmas c = self();
        return c != null && c.enabled();
    }

    public static boolean menuOn() {
        return on() && self().menu.get();
    }

    public static boolean guiOn() {
        return on() && self().gui.get();
    }

    public static boolean coloursOn() {
        return on() && self().colours.get();
    }

    /** The colour of bulb number i of a string, as the "Гирлянда" setting says. */
    public static int bulb(int i) {
        Christmas c = self();
        String m = c == null ? GREEN : c.lights.get();
        if (MULTI.equals(m)) return MULTI_COLOURS[Math.floorMod(i, MULTI_COLOURS.length)];
        if (WARM.equals(m)) return 0xFFFFC46B;
        return 0xFF3CFF4E;
    }
}
