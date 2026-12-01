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

    /**
     * Your aura: one of 25 looks, each a shape the particles are let go in (a spiral, a double helix, a ring at the feet,
     * a halo, orbiting lights, a pillar, a vortex, a shell, rising flames, snowfall, ground waves) and one of the
     * FxStyles looks they are drawn with. Drawn with the mod's own particles in the world, every tick, so it shows
     * whatever the HUD and the particle setting are.
     */
    public static final class Aura extends Module {
        enum Shape {
            SPIRAL,
            HELIX,
            RING,
            HALO,
            ORBIT,
            PILLAR,
            VORTEX,
            SHELL,
            FLAMES,
            SNOWFALL,
            WAVES
        }

        record Look(String name, Shape shape, String style, boolean ownColour) {}

        static final Look[] LOOKS = {
            new Look("Спираль", Shape.SPIRAL, "Неон", true),
            new Look("Двойная спираль", Shape.HELIX, "Плазма", false),
            new Look("Кольцо у ног", Shape.RING, "Искры", false),
            new Look("Нимб", Shape.HALO, "Звёзды", false),
            new Look("Орбиты", Shape.ORBIT, "Неон", false),
            new Look("Столб света", Shape.PILLAR, "Блёстки", false),
            new Look("Вихрь", Shape.VORTEX, "Космос", false),
            new Look("Сфера", Shape.SHELL, "Пузыри", false),
            new Look("Пламя", Shape.FLAMES, "Пламя", false),
            new Look("Синее пламя", Shape.FLAMES, "Синее пламя", false),
            new Look("Снегопад", Shape.SNOWFALL, "Снег", false),
            new Look("Сакура", Shape.VORTEX, "Сакура", false),
            new Look("Сердечки", Shape.ORBIT, "Сердечки", false),
            new Look("Волны", Shape.WAVES, "Кольца", false),
            new Look("Молнии", Shape.SHELL, "Молния", false),
            new Look("Тень", Shape.PILLAR, "Тень", false),
            new Look("Токсин", Shape.RING, "Токсин", false),
            new Look("Золото", Shape.SPIRAL, "Золото", false),
            new Look("Лёд", Shape.HELIX, "Лёд", false),
            new Look("Кровь", Shape.FLAMES, "Кровь", false),
            new Look("Перья", Shape.SNOWFALL, "Перья", false),
            new Look("Светлячки", Shape.SHELL, "Светлячки", false),
            new Look("Деньги", Shape.SNOWFALL, "Деньги", false),
            new Look("Радуга", Shape.HELIX, "Радуга", false),
            new Look("Дым", Shape.RING, "Дым", false),
        };

        private static String[] lookNames() {
            String[] out = new String[LOOKS.length];
            for (int i = 0; i < out.length; i++) out[i] = LOOKS[i].name();
            return out;
        }

        public final Setting.Mode mode = this.add(new Setting.Mode("mode", "Режим", "Спираль", lookNames()));
        public final Setting.Colour colour = this.add(new Setting.Colour("colour", "Цвет ауры", false, 0xFF9B6BFF));
        private final Setting.Bool ownColour =
                this.add(new Setting.Bool("own_color", "Свой цвет во всех режимах", false));
        private final Setting.Num amount =
                this.add(new Setting.Num("amount", "Плотность", 100.0, 25.0, 300.0, 5.0, "%"));
        private final Setting.Num size = this.add(new Setting.Num("size", "Размер частиц", 1.0, 0.4, 2.5, 0.05, "×"));
        private final Setting.Num radius = this.add(new Setting.Num("radius", "Радиус", 1.0, 0.5, 2.0, 0.05, "×"));
        private final Setting.Num speed = this.add(new Setting.Num("speed", "Скорость", 1.0, 0.2, 3.0, 0.1, "×"));
        private final Setting.Bool firstPerson = this.add(new Setting.Bool("first_person", "Видно от 1-го лица", true));

        private final java.util.Random rnd = new java.util.Random();
        private float phase;

        public Aura() {
            super(
                    "premium_aura",
                    "Аура",
                    "Аура вокруг тебя: 25 режимов — спирали, нимб, орбиты, пламя, снегопад, вихрь, сфера, волны",
                    Category.PLAYERS,
                    false);
        }

        Look look() {
            return LOOKS[this.mode.index()];
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            Player me = mc.player;
            if (me == null || mc.level == null || mc.isPaused() || !me.isAlive() || me.isSpectator()) return;
            boolean first = mc.options.getCameraType().isFirstPerson();
            if (first && !this.firstPerson.on()) return;
            Look lk = this.look();
            FxStyles.Style st = FxStyles.byName(lk.style());
            if (st == null) return;
            int custom = lk.ownColour() || this.ownColour.on() ? this.colour.argb() | 0xFF000000 : 0;
            int[] c = FxStyles.colours(st, custom);
            float sp = this.speed.f();
            this.phase = (this.phase + 0.16F * sp) % 6283.0F;
            // ground waves: one new ring every so often, not every tick
            if (lk.shape() == Shape.WAVES && me.tickCount % Math.max(3, Math.round(12.0F / sp)) != 0) return;
            float k = this.amount.f() / 100.0F;
            float r = 0.62F * this.radius.f();
            float h = me.getBbHeight();
            Vec3 at = me.position();
            // in first person, nothing right in front of the eyes: the particles keep out of a cone ahead of the camera
            Vec3 look = first ? me.getLookAngle() : null;
            int n = Math.max(1, Math.round(this.perTick(lk.shape()) * k));
            for (int i = 0; i < n; i++) {
                double[] p = this.place(lk.shape(), i, n, r, h, sp);
                Vec3 pos = at.add(p[0], p[1], p[2]);
                if (look != null) {
                    Vec3 eye = me.getEyePosition();
                    Vec3 to = pos.subtract(eye);
                    if (to.lengthSqr() < 0.36 || to.normalize().dot(look) > 0.55) continue;
                }
                Fx.P q = Fx.spawn()
                        .at(pos)
                        .vel(p[3], p[4], p[5])
                        .tex(st.tex())
                        .colour(c[0], c[1])
                        .life(st.life() * (0.8F + this.rnd.nextFloat() * 0.4F))
                        .size(st.size() * this.size.f() * (0.8F + this.rnd.nextFloat() * 0.4F), 0.0F)
                        .spin(this.rnd.nextFloat() * 6.28F, (this.rnd.nextFloat() - 0.5F) * 3.0F)
                        .drag((float) p[6])
                        .gravity((float) p[7])
                        .blend(st.additive());
                if (st.tex() == Fx.Tex.SMOKE) q.soft();
                if (lk.shape() == Shape.WAVES) q.mode(Fx.Mode.FLAT).size(0.2F * this.size.f(), 1.6F * this.radius.f());
            }
        }

        /** About how many particles a tick each shape lets go at 100%. */
        private float perTick(Shape s) {
            return switch (s) {
                case SPIRAL, HALO -> 4.0F;
                case HELIX -> 4.0F;
                case RING, PILLAR, SHELL, FLAMES, SNOWFALL -> 3.0F;
                case ORBIT -> 6.0F;
                case VORTEX -> 3.0F;
                case WAVES -> 0.12F;
            };
        }

        /**
         * Where particle {@code i} of this tick starts round the feet, and how it moves: {x, y, z, vx, vy, vz, drag,
         * gravity}.
         */
        private double[] place(Shape s, int i, int n, float r, float h, float sp) {
            float ph = this.phase;
            java.util.Random R = this.rnd;
            switch (s) {
                case SPIRAL -> {
                    // two strands; the extra particles of a tick sit a little behind, so each strand is a line
                    double a = ph + (i % 2) * Math.PI - (i / 2) * 0.08;
                    double y = 0.15 + ((ph * 0.24) % 1.0) * (h - 0.1);
                    return new double[] {Math.cos(a) * r, y, Math.sin(a) * r, 0, 0, 0, 4.0, 0.0};
                }
                case HELIX -> {
                    double y = 0.1 + R.nextDouble() * (h + 0.1);
                    double a = ph * 1.4 + y * 4.0 + (i % 2) * Math.PI;
                    return new double[] {Math.cos(a) * r, y, Math.sin(a) * r, 0, 0.05, 0, 3.0, 0.0};
                }
                case RING -> {
                    double a = R.nextDouble() * Math.PI * 2;
                    return new double[] {Math.cos(a) * r, 0.05, Math.sin(a) * r, 0, 0.35 * sp, 0, 1.5, -0.1};
                }
                case HALO -> {
                    double a = ph * 1.2 + i * Math.PI + R.nextGaussian() * 0.1;
                    double rr = r * 0.55;
                    return new double[] {Math.cos(a) * rr, h + 0.28, Math.sin(a) * rr, 0, 0, 0, 5.0, 0.0};
                }
                case ORBIT -> {
                    double a = ph * 1.6 + (i % 3) * Math.PI * 2 / 3.0 - (i / 3) * 0.1;
                    double y = h * 0.55 + Math.sin(ph * 0.8 + i * 2.0) * 0.35;
                    return new double[] {Math.cos(a) * r * 1.1, y, Math.sin(a) * r * 1.1, 0, 0, 0, 6.0, 0.0};
                }
                case PILLAR -> {
                    double a = R.nextDouble() * Math.PI * 2, rr = Math.sqrt(R.nextDouble()) * r;
                    return new double[] {
                        Math.cos(a) * rr, R.nextDouble() * 0.3, Math.sin(a) * rr, 0, 0.9 * sp, 0, 0.8, -0.2
                    };
                }
                case VORTEX -> {
                    double t = R.nextDouble();
                    double a = ph * 2.0 + t * 9.0 + i;
                    double rr = r * (1.25 - 0.85 * t);
                    return new double[] {
                        Math.cos(a) * rr,
                        t * (h + 0.3),
                        Math.sin(a) * rr,
                        -Math.sin(a) * 0.6 * sp,
                        0.25 * sp,
                        Math.cos(a) * 0.6 * sp,
                        2.0,
                        0.0
                    };
                }
                case SHELL -> {
                    double u = R.nextDouble() * 2 - 1, a = R.nextDouble() * Math.PI * 2;
                    double sr = Math.sqrt(1 - u * u);
                    double rad = r * 1.35;
                    return new double[] {
                        Math.cos(a) * sr * rad, h * 0.5 + u * rad * 1.1, Math.sin(a) * sr * rad, 0, 0, 0, 5.0, 0.0
                    };
                }
                case FLAMES -> {
                    double a = R.nextDouble() * Math.PI * 2, rr = r * (0.6 + 0.4 * R.nextDouble());
                    return new double[] {
                        Math.cos(a) * rr,
                        0.05,
                        Math.sin(a) * rr,
                        -Math.cos(a) * 0.15,
                        1.1 * sp,
                        -Math.sin(a) * 0.15,
                        1.6,
                        -0.3
                    };
                }
                case SNOWFALL -> {
                    double a = R.nextDouble() * Math.PI * 2, rr = Math.sqrt(R.nextDouble()) * r * 1.4;
                    return new double[] {
                        Math.cos(a) * rr,
                        h + 0.6,
                        Math.sin(a) * rr,
                        R.nextGaussian() * 0.05,
                        -0.5 * sp,
                        R.nextGaussian() * 0.05,
                        0.5,
                        0.6
                    };
                }
                default -> { // WAVES: flat rings spreading out over the ground
                    return new double[] {0, 0.04, 0, 0, 0, 0, 0.0, 0.0};
                }
            }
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
            if (p == mc.player) { // your own aura is drawn by the Aura module itself, in its chosen look
                aura = -1;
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
