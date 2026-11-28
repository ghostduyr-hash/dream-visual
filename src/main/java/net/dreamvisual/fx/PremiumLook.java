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

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Sync;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Premium look other players see: an aura (a slow spiral of sparks around the body) and a trail (sparks left where
 * the feet were). What a player wears comes from the sync service, which passes it on for Premium accounts only; this
 * class only draws it - two or three vanilla particles a tick for each such player near, so it costs nothing.
 */
public final class PremiumLook {
    private PremiumLook() {}

    public static final class Aura extends Module {
        public final Setting.Colour colour = this.add(new Setting.Colour("colour", "Цвет ауры", false, 0xFF9B6BFF));

        public Aura() {
            super("premium_aura", "Аура", "Спираль искр вокруг тебя — видно от третьего лица", Category.PLAYERS, false);
        }
    }

    public static final class Trail extends Module {
        public final Setting.Colour colour = this.add(new Setting.Colour("colour", "Цвет следа", false, 0xFF4FD1FF));

        public Trail() {
            super(
                    "premium_trail",
                    "След",
                    "Искры там, где ты прошёл — видно от третьего лица",
                    Category.PLAYERS,
                    false);
        }
    }

    /** What goes to the sync service with the rest of the look, or null when there is nothing to show. */
    public static JsonObject mine() {
        JsonObject o = new JsonObject();
        if (Modules.PREMIUM_AURA.enabled()) o.addProperty("aura", hex(Modules.PREMIUM_AURA.colour.argb()));
        if (Modules.PREMIUM_TRAIL.enabled()) o.addProperty("trail", hex(Modules.PREMIUM_TRAIL.colour.argb()));
        String style = Modules.NICK_TITLE.style();
        if (style != null) o.addProperty("tstyle", style);
        return o.size() == 0 ? null : o;
    }

    private static String hex(int argb) {
        return String.format("%06x", argb & 0xFFFFFF);
    }

    private static int colour(String hex) {
        try {
            return hex == null ? -1 : Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static int tick = -1;

    /** Called every frame; does its work once a game tick. */
    public static void frame() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (mc.player.tickCount == tick) return;
        tick = mc.player.tickCount;
        boolean first = mc.options.getCameraType().isFirstPerson();
        for (Player p : mc.level.players()) {
            if (p.isInvisible() || p.distanceToSqr(mc.player) > 32.0 * 32.0) continue;
            int aura, trail;
            if (p == mc.player) { // your own, and not in your face
                aura = Modules.PREMIUM_AURA.enabled() && !first ? Modules.PREMIUM_AURA.colour.argb() & 0xFFFFFF : -1;
                trail = Modules.PREMIUM_TRAIL.enabled() ? Modules.PREMIUM_TRAIL.colour.argb() & 0xFFFFFF : -1;
            } else {
                Map<String, String> look = Sync.look(p);
                if (look.isEmpty()) continue;
                aura = colour(look.get("aura"));
                trail = colour(look.get("trail"));
            }
            Vec3 at = p.position();
            if (aura >= 0) {
                double a = (tick % 40) / 40.0 * Math.PI * 2.0;
                double y = at.y + 0.15 + ((tick % 60) / 60.0) * 1.7;
                for (int k = 0; k < 2; k++) {
                    double b = a + k * Math.PI;
                    mc.level.addParticle(
                            new DustParticleOptions(aura, 0.7F),
                            at.x + Math.cos(b) * 0.62,
                            y,
                            at.z + Math.sin(b) * 0.62,
                            0.0,
                            0.0,
                            0.0);
                }
            }
            if (trail >= 0) {
                Vec3 was = LAST.put(p.getUUID(), at);
                if (was != null && was.distanceToSqr(at) > 0.01 && was.distanceToSqr(at) < 9.0)
                    mc.level.addParticle(new DustParticleOptions(trail, 0.9F), at.x, at.y + 0.08, at.z, 0.0, 0.0, 0.0);
            }
        }
        if (tick % 200 == 0) LAST.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
    }
}
