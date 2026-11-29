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
package net.dreamvisual;

import java.util.List;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A look at the HUD in a real game, for development only (-Ddream.selftest=true in a dev run): a fresh world, the
 * new modules on, a screenshot of each step into run/screenshots, then the game closes. Inert in players' games.
 */
final class SelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("dream-selftest");
    private static int tick, phase;

    private SelfTest() {}

    static void register() {
        if (!Boolean.getBoolean("dream.selftest") || !FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        ClientTickEvents.END_CLIENT_TICK.register(SelfTest::step);
    }

    private static void on(String... ids) {
        for (Module m : Modules.ALL) for (String id : ids) if (m.id.equals(id)) m.setEnabled(true);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "selftest-" + name + ".png", mc.getMainRenderTarget(), 1, c -> {});
        LOG.info("selftest: screenshot {}", name);
    }

    private static net.minecraft.client.gui.screens.Screen title;
    private static int menuTick;

    /** Before the world: removing an account by its x, and the main menu with an own background. */
    private static void menuSteps(Minecraft mc) {
        menuTick++;
        if (menuTick == 1) {
            title = mc.screen;
            net.dreamvisual.core.LocalAccounts.add("SelfTestNick");
            mc.setScreen(new net.dreamvisual.gui.AccountManagerScreen(title));
        }
        if (menuTick == 40) {
            for (var w : mc.screen.children())
                if (w instanceof net.minecraft.client.gui.components.Button b
                        && b.getMessage().getString().equals("×")) {
                    double x = b.getX() + b.getWidth() / 2.0, y = b.getY() + b.getHeight() / 2.0;
                    mc.screen.mouseClicked(
                            new net.minecraft.client.input.MouseButtonEvent(
                                    x, y, new net.minecraft.client.input.MouseButtonInfo(0, 0)),
                            false);
                    break;
                }
            LOG.info(
                    "selftest: profile removed by its x: {}",
                    !net.dreamvisual.core.LocalAccounts.list().contains("SelfTestNick"));
        }
        if (menuTick == 50) shot(mc, "accounts");
        if (menuTick == 55) { // switching to an offline profile and back, as a click on its tile does
            net.dreamvisual.core.LocalAccounts.add("SwitchNick");
            String err = net.dreamvisual.core.LocalAccounts.select("SwitchNick");
            LOG.info(
                    "selftest: switched to offline profile: {} ({})",
                    mc.getUser().getName(),
                    err);
            mc.setScreen(new net.dreamvisual.gui.dream.DreamServers(title));
        }
        if (menuTick == 65) {
            shot(mc, "servers-account");
            net.dreamvisual.core.LocalAccounts.restore();
            net.dreamvisual.core.LocalAccounts.remove("SwitchNick");
            LOG.info("selftest: back to the launcher profile: {}", mc.getUser().getName());
        }
        if (menuTick == 70) {
            try { // an own picture: a gradient, as a player's file would be
                com.mojang.blaze3d.platform.NativeImage img =
                        new com.mojang.blaze3d.platform.NativeImage(640, 360, false);
                for (int y = 0; y < 360; y++)
                    for (int x = 0; x < 640; x++)
                        img.setPixel(x, y, 0xFF000000 | (x * 255 / 640) << 16 | 40 << 8 | (y * 255 / 360));
                java.nio.file.Files.createDirectories(net.dreamvisual.gui.Wallpaper.CUSTOM.getParent());
                img.writeToFile(net.dreamvisual.gui.Wallpaper.CUSTOM);
                img.close();
            } catch (Exception e) {
                LOG.info("selftest: wallpaper {}", e.toString());
            }
            Modules.PREFS.customWallpaper.set(true);
            Modules.PREFS.frontParallax.set(false);
            mc.setScreen(new net.dreamvisual.gui.MenuLookScreen(title));
        }
        if (menuTick == 110) shot(mc, "menu-look");
        if (menuTick == 120) mc.setScreen(title);
        if (menuTick == 170) shot(mc, "title-custom");
        if (menuTick == 180) {
            Modules.PREFS.customWallpaper.set(false);
            Modules.PREFS.frontParallax.set(true);
            phase = 5;
        }
    }

    private static int ox, oy, oz;

    /** A course in the sky: 3-gaps, a step up, drops and a turn; the parkour script has to run it alone. */
    private static void parkour(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            for (Module m : Modules.SCRIPTED) if (m.id.equals("lua_parkour_by_tuff")) m.setEnabled(false);
            ox = mc.player.getBlockX() - 1;
            oy = mc.player.getBlockY() + 25 - 100;
            oz = mc.player.getBlockZ() - 1;
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("gamemode survival");
            c.sendCommand("effect give @s resistance 1000 255 true");
            c.sendCommand("time set day");
            c.sendCommand("fill " + ox + " " + (oy + 100) + " " + oz + " " + (ox + 2) + " " + (oy + 100) + " "
                    + (oz + 2) + " stone");
            // a 3-gap, a fence after a 2-gap, slabs down and up, a 90 degree turn on a fence, a 3-gap, a drop
            int[][] blocks = {
                {6, 100, 1},
                {9, 100, 1},
                {12, 100, 1},
                {15, 101, 1},
                {18, 101, 1},
                {21, 100, 1},
                {21, 100, 4},
                {21, 100, 7},
                {21, 100, 11},
                {24, 99, 11}
            };
            String[] kinds = {
                "stone",
                "oak_fence",
                "smooth_stone_slab",
                "smooth_stone_slab",
                "stone",
                "stone",
                "oak_fence",
                "stone",
                "stone",
                "stone"
            };
            for (int i = 0; i < blocks.length; i++) {
                int[] b = blocks[i];
                c.sendCommand("setblock " + (ox + b[0]) + " " + (oy + b[1]) + " " + (oz + b[2]) + " " + kinds[i]);
            }
            // not on the list: the bot has to leave these alone
            c.sendCommand("setblock " + (ox + 5) + " " + (oy + 100) + " " + (oz + 3) + " dirt");
            c.sendCommand("setblock " + (ox + 20) + " " + (oy + 100) + " " + (oz + 3) + " dirt");
            c.sendCommand("setblock " + (ox + 27) + " " + (oy + 99) + " " + (oz + 11) + " gold_block");
        }
        if (tick == 30) c.sendCommand("tp @s " + (ox + 1.5) + " " + (oy + 101) + " " + (oz + 1.5) + " 90 20");
        if (tick == 60) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            for (Module m : Modules.SCRIPTED)
                if (m.id.equals("lua_parkour_by_tuff")) {
                    for (var s : m.settings)
                        if (s.key.equals("spin") && s instanceof net.dreamvisual.core.Setting.Bool b) b.set(true);
                        else if (s.key.equals("blocks") && s instanceof net.dreamvisual.core.Setting.Blocks x)
                            x.set(java.util.Set.of(
                                    "minecraft:oak_fence",
                                    "minecraft:smooth_stone_slab",
                                    "minecraft:stone",
                                    "minecraft:gold_block"));
                    m.setEnabled(true);
                }
        }
        if (tick == 50) {
            mc.gui.getChat().clearMessages(false);
            for (Module m : Modules.HUD) if (m.id.equals("session")) m.setEnabled(false);
        }
        // the player turning the camera all the time: the bot has to keep its course anyway
        if (tick > 62 && tick < 320) mc.player.setYRot(mc.player.getYRot() + 9.0F);
        if (tick == 64) net.dreamvisual.lua.Scripts.key(org.lwjgl.glfw.GLFW.GLFW_KEY_G);
        if (tick == 75) shot(mc, "parkour-start");
        if (tick == 84) shot(mc, "parkour-air1");
        if (tick == 90) shot(mc, "parkour-air2");
        if (tick == 95) shot(mc, "parkour-mid");
        if (tick % 20 == 0 && tick >= 60)
            LOG.info(
                    "selftest: parkour at {} {} {} ground {}",
                    Math.round(mc.player.getX() * 10) / 10.0,
                    Math.round(mc.player.getY() * 10) / 10.0,
                    Math.round(mc.player.getZ() * 10) / 10.0,
                    mc.player.onGround());
        if (tick == 336)
            for (Module m : Modules.SCRIPTED)
                if (m.id.equals("lua_parkour_by_tuff"))
                    for (var s : m.settings)
                        if (s instanceof net.dreamvisual.core.Setting.Blocks x)
                            mc.setScreen(new net.dreamvisual.gui.BlockPickerScreen(null, "Блоки паркура", x));
        if (tick == 346) shot(mc, "parkour-picker");
        if (tick == 330) {
            shot(mc, "parkour-end");
            LOG.info("selftest: parkour finished at {} {} {}", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        }
        if (tick == 350) {
            LOG.info("selftest: done");
            mc.stop();
        }
    }

    /** Players say the game crashes on going into water: every module on, then walk in, dive and swim. */
    private static void water(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            for (Module m : Modules.everything()) {
                try {
                    m.setEnabled(true);
                } catch (RuntimeException e) {
                    LOG.warn("selftest: {} would not turn on: {}", m.id, e.toString());
                }
            }
            if (Boolean.getBoolean("dream.selftest.fabulous")) { // "Fabulous!": water goes to its own buffers
                mc.options.improvedTransparency().set(true);
                mc.levelRenderer.allChanged();
            }
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("gamemode survival");
            c.sendCommand("time set day");
            c.sendCommand("fill ~3 ~-4 ~-3 ~9 ~-1 ~3 water");
            LOG.info("selftest: water pool made, modules on");
        }
        if (tick == 20) {
            c.sendCommand("effect give @s fire_resistance 1000 0 true");
            c.sendCommand("effect give @s resistance 1000 255 true");
            c.sendCommand("fill ~-9 ~-4 ~-3 ~-3 ~-1 ~3 lava");
        }
        if (tick == 40) c.sendCommand("tp @s ~6 ~-2 ~");
        // in the water: walk, dive, swim up; first person, then the camera behind (the cape is drawn there)
        if (tick > 40 && tick < 400) {
            mc.options.keyUp.setDown(tick % 40 < 20);
            mc.options.keyShift.setDown(tick % 100 > 50 && tick % 100 < 80);
            mc.options.keyJump.setDown(tick % 100 >= 80);
        }
        if (tick == 120) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (tick == 160) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (tick == 80) shot(mc, "water-in");
        if (tick == 140) shot(mc, "water-back");
        // then the lava, the same way
        if (tick == 200) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            c.sendCommand("tp @s ~ ~12 ~");
        }
        if (tick == 210) {
            c.sendCommand("fill ~-3 ~-2 ~-3 ~3 ~3 ~3 lava");
        }
        if (tick == 240) shot(mc, "lava-in");
        if (tick == 280) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (tick == 300) shot(mc, "lava-back");
        if (tick == 400) {
            mc.options.keyUp.setDown(false);
            mc.options.keyShift.setDown(false);
            mc.options.keyJump.setDown(false);
            c.sendCommand("tp @s ~ ~8 ~");
        }
        if (tick % 20 == 0)
            LOG.info(
                    "selftest: fluid tick {} water {} lava {} y {}",
                    tick,
                    mc.player.isInWater(),
                    mc.player.isInLava(),
                    mc.player.getY());
        if (tick == 420) {
            net.dreamvisual.core.ArcChat.demo();
            net.dreamvisual.gui.ArcChatScreen.preselect("g:demo");
            mc.setScreen(new net.dreamvisual.gui.ArcChatScreen(null));
        }
        if (tick == 402) mc.setScreen(new net.dreamvisual.gui.dream.DreamPanel(null));
        if (tick == 416) shot(mc, "menu-cards");
        if (tick == 436) shot(mc, "friend-chat");
        if (tick == 440) {
            LOG.info("selftest: water done");
            mc.stop();
        }
    }

    private static void step(Minecraft mc) {
        tick++;
        switch (phase) {
            case 0 -> {
                if (mc.screen != null && mc.level == null && mc.getOverlay() == null && tick > 200) menuSteps(mc);
            }
            case 5 -> {
                if (mc.screen != null && mc.level == null) {
                    Modules.SCREENSHOTS.setEnabled(false); // never touches the clipboard here
                    mc.createWorldOpenFlows()
                            .createFreshLevel(
                                    "dream-selftest-" + System.currentTimeMillis(),
                                    new LevelSettings(
                                            "Dream Visual self-test",
                                            GameType.CREATIVE,
                                            false,
                                            Difficulty.PEACEFUL,
                                            true,
                                            new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()),
                                            WorldDataConfiguration.DEFAULT),
                                    new WorldOptions(20261109L, true, false),
                                    WorldPresets::createNormalWorldDimensions,
                                    mc.screen);
                    phase = 1;
                    LOG.info("selftest: making the world");
                }
            }
            case 1 -> {
                if (Boolean.getBoolean("dream.selftest.water") && mc.player != null && mc.screen == null) {
                    phase = 30;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.parkour") && mc.player != null && mc.screen == null) {
                    phase = 20;
                    tick = 0;
                    return;
                }
                if (mc.player != null && mc.level != null && mc.screen == null) {
                    on(
                            "minimap",
                            "compass",
                            "status",
                            "session",
                            "light_levels",
                            "chat_helper",
                            "waypoints",
                            "tooltips");
                    mc.player.connection.sendCommand("time set 13000");
                    mc.gui.getChat().addMessage(Component.literal("Тест: время перед сообщением и поиск"));
                    phase = 2;
                    tick = 0;
                }
            }
            case 2 -> {
                if (tick == 150)
                    for (var h : Modules.HUD)
                        if (h.id.equals("minimap")) { // moved and made bigger, as the player would in the HUD editor
                            h.fx = 0.01;
                            h.fy = 0.05;
                            h.scale.set(1.6);
                        }
                if (tick == 200) shot(mc, "hud");
                if (tick == 220) {
                    mc.player.connection.sendCommand("kill");
                    phase = 3;
                    tick = 0;
                }
            }
            case 3 -> {
                if (tick == 40) {
                    mc.player.respawn();
                    mc.setScreen(null);
                }
                if (tick == 120) {
                    mc.player.connection.sendCommand("tp @s ~30 ~ ~30");
                }
                if (tick == 200) shot(mc, "death-mark");
                if (tick == 220) {
                    mc.setScreen(new ChatScreen("", false));
                    phase = 4;
                    tick = 0;
                }
            }
            case 4 -> {
                if (tick == 10 && mc.screen instanceof ChatScreen chat) {
                    chat.keyPressed(new KeyEvent(GLFW.GLFW_KEY_F, 0, GLFW.GLFW_MOD_CONTROL));
                    chat.insertText("тест", false);
                }
                if (tick == 40) shot(mc, "chat-search");
                if (tick == 60) {
                    mc.setScreen(null);
                    net.dreamvisual.helper.Screenshots.openGallery();
                }
                if (tick == 160) shot(mc, "gallery");
                if (tick == 170) { // a Lua script drawing over the open inventory (the "overlay" event)
                    mc.setScreen(null);
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                }
                if (tick == 230) shot(mc, "lua-overlay");
                if (tick == 260) {
                    LOG.info("selftest: done, modules {}", List.of("minimap", "compass", "status", "session"));
                    mc.stop();
                }
            }
            case 20 -> parkour(mc);
            case 30 -> water(mc);
            default -> {}
        }
    }
}
