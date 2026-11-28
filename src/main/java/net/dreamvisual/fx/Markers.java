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

import com.mojang.blaze3d.vertex.PoseStack;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tracer lines to players and the death marker: small world overlays that other visual mods ship too. */
public final class Markers {
    private Markers() {}

    /** Soft glowing lines from the crosshair to every player near you, coloured by distance. */
    public static final class Tracers extends Module {
        final Setting.Num range = this.add(new Setting.Num("range", "Дальность", 64.0, 8.0, 256.0, 8.0, " бл."));
        final Setting.Num width = this.add(new Setting.Num("width", "Толщина", 1.0, 0.3, 3.0, 0.1, "×"));
        final Setting.Mode colour =
                this.add(new Setting.Mode("color_mode", "Окраска", "Дистанция", "Дистанция", "Тема"));

        public Tracers() {
            super(
                    "tracers",
                    "Трейсеры",
                    "Светящиеся линии от прицела к игрокам рядом, цвет по дистанции",
                    Category.PLAYERS,
                    false);
        }

        void render(PoseStack ps, float pt) {
            if (!this.enabled()) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer me = mc.player;
            if (me == null || mc.level == null) return;
            Show.View v = Show.view(ps);
            Vec3 look = me.getViewVector(pt);
            // start a little ahead of the camera so the line meets the crosshair
            float sx = (float) look.x * 0.6F, sy = (float) look.y * 0.6F, sz = (float) look.z * 0.6F;
            double max = this.range.get();
            for (Player p : mc.level.players()) {
                if (p == me || p.isSpectator() || p.isInvisible()) continue;
                double dist = p.distanceTo(me);
                if (dist > max) continue;
                double x = p.xo + (p.getX() - p.xo) * pt,
                        y = p.yo + (p.getY() - p.yo) * pt + p.getBbHeight() * 0.55,
                        z = p.zo + (p.getZ() - p.zo) * pt;
                float f = (float) Math.min(1.0, dist / Math.max(8.0, max * 0.6));
                int c = this.colour.is("Тема")
                        ? Theme.accent() | 0xFF000000
                        : Fx.lerp(0xFFFF3B4A, 0xFF3BFF7A, f); // close: red, far: green
                float[] xs = {sx, (sx + v.x(x)) * 0.5F, v.x(x)};
                float[] ys = {sy, (sy + v.y(y)) * 0.5F, v.y(y)};
                float[] zs = {sz, (sz + v.z(z)) * 0.5F, v.z(z)};
                float w = 0.025F * this.width.f() * (float) (1.0 + dist * 0.02);
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, w * 2.5F, Show.alpha(c, 0.55F), 1.0F);
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, w, Show.alpha(Fx.lerp(c, -1, 0.5F), 0.9F), 1.0F);
            }
        }
    }

    /** Where you died: a beam of light to the sky, a turning ring on the ground and the distance, until you get back. */
    public static final class DeathMarker extends Module {
        final Setting.Num minutes = this.add(new Setting.Num("minutes", "Держать", 10.0, 1.0, 60.0, 1.0, " мин"));
        private Vec3 at;
        private ResourceKey<Level> dim;
        private long when;
        private boolean wasDead;

        public DeathMarker() {
            super(
                    "death_marker",
                    "Метка смерти",
                    "Луч света и кольцо там, где ты умер, пока не вернёшься за вещами",
                    Category.UTILITY,
                    false);
        }

        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer me = mc.player;
            if (me == null || mc.level == null) return;
            boolean dead = me.isDeadOrDying();
            if (dead && !this.wasDead) {
                this.at = me.position();
                this.dim = mc.level.dimension();
                this.when = System.currentTimeMillis();
            }
            this.wasDead = dead;
            if (this.at != null
                    && !dead
                    && mc.level.dimension() == this.dim
                    && me.position().distanceTo(this.at) < 3.0) {
                this.at = null; // you made it back
            }
        }

        void render(PoseStack ps, float pt) {
            Minecraft mc = Minecraft.getInstance();
            if (!this.enabled() || this.at == null || mc.level == null || mc.player == null) return;
            if (mc.level.dimension() != this.dim) return;
            if (System.currentTimeMillis() - this.when > this.minutes.get() * 60_000L) {
                this.at = null;
                return;
            }
            Show.View v = Show.view(ps);
            float x = v.x(this.at.x), y = v.y(this.at.y), z = v.z(this.at.z);
            float t = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
            int c = 0xFFFF3B5C;
            float pulse = 0.75F + 0.25F * (float) Math.sin(t * 3.0F);
            float[] xs = {x, x, x}, zs = {z, z, z}, ys = {y, y + 40.0F, y + 120.0F};
            Show.line(v, Show.BEAM, xs, ys, zs, 1.2F, Show.alpha(c, 0.55F * pulse), 1.0F);
            Show.line(v, Show.BEAM, xs, ys, zs, 0.4F, Show.alpha(0xFFFFE0E6, 0.8F), 1.0F);
            Show.flat(v, Fx.Tex.RING_NEON.id, x, y + 0.05F, z, 1.2F, t, Show.alpha(c, pulse), 0.2F, 1.0F);
            Show.flat(v, Fx.Tex.GLOW.id, x, y + 0.04F, z, 1.8F, 0, Show.alpha(c, 0.5F), 0.0F, 1.0F);
            Solid s = new Solid();
            s.gem(
                    new org.joml.Vector3f(x, y + 1.2F + 0.15F * (float) Math.sin(t * 2.0F), z),
                    0.18F,
                    0.4F,
                    new org.joml.Quaternionf().rotateY(t * 1.5F),
                    Solid.Look.shiny(c));
            s.draw(v, true);
        }
    }
}
