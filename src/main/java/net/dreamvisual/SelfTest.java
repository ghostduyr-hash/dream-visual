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
        // development runs only, unless dream.selftest.anywhere asks for it too (measuring a real modpack)
        if (!Boolean.getBoolean("dream.selftest")
                || !(FabricLoader.getInstance().isDevelopmentEnvironment()
                        || Boolean.getBoolean("dream.selftest.anywhere"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(SelfTest::step);
    }

    private static void on(String... ids) {
        for (Module m : Modules.ALL) for (String id : ids) if (m.id.equals(id)) m.setEnabled(true);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "selftest-" + name + ".png", mc.getMainRenderTarget(), 1, c -> {});
        LOG.info("selftest: screenshot {}", name);
    }

    private static void configRoundTrip() {
        var cfg = net.dreamvisual.core.Config.class;
        // some values off their defaults, so a lost one shows
        for (Module m : Modules.ALL) {
            for (var s : m.settings) {
                if (s instanceof net.dreamvisual.core.Setting.Num n) n.set(n.min + (n.max - n.min) * 0.37);
                else if (s instanceof net.dreamvisual.core.Setting.Bool b) b.set(!b.get());
            }
        }
        com.google.gson.JsonObject before = net.dreamvisual.core.Config.snapshot();
        String name = net.dreamvisual.core.Config.savePreset("selftest-config", "");
        LOG.info("selftest: config saved as {}", name);
        net.dreamvisual.core.Config.resetAll();
        boolean ok = net.dreamvisual.core.Config.loadPreset(name);
        com.google.gson.JsonObject after = net.dreamvisual.core.Config.snapshot();
        int bad = 0;
        var mb = before.getAsJsonObject("modules");
        var ma = after.getAsJsonObject("modules");
        for (String id : mb.keySet()) {
            var sb = mb.getAsJsonObject(id).getAsJsonObject("settings");
            var sa = ma.getAsJsonObject(id).getAsJsonObject("settings");
            for (String k : sb.keySet()) {
                if (!sb.get(k).equals(sa.get(k))) {
                    if (bad++ < 40) LOG.info("selftest: config lost {}.{}: {} -> {}", id, k, sb.get(k), sa.get(k));
                }
            }
            if (!mb.getAsJsonObject(id)
                    .get("enabled")
                    .equals(ma.getAsJsonObject(id).get("enabled"))) LOG.info("selftest: config lost {}.enabled", id);
        }
        if (!before.get("theme").equals(after.get("theme")))
            LOG.info("selftest: config theme differs: {} -> {}", before.get("theme"), after.get("theme"));
        LOG.info("selftest: config loaded={} lost={} ({})", ok, bad, cfg.getSimpleName());
        net.dreamvisual.core.Config.deletePreset(name);

        // a config from elsewhere: a byte order mark, one entry broken, own theme colours
        try {
            com.google.gson.JsonObject odd = net.dreamvisual.core.Config.snapshot();
            odd.getAsJsonObject("theme").addProperty("accentA", "ff112233");
            com.google.gson.JsonObject first = new com.google.gson.JsonObject();
            first.addProperty("enabled", "not a switch");
            first.addProperty("settings", 5);
            odd.getAsJsonObject("modules").add(Modules.ALL.get(0).id, first);
            odd.getAsJsonObject("modules").getAsJsonObject(Modules.CROSSHAIR.id).addProperty("enabled", true);
            java.nio.file.Path p = net.dreamvisual.core.Config.presetsFolder().resolve("selftest-odd.json");
            java.nio.file.Files.write(p, ("﻿" + odd).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Modules.CROSSHAIR.setEnabled(false);
            boolean oddOk = net.dreamvisual.core.Config.loadPreset("selftest-odd");
            LOG.info(
                    "selftest: config odd file loaded={} crosshair on={} accentA={}",
                    oddOk,
                    Modules.CROSSHAIR.enabled(),
                    Integer.toHexString(net.dreamvisual.core.Theme.customA));
            net.dreamvisual.core.Config.deletePreset("selftest-odd");
        } catch (java.io.IOException e) {
            LOG.info("selftest: config odd file: {}", e.toString());
        }
    }

    private static net.minecraft.client.gui.screens.Screen title;
    private static int menuTick;
    private static int readyAt;

    /** Before the world: removing an account by its x, and the main menu with an own background. */
    private static void menuSteps(Minecraft mc) {
        menuTick++;
        // -Ddream.selftest.startup=true: how long the game takes to reach the main menu, then quit
        // -Ddream.selftest.al=true: which OpenAL capture devices there are (for Replay's sound)
        if (Boolean.getBoolean("dream.selftest.al")) {
            LOG.info("selftest: al version {}", org.lwjgl.openal.AL10.alGetString(org.lwjgl.openal.AL10.AL_VERSION));
            java.util.List<String> caps =
                    org.lwjgl.openal.ALUtil.getStringList(0L, org.lwjgl.openal.ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
            LOG.info("selftest: al capture devices {}", caps);
            java.util.List<String> outs = org.lwjgl.openal.ALUtil.getStringList(
                    0L, org.lwjgl.openal.EnumerateAllExt.ALC_ALL_DEVICES_SPECIFIER);
            LOG.info("selftest: al playback devices {}", outs);
            // can a playback device be opened for capture (loopback)?
            String def = org.lwjgl.openal.ALC10.alcGetString(
                    0L, org.lwjgl.openal.EnumerateAllExt.ALC_DEFAULT_ALL_DEVICES_SPECIFIER);
            for (String name : new String[] {def, def == null ? null : def.replace("OpenAL Soft on ", "")}) {
                if (name == null) continue;
                long dev = org.lwjgl.openal.ALC11.alcCaptureOpenDevice(
                        name, 48000, org.lwjgl.openal.AL10.AL_FORMAT_STEREO16, 48000);
                LOG.info("selftest: al loopback '{}' opened={}", name, dev != 0L);
                if (dev != 0L) {
                    org.lwjgl.openal.ALC11.alcCaptureStart(dev);
                    Modules.KILLSOUND.play(net.dreamvisual.fx.KillSound.ALL.get(0));
                    try {
                        Thread.sleep(800);
                    } catch (InterruptedException ignored) {
                    }
                    int n = org.lwjgl.openal.ALC10.alcGetInteger(dev, org.lwjgl.openal.ALC11.ALC_CAPTURE_SAMPLES);
                    short[] buf = new short[Math.max(2, n * 2)];
                    org.lwjgl.openal.ALC11.alcCaptureSamples(dev, buf, n);
                    long sum = 0;
                    for (short v : buf) sum += Math.abs(v);
                    LOG.info("selftest: al loopback samples={} level={}", n, sum / buf.length);
                    org.lwjgl.openal.ALC11.alcCaptureStop(dev);
                    org.lwjgl.openal.ALC11.alcCaptureCloseDevice(dev);
                }
            }
            mc.stop();
            return;
        }
        // -Ddream.selftest.sounds=true: the own kill sounds are found, decoded and played as a streak
        if (Boolean.getBoolean("dream.selftest.sounds")) {
            if (menuTick == 1) {
                Modules.KILLSOUND.sound.set(net.dreamvisual.fx.KillSound.OWN_STREAK);
                Modules.KILLSOUND.tick();
            }
            if (menuTick == 120) {
                LOG.info("selftest: own kill sounds: {}", Modules.KILLSOUND.folder.label());
                Modules.KILLSOUND.preview();
            }
            if (menuTick == 200) mc.stop();
            return;
        }
        // -Ddream.selftest.xmas=true: the Merry Christmas look on the title, the Dream menu and the Click GUI
        if (Boolean.getBoolean("dream.selftest.xmas")) {
            if (menuTick == 1) {
                title = mc.screen;
                Modules.CHRISTMAS.setEnabled(true);
                String l = System.getProperty("dream.selftest.xmas.lights");
                if (l != null) Modules.CHRISTMAS.lights.set(l);
            }
            if (menuTick == 120) shot(mc, "xmas-title");
            if (menuTick == 130) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(title).showing(5));
            if (menuTick == 200) shot(mc, "xmas-themes");
            if (menuTick == 202) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(title).showing(7));
            if (menuTick == 270) shot(mc, "xmas-lua");
            if (menuTick == 280) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(title));
            if (menuTick == 350) shot(mc, "xmas-click");
            if (menuTick == 360) mc.stop();
            return;
        }
        // -Ddream.selftest.avatar=true: the wardrobe Models tab, then each model on the player in a world
        if (Boolean.getBoolean("dream.selftest.avatar")) {
            if (menuTick == 1) title = mc.screen;
            if (menuTick == 60) shot(mc, "avatar-title");
            if (menuTick == 62 && mc.screen instanceof net.dreamvisual.gui.dream.DreamTitle t) t.devTap("model");
            if (menuTick == 63) shot(mc, "avatar-leaving");
            if (menuTick == 68) shot(mc, "avatar-entering");
            if (menuTick == 120) shot(mc, "avatar-wardrobe");
            if (menuTick == 130) {
                if (Boolean.getBoolean("dream.selftest.avatar.menu")) {
                    mc.stop();
                    return;
                }
                mc.setScreen(title);
                phase = 5;
            }
            return;
        }
        // -Ddream.selftest.catalog=true: the catalog page with Modrinth's results, each shelf
        if (Boolean.getBoolean("dream.selftest.catalog")) {
            if (menuTick == 1) title = mc.screen;
            if (menuTick == 20) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(title).showing(8));
            if (menuTick == 200) {
                LOG.info(
                        "selftest: catalog results {}",
                        net.dreamvisual.helper.Catalog.results().size());
                shot(mc, "catalog-packs");
            }
            if (menuTick == 210 && mc.screen instanceof net.dreamvisual.gui.dream.ClickGui c)
                c.devPageClick("cat:kind:SHADER", 0.5);
            if (menuTick == 360) {
                LOG.info(
                        "selftest: catalog shaders {}",
                        net.dreamvisual.helper.Catalog.results().size());
                shot(mc, "catalog-shaders");
            }
            if (menuTick == 370 && mc.screen instanceof net.dreamvisual.gui.dream.ClickGui c)
                c.devPageClick("cat:kind:MOD", 0.5);
            if (menuTick == 520) {
                LOG.info(
                        "selftest: catalog mods {}",
                        net.dreamvisual.helper.Catalog.results().size());
                shot(mc, "catalog-mods");
            }
            if (menuTick == 530) mc.stop();
            return;
        }
        // -Ddream.selftest.discord=true: the Discord page; signs in (saved token, else the consent window), lists
        // friends, opens the first chat (reads only: nothing is sent)
        if (Boolean.getBoolean("dream.selftest.discord")) {
            if (menuTick == 1) title = mc.screen;
            if (menuTick == 20) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(title).showing(9));
            if (menuTick == 120) shot(mc, "discord-gate");
            if (menuTick == 130
                    && net.dreamvisual.discord.DiscordChat.phase()
                            == net.dreamvisual.discord.DiscordChat.Phase.SIGNED_OUT)
                net.dreamvisual.discord.DiscordChat.signIn();
            if (readyAt == 0
                    && net.dreamvisual.discord.DiscordChat.phase() == net.dreamvisual.discord.DiscordChat.Phase.READY)
                readyAt = menuTick;
            if (readyAt > 0 && menuTick == readyAt + 120) {
                LOG.info(
                        "selftest: discord ready, friends {}",
                        net.dreamvisual.discord.DiscordChat.friends().size());
                shot(mc, "discord-friends");
                var fr = net.dreamvisual.discord.DiscordChat.friends();
                if (!fr.isEmpty())
                    net.dreamvisual.discord.DiscordChat.open(fr.get(0).id());
            }
            if (readyAt > 0 && menuTick == readyAt + 240) {
                long o = net.dreamvisual.discord.DiscordChat.opened();
                LOG.info(
                        "selftest: discord chat messages {}",
                        net.dreamvisual.discord.DiscordChat.chat(o).size());
                shot(mc, "discord-chat");
            }
            if ((readyAt > 0 && menuTick == readyAt + 250) || menuTick == 4000) {
                LOG.info(
                        "selftest: discord end, phase {} problem {}",
                        net.dreamvisual.discord.DiscordChat.phase(),
                        net.dreamvisual.discord.DiscordChat.problem());
                mc.stop();
            }
            return;
        }
        // -Ddream.selftest.config=true: a config saved, everything reset, the config loaded: what came back wrong
        if (Boolean.getBoolean("dream.selftest.config")) {
            configRoundTrip();
            mc.stop();
            return;
        }
        if (Boolean.getBoolean("dream.selftest.startup")) {
            long up = java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();
            LOG.info("selftest: startup to the main menu in {} ms", up);
            mc.stop();
            return;
        }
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

    private static void mode(Module m, String key, String value) {
        for (var s : m.settings)
            if (s.key.equals(key) && s instanceof net.dreamvisual.core.Setting.Mode md) {
                if (!md.modes.contains(value)) LOG.warn("selftest: {} has no {} = {}", m.id, key, value);
                md.set(value);
            }
    }

    private static void bool(Module m, String key, boolean value) {
        for (var s : m.settings)
            if (s.key.equals(key) && s instanceof net.dreamvisual.core.Setting.Bool b) b.set(value);
    }

    private static net.minecraft.world.entity.LivingEntity dummy(Minecraft mc) {
        for (var e : mc.level.entitiesForRendering())
            if (e instanceof net.minecraft.world.entity.monster.zombie.Zombie z) return z;
        return null;
    }

    private static void num(Module m, String key, double value) {
        for (var s : m.settings) if (s.key.equals(key) && s instanceof net.dreamvisual.core.Setting.Num n) n.set(value);
    }

    /** CS Knives gloves: each kind in a different colourway (-Ddream.selftest.gloves=true). */
    private static void gloves(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("time set day");
            c.sendCommand("item replace entity @s weapon.mainhand with diamond_sword");
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            on("arc_melee");
            num(Modules.KNIVES, "hand_fov", 60.0); // a little closer, so the gloves fill more of the picture
        }
        if (tick == 8) {
            for (int k = 1; k <= 5; k++)
                try {
                    net.dreamvisual.arc.Gloves.dump(
                            k, k == 3 ? 3 : 0, mc.gameDirectory.toPath().resolve("screenshots/glove-" + k + ".png"));
                } catch (Exception e) {
                    LOG.warn("selftest: glove dump {}", e.toString());
                }
        }
        // the wardrobe tab with the gloves
        if (tick == 25) mc.setScreen(new net.dreamvisual.gui.dream.DreamPanel(null).at(3, 6));
        if (tick == 45) shot(mc, "g-wardrobe");
        if (tick == 50) mc.setScreen(null);
        // -Ddream.selftest.killmsg=true: Kill Message for three kills, the messages in turn and one after a delay
        if (Boolean.getBoolean("dream.selftest.killmsg")) {
            var km = Modules.KILL_MESSAGE;
            if (tick == 55) {
                km.text.set("gg {name} | ez {name}");
                km.setEnabled(true);
                km.devKilled("Alpha");
            }
            if (tick == 85) km.devKilled("Bravo");
            if (tick == 115) {
                km.delay.set(1.0);
                km.devKilled("Charlie");
                LOG.info("selftest: killmsg queued with a delay");
            }
            if (tick == 170) {
                km.setEnabled(false);
                km.text.set("gg {name}");
                km.delay.set(0.0);
                LOG.info("selftest: killmsg done");
                mc.stop();
            }
            return;
        }
        // -Ddream.selftest.viewmodel=true: the knife at the default place, then CS's three preset places
        if (Boolean.getBoolean("dream.selftest.viewmodel")) {
            String[] presets = {"Свой", "Desktop", "Couch", "Classic"};
            for (int i = 0; i < presets.length; i++) {
                if (tick == 60 + i * 30) mode(Modules.KNIVES, "view_preset", presets[i]);
                if (tick == 80 + i * 30) {
                    LOG.info(
                            "selftest: viewmodel {}: x={} y={} z={}",
                            presets[i],
                            Modules.KNIVES.viewX.get(),
                            Modules.KNIVES.viewY.get(),
                            Modules.KNIVES.viewZ.get());
                    shot(mc, "vm-" + i);
                }
            }
            if (tick == 60 + presets.length * 30) { // a slider moved by hand makes the place your own again
                num(Modules.KNIVES, "view_x", 0.5);
            }
            if (tick == 70 + presets.length * 30) {
                LOG.info("selftest: viewmodel after a slider: {}", Modules.KNIVES.viewPreset.get());
                mode(Modules.KNIVES, "view_preset", "Свой");
                num(Modules.KNIVES, "view_x", 0.0);
                num(Modules.KNIVES, "view_y", 0.0);
                num(Modules.KNIVES, "view_z", 0.0);
                num(Modules.KNIVES, "hand_fov", 70.0);
                LOG.info("selftest: viewmodel done");
                mc.stop();
            }
            return;
        }
        String[][] steps = {
            {"Спортивные", "Классика"},
            {"Водительские", "Кофе"},
            {"Обмотки", "Пустыня"},
            {"Мото", "Неон"},
            {"Тактические", "Лесной камуфляж"},
            {"Спортивные", "Сакура"},
            {"Мото", "Лава"}
        };
        for (int i = 0; i < steps.length; i++) {
            if (tick == 60 + i * 24) {
                mode(Modules.KNIVES, "gloves", steps[i][0]);
                mode(Modules.KNIVES, "glove_colour", steps[i][1]);
            }
            if (tick == 72 + i * 24 || tick == 80 + i * 24) shot(mc, "g-" + i + "-" + (tick - 60 - i * 24));
        }
        if (tick == 60 + steps.length * 24) {
            mode(Modules.KNIVES, "gloves", "Без перчаток");
            num(Modules.KNIVES, "hand_fov", 70.0);
            LOG.info("selftest: gloves done");
            mc.stop();
        }
    }

    /**
     * The crosshair by target health, Enchant Glint patterns, the third-person camera and the click menu
     * (-Ddream.selftest.visual=true), one screenshot each.
     */
    private static void visual(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("time set day");
            c.sendCommand("difficulty easy");
            c.sendCommand("effect give @s resistance 1000 255 true");
            c.sendCommand("fill ~-5 ~ ~-5 ~5 ~4 ~5 air");
            c.sendCommand("fill ~-5 ~-1 ~-5 ~5 ~-1 ~5 grass_block");
            c.sendCommand("tp @s ~ ~ ~ 0 8");
            c.sendCommand("kill @e[type=husk]");
            c.sendCommand("summon husk ~ ~ ~3 {NoAI:1b,Health:4f,Rotation:[180f,0f]}");
            c.sendCommand("item replace entity @s weapon.mainhand with diamond_sword[enchantments={sharpness:5}]");
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            on("crosshair");
            bool(Modules.CROSSHAIR, "health_color", true);
            num(Modules.CROSSHAIR, "size", 9);
            mode(Modules.CROSSHAIR, "anim", "Нет");
        }
        if (tick == 8) {
            for (int k = 1; k < net.dreamvisual.fx.Glint.PATTERNS.length; k++)
                try {
                    net.dreamvisual.fx.Glint.dump(
                            k, mc.gameDirectory.toPath().resolve("screenshots/glint-" + k + ".png"));
                } catch (Exception e) {
                    LOG.warn("selftest: glint dump {}", e.toString());
                }
        }
        if (tick == 60 || tick == 70) shot(mc, "v-xhair-low-" + tick);
        if (tick == 100) c.sendCommand("data merge entity @e[type=husk,limit=1] {Health:20f}");
        if (tick == 150 || tick == 160) shot(mc, "v-xhair-full-" + tick);
        // the glint: a few patterns and colourings on the sword in hand
        String[][] glints = {
            {"Полосы", "Один цвет"}, {"Звёзды", "Два цвета"}, {"Соты", "Радуга"}, {"Галактика", "Переливание"}
        };
        for (int i = 0; i < glints.length; i++) {
            if (tick == 200 + i * 60) {
                on("glint_colour");
                mode(Modules.GLINT, "pattern", glints[i][0]);
                mode(Modules.GLINT, "coloring", glints[i][1]);
                num(Modules.GLINT, "brightness", 1.8);
            }
            if (tick == 240 + i * 60) shot(mc, "v-glint-" + i);
        }
        // the camera: right shoulder, then left with the smooth follow
        int cam = 200 + glints.length * 60;
        if (tick == cam) {
            c.sendCommand("tp @s ~ ~ ~ 30 10");
            on("third_person");
            num(Modules.THIRD_PERSON, "distance", 3.0);
            mode(Modules.THIRD_PERSON, "shoulder", "Справа");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        if (tick == cam + 50) shot(mc, "v-cam-right");
        if (tick == cam + 70) mode(Modules.THIRD_PERSON, "shoulder", "Слева");
        if (tick == cam + 120) shot(mc, "v-cam-left");
        if (tick == cam + 170) {
            Modules.THIRD_PERSON.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).opening(Modules.CROSSHAIR));
        }
        if (tick == cam + 230) shot(mc, "v-click");
        if (tick == cam + 290) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).opening(Modules.GLINT));
        if (tick == cam + 350) shot(mc, "v-click2");
        if (tick == cam + 410) {
            mc.setScreen(null);
            LOG.info("selftest: visual done");
            mc.stop();
        }
    }

    /** Replay (-Ddream.selftest.replay=true): one minute recorded with the game's sound, then saved. */
    private static void replay(Minecraft mc) {
        if (tick == 2) {
            mc.player.connection.sendCommand("time set 1000");
            Modules.REPLAY.minutes.set(1.0);
            Modules.REPLAY.fps.set("120");
            Modules.REPLAY.sound.set("Только игра");
            Modules.REPLAY.setEnabled(true);
        }
        mc.player.setYRot(mc.player.getYRot() + 1.0F);
        if (tick % 60 == 30) Modules.KILLSOUND.play(net.dreamvisual.fx.KillSound.ALL.get(tick / 60 % 3));
        if (tick > 400 && tick <= 1400) {
            perfSum += mc.getFps();
            perfN++;
        }
        if (tick == 1400) LOG.info("selftest: replay recording, {} fps", perfSum / Math.max(1, perfN));
        if (tick == 1500) Modules.REPLAY.save();
        if (tick == 1900) {
            LOG.info("selftest: replay done");
            Modules.REPLAY.setEnabled(false);
            mc.stop();
        }
    }

    private static long perfSum, perfN;
    private static java.util.List<Module> perfOn;

    /**
     * Frame rate with the config as it is (-Ddream.selftest.perf=true), the camera turning slowly; with
     * -Ddream.selftest.perf.off=true every function is switched off first, for the baseline.
     */
    private static void perf(Minecraft mc) {
        // a minimized window draws 10 frames a second: keep it open while measuring
        long win = mc.getWindow().handle();
        if (org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(win, org.lwjgl.glfw.GLFW.GLFW_ICONIFIED) == 1)
            org.lwjgl.glfw.GLFW.glfwRestoreWindow(win);
        if (tick == 2) {
            mc.player.connection.sendCommand("time set 1000");
            mc.player.connection.sendCommand("gamerule doDaylightCycle false");
            if (Boolean.getBoolean("dream.selftest.perf.off"))
                for (Module m : Modules.ALL) if (m != Modules.PREFS && m.enabled()) m.setEnabled(false);
            // -Ddream.selftest.perf.sync=on|off: Frame Sync on or off for the measurement
            String sync = System.getProperty("dream.selftest.perf.sync");
            if (sync != null) Modules.FRAME_SYNC.setEnabled(sync.equals("on"));
            // -Ddream.selftest.perf.opt=off|Слабый ПК|...: the Optimizer off, or on with that computer
            String opt = System.getProperty("dream.selftest.perf.opt");
            if (opt != null) {
                if (opt.equals("off")) Modules.OPTIMIZER.setEnabled(false);
                else {
                    Modules.OPTIMIZER.profile.set(
                            switch (opt) {
                                case "weak" -> net.dreamvisual.fx.Optimizer.WEAK;
                                case "strong" -> net.dreamvisual.fx.Optimizer.STRONG;
                                default -> net.dreamvisual.fx.Optimizer.MEDIUM;
                            });
                    Modules.OPTIMIZER.setEnabled(false);
                    Modules.OPTIMIZER.setEnabled(true);
                }
                LOG.info(
                        "selftest: optimizer {} ({}), render distance {}",
                        Modules.OPTIMIZER.enabled() ? "on" : "off",
                        Modules.OPTIMIZER.profile.get(),
                        mc.options.renderDistance().get());
            }
            LOG.info(
                    "selftest: frame sync {} at {} fps, monitor {} Hz",
                    Modules.FRAME_SYNC.enabled() ? "on" : "off",
                    net.dreamvisual.fx.FrameSync.target(),
                    mc.getWindow().getRefreshRate());
        }
        int crowd = Integer.getInteger("dream.selftest.perf.crowd", 0);
        if (crowd > 0) crowd(mc, crowd);
        if (crowd == 0) mc.player.setYRot(mc.player.getYRot() + 0.6F); // the optimizer kinds are compared on one view
        if (tick == 280) shot(mc, "perf-look");
        if (tick > 700) { // 35 s to settle (chunks, shaders), then the game's own frame counter, once a tick
            perfSum += mc.getFps();
            perfN++;
        }
        if (tick > 700 && (tick - 700) % 350 == 0) {
            LOG.info(
                    "selftest: perf {} fps (average of {} samples)",
                    String.format("%.1f", perfSum / (double) perfN),
                    perfN);
        }
        // -Ddream.selftest.perf.ab=<id>: that function off and on in turn, 5 s each, four times
        String ab = System.getProperty("dream.selftest.perf.ab");
        if (ab != null && tick >= 300) {
            Module m = null;
            for (Module x : Modules.ALL) if (x.id.equals(ab)) m = x;
            int step = (tick - 300) / 100, at = (tick - 300) % 100;
            if (step < 8 && m != null) {
                if (at == 0) {
                    m.setEnabled(step % 2 == 0);
                    perfSum = perfN = 0;
                }
                if (at >= 40) {
                    perfSum += mc.getFps();
                    perfN++;
                }
                if (at == 99)
                    LOG.info(
                            "selftest: perf {} {}: {} fps",
                            ab,
                            m.enabled() ? "on" : "off",
                            perfSum / Math.max(1, perfN));
                return;
            }
            LOG.info("selftest: perf done");
            mc.stop();
            return;
        }
        // -Ddream.selftest.perf.each=true: every function that is on, switched off alone for 5 s: what it costs
        if (Boolean.getBoolean("dream.selftest.perf.each")
                && tick >= 400) { // starts after 20 s, when the chunks are in
            if (tick == 400) {
                perfOn = new java.util.ArrayList<>();
                for (Module m : Modules.ALL) if (m != Modules.PREFS && m.enabled()) perfOn.add(m);
            }
            int step = (tick - 400) / 100, at = (tick - 400) % 100;
            if (step <= perfOn.size()) {
                Module m = step == 0 ? null : perfOn.get(step - 1);
                if (at == 0) {
                    if (step >= 2) perfOn.get(step - 2).setEnabled(true);
                    if (m != null) m.setEnabled(false);
                    perfSum = perfN = 0;
                }
                if (at >= 40) {
                    perfSum += mc.getFps();
                    perfN++;
                }
                if (at == 99)
                    LOG.info(
                            "selftest: perf without {}: {} fps",
                            m == null ? "nothing" : m.id,
                            perfSum / Math.max(1, perfN));
                return;
            }
            LOG.info("selftest: perf done");
            mc.stop();
            return;
        }
        if (tick == 1400) {
            LOG.info("selftest: perf done");
            mc.stop();
        }
    }

    private static final java.util.List<net.minecraft.client.player.RemotePlayer> CROWD = new java.util.ArrayList<>();

    /**
     * -Ddream.selftest.perf.crowd=N: N players around you, as on a busy server: in armour with swords, walking in
     * circles, swinging, now and then hurt. They live only on this client.
     */
    private static void crowd(Minecraft mc, int n) {
        var level = mc.level;
        var me = mc.player;
        if (tick == 20) {
            for (int i = 0; i < n; i++) {
                var p = new net.minecraft.client.player.RemotePlayer(
                        level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Crowd" + i));
                p.setId(-9000 - i);
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.HEAD,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.CHEST,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE));
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.LEGS,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS));
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.FEET,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS));
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
                p.setItemSlot(
                        net.minecraft.world.entity.EquipmentSlot.OFFHAND,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
                level.addEntity(p);
                CROWD.add(p);
            }
            LOG.info("selftest: crowd of {} players", n);
        }
        if (tick < 20) return;
        for (int i = 0; i < CROWD.size(); i++) {
            var p = CROWD.get(i);
            double r = 3.0 + (i % 5) * 2.2;
            double a = i * 2.399 + tick * 0.02 * (i % 2 == 0 ? 1 : -1);
            double x = me.getX() + Math.cos(a) * r, z = me.getZ() + Math.sin(a) * r;
            int y = level.getHeight(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int)
                            Math.floor(z));
            float yaw = (float) Math.toDegrees(a) + (i % 2 == 0 ? 0.0F : 180.0F);
            p.moveOrInterpolateTo(new net.minecraft.world.phys.Vec3(x, y, z), yaw, 0.0F);
            p.setYHeadRot(yaw);
            if ((tick + i * 7) % 20 == 0) p.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if ((tick + i * 13) % 60 == 0) {
                p.animateHurt(yaw);
                p.setHealth(Math.max(2.0F, p.getHealth() - 3.0F));
            }
            if ((tick + i) % 200 == 0) p.setHealth(p.getMaxHealth());
        }
    }

    /** The window menu (-Ddream.selftest.menu=true): a category, a function's settings, then Wardrobe and Studio. */
    private static void menu(Minecraft mc) {
        if (tick == 20) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null));
        if (tick == 100) shot(mc, "menu-window");
        if (tick == 120) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).opening(Modules.CROSSHAIR));
        if (tick == 200) shot(mc, "menu-window-open");
        if (tick == 220) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).showing(3));
        if (tick == 340) shot(mc, "menu-wardrobe");
        if (tick == 380) shot(mc, "menu-wardrobe2");
        if (tick == 400) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).showing(4));
        if (tick == 480) shot(mc, "menu-studio");
        if (tick == 520) shot(mc, "menu-studio2");
        if (tick == 525) { // two configs that differ in one switch
            Modules.CROSSHAIR.setEnabled(true);
            net.dreamvisual.core.Config.savePreset("selftest-a", "");
            Modules.CROSSHAIR.setEnabled(false);
            net.dreamvisual.core.Config.savePreset("selftest-b", "");
        }
        if (tick == 530) mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null).showing(6));
        if (tick == 600 && mc.screen instanceof net.dreamvisual.gui.dream.ClickGui gui) {
            boolean clicked = gui.devPageClick("cfg:selftest-a:load", 0.5);
            LOG.info(
                    "selftest: config Apply clicked={} crosshair on={} (want true)",
                    clicked,
                    Modules.CROSSHAIR.enabled());
        }
        if (tick == 620) shot(mc, "menu-configs");
        if (tick == 640 && mc.screen instanceof net.dreamvisual.gui.dream.ClickGui gui) {
            boolean clicked = gui.devPageClick("cfg:selftest-b", 0.15);
            LOG.info(
                    "selftest: config card clicked={} crosshair on={} (want false)",
                    clicked,
                    Modules.CROSSHAIR.enabled());
        }
        if (tick == 660) shot(mc, "menu-configs2");
        if (tick == 670) {
            net.dreamvisual.core.Config.deletePreset("selftest-a");
            net.dreamvisual.core.Config.deletePreset("selftest-b");
        }
        if (tick == 680) {
            mc.setScreen(null);
            LOG.info("selftest: menu done");
            mc.stop();
        }
    }

    /** Ambience sun rays and shader sky, and the Saturation looks (-Ddream.selftest.sky=true), one screenshot each. */
    private static void sky(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("gamerule doDaylightCycle false");
            c.sendCommand("weather clear");
            c.sendCommand("time set 23600");
            c.sendCommand("effect give @s resistance 1000 255 true");
            // facing the morning sun, low in the east, through the trees
            c.sendCommand("tp @s ~ ~ ~ -90 -12");
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
        }
        String[] steps = {"plain", "rays", "sky", "sky-rays", "noon", "grade-vivid", "grade-film", "grade-bw"};
        for (int i = 0; i < steps.length; i++) {
            if (tick == 40 + i * 120) {
                switch (steps[i]) {
                    case "rays" -> {
                        on("ambience");
                        for (var s : Modules.AMBIENCE.settings)
                            if (s instanceof net.dreamvisual.core.Setting.Bool b
                                    && !s.key.equals("sun_rays")
                                    && !s.key.equals("moon_rays")
                                    && !s.key.equals("shader_clouds")) b.set(false);
                        bool(Modules.AMBIENCE, "sun_rays", true);
                        num(Modules.AMBIENCE, "rays_strength", 90);
                    }
                    case "sky" -> {
                        bool(Modules.AMBIENCE, "sun_rays", false);
                        bool(Modules.AMBIENCE, "shader_sky", true);
                    }
                    case "sky-rays" -> bool(Modules.AMBIENCE, "sun_rays", true);
                    case "noon" -> {
                        c.sendCommand("time set 4500");
                        c.sendCommand("tp @s ~ ~ ~ -90 -35");
                    }
                    case "grade-vivid" -> {
                        on("color_grade");
                        mode(Modules.COLOR_GRADE, "look", "Сочный");
                    }
                    case "grade-film" -> mode(Modules.COLOR_GRADE, "look", "Кино");
                    case "grade-bw" -> mode(Modules.COLOR_GRADE, "look", "Ч/Б");
                    default -> {}
                }
            }
            if (tick == 130 + i * 120) shot(mc, "s-" + i + "-" + steps[i]);
        }
        if (tick == 40 + steps.length * 120) {
            mc.options.hideGui = false;
            c.sendCommand("gamerule doDaylightCycle true");
            LOG.info("selftest: sky done");
            mc.stop();
        }
    }

    /** Aura in a range of its looks, from the front in third person (-Ddream.selftest.aura=true). */
    private static void aura(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("time set day");
            c.sendCommand("fill ~-4 ~ ~-4 ~4 ~4 ~4 air");
            c.sendCommand("fill ~-4 ~-1 ~-4 ~4 ~-1 ~4 grass_block");
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            on("premium_aura");
        }
        String[] looks = {
            "Спираль", "Двойная спираль", "Нимб", "Орбиты", "Вихрь", "Пламя", "Снегопад", "Волны", "Радуга"
        };
        for (int i = 0; i < looks.length; i++) {
            if (tick == 30 + i * 30) mode(Modules.PREMIUM_AURA, "mode", looks[i]);
            if (tick == 55 + i * 30) shot(mc, "a-" + i);
        }
        int end = 30 + looks.length * 30;
        if (tick == end) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (tick == end + 20) shot(mc, "a-first-person");
        if (tick == end + 25) {
            LOG.info("selftest: aura done");
            mc.stop();
        }
    }

    /** CS Knives: hand size, knife size and the hands' FOV (-Ddream.selftest.knife=true), one screenshot each. */
    /** Custom Model in a world: each built-in model and a picture, standing and walking, seen from the front. */
    private static void avatar(Minecraft mc) {
        var c = mc.player.connection;
        String[] keys = {"builtin:astronaut", "builtin:bigguy", "builtin:robobear", "selftest-picture.png"};
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("time set day");
            c.sendCommand("tp @s ~ ~ ~ 0 15");
            try (var in = SelfTest.class.getResourceAsStream("/assets/dreamvisual/textures/xmas/tree.png")) {
                java.nio.file.Files.createDirectories(net.dreamvisual.cosmetic.Avatars.folder());
                java.nio.file.Files.write(
                        net.dreamvisual.cosmetic.Avatars.folder().resolve("selftest-picture.png"), in.readAllBytes());
            } catch (Exception e) {
                LOG.info("selftest: avatar picture {}", e.toString());
            }
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            Modules.CUSTOM_MODEL.setEnabled(true);
        }
        for (int i = 0; i < keys.length; i++) {
            int t0 = 40 + i * 90;
            if (tick == t0) Modules.CUSTOM_MODEL.file.set(keys[i]);
            if (tick == t0 + 30) shot(mc, "avatar-" + i + "-stand");
            if (tick == t0 + 40) mc.options.keyUp.setDown(true);
            if (tick == t0 + 60) shot(mc, "avatar-" + i + "-walk");
            if (tick == t0 + 62) mc.options.keyUp.setDown(false);
            if (tick == t0 + 64) c.sendCommand("tp @s ~ ~ ~-4 0 15");
        }
        if (tick == 40 + keys.length * 90) {
            LOG.info("selftest: avatar done");
            mc.stop();
        }
    }

    private static void knife(Minecraft mc) {
        var c = mc.player.connection;
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("time set day");
            c.sendCommand("tp @s ~ ~ ~ -90 10");
            c.sendCommand("item replace entity @s weapon.mainhand with diamond_sword");
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            on("arc_melee");
        }
        Object[][] steps = {
            {"k-default", 1.0, 1.0, 70.0},
            {"k-hand-big", 1.4, 1.0, 70.0},
            {"k-hand-small", 0.7, 1.0, 70.0},
            {"k-knife-big", 1.0, 1.7, 70.0},
            {"k-fov-50", 1.0, 1.0, 50.0},
            {"k-fov-100", 1.0, 1.0, 100.0},
        };
        for (int i = 0; i < steps.length; i++) {
            if (tick == 100 + i * 25) {
                num(Modules.KNIVES, "hand_scale", (Double) steps[i][1]);
                num(Modules.KNIVES, "skin_scale", (Double) steps[i][2]);
                num(Modules.KNIVES, "hand_fov", (Double) steps[i][3]);
            }
            if (tick == 112 + i * 25 || tick == 116 + i * 25 || tick == 120 + i * 25)
                shot(mc, steps[i][0] + "-" + (tick - 100 - i * 25));
        }
        if (tick == 100 + steps.length * 25) {
            num(Modules.KNIVES, "hand_scale", 1.0);
            num(Modules.KNIVES, "skin_scale", 1.0);
            num(Modules.KNIVES, "hand_fov", 70.0);
            LOG.info("selftest: knife done");
            mc.stop();
        }
    }

    /** The real-world Target ESP looks and combined hand modes (-Ddream.selftest.esp=true), one screenshot each. */
    private static void espAndHands(Minecraft mc) {
        var c = mc.player.connection;
        var zombie = dummy(mc);
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("difficulty easy");
            c.sendCommand("time set day");
            c.sendCommand("weather clear");
            c.sendCommand("tp @s ~ ~ ~ -90 15");
            c.sendCommand("fill ~-8 ~-1 ~-8 ~12 ~-1 ~8 grass_block");
            c.sendCommand("fill ~-8 ~ ~-8 ~12 ~6 ~8 air");
            c.sendCommand("item replace entity @s weapon.mainhand with diamond_sword");
            c.sendCommand("item replace entity @s weapon.offhand with totem_of_undying");
        }
        if (tick == 15)
            c.sendCommand(
                    "summon zombie ~4.5 ~ ~ {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],equipment:{head:{id:\"leather_helmet\"}}}");
        if (tick == 25) {
            for (Module m : Modules.ALL)
                if (m.enabled() && !(m instanceof net.dreamvisual.hud.HudModule)) m.setEnabled(false);
            on("target_marker");
        }
        String[] marks = {
            "Мечи",
            "Скитлс",
            "Мишура",
            "Гирлянды",
            "Ёлка",
            "Лазерные прицелы",
            "Мишень",
            "Полицейская лента",
            "Воздушные шары",
            "Свечи"
        };
        if (tick >= 25 && tick < 40 + marks.length * 16 && zombie != null && tick % 5 == 0)
            net.dreamvisual.hud.TargetHud.hit(zombie);
        for (int i = 0; i < marks.length; i++) {
            if (tick == 30 + i * 16) Modules.MARKER.style.set(marks[i]);
            if (tick == 44 + i * 16) shot(mc, "e-target-" + i);
        }
        int h = 40 + marks.length * 16;
        if (tick == h) {
            Modules.MARKER.setEnabled(false);
            on("hands_fx");
            bool(Modules.HANDS_FX, "sync", true);
            mode(Modules.HANDS_FX, "mode", "Шейдер");
            bool(Modules.HANDS_FX, "add_fire", true);
            bool(Modules.HANDS_FX, "add_glow", true);
        }
        if (tick == h + 10) shot(mc, "e-hands-shader-fire-glow");
        if (tick == h + 12) {
            mode(Modules.HANDS_FX, "mode", "Liquid Glass");
            bool(Modules.HANDS_FX, "add_glow", false);
        }
        if (tick == h + 22) shot(mc, "e-hands-glass-fire");
        if (tick == h + 24) { // each hand its own mix
            bool(Modules.HANDS_FX, "sync", false);
            mode(Modules.HANDS_FX, "mode", "Заливка");
            bool(Modules.HANDS_FX, "add_fire", true);
            mode(Modules.HANDS_FX, "l_mode", "Шейдер");
            bool(Modules.HANDS_FX, "l_add_glow", true);
        }
        if (tick == h + 34) shot(mc, "e-hands-split-mix");
        if (tick == h + 40) {
            LOG.info("selftest: esp and hands done");
            mc.stop();
        }
    }

    /**
     * The 1.12 features in a real game (-Ddream.selftest.features=true): hit colour on armour, hitbox presets, the
     * new Target ESP looks, body glow, hands, swing styles, trails and pearl particles, one screenshot each.
     */
    private static void features(Minecraft mc) {
        var c = mc.player.connection;
        var zombie = dummy(mc);
        if (tick == 5) {
            c.sendCommand("gamerule sendCommandFeedback false");
            c.sendCommand("difficulty easy");
            c.sendCommand("time set day");
            c.sendCommand("weather clear");
            c.sendCommand("tp @s ~ ~ ~ -90 15");
            c.sendCommand("fill ~-6 ~-1 ~-6 ~10 ~-1 ~6 grass_block");
            c.sendCommand("fill ~-6 ~ ~-6 ~10 ~5 ~6 air");
            c.sendCommand("item replace entity @s weapon.mainhand with diamond_sword");
            c.sendCommand("item replace entity @s weapon.offhand with totem_of_undying");
        }
        if (tick == 15)
            c.sendCommand("summon zombie ~4 ~ ~ {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],"
                    + "equipment:{head:{id:\"iron_helmet\"},chest:{id:\"iron_chestplate\"},"
                    + "legs:{id:\"iron_leggings\"},feet:{id:\"iron_boots\"}}}");
        if (tick == 30) {
            on("hit_color", "damage_numbers");
            for (var s : Modules.HIT_COLOR.settings)
                if (s.key.equals("color") && s instanceof net.dreamvisual.core.Setting.Colour col) {
                    col.setTheme(false);
                    col.set(0xFFFF2020);
                }
            LOG.info("selftest: zombie there: {}", zombie != null);
        }
        // Hit Color on armour (grey iron, so a red tint shows): hurt, then shots while it flashes
        // hurt it every half second for three seconds, so frames are drawn while it flashes even at a low frame rate
        if (tick >= 32 && tick <= 92 && (tick - 32) % 11 == 0) c.sendCommand("damage @e[type=zombie,limit=1] 1");
        if (tick == 39) shot(mc, "f-hitcolor-armor");
        if (tick == 94)
            LOG.info("selftest: armour drawn in the hit colour: {}", net.dreamvisual.fx.Extras.HitColor.armourTinted);
        if (tick == 95) on("hitboxes");
        // a quick run: only the hit colour, swing, trail and pearl
        if (tick == 96 && Boolean.getBoolean("dream.selftest.quick")) tick = 379;
        // hitbox presets
        String[] boxes = {"Кольца", "Рамка 2D", "Сканер", "Капсула", "Голограмма"};
        for (int i = 0; i < boxes.length; i++) {
            if (tick == 60 + i * 12) Modules.HITBOXES.preset.set(boxes[i]);
            if (tick == 68 + i * 12) shot(mc, "f-hitbox-" + i);
        }
        // Target ESP: the zombie is the target
        if (tick == 130) {
            Modules.HITBOXES.setEnabled(false);
            on("target_marker");
        }
        String[] marks = {"Молнии", "Мечи", "Скитлс", "Мишура", "Гирлянды", "Ёлка"};
        for (int i = 0; i < marks.length; i++) {
            if (tick >= 130 && tick < 140 + marks.length * 20 && zombie != null && tick % 5 == 0)
                net.dreamvisual.hud.TargetHud.hit(zombie);
            if (tick == 135 + i * 20) Modules.MARKER.style.set(marks[i]);
            if (tick == 152 + i * 20) shot(mc, "f-target-" + i);
        }
        // body glow, seen from the front
        if (tick == 260) {
            Modules.MARKER.setEnabled(false);
            on("body_glow");
            mode(Modules.BODY_GLOW, "mode", "Огонь");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }
        if (tick == 272) shot(mc, "f-bodyglow-fire");
        if (tick == 275) mode(Modules.BODY_GLOW, "mode", "Радужная волна");
        if (tick == 287) shot(mc, "f-bodyglow-rainbow");
        // hands, first person
        if (tick == 290) {
            Modules.BODY_GLOW.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            on("hands_fx");
        }
        String[] hands = {"Огонь", "Свечение", "Заливка", "Liquid Glass", "Шейдер"};
        for (int i = 0; i < hands.length; i++) {
            if (tick == 295 + i * 12) mode(Modules.HANDS_FX, "mode", hands[i]);
            if (tick == 304 + i * 12) shot(mc, "f-hands-" + i);
        }
        if (tick == 360) { // each hand its own: fire right, glow left
            bool(Modules.HANDS_FX, "sync", false);
            mode(Modules.HANDS_FX, "mode", "Огонь");
            mode(Modules.HANDS_FX, "l_mode", "Свечение");
        }
        if (tick == 370) shot(mc, "f-hands-split");
        // swing style, caught mid-swing
        if (tick == 380) {
            Modules.HANDS_FX.setEnabled(false);
            on("swing_animation");
            mode(Modules.SWING_ANIMATION, "mode", "Самурай");
        }
        if (tick == 380) {
            Modules.HITBOXES.setEnabled(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        if (tick == 384 || tick == 390) mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (tick == 386) shot(mc, "f-swing");
        if (tick == 391) shot(mc, "f-swing2");
        // trail particles while walking, from behind
        if (tick == 395) {
            Modules.SWING_ANIMATION.setEnabled(false);
            on("player_trail");
            Modules.TRAILS.style.set("Частицы · Сакура");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            c.sendCommand("tp @s ~ ~ ~ 180 20");
        }
        if (tick > 396 && tick < 430) mc.options.keyUp.setDown(true);
        if (tick == 428) shot(mc, "f-trail");
        if (tick == 430) mc.options.keyUp.setDown(false);
        // a pearl in the air
        if (tick == 435) {
            Modules.TRAILS.setEnabled(false);
            on("pearl_particles");
            mode(Modules.PEARL_PARTICLES, "whose", "Все");
            mode(Modules.PEARL_PARTICLES, "style", "Синее пламя");
            // first person, looking along +x: the pearls cross the view a few blocks ahead
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.player.setYRot(-90.0F);
            mc.player.setXRot(-10.0F);
        }
        if (tick == 440 || tick == 446)
            c.sendCommand("summon ender_pearl " + (mc.player.getX() + 6) + " " + (mc.player.getY() + 2.5) + " "
                    + (mc.player.getZ() - 4) + " {Motion:[0.0d,0.25d,0.55d]}");
        if (tick > 440 && tick < 470 && tick % 6 == 0)
            LOG.info(
                    "selftest: pearls in the air {}",
                    mc.level
                            .getEntitiesOfClass(
                                    net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl
                                            .class,
                                    mc.player.getBoundingBox().inflate(30))
                            .size());
        if (tick == 452) shot(mc, "f-pearl");
        if (tick == 470) {
            LOG.info("selftest: features done");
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
                if ((Boolean.getBoolean("dream.selftest.gloves")
                                || Boolean.getBoolean("dream.selftest.viewmodel")
                                || Boolean.getBoolean("dream.selftest.killmsg"))
                        && mc.player != null
                        && mc.screen == null) {
                    phase = 44;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.avatar") && mc.player != null && mc.screen == null) {
                    phase = 50;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.replay") && mc.player != null && mc.screen == null) {
                    phase = 49;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.perf") && mc.player != null && mc.screen == null) {
                    phase = 48;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.menu") && mc.player != null && mc.screen == null) {
                    phase = 47;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.sky") && mc.player != null && mc.screen == null) {
                    phase = 46;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.visual") && mc.player != null && mc.screen == null) {
                    phase = 45;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.aura") && mc.player != null && mc.screen == null) {
                    phase = 43;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.knife") && mc.player != null && mc.screen == null) {
                    phase = 42;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.esp") && mc.player != null && mc.screen == null) {
                    phase = 41;
                    tick = 0;
                    return;
                }
                if (Boolean.getBoolean("dream.selftest.features") && mc.player != null && mc.screen == null) {
                    phase = 40;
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
            case 40 -> features(mc);
            case 41 -> espAndHands(mc);
            case 42 -> knife(mc);
            case 43 -> aura(mc);
            case 44 -> gloves(mc);
            case 45 -> visual(mc);
            case 46 -> sky(mc);
            case 47 -> menu(mc);
            case 48 -> perf(mc);
            case 49 -> replay(mc);
            case 50 -> avatar(mc);
            default -> {}
        }
    }
}
