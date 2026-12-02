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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Writes the player's own message to chat when a player they hit dies. {name} becomes the one who died; several messages
 * split by | are taken in turn or at random; one starting with / is sent as a command (/msg {name} ... for example).
 */
public final class KillMessage extends Module {
    public static final String TURN = "По очереди";
    public static final String RANDOM = "Случайно";

    public final Setting.Text text = this.add(
            new Setting.Text("text", "Сообщение", "gg {name}", "{name} — ник убитого, несколько через |", 240));
    public final Setting.Mode order = this.add(new Setting.Mode("order", "Если их несколько", TURN, TURN, RANDOM));
    public final Setting.Num delay = this.add(new Setting.Num("delay", "Задержка", 0.0, 0.0, 3.0, 0.1, " с"));

    /** Players hit lately: entity id to when. */
    private final Map<Integer, Long> hit = new HashMap<>();
    /** Messages waiting for their delay: when to send, what. */
    private final List<Object[]> queue = new ArrayList<>();

    private int next;
    private long sentAt;

    public KillMessage() {
        super(
                "kill_message",
                "Kill Message",
                "Когда убиваешь игрока, пишет в чат твоё сообщение. {name} заменяется ником убитого.",
                Category.COMBAT,
                false);
    }

    public void onAttack(Entity target) {
        if (target instanceof Player && target != Minecraft.getInstance().player) {
            this.hit.put(target.getId(), System.currentTimeMillis());
        }
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            this.hit.clear();
            this.queue.clear();
            return;
        }
        long now = System.currentTimeMillis();
        this.hit.entrySet().removeIf(en -> {
            if (now - en.getValue() > 3000L) return true;
            Entity e = level.getEntity(en.getKey());
            if (!(e instanceof Player p)) return true;
            if (p.isAlive() && p.getHealth() > 0.0F) return false;
            this.killed(p.getGameProfile().name(), now);
            return true;
        });
        this.queue.removeIf(q -> {
            if (now < (long) q[0]) return false;
            this.send(me, (String) q[1]);
            return true;
        });
    }

    private void killed(String name, long now) {
        // two kills at once (or a server that reports one death twice): one message
        if (now - this.sentAt < 1000L) return;
        this.sentAt = now;
        List<String> all = new ArrayList<>();
        for (String s : this.text.get().split("\\|")) if (!s.isBlank()) all.add(s.trim());
        if (all.isEmpty()) return;
        String msg;
        if (this.order.is(RANDOM)) msg = all.get(ThreadLocalRandom.current().nextInt(all.size()));
        else msg = all.get(Math.floorMod(this.next++, all.size()));
        msg = msg.replace("{name}", name);
        this.queue.add(new Object[] {now + Math.round(this.delay.get() * 1000.0), msg});
    }

    /** Development only (the self-test): as if the player with this nick had just died by your hand. */
    public void devKilled(String name) {
        this.killed(name, System.currentTimeMillis());
    }

    private void send(LocalPlayer me, String msg) {
        if (msg.length() > 256) msg = msg.substring(0, 256);
        if (msg.startsWith("/")) me.connection.sendCommand(msg.substring(1));
        else me.connection.sendChat(msg);
    }
}
