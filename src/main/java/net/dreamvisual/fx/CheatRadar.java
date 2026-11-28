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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.render.Px;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/**
 * Cheat radar: watches how the other players fight and marks the ones who look like they cheat. The server tells the
 * client who hit whom (the damage event names the attacker), so every hit of another player is checked: from too far
 * (reach), through blocks (wall hits), at someone they were not looking at (kill aura), after a sudden snap of the head
 * onto the target (aim), and clicking too fast for too long (CPS). Each finding adds to a score that fades with time.
 * It only guesses from what the client sees: lag makes honest players look odd now and then, so one hit means nothing.
 */
public final class CheatRadar extends Module {
    private static final double SUSPECT = 4.0;
    private static final double CHEATER = 8.0;

    private final Setting.Bool tags = this.add(new Setting.Bool("tags", "Метки над игроками", true));
    private final Setting.Bool chat = this.add(new Setting.Bool("chat", "Сообщать в чат", true));
    private final Setting.Bool reachCheck = this.add(new Setting.Bool("reach", "Проверять дальность", true));
    private final Setting.Bool wallCheck = this.add(new Setting.Bool("walls", "Проверять удары сквозь стены", true));
    private final Setting.Bool auraCheck = this.add(new Setting.Bool("aura", "Проверять киллауру и аим", true));
    private final Setting.Bool cpsCheck = this.add(new Setting.Bool("cps", "Проверять CPS", true));

    private final Map<UUID, Track> tracks = new HashMap<>();

    private static final class Track {
        String name = "";
        double score;
        String why = "";
        float yaw, pitch;
        boolean seen, swinging;
        final float[] turns = new float[4]; // how far the head turned in each of the last ticks
        final ArrayDeque<Long> swings = new ArrayDeque<>();
        int fastSeconds;
        long secondAt;
        int level; // 0 clean, 1 suspect, 2 cheater: what has been told in chat already
    }

    public CheatRadar() {
        super(
                "cheat_radar",
                "Чит-радар",
                "Показывает, кто похож на софтера: дальность ударов, удары сквозь стены, киллаура, аим и CPS",
                Category.COMBAT,
                false);
    }

    @Override
    protected void onDisable() {
        this.tracks.clear();
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            this.tracks.clear();
            return;
        }
        long now = System.currentTimeMillis();
        java.util.Set<UUID> here = new java.util.HashSet<>();
        for (Player p : level.players()) {
            if (p == mc.player) continue;
            here.add(p.getUUID());
            Track t = this.tracks.computeIfAbsent(p.getUUID(), id -> new Track());
            t.name = p.getName().getString();
            float yaw = p.getYHeadRot(), pitch = p.getXRot();
            float turn = t.seen ? Math.abs(wrap(yaw - t.yaw)) + Math.abs(pitch - t.pitch) : 0.0F;
            System.arraycopy(t.turns, 0, t.turns, 1, t.turns.length - 1);
            t.turns[0] = turn;
            t.yaw = yaw;
            t.pitch = pitch;
            t.seen = true;
            // a swing starts: count it for the clicks per second
            if (p.swinging && !t.swinging) t.swings.addLast(now);
            t.swinging = p.swinging;
            while (!t.swings.isEmpty() && now - t.swings.peekFirst() > 1000L) t.swings.pollFirst();
            if (now - t.secondAt >= 1000L) {
                t.secondAt = now;
                t.fastSeconds = t.swings.size() > 16 ? t.fastSeconds + 1 : 0;
                if (this.cpsCheck.on() && t.fastSeconds >= 3) {
                    t.fastSeconds = 0;
                    this.flag(t, 2.0, "CPS " + t.swings.size());
                }
                t.score = Math.max(0.0, t.score - 0.1); // a point fades in ten seconds
                this.announce(t);
            }
        }
        this.tracks.keySet().retainAll(here);
    }

    /** From the damage event: someone was hurt, and the server named who did it. */
    public void damaged(int targetId, int causeId, int directId, boolean melee) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!this.enabled() || level == null || !melee || causeId < 0 || causeId != directId) return;
        Entity a = level.getEntity(causeId), b = level.getEntity(targetId);
        if (!(a instanceof Player attacker) || attacker == mc.player || !(b instanceof LivingEntity target)) return;
        Track t = this.tracks.computeIfAbsent(attacker.getUUID(), id -> new Track());
        t.name = attacker.getName().getString();
        Vec3 eye = attacker.getEyePosition();
        AABB box = target.getBoundingBox();
        double reach = Math.sqrt(box.distanceToSqr(eye));
        double allowed = attacker.entityInteractionRange();

        if (this.reachCheck.on()) {
            // what the client sees lags behind the server, so only clearly too far counts
            if (reach > allowed + 1.0) this.flag(t, 3.0, String.format(Locale.ROOT, "reach %.1f", reach));
            else if (reach > allowed + 0.45) this.flag(t, 1.0, String.format(Locale.ROOT, "reach %.1f", reach));
        }
        if (this.wallCheck.on() && reach > 1.2 && !seen(level, attacker, eye, box)) this.flag(t, 2.5, "сквозь стену");
        if (this.auraCheck.on() && reach > 1.2) {
            Vec3 look = Vec3.directionFromRotation(attacker.getXRot(), attacker.getYHeadRot());
            Vec3 to = box.getCenter().subtract(eye).normalize();
            double angle = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, look.dot(to)))));
            if (angle > 70.0) this.flag(t, 2.0, String.format(Locale.ROOT, "килаура %.0f°", angle));
            else {
                float snap = Math.max(Math.max(t.turns[0], t.turns[1]), t.turns[2]);
                if (snap > 55.0F && angle < 6.0)
                    this.flag(t, 1.0, String.format(Locale.ROOT, "аим-доворот %.0f°", snap));
            }
        }
        this.announce(t);
    }

    /** Can the attacker's eye see any part of the target? Its middle, top and the middles of its four sides. */
    private static boolean seen(ClientLevel level, Entity attacker, Vec3 eye, AABB box) {
        Vec3 c = box.getCenter();
        Vec3[] points = {
            c,
            new Vec3(c.x, box.maxY - 0.1, c.z),
            new Vec3(box.minX + 0.05, c.y, c.z),
            new Vec3(box.maxX - 0.05, c.y, c.z),
            new Vec3(c.x, c.y, box.minZ + 0.05),
            new Vec3(c.x, c.y, box.maxZ - 0.05)
        };
        for (Vec3 p : points) {
            if (level.clip(new ClipContext(eye, p, Block.COLLIDER, Fluid.NONE, attacker))
                            .getType()
                    == Type.MISS) return true;
        }
        return false;
    }

    private void flag(Track t, double points, String why) {
        t.score = Math.min(20.0, t.score + points);
        t.why = why;
    }

    private void announce(Track t) {
        int now = t.score >= CHEATER ? 2 : t.score >= SUSPECT ? 1 : 0;
        if (now > t.level && this.chat.on()) {
            Minecraft mc = Minecraft.getInstance();
            mc.gui
                    .getChat()
                    .addMessage(Component.literal("[Чит-радар] ")
                            .withStyle(ChatFormatting.DARK_PURPLE)
                            .append(Component.literal(t.name).withStyle(ChatFormatting.WHITE))
                            .append(Component.literal(now == 2 ? " — похож на софтера" : " — подозрительный")
                                    .withStyle(now == 2 ? ChatFormatting.RED : ChatFormatting.GOLD))
                            .append(Component.literal(" (" + t.why + ")").withStyle(ChatFormatting.GRAY)));
        }
        if (now < t.level && t.score < SUSPECT - 1.0) t.level = 0;
        else t.level = Math.max(t.level, now);
    }

    /** The marks over the players the radar suspects. */
    public void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!this.tags.on() || mc.level == null || mc.options.hideGui) return;
        for (Player p : mc.level.players()) {
            Track t = this.tracks.get(p.getUUID());
            if (t == null || t.score < SUSPECT || p == mc.player || p.isInvisible()) continue;
            Vec3 at = p.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false))
                    .add(0.0, p.getBbHeight() + 0.85, 0.0);
            double[] s = Projection.toScreen(at, Px.width(), Px.height());
            if (s == null) continue;
            boolean cheater = t.score >= CHEATER;
            String text = (cheater ? "софтер" : "подозрительный") + " · " + t.why;
            int colour = cheater ? 0xFFFF5A5A : 0xFFFFB347;
            int w = Px.textWidth(text, Px.Weight.SEMIBOLD, 11) + 20;
            int x = (int) s[0] - w / 2, y = (int) s[1] - 11;
            Px.round(g, x, y, w, 22, 8, 0xE0151218);
            Px.outline(g, x, y, w, 22, 8, (colour & 0x00FFFFFF) | 0x99000000);
            Px.textCenter(g, text, (int) s[0], y + 5, Px.Weight.SEMIBOLD, 11, colour);
        }
    }

    private static float wrap(float deg) {
        deg %= 360.0F;
        if (deg >= 180.0F) deg -= 360.0F;
        if (deg < -180.0F) deg += 360.0F;
        return deg;
    }

    /** True for the damage types a melee hit of a player makes. */
    public static boolean melee(net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> type) {
        return type.is(DamageTypes.PLAYER_ATTACK);
    }
}
