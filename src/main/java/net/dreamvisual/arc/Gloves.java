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

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.dreamvisual.render.GpuOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Gloves on the first-person arms of the CS skins: five kinds, each in 24 colourways. A glove is a 64x64 texture laid
 * out like a player skin, where only the hand end of both arms (the base layer and, a little bigger, the sleeve layer)
 * is painted; the arm is drawn a second time with it, so the glove follows every bend of the arm exactly.
 */
public final class Gloves {
    private Gloves() {}

    public static final String NONE = "Без перчаток";
    static final String[] KINDS = {NONE, "Спортивные", "Водительские", "Обмотки", "Мото", "Тактические"};

    /** A colourway: main colour, second colour, accent. */
    record Colourway(String name, int a, int b, int c) {}

    static final Colourway[] COLOURWAYS = {
        new Colourway("Классика", 0xFF1E1E22, 0xFFF2F2F2, 0xFFD32F2F),
        new Colourway("Неон", 0xFF121218, 0xFF00E5FF, 0xFFFF2BD6),
        new Colourway("Лесной камуфляж", 0xFF4B5A2E, 0xFF2E3B1E, 0xFFB8A273),
        new Colourway("Пустыня", 0xFFC9A66B, 0xFFE6D3A3, 0xFF7A5230),
        new Colourway("Снег", 0xFFF4F6F8, 0xFFB8C2CC, 0xFF8FD3FF),
        new Colourway("Кровь", 0xFF5A0A0E, 0xFF141414, 0xFFE0242F),
        new Colourway("Океан", 0xFF0F2D5C, 0xFF16A3A3, 0xFF7FF0FF),
        new Colourway("Закат", 0xFFFF7A1A, 0xFF6A2BB0, 0xFFFFD23F),
        new Colourway("Мята", 0xFF7FE3C4, 0xFFF4FFFA, 0xFF136B5A),
        new Colourway("Сакура", 0xFFFFB3CF, 0xFFFFFFFF, 0xFFC2185B),
        new Colourway("Токсин", 0xFF151515, 0xFF7CFF2E, 0xFFFFEA00),
        new Colourway("Золото", 0xFF161616, 0xFFE0B23A, 0xFFFFF4C8),
        new Colourway("Королевский", 0xFF4A1F8F, 0xFFE0B23A, 0xFF101010),
        new Colourway("Кибер", 0xFF2B2E33, 0xFF39FF14, 0xFF00D1FF),
        new Colourway("Лава", 0xFF1A0F0C, 0xFFFF6A00, 0xFFE0242F),
        new Colourway("Лёд", 0xFFA8D8FF, 0xFFFFFFFF, 0xFF1F4E8C),
        new Colourway("Карамель", 0xFF7A4A24, 0xFFE8D2B0, 0xFFFF9A3C),
        new Colourway("Светофор", 0xFFD32F2F, 0xFFFFD21E, 0xFF2F7FD0),
        new Colourway("Хаки", 0xFFA89A6B, 0xFF5E6B36, 0xFF1A1A1A),
        new Colourway("Полиция", 0xFF14213D, 0xFFF2F2F2, 0xFFE0B23A),
        new Colourway("Ночь", 0xFF0E1326, 0xFF2C2F3A, 0xFF8A5CFF),
        new Colourway("Кофе", 0xFF3E2618, 0xFFEADBC8, 0xFFB07A4A),
        new Colourway("Вишня", 0xFF6B0F2A, 0xFFFF8AB0, 0xFFFFFFFF),
        new Colourway("Графит", 0xFF5A5E66, 0xFF2A2C30, 0xFFF2F2F2),
    };

    static String[] colourwayNames() {
        String[] out = new String[COLOURWAYS.length];
        for (int i = 0; i < out.length; i++) out[i] = COLOURWAYS[i].name();
        return out;
    }

    public static String[] kinds() {
        return KINDS.clone();
    }

    public static int colourwayCount() {
        return COLOURWAYS.length;
    }

    public static String colourwayName(int i) {
        return COLOURWAYS[Math.floorMod(i, COLOURWAYS.length)].name();
    }

    /**
     * A flat picture of the glove for the wardrobe: the back of a hand with its fingers up, the cuff below, and each
     * kind's own marks (stripes, a button, wraps, a knuckle plate, a long banded cuff) in the colourway's colours.
     */
    public static void icon(net.minecraft.client.gui.GuiGraphics g, int kind, int colourway, int cx, int cy, float s) {
        Colourway cw = COLOURWAYS[Math.floorMod(colourway, COLOURWAYS.length)];
        int a = cw.a(), b = cw.b(), c = cw.c();
        float fade = net.dreamvisual.render.Px.fade;
        java.util.function.IntUnaryOperator op = col -> net.dreamvisual.render.Px.a(col, Math.round(255 * fade));
        int u = Math.max(1, Math.round(s / 10.0F)); // one "stitch" of the picture
        int palmW = Math.round(s * 1.0F), palmH = Math.round(s * 0.9F);
        int px = cx - palmW / 2, py = cy - palmH / 2 + Math.round(s * 0.1F);
        int fingerW = Math.round(s * 0.21F), fingerGap = Math.round(s * 0.05F);
        boolean longCuff = kind == 5;
        int cuffH = Math.round(s * (longCuff ? 0.55F : 0.34F)), cuffW = Math.round(s * 1.08F);
        // fingers, the middle ones longer
        float[] lengths = {0.42F, 0.55F, 0.52F, 0.4F};
        for (int f = 0; f < 4; f++) {
            int fh = Math.round(s * lengths[f]);
            int fx = px + f * (fingerW + fingerGap) + Math.round(s * 0.015F);
            int col = kind == 3 && f % 2 == 1 ? shade(b, 0.95F) : shade(a, 0.95F);
            net.dreamvisual.render.Px.round(g, fx, py - fh + u, fingerW, fh + u, fingerW / 2, op.applyAsInt(col));
            if (kind == 3) { // wraps: a band round each finger
                net.dreamvisual.render.Px.round(g, fx, py - fh / 2, fingerW, u * 2, 0, op.applyAsInt(b));
            }
        }
        // thumb, out to the left
        net.dreamvisual.render.Px.round(
                g,
                px - Math.round(s * 0.2F),
                py + Math.round(s * 0.25F),
                Math.round(s * 0.28F),
                Math.round(s * 0.42F),
                Math.round(s * 0.13F),
                op.applyAsInt(shade(a, 0.9F)));
        // the back of the hand
        net.dreamvisual.render.Px.round(g, px, py, palmW, palmH, Math.round(s * 0.14F), op.applyAsInt(a));
        // the cuff
        int cuffY = py + palmH - u;
        net.dreamvisual.render.Px.round(
                g, cx - cuffW / 2, cuffY, cuffW, cuffH, Math.round(s * 0.08F), op.applyAsInt(b));
        switch (kind) {
            case 1 -> { // sport: two diagonal stripes across the back
                for (int i = 0; i < 3; i++) {
                    int sx = px + Math.round(palmW * (0.15F + i * 0.18F)),
                            sy = py + Math.round(palmH * (0.2F + i * 0.2F));
                    net.dreamvisual.render.Px.round(g, sx, sy, Math.round(palmW * 0.5F), u * 2, u, op.applyAsInt(c));
                }
            }
            case 2 -> { // driver: a strap button and stitched knuckles
                int r = Math.max(2, u * 2);
                net.dreamvisual.render.Px.round(g, cx - r, cuffY + cuffH / 2 - r, r * 2, r * 2, r, op.applyAsInt(c));
                net.dreamvisual.render.Px.round(
                        g, px + u * 2, py + u * 2, palmW - u * 4, u, 0, op.applyAsInt(shade(a, 0.7F)));
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++)
                        net.dreamvisual.render.Px.round(
                                g,
                                px + palmW / 4 + i * palmW / 4 - u / 2,
                                py + palmH / 3 + j * palmH / 6,
                                u,
                                u,
                                0,
                                op.applyAsInt(shade(a, 0.65F)));
            }
            case 3 -> { // wraps: strips across the hand
                for (int i = 0; i < 4; i++)
                    net.dreamvisual.render.Px.round(
                            g, px, py + Math.round(palmH * (0.12F + i * 0.22F)), palmW, u * 2, 0, op.applyAsInt(b));
            }
            case 4 -> { // moto: a hard knuckle plate with its edge, and vents on the cuff
                int kh = Math.round(palmH * 0.32F);
                net.dreamvisual.render.Px.round(
                        g, px + u, py + u, palmW - u * 2, kh, u * 2, op.applyAsInt(shade(c, 0.7F)));
                net.dreamvisual.render.Px.round(
                        g, px + u * 2, py + u * 2, palmW - u * 4, kh - u * 2, u * 2, op.applyAsInt(c));
                for (int i = 0; i < 4; i++)
                    net.dreamvisual.render.Px.round(
                            g,
                            cx - cuffW / 2 + u * 2 + i * cuffW / 4,
                            cuffY + u * 2,
                            u,
                            cuffH - u * 4,
                            0,
                            op.applyAsInt(shade(b, 0.6F)));
            }
            default -> { // tactical: a coloured band on the long cuff and a raised back panel
                net.dreamvisual.render.Px.round(
                        g, cx - cuffW / 2, cuffY + cuffH / 3, cuffW, u * 2, 0, op.applyAsInt(c));
                net.dreamvisual.render.Px.round(
                        g, px + palmW / 4, py + palmH / 4, palmW / 2, palmH / 2, u * 2, op.applyAsInt(shade(a, 1.18F)));
            }
        }
    }

    /** Development: the hand end of the right arm, unwrapped, written to a PNG (the self-test looks at it). */
    public static void dump(int kind, int colourway, java.nio.file.Path to) throws java.io.IOException {
        NativeImage img = new NativeImage(64 * S, 64 * S, true);
        paint(img, kind, COLOURWAYS[Math.floorMod(colourway, COLOURWAYS.length)], false);
        int len = length(kind);
        // the four sides of the right arm, side by side, and the fingertips below
        NativeImage out = new NativeImage(16 * S, (len + 4) * S, true);
        for (int x = 0; x < 16 * S; x++)
            for (int y = 0; y < len * S; y++) out.setPixel(x, y, img.getPixel(40 * S + x, (32 + 16 - len) * S + y));
        for (int x = 0; x < 4 * S; x++)
            for (int y = 0; y < 4 * S; y++)
                out.setPixel(4 * S + x, (len) * S + y, img.getPixel((40 + 8) * S + x, 32 * S + y));
        java.nio.file.Files.createDirectories(to.getParent());
        out.writeToFile(to);
        out.close();
        img.close();
    }

    private static final Map<String, Identifier> CACHE = new HashMap<>();

    /** The glove texture for this kind, colourway and arm shape, made the first time it is asked for; null for none. */
    public static Identifier texture(int kind, int colourway, boolean slim) {
        if (kind <= 0 || kind >= KINDS.length) return null;
        int cw = Math.floorMod(colourway, COLOURWAYS.length);
        String key = kind + "_" + cw + (slim ? "_slim" : "_wide");
        return CACHE.computeIfAbsent(key, k -> {
            Identifier id = Identifier.fromNamespaceAndPath("dreamvisual", "glove/" + k);
            NativeImage img = new NativeImage(64 * S, 64 * S, true);
            paint(img, kind, COLOURWAYS[cw], slim);
            Minecraft.getInstance().getTextureManager().register(id, GpuOnly.of(() -> "Dream Visual glove " + k, img));
            return id;
        });
    }

    /**
     * Texture pixels per skin pixel. The arm's UVs are fractions of the texture, so a glove texture eight times the
     * skin's size (512x512) puts 32x48 or so pixels on each face of the hand instead of 4x6: room for leather grain,
     * weave, seams with stitching, separate fingers, knuckles, straps and buttons.
     */
    private static final int S = 8;

    /** How many rows of the arm, up from the hand end, each kind covers (an arm is 12 rows long). */
    private static int length(int kind) {
        return switch (kind) {
            case 3 -> 6; // hand wraps go up the wrist
            case 5 -> 7; // tactical gloves have a long cuff
            case 4 -> 6;
            default -> 5;
        };
    }

    private static void paint(NativeImage img, int kind, Colourway cw, boolean slim) {
        int w = slim ? 3 : 4;
        // the base layer and the sleeve layer of both arms (u, v of each box's corner in the skin)
        int[][] boxes = {{40, 16}, {40, 32}, {32, 48}, {48, 48}};
        for (int[] b : boxes) arm(img, b[0], b[1], w, kind, cw);
    }

    /** One arm box: the hand end of its four sides, and the end face with the fingertips. */
    private static void arm(NativeImage img, int u0, int v0, int w, int kind, Colourway cw) {
        int d = 4, h = 12, len = length(kind);
        // sides in skin order: right (d wide), front (w), left (d), back (w)
        int[] widths = {d, w, d, w};
        int x = u0 * S;
        int top = (v0 + d + h - len) * S;
        int rows = len * S;
        Zones z = new Zones(len);
        for (int face = 0; face < 4; face++) {
            int fw = widths[face] * S;
            for (int px = 0; px < fw; px++)
                for (int py = 0; py < rows; py++) {
                    float u = (px + 0.5F) / fw, v = (py + 0.5F) / rows;
                    img.setPixel(x + px, top + py, side(kind, cw, face, u, v, px, py, fw, rows, z));
                }
            x += fw;
        }
        int ex = (u0 + d + w) * S, ey = v0 * S, ew = w * S, ed = d * S;
        for (int px = 0; px < ew; px++)
            for (int pz = 0; pz < ed; pz++)
                img.setPixel(ex + px, ey + pz, tip(kind, cw, (px + 0.5F) / ew, (pz + 0.5F) / ed, px, pz));
    }

    /** Where the parts of a glove are along it, from the cuff's top (0) to the fingertips (1). */
    private record Zones(float cuff, float knuckles) {
        Zones(int len) {
            this(Math.max(0.18F, (len - 4.0F) / len), 1.0F - 2.0F / len);
        }
    }

    // ---------------------------------------------------------------- materials

    private static float hash(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 1442695041;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535.0F;
    }

    /** Smooth value noise, one cell every {@code cell} pixels. */
    private static float noise(int px, int py, float cell, int seed) {
        float fx = px / cell, fy = py / cell;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
        float tx = fx - ix, ty = fy - iy;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        float a = hash(ix, iy, seed),
                b = hash(ix + 1, iy, seed),
                c = hash(ix, iy + 1, seed),
                d = hash(ix + 1, iy + 1, seed);
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty;
    }

    private static int shade(int c, float f) {
        int r = Math.max(0, Math.min(255, Math.round((c >> 16 & 255) * f)));
        int g = Math.max(0, Math.min(255, Math.round((c >> 8 & 255) * f)));
        int b = Math.max(0, Math.min(255, Math.round((c & 255) * f)));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int mix(int x, int y, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = Math.round((x >> 16 & 255) + ((y >> 16 & 255) - (x >> 16 & 255)) * t);
        int g = Math.round((x >> 8 & 255) + ((y >> 8 & 255) - (x >> 8 & 255)) * t);
        int b = Math.round((x & 255) + ((y & 255) - (x & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Leather: a soft grain and a finer pore texture. */
    private static int leather(int c, int px, int py, float strength) {
        float grain = (noise(px, py, 3.0F, 11) - 0.5F) * 0.16F + (hash(px, py, 12) - 0.5F) * 0.06F;
        return shade(c, 1.0F + grain * strength);
    }

    /** Woven textile: a fine basket weave. */
    private static int weave(int c, int px, int py) {
        boolean over = ((px >> 1) + (py >> 1)) % 2 == 0;
        float f = (over ? 1.03F : 0.9F) + (hash(px, py, 21) - 0.5F) * 0.05F;
        return shade(c, f);
    }

    /** Knit rib: vertical ribs like the elastic of a cuff. */
    private static int rib(int c, int px, int py) {
        int k = px % 4;
        float f = k == 0 ? 0.78F : k == 2 ? 1.06F : 0.95F;
        return shade(c, f + (hash(px, py, 31) - 0.5F) * 0.04F);
    }

    /** Light thread for stitching, on the colour it is sewn into. */
    private static int thread(int c) {
        return mix(c, 0xFFF4F0E6, 0.62F);
    }

    /** A dashed seam across at row {@code at}: true where a stitch is. */
    private static boolean stitchRow(int px, int py, int at) {
        return Math.abs(py - at) < 1 && (px / 3) % 2 == 0;
    }

    private static boolean stitchCol(int px, int py, int at) {
        return Math.abs(px - at) < 1 && (py / 3) % 2 == 0;
    }

    // ---------------------------------------------------------------- the sides

    /** One pixel of a side: face 0 and 2 the sides of the hand, 1 and 3 its back and palm; u across, v down to the tips. */
    private static int side(
            int kind, Colourway cw, int face, float u, float v, int px, int py, int fw, int rows, Zones z) {
        int a = cw.a(), b = cw.b(), c = cw.c();
        boolean flat = face == 1 || face == 3; // the broad faces carry the knuckles and panels
        int col =
                switch (kind) {
                    case 1 -> sport(a, b, c, flat, u, v, px, py, fw, z, rows);
                    case 2 -> driver(a, b, c, flat, face, u, v, px, py, fw, z, rows);
                    case 3 -> wraps(a, b, c, face, u, v, px, py, fw, z);
                    case 4 -> moto(a, b, c, flat, u, v, px, py, fw, z, rows);
                    default -> tactical(a, b, c, flat, face, u, v, px, py, fw, z, rows);
                };
        if (col == 0) return 0;
        // fingers: grooves between them on the broad faces, rounded shading at the tips
        if (v > z.knuckles() && kind != 3) col = fingers(col, flat, u, v, px, fw, z);
        // the shape: darker towards the edges of a face (it reads as rounded) and towards the tips
        float rim = 1.0F - 0.16F * (float) Math.pow(Math.abs(u - 0.5F) * 2.0F, 3.0);
        float down = 1.04F - 0.1F * v;
        return shade(col, rim * down);
    }

    private static int fingers(int col, boolean flat, float u, float v, int px, int fw, Zones z) {
        if (flat) {
            for (int f = 1; f < 4; f++) {
                int gx = Math.round(fw * f / 4.0F);
                if (Math.abs(px - gx) < 1) return shade(col, 0.55F); // the groove between two fingers
                if (px == gx + 1) return shade(col, 1.12F); // the next finger's lit edge
            }
            // each finger rounds off a little across its width
            float fu = (u * 4.0F) % 1.0F;
            col = shade(col, 0.9F + 0.14F * (float) Math.sin(fu * Math.PI));
        }
        // the knuckle bend: a soft crease where the fingers start
        float k = (v - z.knuckles()) / (1.0F - z.knuckles());
        if (k < 0.08F) col = shade(col, 0.82F);
        return col;
    }

    private static int sport(
            int a, int b, int c, boolean flat, float u, float v, int px, int py, int fw, Zones z, int rows) {
        if (v < z.cuff()) {
            int cuffEnd = Math.round(z.cuff() * rows);
            // a velcro tab on the broad faces, with its stitching
            if (flat && u > 0.18F && u < 0.82F && v > z.cuff() * 0.18F && v < z.cuff() * 0.86F) {
                int tab = leather(c, px, py, 1.0F);
                float eu = Math.min(u - 0.18F, 0.82F - u) * fw;
                if (eu < 2.5F && eu > 1.2F && (py / 3) % 2 == 0) return thread(c);
                return tab;
            }
            if (py >= cuffEnd - 2) return shade(b, 0.7F); // the seam where cuff meets glove
            return py < 2 ? shade(b, 1.15F) : rib(b, px, py);
        }
        int col = leather(a, px, py, 0.8F);
        if (flat && v < z.knuckles()) {
            // two diagonal stripes across the back of the hand, piped with white thread
            float t = u * 0.8F + v * 1.25F;
            for (float k : new float[] {0.82F, 1.02F}) {
                float dd = Math.abs(t - k);
                if (dd < 0.055F) return dd > 0.042F ? thread(c) : leather(c, px, py, 0.6F);
            }
        }
        // a padded band over the knuckles
        if (v > z.knuckles() - 0.08F && v < z.knuckles()) {
            int at = Math.round((z.knuckles() - 0.08F) * rows);
            if (stitchRow(px, py, at)) return thread(a);
            col = shade(col, 1.1F);
        }
        // little breathing holes on the fingers
        if (flat && v > z.knuckles() + 0.06F && px % 6 == 3 && py % 6 == 3) return shade(a, 0.45F);
        return col;
    }

    private static int driver(
            int a, int b, int c, boolean flat, int face, float u, float v, int px, int py, int fw, Zones z, int rows) {
        int col = leather(a, px, py, 1.6F);
        // creases where the hand bends
        if (v > z.knuckles() - 0.12F && v < z.knuckles() + 0.05F && noise(px, py, 5.0F, 7) > 0.72F)
            col = shade(col, 0.82F);
        if (v < z.cuff()) {
            // a strap round the wrist, stitched on both edges, with a metal snap on the back
            int cuffEnd = Math.round(z.cuff() * rows);
            int strap = leather(b, px, py, 1.4F);
            if (stitchRow(px, py, 3) || stitchRow(px, py, cuffEnd - 4)) return thread(b);
            if (face == 1) {
                float du = (u - 0.5F) * fw, dv = (v - z.cuff() * 0.5F) * rows;
                float r = (float) Math.sqrt(du * du + dv * dv);
                if (r < fw * 0.16F) {
                    // the snap: a domed metal disc, lit at the top left
                    float lit = 1.25F - (du + dv) / (fw * 0.3F) * 0.4F;
                    return shade(mix(c, 0xFFE8E8E8, 0.35F), r > fw * 0.13F ? 0.6F : lit);
                }
            }
            return strap;
        }
        // perforated back of the hand
        if (face == 3 && v < z.knuckles() - 0.06F && px % 7 == 3 && py % 7 == 3) return shade(a, 0.35F);
        // seams down the sides of the fingers
        if (flat && v > z.knuckles()) {
            for (int f = 1; f < 4; f++) if (stitchCol(px, py, Math.round(fw * f / 4.0F) + 2)) return thread(a);
        }
        // a stitched seam across the knuckles
        if (stitchRow(px, py, Math.round(z.knuckles() * rows) - 3)) return thread(a);
        return col;
    }

    private static int wraps(int a, int b, int c, int face, float u, float v, int px, int py, int fw, Zones z) {
        // the fingers stay bare past the knuckle tape
        if (v > z.knuckles() + 0.16F) return 0;
        // a ragged top edge where the wrap ends
        if (v < 0.03F + noise(px, py, 2.0F, 41) * 0.05F) return 0;
        if (v > z.knuckles()) {
            // tape over the knuckles
            int tape = weave(shade(b, 1.05F), px, py);
            return (py % 9 == 0) ? shade(tape, 0.8F) : tape;
        }
        // strips wound round at an angle; each overlaps the last and casts a thin shadow on it
        float t = (u * fw * 0.55F + py) / (S * 1.6F) + face * 0.37F;
        int band = (int) Math.floor(t);
        float in = t - band;
        int base = band % 2 == 0 ? a : b;
        int col = weave(base, px, py);
        if (in < 0.1F) col = shade(col, 0.72F);
        else if (in > 0.92F) col = shade(col, 1.12F);
        // loose threads at the strip edges
        if (in < 0.04F && hash(px, py, 43) > 0.7F) col = shade(base, 1.2F);
        return col;
    }

    private static int moto(
            int a, int b, int c, boolean flat, float u, float v, int px, int py, int fw, Zones z, int rows) {
        if (v < z.cuff()) {
            int cuffEnd = Math.round(z.cuff() * rows);
            if (stitchRow(px, py, 2) || stitchRow(px, py, cuffEnd - 3)) return thread(b);
            // a mesh vent panel in the middle of the cuff
            if (u > 0.15F && u < 0.85F && v > z.cuff() * 0.25F && v < z.cuff() * 0.75F)
                return (px % 4 < 2 && py % 4 < 2) ? shade(b, 0.35F) : shade(b, 0.85F);
            return weave(b, px, py);
        }
        int col = weave(a, px, py);
        if (flat) {
            // the hard knuckle shell: moulded, glossy, with a dark rim and two screws
            float k0 = z.knuckles() - 0.17F, k1 = z.knuckles() + 0.03F;
            if (v > k0 && v < k1 && u > 0.07F && u < 0.93F) {
                float eu = Math.min(u - 0.07F, 0.93F - u) * fw, ev = Math.min(v - k0, k1 - v) * rows;
                if (Math.min(eu, ev) < 1.5F) return shade(c, 0.45F);
                for (float su : new float[] {0.25F, 0.75F}) {
                    float du = (u - su) * fw, dv = (v - (k0 + k1) / 2) * rows;
                    if (du * du + dv * dv < 3.0F) return du + dv < 0 ? 0xFFDADADA : 0xFF7A7A7A;
                }
                float spec = (float) Math.exp(-Math.pow((u - 0.32F) * 5.0F, 2.0)) * 0.55F;
                float body = 0.8F + 0.35F * (1.0F - (v - k0) / (k1 - k0));
                return mix(shade(c, body), 0xFFFFFFFF, spec);
            }
            // padded finger segments: two raised pads on each finger
            if (v > k1 + 0.02F) {
                float fv = (v - k1) / (1.0F - k1);
                if (Math.abs(fv - 0.5F) < 0.04F) return shade(a, 0.55F);
                col = shade(col, 1.0F + 0.12F * (float) Math.sin(fv * Math.PI * 2.0F));
            }
        } else {
            // stretch ribs down the sides
            if (v < z.knuckles() && py % 5 == 0) return shade(b, 0.75F);
            if (v < z.knuckles()) col = weave(shade(b, 0.95F), px, py);
        }
        return col;
    }

    private static int tactical(
            int a, int b, int c, boolean flat, int face, float u, float v, int px, int py, int fw, Zones z, int rows) {
        if (v < z.cuff()) {
            int cuffEnd = Math.round(z.cuff() * rows);
            int bandTop = Math.round(z.cuff() * rows * 0.45F), bandBottom = bandTop + 5;
            // the pull tab loop at the top of the back
            if (face == 1 && u > 0.38F && u < 0.62F && py < 6) return leather(c, px, py, 0.8F);
            if (py >= bandTop && py <= bandBottom) {
                if (py == bandTop || py == bandBottom) return thread(c);
                return weave(c, px, py);
            }
            if (py >= cuffEnd - 2) return shade(b, 0.65F);
            return rib(b, px, py);
        }
        int col = weave(a, px, py); // Cordura
        if (flat && face == 1) {
            // knuckle armour: three padded segments across, each outlined in stitching
            float k0 = z.knuckles() - 0.2F, k1 = z.knuckles() - 0.02F;
            if (v > k0 && v < k1) {
                float seg = (u * 3.0F) % 1.0F;
                if (seg < 0.06F || seg > 0.94F) return shade(a, 0.5F);
                if (seg < 0.12F || seg > 0.88F) return (py / 3) % 2 == 0 ? thread(a) : shade(col, 1.15F);
                return shade(col, 1.2F - 0.25F * Math.abs(seg - 0.5F));
            }
        }
        if (flat && face == 3 && v < z.knuckles()) {
            // a reinforced palm panel with a grippy dot print
            if (u > 0.1F && u < 0.9F) {
                if (px % 5 == 2 && py % 5 == 2) return shade(a, 0.4F);
                return leather(shade(a, 0.8F), px, py, 1.2F);
            }
        }
        // reinforced fingertips
        if (v > 0.9F) col = shade(col, 0.8F);
        return col;
    }

    /** The end of the arm: four fingertips side by side, the gaps between them in shadow. */
    private static int tip(int kind, Colourway cw, float u, float w, int px, int pz) {
        if (kind == 3) return 0; // bare fingers for hand wraps
        int base =
                switch (kind) {
                    case 4, 5 -> weave(cw.a(), px, pz);
                    default -> leather(cw.a(), px, pz, 1.0F);
                };
        float fu = (u * 4.0F) % 1.0F;
        float round = (float) Math.sin(fu * Math.PI) * (float) Math.sin(w * Math.PI);
        if (fu < 0.07F || fu > 0.93F) return shade(base, 0.45F);
        return shade(base, 0.7F + 0.4F * round);
    }
}
