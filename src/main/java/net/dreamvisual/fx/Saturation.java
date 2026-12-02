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
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;

/**
 * Saturation: colour grading of the world (the interface stays as it is): brightness, contrast, saturation, vibrance
 * and temperature, with a few ready looks. Drawn by {@code AmbienceWeather.grade} over the finished world frame.
 */
public final class Saturation extends Module {
    /** {name, brightness, contrast, saturation, vibrance, temperature}. */
    private static final Object[][] LOOKS = {
        {"Свой", null},
        {"Сочный", 4.0, 112.0, 135.0, 35.0, 0.0},
        {"Кино", -4.0, 118.0, 85.0, 0.0, 12.0},
        {"Тёплый", 3.0, 105.0, 110.0, 10.0, 45.0},
        {"Холодный", 0.0, 108.0, 95.0, 10.0, -45.0},
        {"Пастель", 10.0, 82.0, 80.0, 20.0, 5.0},
        {"Яркий день", 12.0, 108.0, 118.0, 20.0, 8.0},
        {"Ч/Б", 0.0, 120.0, 0.0, 0.0, 0.0},
        {"Нуар", -8.0, 145.0, 0.0, 0.0, -10.0}
    };

    public final Setting.Mode look = this.add(new Setting.Mode("look", "Готовый вид", "Свой", names()));
    public final Setting.Num brightness = this.add(new Setting.Num("brightness", "Яркость", 0, -100, 100, 1, "%"));
    public final Setting.Num contrast = this.add(new Setting.Num("contrast", "Контраст", 100, 0, 200, 1, "%"));
    public final Setting.Num saturation = this.add(new Setting.Num("saturation", "Насыщенность", 120, 0, 200, 1, "%"));
    public final Setting.Num vibrance = this.add(new Setting.Num("vibrance", "Сочность", 0, 0, 100, 1, "%"));
    public final Setting.Num temperature = this.add(new Setting.Num("temperature", "Температура", 0, -100, 100, 1, ""));
    public final Setting.Action reset =
            this.add(new Setting.Action("reset", "Сбросить", "Как в игре", this::neutralise));

    private String applied = "Свой";

    public Saturation() {
        super("color_grade", "Saturation", "Яркость, контраст и насыщенность мира", Category.WORLD, false);
    }

    private static String[] names() {
        String[] out = new String[LOOKS.length];
        for (int i = 0; i < out.length; i++) out[i] = (String) LOOKS[i][0];
        return out;
    }

    /** Nothing to draw: every slider is where the game is. */
    public boolean neutral() {
        return Math.abs(this.brightness.get()) < 0.5
                && Math.abs(this.contrast.get() - 100.0) < 0.5
                && Math.abs(this.saturation.get() - 100.0) < 0.5
                && this.vibrance.get() < 0.5
                && Math.abs(this.temperature.get()) < 0.5;
    }

    private void neutralise() {
        this.look.set("Свой");
        this.applied = "Свой";
        this.brightness.set(0.0);
        this.contrast.set(100.0);
        this.saturation.set(100.0);
        this.vibrance.set(0.0);
        this.temperature.set(0.0);
        Config.dirty();
    }

    @Override
    public void tick() {
        // a ready look puts its numbers into the sliders once; moving a slider afterwards makes it "Свой" again
        String now = this.look.get();
        if (!now.equals(this.applied)) {
            this.applied = now;
            for (Object[] l : LOOKS) {
                if (!l[0].equals(now) || l[1] == null) continue;
                this.brightness.set((Double) l[1]);
                this.contrast.set((Double) l[2]);
                this.saturation.set((Double) l[3]);
                this.vibrance.set((Double) l[4]);
                this.temperature.set((Double) l[5]);
                Config.dirty();
            }
        }
    }
}
