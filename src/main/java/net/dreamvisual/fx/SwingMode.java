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

public enum SwingMode {
    SMOOTH("Плавная"),
    PUNCH("Панч"),
    SLIDE("Слайд"),
    SWAG("Свэговая"),
    SELF_BACK("В себя"),
    CHOP("Рубящая"),
    STAB("Колющая"),
    SPIN("Вихрь"),
    WINDMILL("Мельница"),
    EXCALIBUR("Экскалибур"),
    PENDULUM("Маятник"),
    SHAKE("Тряска"),
    BOUNCE("Пружина"),
    DASH("Рывок"),
    UPPERCUT("Апперкот"),
    DIAGONAL("Диагональ"),
    BOOMERANG("Бумеранг"),
    FLIP("Сальто"),
    SCISSORS("Ножницы"),
    PUSH("Толчок"),
    WAVE("Волна"),
    ORBIT("Орбита"),
    SAMURAI("Самурай"),
    TAP("Тап"),
    DOUBLE("Двойной удар"),
    RISE("Взмах вверх");

    private final String text;

    private SwingMode(String text) {
        this.text = text;
    }

    /** Every style's name, in menu order. */
    public static String[] names() {
        SwingMode[] v = values();
        String[] out = new String[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i].text;
        return out;
    }

    public static SwingMode of(String text) {
        for (SwingMode m : values()) {
            if (m.text.equals(text)) {
                return m;
            }
        }

        return SMOOTH;
    }
}
