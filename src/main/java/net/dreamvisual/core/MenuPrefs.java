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

import net.dreamvisual.render.Anim;

public final class MenuPrefs extends Module {
    public final Setting.Mode language =
            this.add(new Setting.Mode("language", "Язык / Language", "Русский", "Русский", "English"));
    public final Setting.Mode style = this.add(
                    new Setting.Mode("menu_style", "Вид меню", "Минимал", "Минимал", "Dream"))
            // the full menu is gone: the menu key always opens the Click GUI
            .showIf(() -> false);
    public final Setting.Bool sounds = this.add(new Setting.Bool("sounds", "Звуки меню", true));
    public final Setting.Bool wide = this.add(new Setting.Bool("wide", "Большое меню", false));
    public final Setting.Num volume;
    public final Setting.Bool hoverSounds;
    public final Setting.Bool sliderSounds;
    public final Setting.Bool blur;
    public final Setting.Num dim;
    public final Setting.Bool spotlight;
    public final Setting.Bool ripples;
    public final Setting.Bool tips;
    public final Setting.Bool notify;
    public final Setting.Bool presetAutosave;
    public final Setting.Bool animations;
    public final Setting.Num animSpeed;
    public final Setting.Num scale;
    public final Setting.Bool drag;
    public final Setting.Bool remember;
    // the main menu (the title screen) and the wallpaper behind it and the account screen
    public final Setting.Bool frontAnimations;
    public final Setting.Bool frontParallax;
    public final Setting.Bool customWallpaper;
    public final Setting.Action pickWallpaper;
    /** Size set by dragging the menu corner, in unscaled menu units; 0 means the default size. */
    public final Setting.Num width =
            add(new Setting.Num("panel_w", "Ширина меню", 0, 0, 4000, 1, "")).showIf(() -> false);

    public final Setting.Num height =
            add(new Setting.Num("panel_h", "Высота меню", 0, 0, 4000, 1, "")).showIf(() -> false);
    public static double posX;
    public static double posY;
    public static boolean compactSidebar;

    public MenuPrefs() {
        super("menu", "Меню", "Настройки самого меню", Category.HUD, true);
        this.volume = this.add(new Setting.Num("volume", "Громкость", 70.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.sounds::on);
        this.hoverSounds = this.add(new Setting.Bool("hover_sounds", "Звук при наведении", true))
                .showIf(this.sounds::on);
        this.sliderSounds = this.add(new Setting.Bool("slider_sounds", "Щелчки ползунков", true))
                .showIf(this.sounds::on);
        this.blur = this.add(new Setting.Bool("blur", "Размытие мира", true));
        this.dim = this.add(new Setting.Num("dim", "Затемнение", 40.0, 0.0, 90.0, 5.0, "%"));
        this.spotlight = this.add(new Setting.Bool("spotlight", "Свет за курсором", true));
        this.ripples = this.add(new Setting.Bool("ripples", "Волны от клика", true));
        this.tips = this.add(new Setting.Bool("tips", "Подсказки", true));
        this.notify = this.add(new Setting.Bool("notify", "Уведомления биндов", true));
        this.presetAutosave = this.add(new Setting.Bool("preset_autosave", "Автосохранение конфига", false));
        this.animations = this.add(new Setting.Bool("animations", "Анимации", true));
        this.animSpeed = this.add(new Setting.Num("anim_speed", "Скорость", 1.0, 0.5, 2.0, 0.1, "×"))
                .showIf(this.animations::on);
        this.scale = this.add(new Setting.Num("scale", "Размер меню", 100.0, 50.0, 200.0, 5.0, "%"));
        this.drag = this.add(new Setting.Bool("drag", "Перетаскивание", true));
        this.remember =
                this.add(new Setting.Bool("remember", "Помнить позицию", true)).showIf(this.drag::on);
        this.frontAnimations = this.add(new Setting.Bool("front_anim", "Анимации главного меню", true));
        this.frontParallax = this.add(new Setting.Bool("front_parallax", "Фон движется за курсором", true));
        this.customWallpaper = this.add(new Setting.Bool("custom_wallpaper", "Свой фон главного меню", false));
        this.pickWallpaper = this.add(new Setting.Action(
                        "pick_wallpaper", "Картинка фона", "Выбрать…", net.dreamvisual.gui.Wallpaper::pick))
                .showIf(this.customWallpaper::on);
    }

    public void sync() {
        Theme.animations = this.animations.on();
        Theme.menuScale = this.scale.get() / 100.0;
        Anim.speedMul = this.animations.on() ? this.animSpeed.f() : 1.0F;
    }
}
