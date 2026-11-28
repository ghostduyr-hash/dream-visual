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
package net.dreamvisual.helper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.hud.DynamicIsland;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/**
 * Screenshots: what F2 takes is copied to the clipboard at once, ready to paste in Discord or a chat; the gallery
 * shows them all.
 */
public final class Screenshots extends Module {
    final Setting.Bool copy = this.add(new Setting.Bool("copy", "Копировать в буфер обмена", true));
    final Setting.Action gallery =
            this.add(new Setting.Action("gallery", "Галерея", "Открыть", Screenshots::openGallery));
    final Setting.Key galleryKey = this.add(new Setting.Key("gallery_key", "Клавиша галереи"));
    private boolean keyDown;

    public Screenshots() {
        super(
                "screenshots",
                "Скриншоты",
                "F2 сразу копирует картинку в буфер обмена, галерея всех скриншотов",
                Category.UTILITY,
                true);
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public static Path folder() {
        return mc().gameDirectory.toPath().resolve("screenshots");
    }

    /** The screenshots, the newest first. */
    public static List<Path> all() {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(folder())) {
            s.filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        return n.endsWith(".png") || n.endsWith(".jpg");
                    })
                    .forEach(out::add);
        } catch (IOException ignored) {
            // no folder yet
        }
        out.sort((a, b) -> Long.compare(modified(b), modified(a)));
        return out;
    }

    static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    public static long modifiedAt(Path p) {
        return modified(p);
    }

    public static void openGallery() {
        mc().execute(() -> mc().setScreen(new net.dreamvisual.gui.ScreenshotsScreen(mc().screen)));
    }

    @Override
    public void tick() {
        boolean down = this.galleryKey.bound()
                && mc().screen == null
                && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc().getWindow(), this.galleryKey.code());
        if (down && !this.keyDown) openGallery();
        this.keyDown = down;
    }

    /** From the game, once it has written a screenshot (on its saving thread). */
    public static void taken() {
        Screenshots s = net.dreamvisual.core.Modules.SCREENSHOTS;
        if (s == null || !s.enabled()) return;
        List<Path> list = all();
        if (list.isEmpty() || System.currentTimeMillis() - modified(list.get(0)) > 15_000L) return;
        Path shot = list.get(0);
        if (s.copy.on()) {
            boolean ok = copyImage(shot);
            notice(ok ? "Скриншот скопирован — вставь его в Discord (Ctrl+V)" : "Скриншот сохранён", true);
        }
    }

    static void notice(String text, boolean good) {
        mc().execute(() -> DynamicIsland.notice(Lang.tr(text), good));
    }

    /**
     * The picture itself into the clipboard. Windows only: the game runs without the desktop toolkit, so Windows'
     * own clipboard is asked through PowerShell; elsewhere the file stays where the game saved it.
     */
    public static boolean copyImage(Path file) {
        if (!Util.getPlatform().equals(Util.OS.WINDOWS)) return false;
        String path = file.toAbsolutePath().toString().replace("'", "''");
        String script = "Add-Type -AssemblyName System.Windows.Forms,System.Drawing;"
                + "$i=[System.Drawing.Image]::FromFile('" + path + "');"
                + "[System.Windows.Forms.Clipboard]::SetImage($i);$i.Dispose()";
        try {
            new ProcessBuilder(
                            "powershell.exe",
                            "-NoProfile",
                            "-NonInteractive",
                            "-STA",
                            "-WindowStyle",
                            "Hidden",
                            "-Command",
                            script)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
