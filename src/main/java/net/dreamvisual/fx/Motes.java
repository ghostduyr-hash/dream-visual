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
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Real 3D particles, one kind per theme and each moving the way its name says: gold coins flip and bounce, sakura
 * petals flutter down, flames rise and burn out, toxic bubbles float up, ice drops snowflakes and shards, feathers
 * drift, hearts rise, lava chunks fall heavy, the abyss sinks into the ground. Used by the swing trail and the trails.
 */
final class Motes {
    enum Form {
        GEM,
        SHARD,
        CUBE,
        HEART,
        STAR,
        COIN,
        SPHERE,
        BUBBLE,
        DROP,
        FEATHER,
        PETAL,
        LEAF,
        TORUS,
        FLAKE,
        FLAME,
        EMBER,
        BOLT
    }

    enum Move {
        FALL,
        BOUNCE,
        RISE,
        FLUTTER,
        FLOAT,
        SPIRAL,
        HOVER,
        SINK
    }

    /** What a theme throws: its solid, how it moves, its size, matte/shiny/glass (0/1/2) and whether it glows. */
    record Recipe(Form form, Move move, float size, int look, boolean glow) {}

    private static final class Mote {
        Recipe r;
        double x, y, z, vx, vy, vz, ox, oz, ground;
        float size, age, life, rot, spin, phase;
        Vector3f axis;
        int colour;
        boolean landed;
    }

    private record Glow(float x, float y, float z, float half, int c) {}

    private static final List<Mote> WORLD = new ArrayList<>();
    private static final List<Mote> STUDIO = new ArrayList<>();
    private static final Random R = new Random();
    private static final int MAX = 700;
    private static long lastWorld, lastStudio;

    private static final int[] RAINBOW = {0xFFFF4D6D, 0xFFFFD23F, 0xFF7CFF6B, 0xFF3EE6FF, 0xFF5B8CFF, 0xFFB57BFF};
    private static final int[] AUTUMN = {0xFFE8742A, 0xFFC8321E, 0xFFF2B33A, 0xFF9A5A1E, 0xFFD9561C};
    private static final int[] CANDY = {0xFFFF8FB8, 0xFF8FF0C8, 0xFFFFE07A, 0xFF8FC8FF, 0xFFE0943A};

    private Motes() {}

    private static Recipe r(Form f, Move m, float size, int look, boolean glow) {
        return new Recipe(f, m, size, look, glow);
    }

    /** The recipe for one of the shared theme names (Рубин, Золото, Сакура...). */
    static Recipe recipe(String theme) {
        return switch (theme) {
            case "Рубин" -> r(Form.GEM, Move.BOUNCE, 1.0F, 1, false);
            case "Сапфир" -> r(Form.SHARD, Move.BOUNCE, 1.0F, 2, false);
            case "Изумруд" -> r(Form.GEM, Move.SPIRAL, 0.9F, 1, false);
            case "Аметист" -> r(Form.SHARD, Move.HOVER, 1.1F, 2, true);
            case "Золото" -> r(Form.COIN, Move.BOUNCE, 1.0F, 1, false);
            case "Лёд" -> r(Form.FLAKE, Move.FLUTTER, 1.2F, 2, false);
            case "Пламя" -> r(Form.FLAME, Move.RISE, 1.2F, 1, true);
            case "Магма" -> r(Form.CUBE, Move.FALL, 0.9F, 1, true);
            case "Бездна" -> r(Form.SPHERE, Move.SINK, 0.9F, 2, true);
            case "Неон" -> r(Form.TORUS, Move.FLOAT, 1.0F, 1, true);
            case "Сердца" -> r(Form.HEART, Move.RISE, 1.0F, 1, false);
            case "Звездопад" -> r(Form.STAR, Move.FALL, 1.0F, 1, true);
            case "Сакура" -> r(Form.PETAL, Move.FLUTTER, 1.0F, 0, false);
            case "Листопад" -> r(Form.LEAF, Move.FLUTTER, 1.2F, 0, false);
            case "Ангел" -> r(Form.FEATHER, Move.FLUTTER, 1.3F, 0, false);
            case "Пиксели" -> r(Form.CUBE, Move.BOUNCE, 0.8F, 0, false);
            case "Гроза" -> r(Form.BOLT, Move.HOVER, 1.0F, 1, true);
            case "Токсин" -> r(Form.BUBBLE, Move.RISE, 1.0F, 2, false);
            case "Кровавая луна" -> r(Form.DROP, Move.FALL, 0.7F, 1, false);
            case "Океан" -> r(Form.DROP, Move.BOUNCE, 0.8F, 2, false);
            case "Призма" -> r(Form.SHARD, Move.HOVER, 1.1F, 2, false);
            case "Хрусталь" -> r(Form.CUBE, Move.BOUNCE, 0.8F, 2, false);
            case "Ночь" -> r(Form.STAR, Move.FLOAT, 0.8F, 1, true);
            case "Карамель" -> r(Form.SPHERE, Move.BOUNCE, 0.8F, 1, false);
            case "Мята" -> r(Form.LEAF, Move.FLUTTER, 1.0F, 1, false);
            case "Тень" -> r(Form.SPHERE, Move.RISE, 1.0F, 0, false);
            case "Солнце" -> r(Form.EMBER, Move.RISE, 0.8F, 1, true);
            case "Кибер" -> r(Form.CUBE, Move.FALL, 0.6F, 1, true);
            case "Галактика" -> r(Form.STAR, Move.SPIRAL, 0.9F, 1, true);
            case "Радуга" -> r(Form.GEM, Move.BOUNCE, 1.0F, 1, false);
            default -> r(Form.GEM, Move.BOUNCE, 1.0F, 1, false);
        };
    }

    private static int colour(String theme, Show.Pal pal) {
        return switch (theme) {
            case "Радуга", "Пиксели", "Призма" -> RAINBOW[R.nextInt(RAINBOW.length)];
            case "Листопад" -> AUTUMN[R.nextInt(AUTUMN.length)];
            case "Карамель" -> CANDY[R.nextInt(CANDY.length)];
            case "Лёд" -> R.nextFloat() < 0.6F ? 0xFFF4FBFF : pal.main();
            case "Ангел" -> R.nextFloat() < 0.8F ? 0xFFFBF8F2 : pal.deep();
            case "Ночь" -> R.nextFloat() < 0.5F ? 0xFFFFFFFF : pal.main();
            default -> {
                float f = R.nextFloat();
                yield f < 0.55F ? pal.main() : f < 0.8F ? pal.light() : pal.deep();
            }
        };
    }

    private static float life(Move m) {
        return switch (m) {
            case FALL -> 1.6F;
            case BOUNCE -> 2.0F;
            case RISE -> 1.6F;
            case FLUTTER -> 2.8F;
            case FLOAT -> 1.8F;
            case SPIRAL -> 1.8F;
            case HOVER -> 1.1F;
            case SINK -> 1.5F;
        };
    }

    private static float kick(Move m) {
        return switch (m) {
            case FALL, BOUNCE -> 1.6F;
            case FLUTTER -> 0.6F;
            case RISE -> 0.3F;
            default -> 0.0F;
        };
    }

    /** Where the ground is under a point (a short ray down), so things land on it, roofs and floors included. */
    private static double ground(Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return at.y - 12.0;
        BlockHitResult h = mc.level.clip(
                new ClipContext(at, at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return h.getType() == HitResult.Type.MISS ? at.y - 12.0 : h.getLocation().y;
    }

    /** Throws {@code n} of the theme's solids from {@code at}, carried along by {@code vel}. */
    static void emit(String theme, Vec3 at, Vec3 vel, float scale, Show.Pal pal, boolean studio, int n) {
        Recipe rc = recipe(theme);
        List<Mote> list = studio ? STUDIO : WORLD;
        net.dreamvisual.core.Module owner = Fx.owner();
        if (owner != null && owner.particleSize != null) {
            scale *= owner.particleSize.f() / 100.0F;
            float want = n * owner.particleCount.f() / 100.0F;
            n = (int) want + (R.nextFloat() < want - (int) want ? 1 : 0);
        }
        double gr = studio ? at.y - 1.3 : ground(at);
        for (int i = 0; i < n && list.size() < MAX; i++) {
            Mote m = new Mote();
            m.r = rc;
            m.x = at.x + R.nextGaussian() * 0.06;
            m.y = at.y + R.nextGaussian() * 0.06;
            m.z = at.z + R.nextGaussian() * 0.06;
            m.ox = at.x;
            m.oz = at.z;
            float spread = rc.move() == Move.HOVER || rc.move() == Move.SPIRAL ? 0.35F : 0.8F;
            m.vx = vel.x + R.nextGaussian() * spread;
            m.vy = vel.y + R.nextGaussian() * spread + kick(rc.move()) * (0.6 + R.nextDouble() * 0.6);
            m.vz = vel.z + R.nextGaussian() * spread;
            m.size = rc.size() * scale * (0.075F + R.nextFloat() * 0.05F);
            m.life = life(rc.move()) * (0.8F + R.nextFloat() * 0.4F);
            m.axis = new Vector3f(R.nextFloat() - 0.5F, R.nextFloat() - 0.5F, R.nextFloat() - 0.5F).normalize();
            m.spin = (3.0F + R.nextFloat() * 6.0F) * (R.nextBoolean() ? 1 : -1);
            if (rc.form() == Form.COIN) m.spin *= 1.6F; // coins flip fast
            if (rc.form() == Form.CUBE && rc.move() == Move.FALL && theme.equals("Кибер")) m.spin = 0.0F;
            m.rot = R.nextFloat() * 6.28F;
            m.phase = R.nextFloat() * 6.28F;
            m.colour = colour(theme, pal) | 0xFF000000;
            m.ground = gr;
            list.add(m);
        }
    }

    static void world(Show.View v) {
        long now = System.nanoTime();
        float dt = lastWorld == 0L ? 0.0F : Math.min(0.1F, (now - lastWorld) / 1.0E9F);
        lastWorld = now;
        if (Minecraft.getInstance().isPaused()) dt = 0.0F;
        run(WORLD, v, dt);
    }

    static void studio(Show.View v) {
        long now = System.nanoTime();
        float dt = lastStudio == 0L ? 0.0F : Math.min(0.1F, (now - lastStudio) / 1.0E9F);
        lastStudio = now;
        run(STUDIO, v, dt);
    }

    static void clearStudio() {
        STUDIO.clear();
    }

    private static void run(List<Mote> list, Show.View v, float dt) {
        if (list.isEmpty()) return;
        Solid opaque = new Solid(), glass = new Solid();
        List<Glow> glows = new ArrayList<>();
        Iterator<Mote> it = list.iterator();
        while (it.hasNext()) {
            Mote m = it.next();
            m.age += dt;
            if (m.age >= m.life) {
                it.remove();
                continue;
            }
            move(m, dt);
            draw(m, v, m.r.look() == 2 ? glass : opaque, glows);
        }
        opaque.draw(v, true);
        glass.draw(v, false);
        if (!glows.isEmpty())
            Show.twice(v.pose(), Show.ORB, 0.0F, 1.0F, e -> {
                for (Glow g : glows) Show.quad(e, v, g.x(), g.y(), g.z(), g.half(), 0, g.c());
            });
    }

    private static void move(Mote m, float dt) {
        if (m.landed) return;
        float t = m.age;
        switch (m.r.move()) {
            case FALL, BOUNCE -> {
                m.vy -= 9.0 * dt;
                damp(m, 0.4F, dt, true);
            }
            case RISE -> {
                m.vy += (1.1 - m.vy) * 2.0 * dt;
                m.vx += Math.sin(t * 3.0 + m.phase) * 0.8 * dt;
                m.vz += Math.cos(t * 2.6 + m.phase) * 0.8 * dt;
                damp(m, 1.5F, dt, false);
            }
            case FLUTTER -> {
                // falls slowly, swinging side to side like a leaf
                m.vy += (-0.45 - m.vy) * 2.5 * dt;
                m.vx += Math.sin(t * 2.6 + m.phase) * 2.2 * dt;
                m.vz += Math.cos(t * 2.1 + m.phase) * 2.2 * dt;
                damp(m, 1.2F, dt, false);
            }
            case FLOAT -> {
                m.vy += (0.25 - m.vy) * 1.5 * dt;
                damp(m, 2.5F, dt, true);
            }
            case HOVER -> damp(m, 4.0F, dt, true);
            case SPIRAL -> {
                double dx = m.x - m.ox, dz = m.z - m.oz;
                double rad = Math.sqrt(dx * dx + dz * dz) + 0.5 * dt + (rad0(m) ? 0.25 : 0);
                double a = Math.atan2(dz, dx) + 5.0 * dt;
                m.x = m.ox + Math.cos(a) * rad;
                m.z = m.oz + Math.sin(a) * rad;
                m.y += 0.9 * dt;
                m.rot += m.spin * dt;
                return;
            }
            case SINK -> {
                m.vx += (m.ox - m.x) * 5.0 * dt;
                m.vz += (m.oz - m.z) * 5.0 * dt;
                m.vy -= 2.5 * dt;
                damp(m, 1.5F, dt, true);
            }
        }
        m.x += m.vx * dt;
        m.y += m.vy * dt;
        m.z += m.vz * dt;
        m.rot += m.spin * dt;
        double floor = m.ground + m.size * 0.6;
        if (m.y < floor && m.r.move() != Move.SINK && m.r.move() != Move.RISE && m.r.move() != Move.FLOAT) {
            m.y = floor;
            if (m.r.move() == Move.BOUNCE && Math.abs(m.vy) > 0.7) {
                m.vy = -m.vy * 0.45;
                m.vx *= 0.7;
                m.vz *= 0.7;
                m.spin *= 0.6F;
            } else {
                m.vx = m.vy = m.vz = 0;
                m.landed = true;
                // a coin, petal, leaf or feather comes to rest lying flat
                Form f = m.r.form();
                if (f == Form.COIN || f == Form.PETAL || f == Form.LEAF || f == Form.FEATHER || f == Form.FLAKE) {
                    m.axis = new Vector3f(1, 0, 0);
                    m.rot = f == Form.COIN ? 0.0F : (float) Math.PI / 2;
                }
            }
        }
    }

    /** True for the first moment of a spiral, to give it a starting radius. */
    private static boolean rad0(Mote m) {
        return m.age < 0.02F;
    }

    private static void damp(Mote m, float k, float dt, boolean vertical) {
        double d = Math.exp(-k * dt);
        m.vx *= d;
        m.vz *= d;
        if (vertical) m.vy *= d;
    }

    private static void draw(Mote m, Show.View v, Solid s, List<Glow> glows) {
        float t = m.age / m.life;
        float grow = Math.min(1.0F, m.age / 0.08F);
        float shrink = 1.0F - Show.smooth((t - 0.72F) / 0.28F);
        float size = m.size * grow * shrink;
        if (size < 0.004F) return;
        Vector3f c = new Vector3f(v.x(m.x), v.y(m.y), v.z(m.z));
        Quaternionf q = new Quaternionf().rotateAxis(m.rot, m.axis);
        int col = m.colour;
        int look = m.r.look();
        switch (m.r.form()) {
            case GEM -> s.gem(c, size * 0.45F, size, q, look(look, col));
            case SHARD -> s.gem(c, size * 0.24F, size * 1.4F, q, look(look, col));
            case CUBE -> {
                int cc = m.r.glow() && m.r.move() == Move.FALL && m.r.size() > 0.8F
                        // lava: a dark crust round a glowing core, cooling as it lives
                        ? Fx.lerp(col, 0xFF2A0E08, t)
                        : col;
                s.box(c, size * 0.5F, size * 0.5F, size * 0.5F, q, look(look, cc));
            }
            case HEART -> s.heart(c, size, size * 0.4F, q, look(look, col));
            case STAR -> s.star(c, size, size * 0.35F, q, look(look, col));
            case COIN ->
                s.coin(
                        c,
                        size * 0.7F,
                        size * 0.12F,
                        q,
                        Solid.Look.shiny(col),
                        Solid.Look.shiny(Fx.lerp(col, 0xFF000000, 0.3F)));
            case SPHERE -> s.sphere(c, size * 0.5F, 5, 8, q, look(look, col));
            case BUBBLE -> {
                // a bubble wobbles as it rises and pops at the end
                float pop = t > 0.9F ? 1.0F + (t - 0.9F) * 6.0F : 1.0F;
                s.sphere(c, size * 0.6F * pop, 6, 10, q, look(2, Fx.lerp(col, -1, 0.35F)));
            }
            case DROP -> {
                float stretch = (float) Math.min(1.8, 1.0 + Math.abs(m.vy) * 0.08);
                s.gem(c, size * 0.42F, size * 0.6F * stretch, new Quaternionf(), look(look, col));
            }
            case FEATHER -> s.feather(c, size * 1.5F, size * 0.45F, q, look(look, col));
            case LEAF -> s.feather(c, size * 1.1F, size * 0.6F, q, look(look, col));
            case PETAL -> s.heart(c, size * 0.8F, size * 0.06F, q, look(look, col));
            case TORUS -> s.torus(c, size * 0.6F, size * 0.14F, q, look(look, col));
            case FLAKE -> {
                // a six-armed snowflake: three thin bars crossing in its plane
                for (int k = 0; k < 3; k++) {
                    Quaternionf qk = new Quaternionf(q).rotateZ(k * (float) Math.PI / 3);
                    s.box(c, size * 0.75F, size * 0.06F, size * 0.03F, qk, look(look, col));
                }
            }
            case FLAME -> {
                // a tongue of fire standing up: yellow when young, red as it dies
                int fc = t < 0.4F ? Fx.lerp(0xFFFFE89A, col, t / 0.4F) : Fx.lerp(col, 0xFFB0200C, (t - 0.4F) / 0.6F);
                Quaternionf up = new Quaternionf().rotateZ((float) Math.sin(m.age * 9 + m.phase) * 0.2F);
                s.gem(c, size * 0.38F, size * 1.3F, up, Solid.Look.shiny(fc));
                col = fc;
            }
            case EMBER -> s.sphere(c, size * 0.35F, 4, 6, q, Solid.Look.shiny(Fx.lerp(0xFFFFF2B0, col, t)));
            case BOLT -> {
                if ((int) (m.age * 30) % 3 != 2) {
                    Random r = new Random((long) (m.phase * 1000));
                    float[] xs = new float[5], ys = new float[5], zs = new float[5];
                    for (int k = 0; k < 5; k++) {
                        xs[k] = c.x + (float) r.nextGaussian() * size * 1.2F;
                        ys[k] = c.y + size * 2.0F - k * size;
                        zs[k] = c.z + (float) r.nextGaussian() * size * 1.2F;
                    }
                    Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, size * 0.35F, Show.alpha(col, 1.0F - t), 1.0F);
                }
            }
        }
        if (m.r.glow()) glows.add(new Glow(c.x, c.y, c.z, size * 1.8F, Show.alpha(col, 0.55F * shrink)));
    }

    private static Solid.Look look(int look, int c) {
        return switch (look) {
            case 0 -> Solid.Look.matte(c);
            case 2 -> Solid.Look.glassy(c);
            default -> Solid.Look.shiny(c);
        };
    }
}
