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

    private static final Map<String, Identifier> CACHE = new HashMap<>();

    /** The glove texture for this kind, colourway and arm shape, made the first time it is asked for; null for none. */
    public static Identifier texture(int kind, int colourway, boolean slim) {
        if (kind <= 0 || kind >= KINDS.length) return null;
        int cw = Math.floorMod(colourway, COLOURWAYS.length);
        String key = kind + "_" + cw + (slim ? "_slim" : "_wide");
        return CACHE.computeIfAbsent(key, k -> {
            Identifier id = Identifier.fromNamespaceAndPath("dreamvisual", "glove/" + k);
            NativeImage img = new NativeImage(64, 64, true);
            paint(img, kind, COLOURWAYS[cw], slim);
            Minecraft.getInstance().getTextureManager().register(id, GpuOnly.of(() -> "Dream Visual glove " + k, img));
            return id;
        });
    }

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

    /** One arm box: four sides (the bottom rows of each) and the bottom face, where the hand is. */
    private static void arm(NativeImage img, int u0, int v0, int w, int kind, Colourway cw) {
        int d = 4, h = 12, len = length(kind);
        // sides in skin order: right (d wide), front (w), left (d), back (w)
        int[] widths = {d, w, d, w};
        int x = u0;
        for (int face = 0; face < 4; face++) {
            for (int px = 0; px < widths[face]; px++) {
                for (int row = 0; row < len; row++) {
                    // row 0 is the top of the glove (the cuff), the last row the fingertips
                    int y = v0 + d + h - len + row;
                    img.setPixel(x + px, y, pixel(kind, cw, face, px, widths[face], row, len));
                }
            }
            x += widths[face];
        }
        // the bottom face (the fingertips' end), w x d at (u0 + d + w, v0)
        for (int px = 0; px < w; px++)
            for (int pz = 0; pz < d; pz++)
                img.setPixel(u0 + d + w + px, v0 + pz, pixel(kind, cw, 4, px, w, len - 1, len));
    }

    private static int shade(int c, float f) {
        int r = Math.min(255, Math.round((c >> 16 & 255) * f));
        int g = Math.min(255, Math.round((c >> 8 & 255) * f));
        int b = Math.min(255, Math.round((c & 255) * f));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** The colour of one glove pixel: face 0-3 the sides, 4 the end; row 0 the cuff. */
    private static int pixel(int kind, Colourway cw, int face, int px, int width, int row, int len) {
        int a = cw.a(), b = cw.b(), c = cw.c();
        int last = len - 1;
        int col =
                switch (kind) {
                    case 1 -> { // Sport: a contrast cuff, a diagonal accent stripe, darker fingertips
                        if (row <= 1) yield b;
                        if ((px + row) % 4 == 0 && face != 4) yield c;
                        yield row == last ? shade(a, 0.8F) : a;
                    }
                    case 2 -> { // Driver: leather with a strap and a button at the wrist, perforated back, stitched
                        // knuckles
                        if (row == 0) yield face == 1 && px == width / 2 ? c : b;
                        if (row == last - 1) yield shade(a, 0.78F);
                        if (face == 3 && row > 0 && row < last - 1 && (px + row) % 2 == 0) yield shade(a, 0.7F);
                        yield a;
                    }
                    case 3 -> { // Hand wraps: strips of cloth wound round at an angle, the knuckles taped
                        if (row == last) yield shade(b, 0.9F);
                        yield (px + row * 2 + face) % 3 == 0 ? b : (row % 2 == 0 ? a : shade(a, 0.88F));
                    }
                    case 4 -> { // Moto: a hard knuckle plate, a vented cuff, padded sides
                        if (row >= last - 1 && (face == 1 || face == 3))
                            yield px == 0 || px == width - 1 ? shade(c, 0.75F) : c;
                        if (row <= 1) yield px % 2 == 0 ? b : shade(b, 0.7F);
                        if ((face == 0 || face == 2) && px == 1) yield b;
                        yield a;
                    }
                    default -> { // Tactical: a long cuff with a coloured band, a textured back panel
                        if (row == 1) yield c;
                        if (row <= 2) yield b;
                        if (face == 3 && (px + row) % 2 == 0) yield shade(a, 1.15F);
                        yield row == last ? shade(a, 0.85F) : a;
                    }
                };
        // a little light from above on the cuff, darker towards the fingers: reads as material, not paint
        float lit = 1.06F - 0.12F * row / Math.max(1, last);
        return shade(col, lit); // NativeImage.setPixel takes ARGB
    }
}
