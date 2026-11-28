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
package net.dreamvisual.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Theme;
import net.dreamvisual.hud.DynamicIsland;
import net.dreamvisual.render.Px;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * The picture behind the main menu and the account screen: ours, or one the player chose (Menu -> own background).
 * It leans after the cursor unless that is switched off, and a blurred copy of it shows while the menu is closed.
 */
public final class Wallpaper {
    private static final Identifier SHARP = Identifier.fromNamespaceAndPath("dreamvisual", "menu_wallpaper");
    private static final Identifier SOFT = Identifier.fromNamespaceAndPath("dreamvisual", "menu_wallpaper_blur");
    /** The player's own picture, kept as a PNG of its own so the original can be moved or deleted. */
    public static final Path CUSTOM =
            FabricLoader.getInstance().getConfigDir().resolve("dreamvisual").resolve("wallpaper.png");

    private static final int MAX_SIDE = 3840;
    private static int w = 1920;
    private static int h = 1080;
    private static int bw = 960;
    private static int bh = 540;
    private static String loadedKey;
    private static String badKey;
    private static boolean broken;
    private static float parX;
    private static float parY;
    private static long lastFrame = -1L;
    private static long lastTick;

    private Wallpaper() {}

    private static boolean custom() {
        return Modules.PREFS != null && Modules.PREFS.customWallpaper.on() && Files.isRegularFile(CUSTOM);
    }

    /** What should be on screen now: ours, or the player's picture as it is on disk (a new pick reloads it). */
    private static String wantedKey() {
        if (!custom()) return "builtin";
        try {
            String key = "custom:" + Files.getLastModifiedTime(CUSTOM).toMillis();
            return key.equals(badKey) ? "builtin" : key;
        } catch (Exception e) {
            return "builtin";
        }
    }

    private static boolean load() {
        String key = wantedKey();
        if (key.equals(loadedKey)) return true;
        if (broken && key.equals("builtin")) return false;
        try {
            NativeImage sharp, soft;
            if (key.equals("builtin")) {
                try (InputStream a = Wallpaper.class.getResourceAsStream(
                                "/assets/dreamvisual/textures/gui/menu/wallpaper.png");
                        InputStream b = Wallpaper.class.getResourceAsStream(
                                "/assets/dreamvisual/textures/gui/menu/wallpaper_blur.png")) {
                    sharp = NativeImage.read(a);
                    soft = NativeImage.read(b);
                }
            } else {
                sharp = NativeImage.read(Files.readAllBytes(CUSTOM));
                soft = blurred(sharp);
            }
            w = sharp.getWidth();
            h = sharp.getHeight();
            bw = soft.getWidth();
            bh = soft.getHeight();
            TextureManager textures = Minecraft.getInstance().getTextureManager();
            textures.register(SHARP, net.dreamvisual.render.GpuOnly.drop(new Texture("Dream Visual wallpaper", sharp)));
            textures.register(
                    SOFT, net.dreamvisual.render.GpuOnly.drop(new Texture("Dream Visual wallpaper, blurred", soft)));
            loadedKey = key;
            return true;
        } catch (Exception ex) {
            System.err.println("[DreamVisual] menu wallpaper: " + ex);
            if (key.equals("builtin")) {
                broken = true;
                return false;
            }
            badKey = key; // a broken own picture is not read again each frame: ours is shown instead
            return load();
        }
    }

    /** A soft copy for the closed menu: an eighth of the size, averaged, then smoothed twice. */
    private static NativeImage blurred(NativeImage src) {
        int sw = Math.max(1, src.getWidth() / 8), sh = Math.max(1, src.getHeight() / 8);
        int[] px = new int[sw * sh];
        for (int y = 0; y < sh; y++)
            for (int x = 0; x < sw; x++) {
                long r = 0, g = 0, b = 0;
                int n = 0;
                for (int dy = 0; dy < 8; dy++)
                    for (int dx = 0; dx < 8; dx++) {
                        int sx = Math.min(src.getWidth() - 1, x * 8 + dx),
                                sy = Math.min(src.getHeight() - 1, y * 8 + dy);
                        int c = src.getPixel(sx, sy);
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                        n++;
                    }
                px[y * sw + x] = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
            }
        for (int pass = 0; pass < 2; pass++) {
            int[] out = new int[px.length];
            for (int y = 0; y < sh; y++)
                for (int x = 0; x < sw; x++) {
                    int r = 0, g = 0, b = 0, n = 0;
                    for (int dy = -1; dy <= 1; dy++)
                        for (int dx = -1; dx <= 1; dx++) {
                            int xx = Math.max(0, Math.min(sw - 1, x + dx)), yy = Math.max(0, Math.min(sh - 1, y + dy));
                            int c = px[yy * sw + xx];
                            r += (c >> 16) & 255;
                            g += (c >> 8) & 255;
                            b += c & 255;
                            n++;
                        }
                    out[y * sw + x] = 0xFF000000 | (r / n) << 16 | (g / n) << 8 | (b / n);
                }
            px = out;
        }
        NativeImage soft = new NativeImage(sw, sh, false);
        for (int y = 0; y < sh; y++) for (int x = 0; x < sw; x++) soft.setPixel(x, y, px[y * sw + x]);
        return soft;
    }

    /**
     * Picks the player's own picture with the system's open dialog (PNG or JPEG), keeps a copy of it as a PNG and
     * turns the own background on. The dialog runs off the game's thread so the game keeps drawing meanwhile.
     */
    public static void pick() {
        Thread t = new Thread(
                () -> {
                    String chosen;
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        PointerBuffer filters = stack.mallocPointer(3);
                        filters.put(stack.UTF8("*.png"))
                                .put(stack.UTF8("*.jpg"))
                                .put(stack.UTF8("*.jpeg"));
                        filters.flip();
                        chosen = TinyFileDialogs.tinyfd_openFileDialog(
                                Lang.tr("Картинка для фона меню"), "", filters, "PNG, JPEG", false);
                    }
                    if (chosen == null || chosen.isBlank()) return;
                    String result = keep(Path.of(chosen));
                    Minecraft.getInstance().execute(() -> {
                        if (result == null) {
                            Modules.PREFS.customWallpaper.set(true);
                            Config.dirty();
                            DynamicIsland.notice(Lang.tr("Фон меню обновлён"), true);
                        } else DynamicIsland.notice(Lang.tr(result), false);
                    });
                },
                "Dream Visual wallpaper pick");
        t.setDaemon(true);
        t.start();
    }

    /** The picture as a PNG next to the settings, no larger than 4K; the reason it could not be read, or null. */
    private static String keep(Path file) {
        try {
            BufferedImage img = ImageIO.read(file.toFile());
            if (img == null) return "Это не картинка: подойдут PNG и JPEG";
            int iw = img.getWidth(), ih = img.getHeight();
            float k = Math.min(1.0F, MAX_SIDE / (float) Math.max(iw, ih));
            if (k < 1.0F) {
                BufferedImage small =
                        new BufferedImage(Math.round(iw * k), Math.round(ih * k), BufferedImage.TYPE_INT_RGB);
                var g = small.createGraphics();
                g.setRenderingHint(
                        java.awt.RenderingHints.KEY_INTERPOLATION,
                        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(img, 0, 0, small.getWidth(), small.getHeight(), null);
                g.dispose();
                img = small;
            } else if (img.getType() != BufferedImage.TYPE_INT_RGB) {
                BufferedImage rgb = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_RGB);
                var g = rgb.createGraphics();
                g.drawImage(img, 0, 0, null);
                g.dispose();
                img = rgb;
            }
            Files.createDirectories(CUSTOM.getParent());
            Path tmp = CUSTOM.resolveSibling("wallpaper.png.tmp");
            if (!ImageIO.write(img, "png", tmp.toFile())) return "Не удалось сохранить картинку";
            Files.move(tmp, CUSTOM, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return null;
        } catch (Exception e) {
            return "Не удалось открыть картинку";
        }
    }

    /** Back to our picture: the own one is switched off (the file stays, to switch it on again). */
    public static void reset() {
        Modules.PREFS.customWallpaper.set(false);
        Config.dirty();
    }

    public static float unit() {
        return Math.max(0.45F, Math.min(1.35F, Math.min((float) Px.height() / 900.0F, (float) Px.width() / 1440.0F)));
    }

    /** How far the picture leans after the cursor; nothing when that is switched off. */
    public static float reach() {
        boolean follow = Modules.PREFS == null || Modules.PREFS.frontParallax.on();
        return follow ? 27.0F * unit() : 0.0F;
    }

    private static void lean(float reach) {
        Minecraft mc = Minecraft.getInstance();
        long frame = mc.getFrameTimeNs();
        if (frame != lastFrame) {
            lastFrame = frame;
            long now = System.nanoTime();
            float dt = lastTick == 0L ? 0.0F : Math.min(0.1F, (float) (now - lastTick) / 1.0E9F);
            lastTick = now;
            Window window = mc.getWindow();
            double mx = mc.mouseHandler.xpos() / (double) Math.max(1, window.getScreenWidth()) * 2.0 - 1.0;
            double my = mc.mouseHandler.ypos() / (double) Math.max(1, window.getScreenHeight()) * 2.0 - 1.0;
            float tx = (float) Math.max(-1.0, Math.min(1.0, mx)) * reach;
            float ty = (float) Math.max(-1.0, Math.min(1.0, my)) * reach;
            float k = Theme.animations ? 1.0F - (float) Math.pow(0.0025, (double) dt) : 1.0F;
            parX += (tx - parX) * k;
            parY += (ty - parY) * k;
        }
    }

    public static void draw(GuiGraphics g, float opacity) {
        draw(g, opacity, 0.0F, 1.0F, reach());
    }

    public static void draw(GuiGraphics g, float opacity, float blur, float zoom, float reach) {
        if (!(opacity <= 0.0F)) {
            int sw = Px.width();
            int sh = Px.height();
            int alpha = Math.round(Math.max(0.0F, Math.min(1.0F, opacity)) * 255.0F);
            if (!load()) {
                g.fillGradient(0, 0, sw, sh, alpha << 24 | 1316383, alpha << 24 | 460555);
            } else {
                lean(reach);
                float margin = 30.0F * unit();
                float cover =
                        Math.max(((float) sw + 2.0F * margin) / (float) w, ((float) sh + 2.0F * margin) / (float) h)
                                * zoom;
                int dw = Math.round((float) w * cover);
                int dh = Math.round((float) h * cover);
                int x = Math.round((float) sw / 2.0F - parX - (float) dw / 2.0F);
                int y = Math.round((float) sh / 2.0F - parY - (float) dh / 2.0F);
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        SHARP,
                        x,
                        y,
                        0.0F,
                        0.0F,
                        dw,
                        dh,
                        w,
                        h,
                        w,
                        h,
                        alpha << 24 | 0xFFFFFF);
                blur = Math.max(0.0F, Math.min(1.0F, blur));
                if (blur > 0.003F) {
                    g.blit(
                            RenderPipelines.GUI_TEXTURED,
                            SOFT,
                            x,
                            y,
                            0.0F,
                            0.0F,
                            dw,
                            dh,
                            bw,
                            bh,
                            bw,
                            bh,
                            Math.round((float) alpha * blur) << 24 | 0xFFFFFF);
                }
            }
        }
    }

    private static final class Texture extends DynamicTexture {
        Texture(String name, NativeImage image) {
            super(() -> name, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
