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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Social;
import net.dreamvisual.hud.Notify;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * Players nearby: a note the moment a player comes into view (the nick, how far, and whether it is a friend), and,
 * if asked, when they leave. Quiet for the first seconds in a world, so joining a busy spawn is not a wall of notes.
 */
public final class PlayerAlert extends Module {
    private final Setting.Bool left = this.add(new Setting.Bool("left", "Сообщать об уходе", false));
    private final Setting.Bool chat = this.add(new Setting.Bool("chat", "Писать в чат", false));
    private final Setting.Bool sound = this.add(new Setting.Bool("sound", "Звук", true));

    private final Map<UUID, String> seen = new HashMap<>();
    private Object world;
    private int quiet;

    public PlayerAlert() {
        super(
                "player_alert",
                "Игроки рядом",
                "Сообщает, когда рядом появляется игрок: ник, расстояние и друг ли это",
                Category.UTILITY,
                false);
    }

    @Override
    protected void onDisable() {
        this.seen.clear();
        this.world = null;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            this.seen.clear();
            this.world = null;
            return;
        }
        if (this.world != mc.level) { // a new world or server: learn who is here first
            this.world = mc.level;
            this.seen.clear();
            this.quiet = 60;
        }
        if (this.quiet > 0) this.quiet--;
        Set<UUID> here = new HashSet<>();
        for (Player p : mc.level.players()) {
            String name = p.getName().getString();
            if (p == mc.player || !name.matches("[A-Za-z0-9_]{3,16}")) continue; // server-made figures have other names
            here.add(p.getUUID());
            if (this.seen.put(p.getUUID(), name) == null && this.quiet == 0) {
                boolean friend = Social.friendOf(p) != null;
                int far = (int) p.distanceTo(mc.player);
                this.say(
                        (friend ? Lang.tr("Друг рядом") : Lang.tr("Игрок рядом")) + ": " + name + " · " + far + " "
                                + Lang.tr("м"),
                        friend);
                if (this.sound.on())
                    mc.getSoundManager()
                            .play(SimpleSoundInstance.forUI(
                                    SoundEvents.EXPERIENCE_ORB_PICKUP, friend ? 1.4F : 0.8F, 0.5F));
            }
        }
        var it = this.seen.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (here.contains(e.getKey())) continue;
            it.remove();
            if (this.left.on() && this.quiet == 0) this.say(Lang.tr("Игрок ушёл") + ": " + e.getValue(), true);
        }
    }

    private void say(String line, boolean good) {
        if (this.chat.on()) {
            Minecraft.getInstance()
                    .gui
                    .getChat()
                    .addMessage(Component.literal("[Dream Visual] ")
                            .withStyle(ChatFormatting.DARK_PURPLE)
                            .append(Component.literal(line)
                                    .withStyle(good ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        } else Notify.text(line, good);
    }
}
