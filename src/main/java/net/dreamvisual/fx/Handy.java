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

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.hud.Notify;
import net.dreamvisual.render.Px;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Five small helpers, each its own function: what killed you, totem counts, server lag, a tool about to break, a full bag. */
public final class Handy {
    private Handy() {}

    private static void pill(GuiGraphics g, String text, int cx, int y, int colour) {
        int w = Px.textWidth(text, Px.Weight.SEMIBOLD, 12) + 26;
        Px.round(g, cx - w / 2, y, w, 26, 13, 0xD9121218);
        Px.outline(g, cx - w / 2, y, w, 26, 13, (colour & 0x00FFFFFF) | 0xAA000000);
        Px.textCenter(g, text, cx, y + 7, Px.Weight.SEMIBOLD, 12, colour);
    }

    // ------------------------------------------------------------------ what killed you

    /** On death: a line in chat with who and what hurt you in the last seconds. */
    public static final class DeathRecap extends Module {
        private record Hit(String who, long at) {}

        private final ArrayDeque<Hit> hits = new ArrayDeque<>();
        private boolean wasDead;

        public DeathRecap() {
            super(
                    "death_recap",
                    "Разбор смерти",
                    "После смерти пишет в чат, кто и чем наносил тебе урон в последние секунды",
                    Category.COMBAT,
                    false);
        }

        /** From the damage event, when the one hurt is you. */
        public void hurt(String kind, String attacker) {
            if (!this.enabled()) return;
            this.hits.addLast(new Hit(attacker != null ? attacker : name(kind), System.currentTimeMillis()));
            while (this.hits.size() > 40) this.hits.pollFirst();
        }

        private static String name(String kind) {
            return switch (kind == null ? "" : kind) {
                case "fall" -> "падение";
                case "lava" -> "лава";
                case "in_fire", "on_fire", "campfire", "hot_floor" -> "огонь";
                case "drown" -> "вода";
                case "explosion", "player_explosion" -> "взрыв";
                case "magic", "indirect_magic" -> "зелье";
                case "wither" -> "иссушение";
                case "starve" -> "голод";
                case "out_of_world" -> "бездна";
                case "cactus", "sweet_berry_bush" -> "колючки";
                case "in_wall", "cramming" -> "удушье";
                case "fly_into_wall" -> "удар о стену";
                case "lightning_bolt" -> "молния";
                case "freeze" -> "холод";
                default -> kind == null || kind.isEmpty() ? "неизвестно" : kind;
            };
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer me = mc.player;
            if (me == null) return;
            boolean dead = me.isDeadOrDying();
            if (dead && !this.wasDead) {
                long now = System.currentTimeMillis();
                Map<String, Integer> count = new LinkedHashMap<>();
                String last = null;
                for (Hit h : this.hits) {
                    if (now - h.at() > 12_000L) continue;
                    count.merge(h.who(), 1, Integer::sum);
                    last = h.who();
                }
                if (last != null) {
                    StringBuilder all = new StringBuilder();
                    for (var e : count.entrySet())
                        all.append(all.length() > 0 ? ", " : "")
                                .append(e.getKey())
                                .append(" ×")
                                .append(e.getValue());
                    mc.gui
                            .getChat()
                            .addMessage(Component.literal("[Разбор смерти] ")
                                    .withStyle(ChatFormatting.DARK_PURPLE)
                                    .append(Component.literal("добил: " + last).withStyle(ChatFormatting.RED))
                                    .append(Component.literal(" · урон за 12 с: " + all)
                                            .withStyle(ChatFormatting.GRAY)));
                }
                this.hits.clear();
            }
            this.wasDead = dead;
        }
    }

    // ------------------------------------------------------------------ totems popped, over the heads

    /** How many totems each player has burnt in this fight, over their head. */
    public static final class TotemPops extends Module {
        private record Pops(int n, long at) {}

        private final Map<UUID, Pops> pops = new HashMap<>();

        public TotemPops() {
            super(
                    "totem_pops",
                    "Счётчик тотемов",
                    "Над игроком видно, сколько тотемов он уже потратил в этом бою",
                    Category.COMBAT,
                    false);
        }

        public void popped(LivingEntity e) {
            if (!this.enabled() || !(e instanceof Player)) return;
            Pops was = this.pops.get(e.getUUID());
            this.pops.put(e.getUUID(), new Pops((was == null ? 0 : was.n()) + 1, System.currentTimeMillis()));
        }

        public void hud(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.options.hideGui || this.pops.isEmpty()) return;
            long now = System.currentTimeMillis();
            this.pops.values().removeIf(p -> now - p.at() > 90_000L); // the fight is over
            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            for (Player p : mc.level.players()) {
                Pops n = this.pops.get(p.getUUID());
                if (n == null || p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                if (p.isDeadOrDying()) {
                    this.pops.remove(p.getUUID());
                    continue;
                }
                Vec3 at = p.getPosition(pt).add(0.0, p.getBbHeight() + 1.1, 0.0);
                double[] s = Projection.toScreen(at, Px.width(), Px.height());
                if (s != null) pill(g, Lang.tr("тотемов") + ": " + n.n(), (int) s[0], (int) s[1] - 13, 0xFFFFD166);
            }
        }
    }

    // ------------------------------------------------------------------ the server went quiet

    /** Says when the server stops answering: it is the server lagging, not your game. */
    public static final class LagAlert extends Module {
        private volatile long heard = System.currentTimeMillis();

        public LagAlert() {
            super(
                    "lag_alert",
                    "Лаг-детектор",
                    "Показывает, когда сервер перестал отвечать и сколько секунд он молчит",
                    Category.UTILITY,
                    false);
        }

        /** From the server's time packet: it comes once a second while the server is alive. */
        public void heard() {
            this.heard = System.currentTimeMillis();
        }

        public void hud(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.hasSingleplayerServer() || mc.options.hideGui) {
                this.heard = System.currentTimeMillis();
                return;
            }
            long quiet = System.currentTimeMillis() - this.heard;
            if (quiet < 2500L) return;
            pill(
                    g,
                    Lang.tr("Сервер не отвечает") + " · " + String.format(java.util.Locale.ROOT, "%.1f", quiet / 1000.0)
                            + " " + Lang.tr("с"),
                    Px.width() / 2,
                    120,
                    0xFFFF5A5A);
        }
    }

    // ------------------------------------------------------------------ the tool is about to break

    /** A warning while the tool or weapon in your hand is nearly broken. */
    public static final class ToolGuard extends Module {
        private final Setting.Num limit = this.add(new Setting.Num("limit", "Предупреждать от", 8, 2, 30, 1, "%"));
        private ItemStack warned = ItemStack.EMPTY;

        public ToolGuard() {
            super(
                    "tool_guard",
                    "Износ инструмента",
                    "Предупреждает, когда инструмент или оружие в руке почти сломано",
                    Category.UTILITY,
                    false);
        }

        public void hud(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            ItemStack it = mc.player.getMainHandItem();
            if (it.isEmpty() || !it.isDamageableItem()) return;
            int left = it.getMaxDamage() - it.getDamageValue();
            if (left * 100 > it.getMaxDamage() * this.limit.get()) return;
            if (!ItemStack.isSameItem(this.warned, it)) { // once for each tool that gets this low
                this.warned = it.copy();
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_BREAK.value(), 1.2F, 0.5F));
            }
            boolean blink = System.currentTimeMillis() / 400 % 2 == 0;
            pill(
                    g,
                    it.getHoverName().getString() + ": " + Lang.tr("осталось") + " " + left,
                    Px.width() / 2,
                    Px.height() - 250,
                    blink ? 0xFFFF5A5A : 0xFFFFB347);
        }
    }

    // ------------------------------------------------------------------ the bag is full

    /** A note when the inventory runs out of free slots. */
    public static final class InventoryAlert extends Module {
        private final Setting.Num slots = this.add(new Setting.Num("slots", "Когда осталось слотов", 0, 0, 5, 1, ""));
        private boolean told;

        public InventoryAlert() {
            super(
                    "inventory_alert",
                    "Инвентарь полон",
                    "Сообщает, когда в инвентаре кончаются свободные слоты",
                    Category.UTILITY,
                    false);
        }

        @Override
        public void tick() {
            LocalPlayer me = Minecraft.getInstance().player;
            if (me == null || me.tickCount % 10 != 0) return;
            int free = 0;
            for (ItemStack s : me.getInventory().getNonEquipmentItems()) if (s.isEmpty()) free++;
            boolean low = free <= this.slots.get();
            if (low && !this.told)
                Notify.text(free == 0 ? Lang.tr("Инвентарь полон") : Lang.tr("Свободных слотов") + ": " + free, false);
            this.told = low;
        }
    }
}
