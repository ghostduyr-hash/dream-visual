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
package net.dreamvisual.gui.dream;

import java.util.ArrayList;
import java.util.List;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.fx.Studio;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/**
 * Development only: with the environment variable DREAMVISUAL_TOUR set, walks the Dream screens once after start-up
 * and saves a screenshot of each (screenshots/dv_*.png), so the design can be checked without clicking.
 */
public final class DevTour {
    private static final boolean ON = System.getenv("DREAMVISUAL_TOUR") != null;
    private static final List<Runnable> STEPS = new ArrayList<>();
    private static final List<Long> WAITS = new ArrayList<>();
    private static int step = -1;
    private static long at;
    private static boolean retry;

    private DevTour() {}

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "dv_" + name + ".png", mc.getMainRenderTarget(), 1, msg -> {});
    }

    private static void then(long waitMs, Runnable r) {
        STEPS.add(r);
        WAITS.add(waitMs);
    }

    private static void open(int page) {
        Minecraft.getInstance().setScreen(new DreamPanel(new DreamTitle()).at(page, 0));
    }

    private static Module find(String id) {
        for (Module m : Modules.ALL) if (m.id.equals(id)) return m;
        return null;
    }

    private static void plan() {
        if ("look".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            then(4000, () -> shot("look_title"));
            then(500, () -> Minecraft.getInstance().setScreen(new DreamWorlds(new DreamTitle())));
            then(1500, () -> shot("look_worlds"));
            then(500, () -> Minecraft.getInstance().setScreen(new DreamServers(new DreamTitle())));
            then(1500, () -> shot("look_servers"));
            then(500, () -> Minecraft.getInstance()
                    .setScreen(new DreamPanel(new DreamTitle()).at(0, 0).showing(Modules.AMBIENCE)));
            then(1500, () -> shot("look_panel"));
            then(500, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(new DreamTitle());
                mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
            });
            then(250, () -> shot("look_loading"));
            then(8000, () -> Minecraft.getInstance().setScreen(new DreamPanel(null).at(1, 0)));
            then(1500, () -> shot("look_panel_world"));
            then(500, () -> Minecraft.getInstance().stop());
            return;
        }
        if ("title".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            then(9000, () -> shot("title_a"));
            then(2500, () -> shot("title_b"));
            then(500, () -> Minecraft.getInstance().stop());
            return;
        }
        if ("fog".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            fogTour();
            return;
        }
        if ("trails".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            trailsTour();
            return;
        }
        if ("keep".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            keepTour();
            return;
        }
        if ("weather".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            weatherTour();
            return;
        }
        if ("adds".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            addsTour();
            return;
        }
        if ("click".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            clickTour();
            return;
        }
        if ("pets".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            petsTour();
            return;
        }
        if ("shade".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            shadeTour();
            return;
        }
        if ("wear".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            wearTour();
            return;
        }
        if ("book".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            bookTour();
            return;
        }
        if ("mem".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            memTour();
            return;
        }
        if ("jump".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            jumpTour();
            return;
        }
        if ("kill".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            killTour();
            return;
        }
        if ("fps".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            bench();
            return;
        }
        if ("esp".equals(System.getenv("DREAMVISUAL_TOUR"))) {
            espOnly();
            return;
        }
        then(3500, () -> open(0));
        then(1500, () -> {
            shot("gui_visuals");
            Minecraft.getInstance()
                    .setScreen(new DreamPanel(new DreamTitle()).at(0, 0).showing(Modules.MARKER));
        });
        then(1500, () -> {
            shot("gui_drawer");
            open(3);
        });
        then(2500, () -> {
            shot("gui_wardrobe");
            open(5);
        });
        then(1500, () -> {
            shot("gui_themes");
            open(6);
        });
        then(1500, () -> {
            shot("gui_configs");
            open(7);
        });
        then(1500, () -> {
            shot("gui_lua");
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            Module p = find("world_particles");
            if (p != null) p.setEnabled(true);
            mc.player.setXRot(10.0F);
        });
        then(6000, () -> {
            shot("world_particles");
            Studio.selected = Modules.MARKER;
            Modules.MARKER.style.set("Кристаллы");
            open(4);
        });
        String[] modes = {"Кристаллы", "Уно", "Сакура", "Души", "Снег"};
        String[] files = {"crystals", "uno", "sakura", "souls", "snow"};
        for (int i = 0; i < modes.length; i++) {
            int fi = i;
            then(4500, () -> {
                shot("esp_" + files[fi]);
                if (fi + 1 < modes.length) Modules.MARKER.style.set(modes[fi + 1]);
                else {
                    Studio.selected = Modules.HIT;
                    Studio.reset();
                }
            });
        }
        then(4500, () -> {
            shot("studio_hit");
            Minecraft.getInstance().setScreen(null);
        });
    }

    private static final String[] ESP = {
        "Кристаллы",
        "Уно",
        "Сакура",
        "Души",
        "Снег",
        "Сердечки",
        "Руны",
        "Молнии",
        "Бабочки",
        "Планеты",
        "Огонь",
        "Голограмма",
        "Созвездие",
        "Пузыри",
        "ДНК"
    };

    private static final List<Integer> SAMPLES = new ArrayList<>();
    private static final List<Module> WAS_ON = new ArrayList<>();

    private static void sample(String phase, int seconds) {
        for (int i = 0; i < seconds; i++) {
            boolean last = i == seconds - 1;
            then(1000, () -> {
                SAMPLES.add(Minecraft.getInstance().getFps());
                if (last) {
                    int sum = 0, min = Integer.MAX_VALUE, max = 0;
                    for (int v : SAMPLES.subList(2, SAMPLES.size())) {
                        sum += v;
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                    int n = SAMPLES.size() - 2;
                    System.out.println(
                            "[DVBENCH] " + phase + " avg=" + (sum / Math.max(1, n)) + " min=" + min + " max=" + max);
                    SAMPLES.clear();
                }
            });
        }
    }

    /** Development only: FPS in a world with the configured modules, then with every module off. */
    private static void bench() {
        then(2000, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(8000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            mc.player.setXRot(5.0F);
        });
        then(20000, () -> {
            for (Module m : Modules.ALL) if (m.enabled()) WAS_ON.add(m);
        });
        for (int round = 1; round <= 2; round++) {
            sample("modules" + round, 10);
            then(10, () -> WAS_ON.forEach(m -> m.setEnabled(false)));
            sample("bare" + round, 10);
            then(10, () -> WAS_ON.forEach(m -> m.setEnabled(true)));
        }
        then(500, () -> Minecraft.getInstance().stop());
    }

    private static void studioShots(
            net.dreamvisual.core.Module m,
            java.util.function.Consumer<String> set,
            String[] names,
            int shots,
            long gap) {
        then(500, () -> {
            Studio.selected = m;
            set.accept(names[0]);
            open(4);
        });
        then(2000, () -> {});
        for (int i = 0; i < names.length; i++) {
            int fi = i;
            for (int f = 0; f < shots; f++) {
                int ff = f;
                then(gap, () -> {
                    shot("book_" + m.id + "_" + fi + "_" + ff);
                    if (ff == shots - 1 && fi + 1 < names.length) set.accept(names[fi + 1]);
                });
            }
        }
    }

    /** Development only: each new weather at night, then the death animation on a mob. */
    private static void weatherTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            cmd("gamemode creative");
            cmd("time set 15000");
            cmd("tp @s ~-40 ~1 ~-40 45 -5");
            Modules.AMBIENCE.setEnabled(true);
            Modules.AMBIENCE.season.set("Выкл");
        });
        String[] ws = {"Гроза", "Метель", "Песчаная буря", "Светлячки", "Пепел", "Звездопад"};
        for (int i = 0; i < ws.length; i++) {
            int fi = i;
            then(i == 0 ? 3000 : 800, () -> {
                Modules.CUSTOM_TIME.setEnabled(false);
                cmd(fi == 3 || fi == 5 ? "time set 18000" : "time set 6000");
                Modules.AMBIENCE.weatherPower.set(fi == 0 || fi == 5 ? 250.0 : 100.0);
                Modules.AMBIENCE.weather.set(ws[fi]);
            });
            then(4500, () -> {
                if (fi == 5) Minecraft.getInstance().player.setXRot(-35.0F);
                shot("weather_" + fi);
            });
            if (fi == 0)
                for (int j = 1; j < 8; j++) {
                    int fj = j;
                    then(1400, () -> {
                        net.dreamvisual.fx.WeatherFx.forceStrike();
                        shot("weather_0_" + fj);
                    });
                }
            if (fi == 5 || fi == 3)
                for (int j = 1; j < 4; j++) {
                    int fj = j;
                    then(400, () -> shot("weather_" + fi + "_" + fj));
                }
        }
        then(500, () -> {
            Modules.AMBIENCE.weather.set("Выкл");
            Minecraft.getInstance().player.setXRot(10.0F);
            Modules.DEATH_ANIM.setEnabled(true);
            cmd("summon cow ^ ^ ^4 {NoAI:1b}");
        });
        then(1500, () -> cmd("kill @e[type=cow]"));
        then(350, () -> shot("death_0"));
        then(300, () -> shot("death_1"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    /** Development only: bow draw ring, glint colour, armour by wear and the fall damage indicator. */
    private static void addsTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            cmd("gamemode survival");
            cmd("tp @s ~-30 ~2 ~-30 135 20");
            cmd("item replace entity @s hotbar.0 with bow");
            cmd("item replace entity @s hotbar.1 with diamond_sword[enchantments={sharpness:5}]");
            cmd("give @s arrow 64");
            cmd("item replace entity @s armor.head with diamond_helmet[damage=300]");
            cmd("item replace entity @s armor.chest with diamond_chestplate[damage=420]");
            cmd("item replace entity @s armor.legs with diamond_leggings[damage=380]");
            cmd("item replace entity @s armor.feet with diamond_boots[damage=350]");
            Modules.USE_PROGRESS.setEnabled(true);
            Modules.FALL_DAMAGE.setEnabled(true);
            Modules.GLINT.setEnabled(true);
            Modules.LANDING.setEnabled(true);
            Modules.ARMOR_PAINT.setEnabled(true);
            Modules.ARMOR_PAINT.mode.set("По прочности");
            mc.player.getInventory().setSelectedSlot(0);
        });
        then(3000, () -> Minecraft.getInstance().options.keyUse.setDown(true));
        then(600, () -> shot("adds_bow"));
        then(400, () -> {
            Minecraft.getInstance().options.keyUse.setDown(false);
            Minecraft.getInstance().player.getInventory().setSelectedSlot(1);
        });
        then(1500, () -> shot("adds_glint"));
        then(500, () -> Minecraft.getInstance()
                .options
                .setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        then(1500, () -> {
            shot("adds_armor");
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            cmd("tp @s ~ ~25 ~");
        });
        then(900, () -> {
            var p = Minecraft.getInstance().player;
            System.out.println("[DVFALL] onGround=" + p.onGround() + " fall=" + p.fallDistance + " dy="
                    + p.getDeltaMovement().y + " flying=" + p.getAbilities().flying + " invuln="
                    + p.getAbilities().invulnerable + " y=" + p.getY() + " enabled=" + Modules.FALL_DAMAGE.enabled());
            shot("adds_fall");
        });
        then(3000, () -> {
            cmd("gamemode creative");
            Minecraft.getInstance().stop();
        });
    }

    private static final int[] TRIES = new int[1];

    /** Development only: picks styles in the Effect Studio by clicking their chips, as the mouse would. */
    /** Development only: ready fog colours. */
    private static void fogTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            mc.options.pauseOnLostFocus = false;
            Modules.CUSTOM_TIME.setEnabled(false);
            Modules.CUSTOM_FOG.setEnabled(false);
            Modules.AMBIENCE.setEnabled(true);
            Modules.AMBIENCE.weather.set("Выкл");
            Modules.AMBIENCE.season.set("Зима");
            cmd("time set 6000");
        });
        String[] cs = {"Белый", "Закатный", "Изумрудный"};
        for (String c : cs) {
            then(500, () -> {
                Modules.AMBIENCE.season.set(c.equals("Белый") ? "Выкл" : c.equals("Закатный") ? "Осень" : "Сакура");
                Modules.AMBIENCE.fog().edge.set(true);
                Modules.AMBIENCE.fog().near.set(true);
                Modules.AMBIENCE.fog().preset.set(c);
            });
            then(2500, () -> shot("fog_" + c));
        }
        then(300, () -> Minecraft.getInstance()
                .setScreen(new DreamPanel(null).at(2, 0).showing(Modules.AMBIENCE)));
        for (int i = 0; i < 6; i++)
            then(250, () -> {
                if (Minecraft.getInstance().screen instanceof DreamPanel dp) dp.devScroll();
            });
        then(1200, () -> shot("fog_menu"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    private static void walk(int steps) {
        for (int i = 0; i < steps; i++)
            then(50, () -> {
                var p = Minecraft.getInstance().player;
                p.setPos(p.getX() + 0.16, p.getY(), p.getZ());
            });
    }

    /** Development only: themed trails, swing particles and the vanish death. */
    private static void trailsTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            Modules.CUSTOM_TIME.setEnabled(false);
            Modules.AMBIENCE.weather.set("Выкл");
            cmd("gamemode creative");
            cmd("time set 6000");
            cmd("tp @s ~ ~ ~ -90 15");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            Modules.TRAILS.setEnabled(true);
            mc.options.pauseOnLostFocus = false;
        });
        String[] st = {"Лента", "Золото", "Сакура", "Пламя", "Токсин", "Лёд", "Сердца", "Пиксели"};
        for (String s : st) {
            then(400, () -> Modules.TRAILS.style.set(s));
            walk(30);
            then(100, () -> shot("trail_" + s));
        }
        then(300, () -> {
            Modules.TRAILS.setEnabled(false);
            Modules.SWING.setEnabled(true);
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        String[] sw = {"Золото", "Сакура", "Пламя", "Лёд"};
        for (String s : sw) {
            then(300, () -> Modules.SWING.style.set(s));
            for (int i = 0; i < 6; i++)
                then(200, () -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
            then(60, () -> shot("swing_" + s));
        }
        then(300, () -> {
            Modules.SWING.setEnabled(false);
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Modules.TRAILS.setEnabled(true);
            Modules.TRAILS.style.set("Лента");
            Modules.DEATH_ANIM.setEnabled(true);
            Modules.DEATH_ANIM.style.set("Исчезнуть");
            cmd("summon cow ^ ^ ^4 {NoAI:1b}");
        });
        then(1000, () -> shot("death_before"));
        then(100, () -> cmd("kill @e[type=cow]"));
        then(250, () -> shot("death_after"));
        walk(30);
        then(100, () -> Minecraft.getInstance().player.setYRot(90.0F));
        then(200, () -> shot("trail_fp"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    /** Development only: the click GUI opens where it was closed. */
    private static void keepTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
                return;
            }
            Minecraft.getInstance().setScreen(new DreamPanel(null).at(1, 0).showing(Modules.AMBIENCE));
        });
        then(1200, () -> {
            if (Minecraft.getInstance().screen instanceof DreamPanel dp) dp.devScroll();
        });
        then(1200, () -> shot("keep_before"));
        then(500, () -> Minecraft.getInstance().setScreen(null));
        then(1200, () -> Minecraft.getInstance().setScreen(new DreamPanel(null)));
        then(1500, () -> shot("keep_after"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    private static void clickTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
                return;
            }
            Studio.selected = Modules.HIT;
            Modules.HIT.type.set("Стекло");
            open(4);
        });
        String[] picks = {"Сакура", "Рубин", "Галактика", "Радуга"};
        for (String pick : picks) {
            then(1500, () -> {
                var sc = Minecraft.getInstance().screen;
                boolean clicked = sc instanceof DreamScreen d && d.devClick(":" + pick);
                if (!clicked && sc instanceof DreamPanel dp && TRIES[0]++ < 12) {
                    dp.devScroll();
                    retry = true;
                    return;
                }
                TRIES[0] = 0;
                System.out.println(
                        "[DVCLICK] " + pick + " chip clickable=" + clicked + " now=" + Modules.HIT.type.get());
            });
        }
        then(1000, () -> shot("click_after"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    /** Development only: every pet in third person, the glass hotbar, and the camera distance. */
    private static void petsTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            cmd("kill @e[type=!player]");
            cmd("time set 6000");
            cmd("tp @s ~-25 ~1 ~-25 135 10");
            Modules.PETS.setEnabled(true);
            Modules.GLASS_HOTBAR.setEnabled(true);
            Modules.CAMERA_TWEAKS.setEnabled(true);
            Modules.CAMERA_TWEAKS.distance.set(3.0);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.player.setXRot(10.0F);
        });
        String[] pets = Modules.PETS.kind.modes.toArray(new String[0]);
        for (int i = 0; i < pets.length; i++) {
            int fi = i;
            then(i == 0 ? 4000 : 1800, () -> {
                Modules.PETS.kind.set(pets[fi]);
            });
            then(1200, () -> shot("pet_" + fi));
        }
        then(500, () -> {
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Modules.PETS.kind.set("Дракончик");
            Minecraft.getInstance().player.getInventory().setSelectedSlot(4);
        });
        then(1500, () -> shot("pet_fp"));
        then(500, () -> {
            Modules.CAMERA_TWEAKS.distance.set(8.0);
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        then(2000, () -> shot("cam_far"));
        then(500, () -> {
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Minecraft.getInstance().stop();
        });
    }

    private static final double[] HOLD = new double[3];

    private static void hold() {
        var p = Minecraft.getInstance().player;
        p.setPos(HOLD[0], HOLD[1], HOLD[2]);
        p.setDeltaMovement(0, 0, 0);
        p.xo = HOLD[0];
        p.yo = HOLD[1];
        p.zo = HOLD[2];
    }

    private static void cmd(String c) {
        var con = Minecraft.getInstance().getConnection();
        if (con != null) con.sendCommand(c);
    }

    /** Development only: a pool and a wall in morning sun, without and with the shader-style shadows and water. */
    private static void shadeTour() {
        then(1500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            cmd("gamemode creative");
            cmd("time set 1500");
            cmd("gamerule advance_time false");
            cmd("weather clear");
            cmd("fill ~3 ~-1 ~-6 ~14 ~-1 ~6 water");
            cmd("fill ~5 ~ ~-3 ~5 ~4 ~3 stone_bricks");
            cmd("fill ~9 ~-1 ~-2 ~9 ~5 ~-2 oak_log");
            cmd("fill ~8 ~5 ~-3 ~10 ~6 ~-1 oak_leaves");
            cmd("kill @e[type=!player]");
            cmd("tp @s ~ ~2 ~ -60 25");
            Modules.AMBIENCE.setEnabled(true);
            Modules.AMBIENCE.season.set("Выкл");
            Modules.AMBIENCE.shadows.set(false);
            Modules.AMBIENCE.water.set(false);
        });
        then(4000, () -> {
            var p = Minecraft.getInstance().player;
            p.getAbilities().flying = true;
            p.setDeltaMovement(0, 0, 0);
            p.setYRot(-90.0F);
            p.setXRot(30.0F);
            HOLD[0] = p.getX();
            HOLD[1] = p.getY();
            HOLD[2] = p.getZ();
        });
        String[][] pairs = {{"-90", "30"}, {"-130", "25"}, {"-60", "45"}};
        for (int i = 0; i < pairs.length; i++) {
            int fi = i;
            then(1500, () -> {
                var p = Minecraft.getInstance().player;
                p.setDeltaMovement(0, 0, 0);
                p.setYRot(Float.parseFloat(pairs[fi][0]));
                p.setXRot(Float.parseFloat(pairs[fi][1]));
                hold();
                Modules.AMBIENCE.shadows.set(false);
                Modules.AMBIENCE.water.set(false);
            });
            then(1200, () -> {
                hold();
                shot("shade_" + fi + "_off");
                Modules.AMBIENCE.shadows.set(true);
                Modules.AMBIENCE.water.set(true);
            });
            then(1200, () -> {
                hold();
                shot("shade_" + fi + "_on");
            });
        }
        then(500, () -> {
            Modules.AMBIENCE.shadows.set(false);
            Modules.AMBIENCE.water.set(false);
            Minecraft.getInstance().stop();
        });
    }

    /** Development only: the wardrobe tabs, then a new cape and new wings on the player in third person. */
    private static void wearTour() {
        int[] tabs = {0, 1, 2, 5};
        for (int t : tabs) {
            then(t == 0 ? 2500 : 2200, () -> Minecraft.getInstance()
                    .setScreen(new DreamPanel(new DreamTitle()).at(3, t)));
            then(2200, () -> shot("wear_tab_" + t));
        }
        then(500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                retry = true;
                return;
            }
            Modules.CAPES.setEnabled(true);
            Modules.CAPES.design.set("Galaxy");
            Modules.WINGS.setEnabled(true);
            Modules.WINGS.design.set("Seraph Ruby");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(15.0F);
        });
        then(5000, () -> shot("wear_back"));
        then(500, () -> Modules.WINGS.design.set("Dragon Neon"));
        then(3000, () -> {
            shot("wear_back2");
            Modules.CAPES.design.set("Inferno");
        });
        then(2500, () -> shot("wear_back3"));
        then(500, () -> {
            Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Minecraft.getInstance().stop();
        });
    }

    /** Development only: the smaller panel, the wardrobe, and a few of the shared themes in each module. */
    private static void bookTour() {
        then(1500, () -> System.out.println("[DVTIME] title shown"));
        then(500, () -> open(0));
        then(2000, () -> {
            shot("book_gui");
            open(3);
        });
        then(2500, () -> shot("book_wardrobe"));
        then(500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) retry = true;
        });
        String[] themes = {"Рубин", "Неон", "Гроза", "Сердца", "Галактика"};
        studioShots(Modules.HIT, Modules.HIT.type::set, themes, 3, 900L);
        studioShots(Modules.MACE, Modules.MACE.style::set, themes, 3, 1300L);
        studioShots(Modules.TOTEM, Modules.TOTEM.style::set, themes, 3, 1600L);
        studioShots(Modules.SWING, Modules.SWING.style::set, themes, 3, 700L);
        then(500, () -> Minecraft.getInstance().stop());
    }

    private static void mem(String phase) {
        System.gc();
        Runtime r = Runtime.getRuntime();
        long used = (r.totalMemory() - r.freeMemory()) >> 20;
        try {
            var vm = java.lang.management.ManagementFactory.getPlatformMXBean(
                    com.sun.management.HotSpotDiagnosticMXBean.class);
            System.out.println("[DVMEM] flags MaxHeapFreeRatio="
                    + vm.getVMOption("MaxHeapFreeRatio").getValue() + " G1PeriodicGCInterval="
                    + vm.getVMOption("G1PeriodicGCInterval").getValue());
        } catch (Throwable t) {
            System.out.println("[DVMEM] flags " + t);
        }
        System.out.println("[DVMEM] " + phase + " used=" + used + "MB committed=" + (r.totalMemory() >> 20) + "MB max="
                + (r.maxMemory() >> 20) + "MB");
    }

    /** Development only: heap in use on the title screen and in a world, for memory work. */
    private static void memTour() {
        then(4000, () -> mem("title"));
        then(500, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
            }
        });
        then(20000, () -> mem("world"));
        then(25000, () -> mem("world2"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    /** Development only: the wide panel, the 3D jump circles in the studio, then autumn and its fog in the world. */
    private static void jumpTour() {
        then(2000, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
                return;
            }
            open(0);
        });
        then(2500, () -> {
            shot("wide_gui");
            Studio.selected = Modules.JUMP;
            Modules.JUMP.style.set("Кристальный круг");
            open(4);
        });
        then(2500, () -> {});
        String[] all = Modules.JUMP.style.modes.toArray(new String[0]);
        for (int i = 8; i < all.length; i++) {
            int fi = i;
            for (int f = 0; f < 3; f++) {
                int ff = f;
                then(870, () -> {
                    shot("jump_" + fi + "_" + ff);
                    if (ff == 2 && fi + 1 < all.length) Modules.JUMP.style.set(all[fi + 1]);
                });
            }
        }
        then(500, () -> {
            Minecraft.getInstance().setScreen(null);
            Modules.AMBIENCE.setEnabled(true);
            Modules.AMBIENCE.season.set("Осень");
            Minecraft.getInstance().player.setXRot(8.0F);
        });
        then(6000, () -> shot("autumn_0"));
        then(2000, () -> {
            shot("autumn_1");
            Minecraft.getInstance()
                    .player
                    .setYRot(Minecraft.getInstance().player.getYRot() + 120.0F);
        });
        then(3000, () -> shot("autumn_2"));
        then(500, () -> {
            Modules.AMBIENCE.season.set("Зима");
        });
        then(5000, () -> shot("winter_fog"));
        then(500, () -> Minecraft.getInstance().stop());
    }

    /** Development only: each of the new kill effects in the studio, four frames apiece. */
    private static void killTour() {
        then(2000, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
                return;
            }
            Studio.selected = Modules.KILL;
            Modules.KILL.type.set("Вознесение");
            open(4);
        });
        then(3000, () -> {});
        String[] all = Modules.KILL.type.modes.toArray(new String[0]);
        for (int i = 8; i < all.length; i++) {
            int fi = i;
            for (int f = 0; f < 4; f++) {
                int ff = f;
                then(850, () -> {
                    shot("kill_" + fi + "_" + ff);
                    if (ff == 3 && fi + 1 < all.length) Modules.KILL.type.set(all[fi + 1]);
                });
            }
        }
        then(500, () -> Minecraft.getInstance().stop());
    }

    private static void espOnly() {
        then(2000, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new DreamTitle());
            mc.createWorldOpenFlows().openWorld("New World", () -> mc.setScreen(new DreamTitle()));
        });
        then(1000, () -> {
            if (Minecraft.getInstance().player == null || Minecraft.getInstance().screen != null) {
                retry = true;
                return;
            }
            Studio.selected = Modules.MARKER;
            Modules.MARKER.style.set(ESP[0]);
            open(4);
        });
        for (int i = 0; i < ESP.length; i++) {
            int fi = i;
            then(3500, () -> {
                shot("esp_" + fi);
                if (fi + 1 < ESP.length) Modules.MARKER.style.set(ESP[fi + 1]);
            });
        }
        then(500, () -> Minecraft.getInstance().setScreen(null));
    }

    public static void tick() {
        if (!ON || step >= 99) return;
        Minecraft mc = Minecraft.getInstance();
        if (step < 0) {
            if (!(mc.screen instanceof DreamTitle)) return;
            plan();
            step = 0;
            at = System.currentTimeMillis() + WAITS.get(0);
            return;
        }
        if (System.currentTimeMillis() < at) return;
        if (step >= STEPS.size()) {
            step = 99;
            return;
        }
        try {
            STEPS.get(step).run();
        } catch (RuntimeException e) {
            System.err.println("[DreamVisual] tour step " + step + " failed");
            e.printStackTrace();
        }
        if (retry) {
            retry = false;
            at = System.currentTimeMillis() + 1000L;
            return;
        }
        step++;
        at = System.currentTimeMillis() + (step < WAITS.size() ? WAITS.get(step) : 0L);
    }
}
