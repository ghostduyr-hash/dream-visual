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
package net.dreamvisual.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.dreamvisual.core.CloudStats;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Setting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The game so far: how long you have played on this server, the players you finished, your deaths, K/D, the best
 * streak and the totems. Counted from joining a server; a short drop and rejoin to the same server keeps the count.
 */
public final class Session extends HudModule {
    /** What one game added up to; the cloud keeps the sum of these for Premium. */
    public record Totals(long seconds, int kills, int deaths, int best, int ownPops, int brokenPops) {}

    private static long startedAt = System.currentTimeMillis();
    private static int kills, deaths, streak, best, ownPops, brokenPops;
    private static final Map<Integer, Long> HITS = new HashMap<>();
    private static boolean wasDead;
    private static String server = "";
    private static long leftAt;

    final Setting.Bool time = this.add(new Setting.Bool("time", "Время в игре", true));
    final Setting.Bool fights = this.add(new Setting.Bool("fights", "Убийства и смерти", true));
    final Setting.Bool ratio = this.add(new Setting.Bool("kd", "K/D", true));
    final Setting.Bool streaks = this.add(new Setting.Bool("streak", "Серия убийств", true));
    final Setting.Bool totems = this.add(new Setting.Bool("totems", "Тотемы", true));
    // all-time totals lived in the Arcanic cloud: hidden and off in Dream Visual
    final Setting.Bool allTime = (Setting.Bool)
            this.add(new Setting.Bool("all_time", "За всё время", false)).showIf(() -> false);
    final Setting.Action reset = this.add(new Setting.Action("reset", "Счёт", "Сбросить", Session::restart));

    public Session() {
        super(
                "session",
                "Сессия",
                "Время в игре, убийства, смерти, K/D, серия и тотемы за эту игру",
                false,
                0.008,
                0.62);
    }

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> joined(mc));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            leftAt = System.currentTimeMillis();
            CloudStats.push(totals(), true);
        });
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && target instanceof Player) {
                HITS.put(target.getId(), System.currentTimeMillis());
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Session::tick);
    }

    private static String serverOf(Minecraft mc) {
        ServerData d = mc.getCurrentServer();
        return d == null || d.ip == null ? "local" : d.ip.toLowerCase(Locale.ROOT);
    }

    /** A new server, or the same one after more than five minutes away, starts a new count. */
    private static void joined(Minecraft mc) {
        String here = serverOf(mc);
        long now = System.currentTimeMillis();
        if (!here.equals(server) || leftAt == 0L || now - leftAt > 300_000L) {
            server = here;
            restart();
        }
        leftAt = 0L;
    }

    static void restart() {
        CloudStats.push(totals(), true); // the old count is sent before it is cleared
        CloudStats.restarted();
        startedAt = System.currentTimeMillis();
        kills = deaths = streak = best = ownPops = brokenPops = 0;
        HITS.clear();
    }

    /** What this game added up to so far. */
    public static Totals totals() {
        return new Totals((System.currentTimeMillis() - startedAt) / 1000L, kills, deaths, best, ownPops, brokenPops);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            HITS.clear();
            return;
        }
        boolean dead = me.isDeadOrDying();
        if (dead && !wasDead) {
            deaths++;
            streak = 0;
        }
        wasDead = dead;
        CloudStats.push(totals(), false);
        long now = System.currentTimeMillis();
        HITS.entrySet().removeIf(en -> {
            if (now - en.getValue() > 4000L) return true;
            Entity e = mc.level.getEntity(en.getKey());
            if (!(e instanceof LivingEntity l)) return true;
            if (!l.isDeadOrDying()) return false;
            kills++;
            streak++;
            net.dreamvisual.core.Modules.KILL_BANNER.kill(streak, l.getName().getString());
            best = Math.max(best, streak);
            return true;
        });
    }

    /** A totem went: ours, or one of a player we hit in the last five seconds. */
    public static void totem(LivingEntity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player) {
            ownPops++;
            return;
        }
        Long at = HITS.get(e.getId());
        if (at != null && System.currentTimeMillis() - at < 5000L) brokenPops++;
    }

    private static String duration(long seconds) {
        long h = seconds / 3600, m = seconds / 60 % 60, s = seconds % 60;
        return h > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    private static Item row(String key, ItemStack icon, String name, String value) {
        return new Item("session/" + key, icon, null, Lang.tr(name), value, TIMER_NONE, 0.0F, -1.0F, false, null);
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics g, boolean editing) {
        List<Item> list = new ArrayList<>();
        if (this.time.on())
            list.add(row(
                    "time",
                    new ItemStack(Items.CLOCK),
                    "Время",
                    duration((System.currentTimeMillis() - startedAt) / 1000L)));
        if (this.fights.on()) {
            list.add(row("kills", new ItemStack(Items.IRON_SWORD), "Убийства", String.valueOf(kills)));
            list.add(row("deaths", new ItemStack(Items.SKELETON_SKULL), "Смерти", String.valueOf(deaths)));
        }
        if (this.ratio.on())
            list.add(row(
                    "kd",
                    new ItemStack(Items.TARGET),
                    "K/D",
                    String.format(Locale.ROOT, "%.2f", deaths == 0 ? (double) kills : (double) kills / deaths)));
        if (this.streaks.on())
            list.add(row(
                    "streak",
                    new ItemStack(Items.BLAZE_POWDER),
                    "Серия",
                    streak + " · " + Lang.tr("лучшая") + " " + best));
        if (this.totems.on()) {
            list.add(row("own", new ItemStack(Items.TOTEM_OF_UNDYING), "Свои тотемы", String.valueOf(ownPops)));
            list.add(row("broken", new ItemStack(Items.SHIELD), "Сбито тотемов", String.valueOf(brokenPops)));
        }
        CloudStats.All all = null;
        if (all != null && !list.isEmpty()) {
            String now = Lang.tr("Эта игра"), ever = Lang.tr("За всё время · Premium");
            List<Item> grouped = new ArrayList<>();
            for (Item it : list)
                grouped.add(new Item(
                        it.key(), it.item(), null, it.name(), it.badge(), TIMER_NONE, 0.0F, -1.0F, false, now));
            grouped.add(new Item(
                    "all/time",
                    new ItemStack(Items.CLOCK),
                    null,
                    Lang.tr("Время"),
                    duration(all.seconds()),
                    TIMER_NONE,
                    0.0F,
                    -1.0F,
                    false,
                    ever));
            grouped.add(new Item(
                    "all/kills",
                    new ItemStack(Items.NETHERITE_SWORD),
                    null,
                    Lang.tr("Убийства"),
                    String.valueOf(all.kills()),
                    TIMER_NONE,
                    0.0F,
                    -1.0F,
                    false,
                    ever));
            grouped.add(new Item(
                    "all/kd",
                    new ItemStack(Items.TARGET),
                    null,
                    "K/D",
                    String.format(
                            Locale.ROOT,
                            "%.2f",
                            all.deaths() == 0 ? (double) all.kills() : (double) all.kills() / all.deaths()),
                    TIMER_NONE,
                    0.0F,
                    -1.0F,
                    false,
                    ever));
            grouped.add(new Item(
                    "all/best",
                    new ItemStack(Items.BLAZE_POWDER),
                    null,
                    Lang.tr("Лучшая серия"),
                    String.valueOf(all.best()),
                    TIMER_NONE,
                    0.0F,
                    -1.0F,
                    false,
                    ever));
            grouped.add(new Item(
                    "all/games",
                    new ItemStack(Items.MAP),
                    null,
                    Lang.tr("Игр"),
                    String.valueOf(all.games()),
                    TIMER_NONE,
                    0.0F,
                    -1.0F,
                    false,
                    ever));
            list = grouped;
        }
        this.list(g, "chart-line", Lang.tr("Сессия"), list, 112.0F);
    }
}
