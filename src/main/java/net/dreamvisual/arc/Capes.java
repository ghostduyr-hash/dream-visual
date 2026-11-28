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
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Sync;
import net.dreamvisual.core.Theme;
import net.dreamvisual.render.TexWarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

public final class Capes extends Module {
    private static final Map<String, int[]> TIMING = new LinkedHashMap<>();
    private static final Map<String, String> FILES = new LinkedHashMap<>();
    public final Setting.Mode design;
    private static final Map<String, Identifier[]> textures;

    private static void add(String name, String file, int frames, int ms) {
        FILES.put(name, file);
        TIMING.put(name, new int[] {frames, ms});
    }

    public static List<String> designs() {
        return List.copyOf(FILES.keySet());
    }

    public Capes() {
        super(
                "capes",
                "Плащи",
                "Живая ткань Dream Visual и 60 плащей: фирменные, с символами, узорами и анимацией.",
                Category.COSMETICS,
                false);
        this.design = this.add(new Setting.Mode(
                "design", "Рисунок", "Dream Visual", (String[]) FILES.keySet().toArray((x$0) -> new String[x$0])));
    }

    public static Identifier resolve(AbstractClientPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player != null && !player.isInvisible()) {
            if (player == mc.player) {
                return Modules.CAPES.enabled() ? worldFrame((String) Modules.CAPES.design.get()) : null;
            } else {
                Sync.Remote remote = Sync.of((Entity) player);
                String design = remote != null && remote.cape() != null ? byId(remote.cape()) : null;
                return design == null ? null : worldFrame(design);
            }
        } else {
            return null;
        }
    }

    public static String id(String design) {
        return FILES.get(known(design));
    }

    private static String byId(String id) {
        for (Map.Entry<String, String> e : FILES.entrySet()) {
            if (e.getValue().equals(id)) {
                return e.getKey();
            }
        }

        return null;
    }

    private static String known(String design) {
        return FILES.containsKey(design) ? design : "Dream Visual";
    }

    private static int frame(String design) {
        int[] timing = TIMING.get(design);
        return Theme.animations ? (int) (System.currentTimeMillis() / (long) timing[1] % (long) timing[0]) : 0;
    }

    public static Strip strip(String design) {
        design = known(design);
        Identifier id = Identifier.fromNamespaceAndPath("dreamvisual", "textures/cape/" + FILES.get(design) + ".png");
        return !TexWarm.ready(id) ? null : new Strip(id, frame(design), TIMING.get(design)[0]);
    }

    private static Identifier worldFrame(String design) {
        design = known(design);
        Identifier[] ids = (Identifier[]) textures.computeIfAbsent(design, Capes::requestWorld);
        int n = ids.length;
        int i = frame(design);

        for (int k = 0; k < n; k++) {
            Identifier id = ids[(i - k + n) % n];
            if (TexWarm.registered(id)) {
                return id;
            }
        }

        return null;
    }

    private static Identifier[] requestWorld(String design) {
        String file = FILES.get(design);
        int count = TIMING.get(design)[0];
        Identifier[] out = new Identifier[count];
        NativeImage[] strip = {null};
        int[] left = {count};

        for (int f = 0; f < count; f++) {
            out[f] = Identifier.fromNamespaceAndPath("dreamvisual", "cape/" + file + "_" + f);
            final int frame = f;
            TexWarm.request(out[f], () -> {
                if (strip[0] == null) {
                    try (InputStream in =
                            Capes.class.getResourceAsStream("/assets/dreamvisual/textures/cape/" + file + ".png")) {
                        strip[0] = NativeImage.read(in);
                    }
                }

                NativeImage image = layout(strip[0], frame);
                if (--left[0] == 0) {
                    strip[0].close();
                    strip[0] = null;
                }

                return image;
            });
        }

        return out;
    }

    private static NativeImage layout(NativeImage strip, int frame) {
        NativeImage image = new NativeImage(1024, 512, false);
        int oy = frame * 256;
        int edge = strip.getPixel(2, oy + 128) | 0xFF000000;
        image.fillRect(0, 0, 1024, 512, edge);

        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 160; x++) {
                int c = strip.getPixel(x, oy + y) | 0xFF000000;
                image.setPixel(16 + x, 16 + y, c);
                image.setPixel(192 + (159 - x), 16 + y, c);
            }
        }

        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 16; x++) {
                image.setPixel(x, 16 + y, strip.getPixel(0, oy + y) | 0xFF000000);
                image.setPixel(176 + x, 16 + y, strip.getPixel(159, oy + y) | 0xFF000000);
            }
        }

        for (int x = 0; x < 160; x++) {
            for (int y = 0; y < 16; y++) {
                image.setPixel(16 + x, y, strip.getPixel(x, oy) | 0xFF000000);
                image.setPixel(176 + x, y, strip.getPixel(x, oy + 255) | 0xFF000000);
            }
        }

        return image;
    }

    static {
        add("Dream Visual", "dream", 16, 140);
        add("Dream Visual Neon", "neon", 12, 110);
        add("Leopard", "leopard", 1, 1000);
        add("Potion", "potion", 1, 1000);
        add("Diamond Sword", "diamond_sword", 11, 150);
        add("Glitch", "glitch", 14, 50);
        add("Sweatgod", "sweatgod", 5, 200);
        // generated capes: pixel art at 20x32, some animated
        add("Heart", "c_heart", 1, 1000);
        add("Star", "c_star", 1, 1000);
        add("Moon", "c_moon", 1, 1000);
        add("Sun", "c_sun", 1, 1000);
        add("Thunder", "c_bolt", 1, 1000);
        add("Diamond", "c_diamond", 1, 1000);
        add("Royal", "c_crown", 1, 1000);
        add("Blaze", "c_flame", 1, 1000);
        add("Autumn Leaf", "c_leaf", 1, 1000);
        add("Snowflake", "c_snow", 1, 1000);
        add("Warrior", "c_sword", 1, 1000);
        add("Watcher", "c_eye", 1, 1000);
        add("Skull", "c_skull", 1, 1000);
        add("Melody", "c_note", 1, 1000);
        add("Paw", "c_paw", 1, 1000);
        add("Blossom", "c_flower", 1, 1000);
        add("Saturn", "c_planet", 1, 1000);
        add("Tide", "c_wave", 1, 1000);
        add("Peaks", "c_mountain", 1, 1000);
        add("Templar", "c_cross", 1, 1000);
        add("Sniper", "c_crosshair", 1, 1000);
        add("Galaxy", "c_galaxy", 1, 1000);
        add("Ice Crystal", "c_ice", 1, 1000);
        add("Ronin", "c_ninja", 1, 1000);
        add("VIP", "c_vip", 1, 1000);
        add("Phantom", "c_ghost", 1, 1000);
        add("Spring", "c_spring", 1, 1000);
        add("Sunset", "c_sunset", 1, 1000);
        add("Deep Ocean", "c_ocean", 1, 1000);
        add("Mint", "c_mint", 1, 1000);
        add("Lava", "c_lava", 1, 1000);
        add("Rose Gold", "c_rosegold", 1, 1000);
        add("Midnight", "c_midnight", 1, 1000);
        add("Toxic", "c_toxic", 1, 1000);
        add("Cotton Candy", "c_cotton", 1, 1000);
        add("Spectrum", "c_pride", 1, 1000);
        add("Candy Stripe", "c_candy", 1, 1000);
        add("Bee", "c_bee", 1, 1000);
        add("Monochrome", "c_mono", 1, 1000);
        add("Checkered", "c_checker", 1, 1000);
        add("Grape", "c_grape", 1, 1000);
        add("Starfield", "c_space", 1, 1000);
        add("Frostbite", "c_frost", 1, 1000);
        add("Rainbow Flow", "a_rainbow", 8, 120);
        add("Twinkle", "a_twinkle", 6, 200);
        add("Inferno", "a_fire", 8, 90);
        add("Matrix", "a_matrix", 8, 100);
        add("Aurora", "a_aurora", 8, 140);
        add("Heartbeat", "a_heartbeat", 6, 150);
        add("Neon Pulse", "a_pulse", 6, 120);
        add("Signal", "a_glitchwave", 8, 80);
        add("Snowfall", "a_snowfall", 8, 130);
        add("Lava Lamp", "a_lavalamp", 8, 160);
        add("Waves", "a_ocean", 8, 140);
        // end generated capes
        textures = new LinkedHashMap<>();
    }

    public static record Strip(Identifier id, int frame, int frames) {}
}
