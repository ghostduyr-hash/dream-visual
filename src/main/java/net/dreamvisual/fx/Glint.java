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

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.Optional;
import java.util.Random;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * The enchantment glint: its colour (own, theme, two-colour gradient, rainbow, shimmer), its pattern (the game's own
 * or one of ours, all drawn seamless so they tile), brightness, speed and the size of the pattern. The game's glint
 * textures are replaced by ours while it is on; the speed and the size go to the game's glint texturing through
 * {@code GlintMixin}.
 */
public final class Glint extends Module {
    public static final String[] PATTERNS = {
        "Стандарт",
        "Полосы",
        "Волны",
        "Искры",
        "Звёзды",
        "Сетка",
        "Облака",
        "Ромбы",
        "Пламя",
        "Молнии",
        "Соты",
        "Пиксели",
        "Кольца",
        "Шахматы",
        "Галактика"
    };
    public static final String[] COLOURINGS = {"Один цвет", "Два цвета", "Радуга", "Переливание"};

    public final Setting.Mode pattern = this.add(new Setting.Mode("pattern", "Узор", "Стандарт", PATTERNS));
    public final Setting.Mode colouring = this.add(new Setting.Mode("coloring", "Окраска", "Один цвет", COLOURINGS));
    public final Setting.Colour colour = this.add(new Setting.Colour("color", "Цвет", true));
    public final Setting.Colour colour2 = this.add(new Setting.Colour("color2", "Второй цвет", false, 0xFF22D3EE))
            .showIf(() -> this.colouring.index() == 1);
    public final Setting.Num brightness = this.add(new Setting.Num("brightness", "Яркость", 1.25, 0.3, 2.5, 0.05, "x"));
    public final Setting.Num speed = this.add(new Setting.Num("speed", "Скорость", 1, 0, 5, 0.1, "x"));
    public final Setting.Num scale = this.add(new Setting.Num("scale", "Размер узора", 1, 0.25, 4, 0.05, "x"));
    public final Setting.Num hueSpeed = this.add(new Setting.Num("hue_speed", "Скорость перелива", 1, 0.1, 4, 0.1, "x"))
            .showIf(() -> this.colouring.index() >= 2);
    public final Setting.Bool armour = this.add(new Setting.Bool("armor", "На броне тоже", true));

    private static final Identifier ITEM = Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
    private static final Identifier ARMOR = Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png");

    private final Layer item = new Layer(ITEM);
    private final Layer armor = new Layer(ARMOR);
    private String applied = "";
    private int frame;

    public Glint() {
        super(
                "glint_colour",
                "Enchant Glint",
                "Цвет, узор, яркость и скорость блеска зачарований",
                Category.HANDS,
                false);
    }

    /** The speed the game's glint scrolls at, for the mixin (1 when off). */
    public static double speedFactor() {
        net.dreamvisual.fx.Glint g = net.dreamvisual.core.Modules.GLINT;
        return g.enabled() ? g.speed.get() : 1.0;
    }

    /** The texture scale for the mixin: a bigger pattern means a smaller texture scale. */
    public static float scaleFactor() {
        net.dreamvisual.fx.Glint g = net.dreamvisual.core.Modules.GLINT;
        return g.enabled() ? 1.0F / g.scale.f() : 1.0F;
    }

    @Override
    public void tick() {
        boolean animated = this.colouring.index() >= 2;
        int c1 = this.colour.argb(), c2 = this.colour2.argb();
        String key = this.pattern.get() + "|" + this.colouring.get() + "|" + Integer.toHexString(c1) + "|"
                + Integer.toHexString(c2) + "|" + this.brightness.get() + "|" + this.armour.on();
        // the rainbow and the shimmer move: repaint every other tick
        if (key.equals(this.applied) && (!animated || (this.frame++ & 1) != 0)) return;
        this.applied = key;
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000.0F * 0.12F * this.hueSpeed.f();
        this.item.paint(this, t);
        if (this.armour.on()) this.armor.paint(this, t);
        else this.armor.release();
    }

    @Override
    protected void onDisable() {
        this.item.release();
        this.armor.release();
        this.applied = "";
    }

    // ------------------------------------------------------------------ painting

    /** One of the game's glint textures: its own brightness and size, and our texture in its place. */
    private static final class Layer {
        final Identifier id;
        float[] base;
        int[] alpha;
        int size;
        DynamicTexture tex;
        String painted = "";
        float[] cache;

        Layer(Identifier id) {
            this.id = id;
        }

        boolean load() {
            if (this.base != null) return true;
            Optional<Resource> res =
                    Minecraft.getInstance().getResourceManager().getResource(this.id);
            if (res.isEmpty()) return false;
            try (InputStream in = res.get().open();
                    NativeImage img = NativeImage.read(in)) {
                int w = img.getWidth(), h = img.getHeight();
                this.size = Math.min(w, h);
                this.base = new float[this.size * this.size];
                this.alpha = new int[this.size * this.size];
                for (int y = 0; y < this.size; y++)
                    for (int x = 0; x < this.size; x++) {
                        int p = img.getPixel(x, y);
                        this.base[y * this.size + x] =
                                Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)) / 255.0F;
                        this.alpha[y * this.size + x] = p >>> 24;
                    }
                return true;
            } catch (Exception e) {
                System.err.println("[DreamVisual] glint: " + e);
                return false;
            }
        }

        void paint(Glint g, float time) {
            if (!this.load()) return;
            int n = this.size;
            String pat = g.pattern.get();
            if (!pat.equals(this.painted)) {
                this.cache = pat.equals("Стандарт") ? this.base : pattern(g.pattern.index(), n);
                this.painted = pat;
            }
            if (this.tex == null) {
                this.tex = new DynamicTexture(() -> "dream glint", n, n, false);
                Minecraft.getInstance().getTextureManager().register(this.id, this.tex);
            }
            NativeImage img = this.tex.getPixels();
            if (img == null) return;
            int mode = g.colouring.index();
            int c1 = g.colour.argb(), c2 = g.colour2.argb();
            float bright = g.brightness.f();
            int flat = mode == 3 ? hsv(time) : c1;
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) {
                    int i = y * n + x;
                    float l = this.cache[i] * bright;
                    int c =
                            switch (mode) {
                                case 1 -> mixRgb(c1, c2, 0.5F - 0.5F * (float) Math.cos((x + y) * Math.PI * 2.0 / n));
                                case 2 -> hsv(time + (float) (x + y) / n);
                                default -> flat;
                            };
                    int r = Math.min(255, Math.round((c >> 16 & 255) * l));
                    int gr = Math.min(255, Math.round((c >> 8 & 255) * l));
                    int b = Math.min(255, Math.round((c & 255) * l));
                    int a = pat.equals("Стандарт") ? this.alpha[i] : 255;
                    img.setPixel(x, y, a << 24 | r << 16 | gr << 8 | b);
                }
            this.tex.upload();
        }

        void release() {
            if (this.tex != null) {
                Minecraft.getInstance().getTextureManager().release(this.id);
                this.tex = null;
            }
            this.painted = "";
        }
    }

    static int hsv(float h) {
        return java.awt.Color.HSBtoRGB(h - (float) Math.floor(h), 0.75F, 1.0F) | 0xFF000000;
    }

    static int mixRgb(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** A seamless brightness pattern (0..1), n by n. */
    static float[] pattern(int kind, int n) {
        float[] out = new float[n * n];
        Random rnd = new Random(1337L + kind);
        // points for the sparkles, stars and the galaxy
        int count =
                switch (kind) {
                    case 3 -> 26;
                    case 4 -> 9;
                    case 14 -> 60;
                    default -> 0;
                };
        float[][] pts = new float[count][3];
        for (float[] p : pts) {
            p[0] = rnd.nextFloat();
            p[1] = rnd.nextFloat();
            p[2] = 0.4F + 0.6F * rnd.nextFloat();
        }
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                float u = (float) x / n, v = (float) y / n;
                float l =
                        switch (kind) {
                            case 1 -> band((float) Math.sin((u + v) * Math.PI * 2.0 * 3.0), 0.55F); // stripes
                            case 2 ->
                                band(
                                        (float) Math.sin(
                                                (u * 2.0 + 0.18 * Math.sin(v * Math.PI * 2.0 * 2.0)) * Math.PI * 2.0),
                                        0.6F); // waves
                            case 3 -> points(pts, u, v, 0.035F, 2.2F); // sparkles
                            case 4 -> stars(pts, u, v); // stars
                            case 5 -> grid(u, v, 4, 0.06F); // grid
                            case 6 -> smooth(fbm(u, v, 4, 5, 1L)); // clouds
                            case 7 -> diamonds(u, v); // diamonds
                            case 8 -> flames(u, v); // flames
                            case 9 -> veins(u, v); // lightning
                            case 10 -> hex(u, v); // honeycomb
                            case 11 -> pixels(x, y, n); // pixels
                            case 12 -> rings(u, v); // rings
                            case 13 -> chess(u, v); // checkers
                            case 14 -> galaxy(pts, u, v); // galaxy
                            default -> 0.5F;
                        };
                out[y * n + x] = Math.max(0.0F, Math.min(1.0F, l));
            }
        return out;
    }

    private static float band(float s, float sharp) {
        float k = (s * 0.5F + 0.5F);
        return (float) Math.pow(k, 1.0F + 4.0F * sharp);
    }

    /** The distance on the torus (the pattern wraps round both ways). */
    private static float wrap(float d) {
        d = Math.abs(d) % 1.0F;
        return Math.min(d, 1.0F - d);
    }

    private static float points(float[][] pts, float u, float v, float r, float power) {
        float l = 0.0F;
        for (float[] p : pts) {
            float dx = wrap(u - p[0]), dy = wrap(v - p[1]);
            float d = (float) Math.sqrt(dx * dx + dy * dy) / (r * p[2]);
            l += p[2] * (float) Math.exp(-d * d * power);
        }
        return l * 1.2F;
    }

    private static float stars(float[][] pts, float u, float v) {
        float l = 0.0F;
        for (float[] p : pts) {
            float dx = wrap(u - p[0]), dy = wrap(v - p[1]);
            float s = 0.09F * p[2];
            // four thin rays and a soft core
            float rays = (float) (Math.exp(-Math.abs(dx) / (s * 0.06F)) * Math.exp(-Math.abs(dy) / s)
                    + Math.exp(-Math.abs(dy) / (s * 0.06F)) * Math.exp(-Math.abs(dx) / s));
            float core = (float) Math.exp(-(dx * dx + dy * dy) / (s * s * 0.04F));
            l += (rays * 0.8F + core) * p[2];
        }
        return l;
    }

    private static float grid(float u, float v, int cells, float w) {
        float gx = wrap(u * cells), gy = wrap(v * cells);
        float d = Math.min(gx, gy);
        return (float) Math.exp(-(d * d) / (w * w * 0.5F)) + 0.1F;
    }

    private static float diamonds(float u, float v) {
        float fx = (u * 4.0F) % 1.0F - 0.5F, fy = (v * 4.0F) % 1.0F - 0.5F;
        float d = Math.abs(fx) + Math.abs(fy);
        float edge = Math.abs(d - 0.42F);
        return (float) Math.exp(-edge * edge / 0.002F) + 0.25F * (1.0F - d);
    }

    private static float flames(float u, float v) {
        float warp = fbm(u, v, 3, 4, 7L);
        float n = fbm(u + 0.25F * warp, v * 1.0F, 2, 4, 9L);
        float rise = 0.5F + 0.5F * (float) Math.sin((v * 3.0 + n * 1.6) * Math.PI * 2.0);
        return (float) Math.pow(rise, 3.0) * (0.6F + 0.8F * n);
    }

    private static float veins(float u, float v) {
        float n = fbm(u, v, 3, 5, 21L);
        float ridge = 1.0F - Math.abs(n * 2.0F - 1.0F);
        return (float) Math.pow(ridge, 22.0) * 1.6F;
    }

    private static float hex(float u, float v) {
        // a hexagon grid, 4 across and 6 rows down (an even count, so the offset rows wrap), drawn as bright edges
        float sx = u * 4.0F, sy = v * 6.0F;
        float best = 9.0F, second = 9.0F;
        for (int j = -1; j <= 7; j++)
            for (int i = -1; i <= 5; i++) {
                float cx = i + (Math.floorMod(j, 2)) * 0.5F;
                float dx = sx - cx, dy = (sy - j) * 0.667F;
                float d = dx * dx + dy * dy;
                if (d < best) {
                    second = best;
                    best = d;
                } else if (d < second) second = d;
            }
        float edge = (float) (Math.sqrt(second) - Math.sqrt(best));
        return (float) Math.exp(-edge * edge / 0.004F) + 0.15F;
    }

    private static float pixels(int x, int y, int n) {
        int cell = Math.max(2, n / 8);
        int cx = x / cell, cy = y / cell;
        float r = hash(cx, cy, 5L);
        return r > 0.55F ? 0.4F + 0.6F * r : 0.08F;
    }

    private static float rings(float u, float v) {
        float dx = wrap(u - 0.5F), dy = wrap(v - 0.5F);
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        return band((float) Math.sin(d * Math.PI * 2.0 * 7.0), 0.6F);
    }

    private static float chess(float u, float v) {
        int cx = (int) (u * 4.0F), cy = (int) (v * 4.0F);
        return ((cx + cy) & 1) == 0 ? 1.0F : 0.12F;
    }

    private static float galaxy(float[][] pts, float u, float v) {
        float cloud = smooth(fbm(u, v, 3, 5, 33L));
        float dust = (float) Math.pow(cloud, 2.2) * 0.8F;
        return dust + points(pts, u, v, 0.012F, 3.0F);
    }

    private static float smooth(float t) {
        t = Math.max(0.0F, Math.min(1.0F, (t - 0.25F) / 0.5F));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float hash(int x, int y, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0xBF58476D1CE4E5B9L + y * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Seamless value noise: the lattice wraps every {@code period} cells. */
    private static float noise(float u, float v, int period, long seed) {
        float x = u * period, y = v * period;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int x0 = Math.floorMod(ix, period), x1 = Math.floorMod(ix + 1, period);
        int y0 = Math.floorMod(iy, period), y1 = Math.floorMod(iy + 1, period);
        float a = hash(x0, y0, seed), b = hash(x1, y0, seed), c = hash(x0, y1, seed), d = hash(x1, y1, seed);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    private static float fbm(float u, float v, int period, int octaves, long seed) {
        float sum = 0.0F, amp = 0.5F, norm = 0.0F;
        for (int o = 0; o < octaves; o++) {
            sum += amp * noise(u, v, period << o, seed + o);
            norm += amp;
            amp *= 0.5F;
        }
        return sum / norm;
    }

    /** For the self-test: writes one pattern to a file. */
    public static void dump(int kind, java.nio.file.Path file) throws java.io.IOException {
        int n = 128;
        float[] p = pattern(kind, n);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(n * 2, n * 2, 1);
        for (int y = 0; y < n * 2; y++)
            for (int x = 0; x < n * 2; x++) {
                int l = Math.round(p[(y % n) * n + x % n] * 255);
                img.setRGB(x, y, l << 16 | l << 8 | l);
            }
        javax.imageio.ImageIO.write(img, "png", file.toFile());
    }

    @SuppressWarnings("unused")
    private static int theme() {
        return Theme.accent();
    }
}
