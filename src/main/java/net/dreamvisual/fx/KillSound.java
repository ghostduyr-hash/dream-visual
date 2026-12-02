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
import java.util.List;
import java.util.Map;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class KillSound extends Module {
    public static final List<Sound> ALL = List.of(
            new Sound("what_a_kill", "What a kill!"),
            new Sound("excellent", "Excellent elimination!"),
            new Sound("godlike", "Godlike"));
    /** The player's own files, in turn: one after another, kill by kill. */
    public static final String OWN_TURN = "Свои: по очереди";
    /** The player's own files as a kill streak: the 1st file for the 1st kill in a row, the 2nd for the 2nd... */
    public static final String OWN_STREAK = "Свои: серия убийств";

    public final Setting.Mode sound;
    public final Setting.Action folder;
    private final OwnSounds own = new OwnSounds("kill");
    private int turn, streak;
    private boolean wasDead;
    private int refreshIn;
    public final Setting.Num volume;
    public final Setting.Bool players;
    private final Map<Integer, Long> hit;
    private final Map<String, SoundEvent> events;
    private long playedAt;

    public KillSound() {
        super(
                "killsound",
                "Killsound",
                "Фраза диктора, когда твоя цель умирает — моб или игрок. Слышишь только ты.",
                Category.COMBAT,
                false);
        String[] names = new String[ALL.size() + 2];
        for (int i = 0; i < ALL.size(); i++) names[i] = ALL.get(i).name();
        names[ALL.size()] = OWN_TURN;
        names[ALL.size() + 1] = OWN_STREAK;
        this.sound = this.add(new Setting.Mode("sound", "Звук", ALL.get(0).name(), names));
        // mp3, ogg or wav files of the player's own, from a folder: sorted by name, a leading number sets the order
        this.folder = this.add(new Setting.Action(
                "folder",
                "Свои звуки",
                () -> net.dreamvisual.core.Lang.tr("Папка") + " ("
                        + this.own.list().size() + ")",
                () -> net.minecraft.util.Util.getPlatform().openPath(this.own.folder())));
        this.volume = this.add(new Setting.Num("volume", "Громкость", 100.0, 0.0, 100.0, 5.0, "%"));
        this.players = this.add(new Setting.Bool("players", "Только игроки", false));
        this.hit = new HashMap<>();
        this.events = new HashMap<>();
    }

    public Sound current() {
        for (Sound s : ALL) {
            if (this.sound.is(s.name())) {
                return s;
            }
        }

        return (Sound) ALL.get(0);
    }

    public void onAttack(Entity target) {
        if (target instanceof LivingEntity) {
            this.hit.put(target.getId(), System.currentTimeMillis());
        }
    }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (--this.refreshIn <= 0) {
            this.refreshIn = 40;
            this.own.refresh();
        }
        // a streak ends when you die or leave the world
        boolean dead = mc.player == null || mc.player.isDeadOrDying();
        if (dead && !this.wasDead) this.streak = 0;
        this.wasDead = dead;
        if (level == null) {
            this.hit.clear();
            this.streak = 0;
        } else {
            long now = System.currentTimeMillis();
            this.hit.entrySet().removeIf((en) -> {
                if (now - en.getValue() > 3000L) {
                    return true;
                } else {
                    Entity e = level.getEntity(en.getKey());
                    if (e instanceof LivingEntity) {
                        LivingEntity l = (LivingEntity) e;
                        if (l.isAlive() && l.getHealth() > 0.0F) {
                            return false;
                        } else {
                            if (!this.players.on() || l instanceof Player) {
                                this.killed();
                            }

                            return true;
                        }
                    } else {
                        return true;
                    }
                }
            });
        }
    }

    private void killed() {
        this.streak++;
        if (this.sound.is(OWN_TURN) || this.sound.is(OWN_STREAK)) {
            List<OwnSounds.Decoded> list = this.own.list();
            if (list.isEmpty()) {
                this.play(ALL.get(0));
                return;
            }
            int i = this.sound.is(OWN_STREAK)
                    ? Math.min(this.streak, list.size()) - 1
                    : Math.floorMod(this.turn++, list.size());
            long now = System.currentTimeMillis();
            if (now - this.playedAt < 250L || this.volume.get() <= 0.0) return;
            this.playedAt = now;
            OwnSounds.play(list.get(i), this.volume.f() / 100.0F);
            return;
        }
        this.play(this.current());
    }

    /** Plays the chosen sound once (the preview in the menu); with own files, the first of them. */
    public void preview() {
        if (this.sound.is(OWN_TURN) || this.sound.is(OWN_STREAK)) {
            this.own.refresh();
            List<OwnSounds.Decoded> list = this.own.list();
            if (!list.isEmpty()) OwnSounds.play(list.get(0), this.volume.f() / 100.0F);
            return;
        }
        this.play(this.current());
    }

    public void play(Sound s) {
        long now = System.currentTimeMillis();
        if (now - this.playedAt >= 250L && !(this.volume.get() <= 0.0)) {
            this.playedAt = now;
            SoundEvent ev = (SoundEvent) this.events.computeIfAbsent(
                    s.id(),
                    (id) -> SoundEvent.createVariableRangeEvent(
                            Identifier.fromNamespaceAndPath("dreamvisual", "kill." + id)));

            try {
                Minecraft.getInstance()
                        .getSoundManager()
                        .play(SimpleSoundInstance.forUI(ev, 1.0F, this.volume.f() / 100.0F));
            } catch (RuntimeException ignored) {
            }
        }
    }

    public static record Sound(String id, String name) {}
}
