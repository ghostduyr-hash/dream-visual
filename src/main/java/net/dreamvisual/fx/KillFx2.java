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
import java.util.List;
import java.util.Random;
import net.dreamvisual.fx.impact.ScreenFx;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The second set of kill effects (styles 8 and up). Each one is drawn from its age alone: positions come from the
 * death's seed, so nothing has to be stored per frame, and the same death replays the same way in the studio.
 */
final class KillFx2 {
    static final String[] NAMES = {
        "Вознесение", "Фейерверк", "Сердца", "Души", "Ледяной взрыв",
        "Сакура", "Портал", "Взрыв", "Джекпот", "Звездопад",
        "Огненный столп", "Распад", "Торнадо", "Полумесяц", "Сверхновая",
        "Перья", "Неон", "Пузыри", "Плазма", "Руны"
    };
    static final float[] LIFE = {
        3.0F, 3.4F, 2.8F, 3.0F, 2.8F,
        3.2F, 3.0F, 2.6F, 3.0F, 3.0F,
        2.8F, 3.0F, 3.2F, 3.0F, 2.8F,
        3.0F, 2.6F, 2.8F, 2.6F, 3.0F
    };
    private static final float TAU = (float) Math.PI * 2.0F;
    private static final Identifier HEART = esp("heart");
    private static final Identifier SOUL = esp("soul");
    private static final Identifier CRYSTAL = esp("crystal");
    private static final Identifier BUBBLE = esp("bubble");
    private static final Identifier WING = esp("wing");
    private static final Identifier RUNES = esp("runes");
    private static final Identifier STAR = esp("star");
    private static final Identifier FLAME = esp("flame");
    private static final int[] PARTY = {0xFFFF4D6D, 0xFFFFD23F, 0xFF3EE6FF, 0xFF7CFF6B, 0xFFB57BFF, 0xFFFF8A3D};

    private KillFx2() {}

    private static Identifier esp(String n) {
        return Identifier.fromNamespaceAndPath("dream", "textures/targetesp/" + n + ".png");
    }

    static Show.Pal pal(int i) {
        return switch (i) {
            case 0 -> new Show.Pal(0xFFFFFBEA, 0xFFFFE08A, 0xFFFFB13B);
            case 1 -> new Show.Pal(0xFFFFF4E0, 0xFFFF6B8B, 0xFF5B8CFF);
            case 2 -> new Show.Pal(0xFFFFE3EC, 0xFFFF5C8A, 0xFFD6246E);
            case 3 -> new Show.Pal(0xFFE6FFFB, 0xFF5EF2E0, 0xFF1F8FA8);
            case 4 -> new Show.Pal(0xFFF2FBFF, 0xFF9BE3FF, 0xFF3A8DFF);
            case 5 -> new Show.Pal(0xFFFFF0F5, 0xFFFF9EC4, 0xFFE0568F);
            case 6 -> new Show.Pal(0xFFF3E6FF, 0xFFB45CFF, 0xFF4B16A8);
            case 7 -> new Show.Pal(0xFFFFF3D6, 0xFFFF8A2A, 0xFFB8260F);
            case 8 -> new Show.Pal(0xFFFFF7D1, 0xFFFFCC33, 0xFF2FBF5B);
            case 9 -> new Show.Pal(0xFFFFFFFF, 0xFFFFE27A, 0xFF7A8CFF);
            case 10 -> new Show.Pal(0xFFFFF0C2, 0xFFFF7A1A, 0xFFD02A12);
            case 11 -> new Show.Pal(0xFFE8FFFA, 0xFF2EE6C5, 0xFFFF4FD8);
            case 12 -> new Show.Pal(0xFFEFF3F7, 0xFFA9B8C8, 0xFF5A6B7E);
            case 13 -> new Show.Pal(0xFFFFF8E6, 0xFFFFE3A3, 0xFF4F5BD5);
            case 14 -> new Show.Pal(0xFFFFFFFF, 0xFFFFB0F0, 0xFF6A5CFF);
            case 15 -> new Show.Pal(0xFFFFFFFF, 0xFFE8F0FF, 0xFFA7C4FF);
            case 16 -> new Show.Pal(0xFFEFFFFF, 0xFF2AF5FF, 0xFFFF2FD1);
            case 17 -> new Show.Pal(0xFFF0FFFF, 0xFF8FE9FF, 0xFFB794FF);
            case 18 -> new Show.Pal(0xFFF2F0FF, 0xFF7F6BFF, 0xFF27D7FF);
            default -> new Show.Pal(0xFFFFF4DA, 0xFFFFB84D, 0xFFB04BFF);
        };
    }

    // ---------------------------------------------------------------- helpers

    /** Sprites of one texture gathered for one draw (a draw call per sprite would cost far more). */
    private static final class Batch {
        final List<float[]> q = new ArrayList<>();
        final List<Integer> c = new ArrayList<>();

        void add(float x, float y, float z, float half, float rot, int colour) {
            if (half > 0.001F && colour >>> 24 != 0) {
                this.q.add(new float[] {x, y, z, half, rot});
                this.c.add(colour);
            }
        }

        void draw(Show.View v, Identifier tex, float shape, float glow) {
            if (this.q.isEmpty()) return;
            Show.twice(v.pose(), tex, shape, glow, e -> {
                for (int i = 0; i < this.q.size(); i++) {
                    float[] p = this.q.get(i);
                    Show.quad(e, v, p[0], p[1], p[2], p[3], p[4], this.c.get(i));
                }
            });
        }
    }

    private static float h(KillFx.Death d, int i) {
        long x = d.seed * -7046029254386353131L + (long) i * -4417276706812531889L;
        x ^= x >>> 31;
        x *= -4658895280553007687L;
        x ^= x >>> 29;
        return (float) (x >>> 40) / 1.6777216E7F;
    }

    private static float span(float t, float a, float b) {
        return Show.clamp((t - a) / (b - a));
    }

    /** 1 while alive, easing to 0 over the last `out` seconds. */
    private static float tail(float t, float life, float out) {
        return 1.0F - Show.smooth((t - life + out) / out);
    }

    private static int a(int c, float k) {
        return Show.alpha(c, k);
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static float cos(float v) {
        return (float) Math.cos(v);
    }

    private static Vector3f p(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static Quaternionf rot(float x, float y, float z) {
        return new Quaternionf().rotateXYZ(x, y, z);
    }

    private static Vec3 world(KillFx.Death d, double dx, double dy, double dz) {
        return d.at.add(dx, dy, dz);
    }

    private static void sparks(KillFx.Death d, Vec3 at, int n, float speed, Show.Pal c, Fx.Tex tex) {
        for (int i = 0; i < n; i++) {
            Vec3 dv = new Vec3(d.rnd.nextGaussian(), d.rnd.nextGaussian() + 0.4, d.rnd.nextGaussian())
                    .normalize()
                    .scale((0.5 + d.rnd.nextDouble()) * speed * d.scale);
            Fx.spawn()
                    .at(at)
                    .vel(dv.x, dv.y, dv.z)
                    .tex(tex)
                    .mode(tex == Fx.Tex.SPARK ? Fx.Mode.STRETCH : Fx.Mode.BILLBOARD)
                    .size(0.06F * d.scale, 0.0F)
                    .life(0.4F + d.rnd.nextFloat() * 0.5F)
                    .drag(2.0F)
                    .gravity(4.0F)
                    .glow(0.8F)
                    .colour(c.light(), c.main() & 0xFFFFFF);
        }
    }

    private static void flash(KillFx.Death d, Show.View v, float x, float y, float z, float k, int colour) {
        float reach = KillFx.screenReach(d);
        if (reach <= 0.0F) return;
        Show.centre(v, x, y, z);
        ScreenFx.flash(k * reach, Show.r(colour), Show.g(colour), Show.b(colour));
    }

    // ---------------------------------------------------------------- dispatch

    static void draw(KillFx.Death d, int i, float t, Show.View v, Show.Pal c) {
        float x = v.x(d.at.x), y = v.y(d.at.y), z = v.z(d.at.z);
        float s = d.scale, life = LIFE[i];
        switch (i) {
            case 0 -> ascension(d, t, v, c, x, y, z, s, life);
            case 1 -> fireworks(d, t, v, c, x, y, z, s, life);
            case 2 -> hearts(d, t, v, c, x, y, z, s, life);
            case 3 -> souls(d, t, v, c, x, y, z, s, life);
            case 4 -> frost(d, t, v, c, x, y, z, s, life);
            case 5 -> sakura(d, t, v, c, x, y, z, s, life);
            case 6 -> portal(d, t, v, c, x, y, z, s, life);
            case 7 -> explosion(d, t, v, c, x, y, z, s, life);
            case 8 -> jackpot(d, t, v, c, x, y, z, s, life);
            case 9 -> starfall(d, t, v, c, x, y, z, s, life);
            case 10 -> pillar(d, t, v, c, x, y, z, s, life);
            case 11 -> dissolve(d, t, v, c, x, y, z, s, life);
            case 12 -> tornado(d, t, v, c, x, y, z, s, life);
            case 13 -> moon(d, t, v, c, x, y, z, s, life);
            case 14 -> supernova(d, t, v, c, x, y, z, s, life);
            case 15 -> feathers(d, t, v, c, x, y, z, s, life);
            case 16 -> neon(d, t, v, c, x, y, z, s, life);
            case 17 -> bubbles(d, t, v, c, x, y, z, s, life);
            case 18 -> plasma(d, t, v, c, x, y, z, s, life);
            default -> runes(d, t, v, c, x, y, z, s, life);
        }
    }

    // ---------------------------------------------------------------- 1. ascension

    /** A beam of light from the sky; the body rises up it as motes while feathers drift down and a halo lifts away. */
    private static void ascension(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.BEACON_ACTIVATE, 0.9F, 1.4F);
            KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 0.7F);
        }
        float out = tail(t, life, 0.8F);
        float beam = Show.easeOut(span(t, 0.0F, 0.35F)) * out;
        float[] ys = new float[8], xs = new float[8], zs = new float[8];
        for (int k = 0; k < 8; k++) {
            xs[k] = x;
            zs[k] = z;
            ys[k] = y - 0.2F + k * 1.6F * s;
        }
        Show.line(v, Show.BEAM, xs, ys, zs, 1.3F * s * beam, a(c.main(), 0.55F * beam), 1.0F);
        Show.line(v, Show.BEAM, xs, ys, zs, 0.45F * s * beam, a(c.light(), 0.9F * beam), 1.0F);
        Batch motes = new Batch();
        for (int k = 0; k < 70; k++) {
            float yn = h(d, k), free = 0.1F + yn * 0.5F, age = t - free;
            if (age < 0.0F) {
                float a = h(d, k + 100) * TAU, r = (float) Math.sqrt(h(d, k + 200)) * d.width * 0.5F;
                motes.add(x + cos(a) * r, y + yn * d.height, z + sin(a) * r, 0.05F * s, 0.0F, a(c.light(), 0.6F));
                continue;
            }
            float a = h(d, k + 100) * TAU + age * 1.5F,
                    r = (float) Math.sqrt(h(d, k + 200)) * d.width * 0.5F * (1.0F - 0.6F * span(age, 0.0F, 1.5F));
            float py = y + yn * d.height + age * age * 1.6F * s + age * 0.6F;
            float k2 = 1.0F - span(age, 1.2F, 2.2F);
            motes.add(
                    x + cos(a) * r,
                    py,
                    z + sin(a) * r,
                    (0.04F + 0.04F * h(d, k + 300)) * s,
                    0.0F,
                    a(k % 3 == 0 ? c.main() : c.light(), k2 * out));
        }
        motes.draw(v, Show.ORB, 0.0F, 1.0F);
        Solid solid = new Solid();
        for (int k = 0; k < 14; k++) {
            float age = t - 0.3F - h(d, k + 400) * 0.6F;
            if (age < 0.0F || out < 0.05F) continue;
            float px = x + (h(d, k + 500) - 0.5F) * 2.4F * s + sin(age * 2.0F + k) * 0.3F * s;
            float pz = z + (h(d, k + 600) - 0.5F) * 2.4F * s;
            float py = Math.max(y + 0.05F, y + d.height + 2.5F * s - age * 0.9F * s);
            solid.feather(
                    p(px, py, pz),
                    0.17F * s,
                    0.05F * s,
                    rot(0.5F + sin(age * 2.5F + k) * 0.6F, age * 1.5F + k, sin(age * 2.0F + k) * 0.5F),
                    Solid.Look.matte(0xFFF4F1EA));
            Solid.shadow(v, px, y, pz, 0.12F * s, py - y, 0.45F * out);
        }
        float hy = y + d.height + 0.25F + Show.easeIn(span(t, 0.8F, life)) * 3.0F * s;
        if (out > 0.05F)
            solid.torus(
                    p(x, hy, z),
                    0.3F * s,
                    0.035F * s,
                    rot(0.15F * sin(t * 2.0F), t, 0.0F),
                    Solid.Look.shiny(0xFFFFD45A));
        solid.draw(v, true);
        Show.flat(v, Fx.Tex.RING_SOFT.id, x, hy, z, 0.38F * s, t, a(c.main(), out), 0.0F, 0.8F);
        Show.groundRing(v, x, y, z, t, 0.0F, 1.2F, 2.2F * s, c.main(), 0.8F);
    }

    // ---------------------------------------------------------------- 2. fireworks

    /** Four rockets leave the body one after another and burst into coloured stars high above. */
    private static void fireworks(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        Batch trail = new Batch(), stars = new Batch();
        for (int k = 0; k < 4; k++) {
            float go = k * 0.28F, te = t - go;
            if (te < 0.0F) continue;
            float ax = x + (h(d, k) - 0.5F) * 2.2F * s, az = z + (h(d, k + 10) - 0.5F) * 2.2F * s;
            float ay = y + d.height + (2.6F + h(d, k + 20)) * s;
            float up = 0.55F;
            int col = PARTY[(int) (h(d, k + 30) * PARTY.length) % PARTY.length];
            if (te < up) {
                if (d.once(k)) KillFx.sound(d, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8F, 1.0F + k * 0.08F);
                float f = Show.easeOut(te / up);
                Solid rocket = new Solid();
                float rx = x + (ax - x) * f, ry = y + d.height * 0.5F + (ay - y - d.height * 0.5F) * f;
                float rz = z + (az - z) * f;
                Quaternionf aim = new Quaternionf().rotationTo(0, 1, 0, ax - x, ay - y - d.height * 0.5F, az - z);
                rocket.box(p(rx, ry, rz), 0.05F * s, 0.16F * s, 0.05F * s, aim, Solid.Look.shiny(col));
                rocket.gem(
                        aim.transform(p(0, 0.2F * s, 0)).add(rx, ry, rz),
                        0.06F * s,
                        0.08F * s,
                        aim,
                        Solid.Look.shiny(0xFFEDEDED));
                rocket.draw(v, true);
                for (int j = 0; j < 6; j++) {
                    float g = Math.max(0.0F, f - j * 0.05F);
                    trail.add(
                            x + (ax - x) * g,
                            y + d.height * 0.5F + (ay - y - d.height * 0.5F) * g,
                            z + (az - z) * g,
                            (0.09F - j * 0.012F) * s,
                            0.0F,
                            a(c.light(), 1.0F - j / 6.0F));
                }
                continue;
            }
            float be = te - up;
            if (d.once(8 + k)) {
                KillFx.sound(d, SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F, 0.9F + k * 0.1F);
                KillFx.sound(d, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.5F, 1.0F);
                KillFx.jolt(d, 0.5F * s);
            }
            float fade = 1.0F - span(be, 0.6F, 1.5F);
            if (fade <= 0.0F) continue;
            for (int j = 0; j < 46; j++) {
                float u = h(d, k * 100 + j) * 2.0F - 1.0F, ph = h(d, k * 100 + j + 50) * TAU;
                float rr = (float) Math.sqrt(1.0F - u * u);
                float dist = Show.easeOut(span(be, 0.0F, 0.9F)) * 1.6F * s;
                float sx = ax + rr * cos(ph) * dist, sz = az + rr * sin(ph) * dist;
                float sy = ay + u * dist - be * be * 0.9F * s;
                boolean twinkle = (int) (be * 20.0F + j) % 4 != 0 || be < 0.6F;
                stars.add(sx, sy, sz, 0.07F * s, 0.0F, a(j % 4 == 0 ? -1 : col, fade * (twinkle ? 1.0F : 0.3F)));
            }
            stars.add(ax, ay, az, 0.9F * s * (1.0F - span(be, 0.0F, 0.25F)), 0.0F, a(col, 0.8F));
        }
        trail.draw(v, Show.ORB, 0.0F, 1.0F);
        stars.draw(v, Show.ORB, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 3. hearts

    /** A big heart beats twice over the body and bursts into a fountain of small hearts. */
    private static void hearts(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float cy = y + d.height * 0.6F;
        if (t < 0.55F) {
            float beat = 1.0F + 0.18F * (float) Math.pow(Math.max(0.0F, sin(t * 22.0F)), 4.0);
            float half = 0.5F * s * Show.backOut(span(t, 0.0F, 0.25F)) * beat;
            Solid big = new Solid();
            big.heart(p(x, cy, z), half, half * 0.35F, rot(0.0F, t * 4.0F, 0.0F), Solid.Look.shiny(c.main()));
            big.draw(v, true);
            Show.sprite(v, Show.ORB, x, cy, z, half * 2.0F, 0.0F, a(c.main(), 0.35F), 0.0F, 1.0F);
            Solid.shadow(v, x, y, z, half, cy - y, 0.5F);
            if (d.once(0)) KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 1.6F);
            return;
        }
        if (d.once(1)) {
            KillFx.sound(d, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 1.3F);
            KillFx.sound(d, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 0.8F);
            KillFx.jolt(d, 0.6F * s);
            flash(d, v, x, cy, z, 0.25F, c.main());
        }
        float te = t - 0.55F, out = tail(t, life, 0.6F);
        Solid hearts = new Solid();
        for (int k = 0; k < 30; k++) {
            float a = h(d, k) * TAU, up = 2.0F + h(d, k + 40) * 2.5F, out2 = 0.8F + h(d, k + 80) * 1.4F;
            float px = x + cos(a) * out2 * te * s, pz = z + sin(a) * out2 * te * s;
            float py = cy + (up * te - 1.8F * te * te) * s;
            float wob = sin(te * 6.0F + k) * 0.3F;
            float half = (0.08F + 0.08F * h(d, k + 120)) * s * Show.backOut(span(te, 0.0F, 0.2F));
            if (out < 0.05F) continue;
            py = Math.max(y + half, py);
            hearts.heart(
                    p(px, py, pz),
                    half * out,
                    half * 0.4F * out,
                    rot(wob, te * 3.0F + k, 0.0F),
                    Solid.Look.shiny(k % 3 == 0 ? c.light() : c.main()));
            Solid.shadow(v, px, y, pz, half, py - y, 0.4F * out);
        }
        hearts.draw(v, true);
        Show.groundRing(v, x, y, z, t, 0.55F, 1.4F, 1.8F * s, c.main(), 0.7F);
    }

    // ---------------------------------------------------------------- 4. souls

    /** The soul leaves the body and rises in a spiral, with smaller wisps circling it and a cold glow below. */
    private static void souls(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.SOUL_ESCAPE.value(), 1.0F, 0.8F);
            KillFx.sound(d, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.25F, 1.6F);
        }
        float out = tail(t, life, 0.7F);
        Batch wisps = new Batch(), glow = new Batch();
        float rise = Show.easeIn(span(t, 0.1F, life)) * 3.5F * s;
        float sx = x + sin(t * 3.0F) * 0.25F * s, sz = z + cos(t * 3.0F) * 0.25F * s;
        float sy = y + d.height * 0.6F + rise;
        for (int j = 0; j < 12; j++) {
            float q = j * 0.05F;
            float tx = x + sin((t - q) * 3.0F) * 0.25F * s, tz = z + cos((t - q) * 3.0F) * 0.25F * s;
            float ty = sy - j * 0.12F * s;
            glow.add(tx, ty, tz, (0.25F - j * 0.016F) * s, 0.0F, a(c.main(), 0.5F * out * (1.0F - j / 12.0F)));
        }
        for (int k = 0; k < 7; k++) {
            float a = k * TAU / 7.0F + t * 2.4F, r = (0.5F + 0.2F * sin(t * 2.0F + k)) * s;
            float py = y + d.height * 0.3F + rise * 0.8F + (h(d, k) - 0.3F) * d.height;
            wisps.add(x + cos(a) * r, py, z + sin(a) * r, 0.1F * s, 0.0F, a(c.light(), 0.8F * out));
        }
        glow.draw(v, Show.ORB, 0.0F, 1.0F);
        Show.sprite(v, SOUL, sx, sy, sz, 0.42F * s, sin(t * 2.0F) * 0.15F, a(c.light(), out), 0.0F, 1.0F);
        wisps.draw(v, SOUL, 0.0F, 1.0F);
        Show.flat(v, Show.DISC, x, y + 0.03F, z, 1.2F * s, 0.0F, a(c.deep(), 0.6F * out), 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 5. frost

    /** Ice shards close around the body, hold for a beat, then shatter outward into snow. */
    private static void frost(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float snap = 0.6F;
        Batch shards = new Batch();
        Solid ice = new Solid();
        if (t < snap) {
            if (d.once(0)) KillFx.sound(d, SoundEvents.POWDER_SNOW_STEP, 1.0F, 0.6F);
            for (int k = 0; k < 10; k++) {
                float a = k * TAU / 10.0F + h(d, k) * 0.4F, r = d.width * 0.55F;
                float grow = Show.backOut(span(t, k * 0.03F, k * 0.03F + 0.3F));
                float py = y + (0.2F + h(d, k + 20) * 0.8F) * d.height;
                ice.gem(
                        p(x + cos(a) * r, py, z + sin(a) * r),
                        0.09F * s * grow,
                        0.32F * s * grow,
                        rot((h(d, k + 40) - 0.5F) * 0.8F, a, (h(d, k + 41) - 0.5F) * 0.6F),
                        Solid.Look.glassy(c.light()));
                shards.add(x + cos(a) * r, py, z + sin(a) * r, 0.25F * s * grow, 0.0F, a(c.main(), 0.35F));
            }
            ice.draw(v, false);
            shards.draw(v, Show.ORB, 0.0F, 1.0F);
            Show.flat(
                    v,
                    Fx.Tex.SNOW.id,
                    x,
                    y + 0.03F,
                    z,
                    1.3F * s * span(t, 0.0F, snap),
                    t,
                    a(c.main(), 0.7F),
                    0.5F,
                    0.8F);
            return;
        }
        float te = t - snap, out = tail(t, life, 0.6F);
        if (d.once(1)) {
            KillFx.sound(d, SoundEvents.GLASS_BREAK, 1.0F, 0.8F);
            KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.2F);
            KillFx.jolt(d, 1.0F * s);
            flash(d, v, x, y + d.height * 0.5F, z, 0.35F, c.light());
            sparks(d, world(d, 0, d.height * 0.5, 0), 40, 3.5F, c, Fx.Tex.SNOW);
        }
        for (int k = 0; k < 26; k++) {
            float a = h(d, k + 60) * TAU, sp = (1.5F + h(d, k + 80) * 2.0F) * s;
            float py = y + (0.2F + h(d, k + 20) * 0.8F) * d.height + (2.0F * te - 4.5F * te * te) * s;
            py = Math.max(y + 0.05F, py);
            float sz2 = (0.04F + 0.05F * h(d, k + 99)) * s * out;
            float spin = te * (3.0F + 4.0F * h(d, k + 7));
            ice.gem(
                    p(x + cos(a) * sp * te, py, z + sin(a) * sp * te),
                    sz2,
                    sz2 * 2.4F,
                    rot(spin, a, spin * 0.7F),
                    Solid.Look.glassy(c.light()));
            Solid.shadow(v, x + cos(a) * sp * te, y, z + sin(a) * sp * te, sz2 * 1.5F, py - y, 0.35F * out);
        }
        ice.draw(v, false);
        Show.groundRing(v, x, y, z, t, snap, snap + 0.8F, 2.6F * s, c.main(), 0.9F);
        Show.flat(v, Fx.Tex.SNOW.id, x, y + 0.03F, z, 1.3F * s, snap, a(c.main(), 0.6F * out), 0.5F, 0.6F);
    }

    // ---------------------------------------------------------------- 6. sakura

    /** A whirl of petals wraps the body, climbs, and scatters on the wind. */
    private static void sakura(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.CHERRY_LEAVES_BREAK, 1.0F, 1.0F);
            KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.4F);
        }
        float out = tail(t, life, 0.8F), scatter = span(t, 1.6F, life);
        Solid petals = new Solid();
        for (int k = 0; k < 80; k++) {
            float p = h(d, k), a = h(d, k + 100) * TAU + t * (3.0F + p * 2.0F);
            float r = (0.35F + 0.5F * p + 0.4F * span(t, 0.0F, 1.6F)) * s + scatter * scatter * 3.0F * s * h(d, k + 7);
            float py = y + p * d.height * (0.6F + 0.6F * span(t, 0.0F, 1.6F)) + scatter * 1.2F * s;
            float px = x + cos(a) * r + d.wind.x * scatter * 2.0F * s;
            float pz = z + sin(a) * r + d.wind.z * scatter * 2.0F * s;
            float in = span(t, p * 0.4F, p * 0.4F + 0.2F);
            float size = (0.06F + 0.04F * h(d, k + 200)) * s * in * out;
            if (size < 0.004F) continue;
            petals.feather(
                    p(px, py, pz),
                    size,
                    size * 0.8F,
                    rot(t * 3.0F + k, t * 4.0F + k * 0.7F, t * 2.0F + k),
                    Solid.Look.matte(k % 5 == 0 ? c.light() : c.main()));
            if (k % 3 == 0) Solid.shadow(v, px, y, pz, size * 1.4F, py - y, 0.25F * out);
        }
        petals.draw(v, true);
        Show.flat(v, Show.DISC, x, y + 0.03F, z, 1.4F * s, 0.0F, a(c.main(), 0.35F * out), 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 7. portal

    /** A ring opens on the ground and swallows the body: everything spirals in and down, and the ring snaps shut. */
    private static void portal(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float open = Show.backOut(span(t, 0.0F, 0.45F)) * (1.0F - Show.easeIn(span(t, life - 0.7F, life - 0.25F)));
        if (d.once(0)) KillFx.sound(d, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.6F);
        Show.flat(v, Fx.Tex.RING_NEON.id, x, y + 0.04F, z, 1.4F * s * open, t * 2.5F, a(c.main(), 1.0F), 0.3F, 1.0F);
        Show.flat(v, Fx.Tex.RING_DOTS.id, x, y + 0.05F, z, 1.1F * s * open, -t * 4.0F, a(c.light(), 0.8F), 0.0F, 1.0F);
        Show.flat(v, Show.DISC, x, y + 0.03F, z, 1.3F * s * open, 0.0F, a(c.deep(), 0.9F), 0.7F, 0.6F);
        Batch motes = new Batch();
        for (int k = 0; k < 70; k++) {
            float yn = h(d, k), start = 0.2F + h(d, k + 50) * 1.2F, age = t - start;
            float pull = Show.easeIn(span(age, 0.0F, 1.0F));
            if (pull >= 1.0F) continue;
            float a0 = h(d, k + 100) * TAU, r0 = d.width * 0.5F * (float) Math.sqrt(h(d, k + 150));
            float a = a0 + pull * 7.0F, r = r0 + (1.0F - pull) * 0.0F + pull * 0.6F * s * (1.0F - pull) * 2.0F;
            float py = y + yn * d.height * (1.0F - pull) - pull * 0.2F;
            motes.add(
                    x + cos(a) * r,
                    py,
                    z + sin(a) * r,
                    0.05F * s,
                    0.0F,
                    a(k % 2 == 0 ? c.main() : c.light(), age < 0.0F ? 0.5F : 1.0F - pull * 0.3F));
        }
        motes.draw(v, Show.ORB, 0.0F, 1.0F);
        float shut = t - (life - 0.25F);
        if (shut > 0.0F && d.once(1)) {
            KillFx.sound(d, SoundEvents.ENDER_EYE_DEATH, 1.0F, 0.7F);
            flash(d, v, x, y, z, 0.3F, c.main());
        }
        if (shut > 0.0F) {
            Show.sprite(v, Show.ORB, x, y + 0.1F, z, 1.2F * s * (1.0F - shut / 0.25F), 0.0F, c.light(), 0.0F, 1.0F);
        }
    }

    // ---------------------------------------------------------------- 8. explosion

    /** A white flash, a fireball that rolls up into smoke, a ground shockwave and a spray of sparks. */
    private static void explosion(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float cy = y + d.height * 0.5F;
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 1.0F);
            KillFx.jolt(d, 2.2F * s);
            flash(d, v, x, cy, z, 0.6F, c.light());
            sparks(d, world(d, 0, d.height * 0.5, 0), 50, 7.0F, c, Fx.Tex.SPARK);
        }
        float out = tail(t, life, 0.9F);
        Batch fire = new Batch(), smoke = new Batch();
        for (int k = 0; k < 22; k++) {
            float u = h(d, k) * 2.0F - 1.0F, ph = h(d, k + 30) * TAU, rr = (float) Math.sqrt(1.0F - u * u);
            float dist = Show.easeOut(span(t, 0.0F, 0.5F)) * 1.1F * s;
            float px = x + rr * cos(ph) * dist, pz = z + rr * sin(ph) * dist;
            float py = cy + u * dist * 0.7F + t * 0.8F * s;
            float heat = 1.0F - span(t, 0.1F, 0.8F);
            fire.add(
                    px,
                    py,
                    pz,
                    (0.45F + 0.3F * h(d, k + 60)) * s * (0.5F + t),
                    t + k,
                    a(Fx.lerp(c.main(), c.light(), heat), heat));
            smoke.add(
                    px,
                    py + t * 0.5F * s,
                    pz,
                    (0.5F + 0.4F * h(d, k + 90)) * s * (0.6F + t * 0.8F),
                    t * 0.5F + k,
                    a(0xFF2A2522, 0.75F * span(t, 0.15F, 0.5F) * out));
        }
        smoke.draw(v, Fx.Tex.SMOKE.id, 1.0F, 0.0F);
        fire.draw(v, Fx.Tex.FLAME.id, 0.4F, 1.0F);
        Solid rubble = new Solid();
        int[] earth = {0xFF6B4A2E, 0xFF7E7E7E, 0xFF4E3A26, 0xFF5E8C3A};
        for (int k = 0; k < 16; k++) {
            float a = h(d, k + 700) * TAU,
                    sp = (1.2F + h(d, k + 720) * 2.0F) * s,
                    up = (3.0F + h(d, k + 740) * 3.0F) * s;
            float py = y + 0.2F + up * t - 9.0F * s * t * t;
            float run = py < y ? up / (9.0F * s) : t;
            float px = x + cos(a) * sp * run, pz = z + sin(a) * sp * run;
            py = Math.max(y + 0.06F * s, py);
            float sz = (0.05F + 0.05F * h(d, k + 760)) * s * out;
            if (sz < 0.004F) continue;
            rubble.box(p(px, py, pz), sz, sz, sz, rot(run * 9.0F + k, run * 7.0F, k), Solid.Look.matte(earth[k % 4]));
            Solid.shadow(v, px, y, pz, sz * 1.4F, py - y, 0.5F * out);
        }
        rubble.draw(v, true);
        Show.sprite(v, Show.ORB, x, cy, z, 2.2F * s * (1.0F - span(t, 0.0F, 0.3F)), 0.0F, c.light(), 0.0F, 1.0F);
        Show.groundRing(v, x, y, z, t, 0.0F, 0.7F, 3.5F * s, c.main(), 1.0F);
        Show.flat(v, Show.DISC, x, y + 0.03F, z, 1.4F * s, 0.0F, a(0xFF1A1310, 0.6F * out), 1.0F, 0.0F);
    }

    // ---------------------------------------------------------------- 9. jackpot

    /** A fountain of coins and dollar signs that bounce on the ground, with a chime for every wave. */
    private static void jackpot(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.PLAYER_LEVELUP, 0.7F, 1.4F);
        for (int w = 0; w < 4; w++) {
            if (t > w * 0.25F && d.once(1 + w))
                KillFx.sound(d, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.0F + w * 0.15F);
        }
        float out = tail(t, life, 0.6F);
        Batch bills = new Batch();
        Solid gold = new Solid();
        for (int k = 0; k < 40; k++) {
            float te = t - h(d, k + 500) * 0.9F;
            if (te < 0.0F) continue;
            float a = h(d, k) * TAU, sp = (0.6F + h(d, k + 40) * 1.4F) * s, up = (3.0F + h(d, k + 80) * 2.0F) * s;
            float py = y + d.height * 0.7F + up * te - 6.0F * s * te * te;
            float fall = Math.max(0.0F, te - up / (6.0F * s));
            if (py < y + 0.05F) py = y + 0.05F + Math.abs(sin(fall * 9.0F)) * 0.25F * s * Math.max(0.0F, 1.0F - fall);
            float px = x + cos(a) * sp * Math.min(te, 1.2F), pz = z + sin(a) * sp * Math.min(te, 1.2F);
            if (k % 3 == 0) bills.add(px, py, pz, 0.14F * s, sin(te * 3.0F + k) * 0.4F, a(c.deep(), out));
            else if (out > 0.05F) {
                gold.coin(
                        p(px, py, pz),
                        0.075F * s,
                        0.012F * s,
                        rot(te * 10.0F + k, te * 4.0F, 0.3F),
                        Solid.Look.shiny(c.main()),
                        Solid.Look.shiny(Fx.lerp(c.main(), 0xFF000000, 0.25F)));
                Solid.shadow(v, px, y, pz, 0.07F * s, py - y, 0.4F * out);
            }
        }
        gold.draw(v, true);
        bills.draw(v, Fx.Tex.DOLLAR.id, 1.0F, 0.6F);
        Show.sprite(
                v,
                Fx.Tex.DOLLAR.id,
                x,
                y + d.height + 0.5F * s + t * 0.4F * s,
                z,
                0.4F * s * Show.backOut(span(t, 0.0F, 0.3F)),
                0.0F,
                a(c.main(), out),
                1.0F,
                0.8F);
        Show.groundRing(v, x, y, z, t, 0.0F, 1.0F, 2.0F * s, c.main(), 0.8F);
    }

    // ---------------------------------------------------------------- 10. starfall

    /** Stars streak down from the sky one after another and burst against the body. */
    private static void starfall(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        Batch heads = new Batch(), bursts = new Batch();
        Solid solidStars = new Solid();
        for (int k = 0; k < 7; k++) {
            float go = k * 0.22F, fall = 0.4F, te = t - go;
            if (te < 0.0F) continue;
            float a = h(d, k) * TAU;
            float tx = x + (h(d, k + 10) - 0.5F) * d.width, tz = z + (h(d, k + 20) - 0.5F) * d.width;
            float ty = y + (0.2F + 0.7F * h(d, k + 30)) * d.height;
            float fx = tx + cos(a) * 3.0F * s, fz = tz + sin(a) * 3.0F * s, fy = ty + 5.0F * s;
            if (te < fall) {
                float f = Show.easeIn(te / fall);
                float[] xs = new float[5], ys = new float[5], zs = new float[5];
                for (int j = 0; j < 5; j++) {
                    float g = Math.max(0.0F, f - j * 0.07F);
                    xs[j] = fx + (tx - fx) * g;
                    ys[j] = fy + (ty - fy) * g;
                    zs[j] = fz + (tz - fz) * g;
                }
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.14F * s, a(c.main(), 0.9F), 1.0F);
                heads.add(xs[0], ys[0], zs[0], 0.3F * s, 0.0F, a(c.light(), 0.7F));
                solidStars.star(
                        p(xs[0], ys[0], zs[0]),
                        0.13F * s,
                        0.05F * s,
                        rot(te * 5.0F, te * 7.0F, 0.0F),
                        Solid.Look.shiny(c.main()));
                continue;
            }
            float be = te - fall;
            if (d.once(k)) {
                KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 1.2F + k * 0.08F);
                KillFx.jolt(d, 0.4F * s);
                sparks(d, new Vec3(d.at.x + (tx - x), d.at.y + (ty - y), d.at.z + (tz - z)), 10, 2.5F, c, Fx.Tex.STAR);
            }
            float k2 = 1.0F - span(be, 0.0F, 0.5F);
            bursts.add(tx, ty, tz, 0.6F * s * Show.easeOut(span(be, 0.0F, 0.3F)), be * 3.0F, a(c.light(), k2));
        }
        solidStars.draw(v, true);
        heads.draw(v, Show.ORB, 0.0F, 1.0F);
        bursts.draw(v, STAR, 0.0F, 1.0F);
        Show.groundRing(v, x, y, z, t, 0.6F, 1.8F, 2.4F * s, c.deep(), 0.7F);
    }

    // ---------------------------------------------------------------- 11. fire pillar

    /** A column of fire erupts from under the body, burns, and settles into embers. */
    private static void pillar(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.BLAZE_SHOOT, 1.0F, 0.7F);
            KillFx.sound(d, SoundEvents.FIRECHARGE_USE, 1.0F, 0.8F);
            KillFx.jolt(d, 1.0F * s);
        }
        float grow = Show.easeOut(span(t, 0.0F, 0.35F)), out = tail(t, life, 1.0F);
        float height = (d.height + 2.5F * s) * grow * (0.4F + 0.6F * out);
        Batch flames = new Batch(), core = new Batch();
        for (int k = 0; k < 40; k++) {
            float p = frac(h(d, k) + t * (0.9F + 0.5F * h(d, k + 40)));
            float a = h(d, k + 80) * TAU + t * 2.0F;
            float r = (0.25F + 0.25F * (1.0F - p)) * s;
            float py = y + p * height;
            int col = Fx.lerp(c.light(), c.deep(), p);
            flames.add(
                    x + cos(a) * r,
                    py,
                    z + sin(a) * r,
                    (0.35F - 0.18F * p) * s,
                    sin(t * 3.0F + k) * 0.3F,
                    a(col, (1.0F - p) * out));
        }
        for (int k = 0; k < 6; k++) {
            core.add(x, y + k * height / 6.0F, z, 0.3F * s, 0.0F, a(c.light(), 0.6F * out));
        }
        flames.draw(v, FLAME, 0.0F, 1.0F);
        core.draw(v, Show.ORB, 0.0F, 1.0F);
        Show.flat(v, Fx.Tex.RING_SUN.id, x, y + 0.03F, z, 1.3F * s * grow, t, a(c.main(), out), 0.3F, 1.0F);
        Show.flat(v, Show.DISC, x, y + 0.02F, z, 1.2F * s, 0.0F, a(0xFF1A0E08, 0.7F * out), 1.0F, 0.0F);
        if ((int) (t * 30.0F) % 2 == 0 && t < life - 0.5F) {
            Fx.spawn()
                    .at(world(d, (d.rnd.nextFloat() - 0.5F) * 0.8F * s, d.rnd.nextFloat() * height, 0.0))
                    .vel(d.rnd.nextGaussian() * 0.3, 1.5 + d.rnd.nextDouble(), d.rnd.nextGaussian() * 0.3)
                    .tex(Fx.Tex.GLOW)
                    .size(0.05F * s, 0.0F)
                    .life(0.8F)
                    .drag(1.0F)
                    .twinkle(0.6F)
                    .colour(c.light(), c.main() & 0xFFFFFF);
        }
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    // ---------------------------------------------------------------- 12. dissolve

    /** The body breaks into small glowing squares from the feet up; they drift away on the wind and fade. */
    private static void dissolve(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 0.6F);
        Solid px = new Solid();
        Batch glowPx = new Batch();
        for (int k = 0; k < 140; k++) {
            float yn = h(d, k), free = yn * 0.9F, age = t - free;
            float a0 = h(d, k + 200) * TAU, r0 = (float) Math.sqrt(h(d, k + 400)) * d.width * 0.5F;
            float bx = x + cos(a0) * r0, bz = z + sin(a0) * r0, by = y + yn * d.height;
            int col = k % 3 == 0 ? c.light() : (k % 3 == 1 ? c.main() : c.deep());
            if (age < 0.0F) {
                glowPx.add(bx, by, bz, 0.05F * s, 0.0F, a(col, 0.35F));
                continue;
            }
            float drift = age * age * 1.2F + age * 0.3F;
            float k2 = 1.0F - span(age, 0.8F, 1.8F);
            float cube = 0.035F * s * (1.0F - 0.6F * span(age, 0.0F, 1.8F)) * k2;
            if (cube < 0.003F) continue;
            float qx = bx + d.wind.x * drift * s + sin(age * 4.0F + k) * 0.1F, qy = by + age * 0.5F * s;
            float qz = bz + d.wind.z * drift * s + cos(age * 3.0F + k) * 0.1F;
            px.box(
                    p(qx, qy, qz),
                    cube,
                    cube,
                    cube,
                    rot(age * 3.0F + k, age * 2.0F, k),
                    Solid.Look.shiny(col | 0xFF000000));
            glowPx.add(qx, qy, qz, cube * 2.2F, 0.0F, a(col, 0.3F * k2));
        }
        px.draw(v, true);
        glowPx.draw(v, Show.ORB, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 13. tornado

    /** A funnel of wind and dust spins up around the body, lifts debris and spins away. */
    private static void tornado(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.ELYTRA_FLYING, 0.6F, 1.3F);
        float grow = Show.easeOut(span(t, 0.0F, 0.6F)), out = tail(t, life, 0.8F);
        float drift = Show.easeIn(span(t, 1.8F, life)) * 3.0F * s;
        Batch dust = new Batch();
        Solid rocks = new Solid();
        for (int k = 0; k < 60; k++) {
            float p = h(d, k);
            float hgt = p * (d.height + 2.2F * s) * grow;
            float r = (0.25F + p * p * 1.3F) * s;
            float a = h(d, k + 60) * TAU + t * (6.0F - p * 2.5F);
            float px = x + cos(a) * r + d.wind.x * drift * p, pz = z + sin(a) * r + d.wind.z * drift * p;
            dust.add(px, y + hgt, pz, (0.3F + 0.3F * p) * s, a, a(Fx.lerp(c.main(), c.deep(), p), 0.5F * out));
        }
        for (int k = 0; k < 18; k++) {
            float p = frac(h(d, k + 200) + t * 0.4F);
            float a = h(d, k + 260) * TAU + t * 7.0F;
            float r = (0.3F + p * 1.1F) * s;
            float dx = x + cos(a) * r + d.wind.x * drift * p, dy = y + p * (d.height + 2.0F * s) * grow;
            float dz = z + sin(a) * r + d.wind.z * drift * p;
            if (out > 0.05F) {
                rocks.box(
                        p(dx, dy, dz),
                        0.05F * s * out,
                        0.04F * s * out,
                        0.06F * s * out,
                        rot(t * 5.0F + k, t * 4.0F, k),
                        Solid.Look.matte(k % 2 == 0 ? 0xFF7A5A3A : 0xFF8A8A8A));
                Solid.shadow(v, dx, y, dz, 0.06F * s, dy - y, 0.35F * out);
            }
        }
        rocks.draw(v, true);
        dust.draw(v, Fx.Tex.SMOKE.id, 0.9F, 0.15F);

        Show.flat(
                v,
                Fx.Tex.RING_WAVE.id,
                x,
                y + 0.03F,
                z,
                1.5F * s * grow,
                t * 4.0F,
                a(c.main(), 0.7F * out),
                0.6F,
                0.4F);
    }

    // ---------------------------------------------------------------- 14. moon

    /** The light dims, a great crescent moon rises over the body and the body drifts up into it as stars. */
    private static void moon(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.BELL_RESONATE, 0.8F, 0.6F);
        float in = Show.easeOut(span(t, 0.0F, 0.7F)), out = tail(t, life, 0.8F);
        float reach = KillFx.screenReach(d);
        if (reach > 0.0F) {
            Show.centre(v, x, y + d.height, z);
            ScreenFx.grade(0.3F * in * out * reach, 0.6F * in * out * reach, 0.0F, 0.0F);
        }
        float my = y + d.height + 1.6F * s + in * 0.4F * s;
        Show.sprite(v, Show.ORB, x, my, z, 1.6F * s * in, 0.0F, a(c.deep(), 0.6F * out), 0.0F, 1.0F);
        if (in * out > 0.05F) {
            Solid moon = new Solid();
            Quaternionf turn = rot(0.3F, t * 0.3F, 0.0F);
            moon.sphere(
                    p(x, my, z), 0.55F * s * in, 10, 18, turn, Solid.Look.matte(Fx.lerp(c.main(), 0xFFFFFFFF, 0.3F)));
            for (int k = 0; k < 6; k++) {
                float ca = h(d, k + 900) * TAU, cb = (h(d, k + 920) - 0.5F) * 2.0F;
                float rr = (float) Math.sqrt(1.0F - cb * cb);
                Vector3f dir = new Quaternionf(turn).transform(p(cos(ca) * rr, cb, sin(ca) * rr));
                moon.sphere(
                        dir.mul(0.52F * s * in).add(x, my, z),
                        (0.06F + 0.05F * h(d, k + 940)) * s * in,
                        4,
                        6,
                        new Quaternionf(),
                        Solid.Look.matte(Fx.lerp(c.main(), 0xFF000000, 0.35F)));
            }
            moon.draw(v, true);
        }
        Batch stars = new Batch();
        for (int k = 0; k < 50; k++) {
            float yn = h(d, k), start = 0.4F + yn * 0.6F, age = t - start;
            float a0 = h(d, k + 100) * TAU, r0 = (float) Math.sqrt(h(d, k + 150)) * d.width * 0.5F;
            float f = Show.easeIn(span(age, 0.0F, 1.4F));
            float bx = x + cos(a0) * r0, bz = z + sin(a0) * r0, by = y + yn * d.height;
            float tw = 0.6F + 0.4F * sin(t * 8.0F + k);
            stars.add(
                    bx + (x - bx) * f,
                    by + (my - by) * f,
                    bz + (z - bz) * f,
                    0.06F * s * tw,
                    0.0F,
                    a(c.light(), (age < 0.0F ? 0.4F : 1.0F - f * 0.7F) * out));
        }
        stars.draw(v, STAR, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 15. supernova

    /** The body's light collapses into a point, then blows out as rings and streaks of colour. */
    private static void supernova(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float cy = y + d.height * 0.55F, boom = 0.65F;
        if (d.once(0)) KillFx.sound(d, SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.6F);
        if (t < boom) {
            float f = Show.easeIn(t / boom);
            Batch in = new Batch();
            for (int k = 0; k < 60; k++) {
                float yn = h(d, k), a0 = h(d, k + 60) * TAU, r0 = (float) Math.sqrt(h(d, k + 120)) * d.width * 0.6F;
                float bx = x + cos(a0) * r0, bz = z + sin(a0) * r0, by = y + yn * d.height;
                in.add(bx + (x - bx) * f, by + (cy - by) * f, bz + (z - bz) * f, 0.05F * s, 0.0F, c.light());
            }
            in.draw(v, Show.ORB, 0.0F, 1.0F);
            Show.sprite(v, Show.ORB, x, cy, z, 0.2F * s + f * 0.25F * s, 0.0F, c.light(), 0.0F, 1.0F);
            return;
        }
        float te = t - boom, out = tail(t, life, 0.7F);
        if (d.once(1)) {
            KillFx.sound(d, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.6F);
            KillFx.sound(d, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 0.6F);
            KillFx.jolt(d, 1.6F * s);
            flash(d, v, x, cy, z, 0.8F, c.light());
            sparks(d, world(d, 0, d.height * 0.55, 0), 60, 8.0F, c, Fx.Tex.SPARK);
        }
        for (int r = 0; r < 3; r++) {
            float u = span(te, r * 0.12F, r * 0.12F + 0.9F);
            if (u <= 0.0F || u >= 1.0F) continue;
            float k = (1.0F - u) * (1.0F - u);
            int col = r == 0 ? c.light() : (r == 1 ? c.main() : c.deep());
            Show.sprite(v, Show.RING, x, cy, z, (0.5F + 3.0F * Show.easeOut(u)) * s, 0.0F, a(col, k), 0.0F, 1.0F);
        }
        Show.sprite(v, Show.ORB, x, cy, z, 2.5F * s * (1.0F - span(te, 0.0F, 0.5F)), 0.0F, c.light(), 0.0F, 1.0F);
        float shellU = span(te, 0.0F, 1.1F);
        if (shellU < 1.0F) {
            Solid shell = new Solid();
            shell.sphere(
                    p(x, cy, z),
                    (0.3F + 2.6F * Show.easeOut(shellU)) * s,
                    10,
                    20,
                    rot(0, te, 0),
                    Solid.Look.glassy(a(c.main(), 1.0F - shellU)));
            shell.draw(v, false);
        }
        Batch streak = new Batch();
        for (int k = 0; k < 40; k++) {
            float u = h(d, k + 300) * 2.0F - 1.0F, ph = h(d, k + 340) * TAU, rr = (float) Math.sqrt(1.0F - u * u);
            float dist = Show.easeOut(span(te, 0.0F, 1.2F)) * (1.5F + h(d, k + 380) * 1.5F) * s;
            streak.add(
                    x + rr * cos(ph) * dist,
                    cy + u * dist,
                    z + rr * sin(ph) * dist,
                    0.07F * s,
                    0.0F,
                    a(k % 2 == 0 ? c.main() : c.deep(), out * (1.0F - span(te, 0.6F, 1.6F))));
        }
        streak.draw(v, Show.ORB, 0.0F, 1.0F);
        Show.groundRing(v, x, y, z, te, 0.0F, 1.0F, 3.2F * s, c.main(), 1.0F);
    }

    // ---------------------------------------------------------------- 16. feathers

    /** Wings of light spread from the back and beat once; the body breaks into feathers that drift down. */
    private static void feathers(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.6F);
        float out = tail(t, life, 0.8F);
        float spread = Show.backOut(span(t, 0.0F, 0.4F)) * (1.0F - span(t, 0.8F, 1.3F));
        if (spread > 0.01F) {
            float wy = y + d.height * 0.7F;
            float beat = sin(t * 9.0F) * 0.2F;
            Vector3f l = v.left();
            float w = 0.5F * s * spread;
            Show.sprite(
                    v, WING, x - l.x * w, wy + beat * s, z - l.z * w, w, 0.0F, a(c.light(), 0.6F * spread), 0.0F, 0.8F);
            Show.twice(
                    v.pose(),
                    WING,
                    0.0F,
                    0.8F,
                    e -> mirrored(e, v, x + l.x * w, wy + beat * s, z + l.z * w, w, a(c.light(), 0.6F * spread)));
        }
        Solid f = new Solid();
        for (int k = 0; k < 45; k++) {
            float start = 0.5F + h(d, k) * 0.5F, age = t - start;
            float yn = h(d, k + 50), a0 = h(d, k + 100) * TAU, r0 = (float) Math.sqrt(h(d, k + 150)) * d.width * 0.5F;
            float bx = x + cos(a0) * r0, bz = z + sin(a0) * r0, by = y + yn * d.height;
            if (age < 0.0F) continue;
            float burst = Show.easeOut(span(age, 0.0F, 0.4F)) * 1.2F * s;
            float px = bx + cos(a0) * burst + sin(age * 2.0F + k) * 0.3F * s;
            float pz = bz + sin(a0) * burst + cos(age * 1.7F + k) * 0.3F * s;
            float py = by + burst * 0.6F - age * 0.6F * s;
            if (out < 0.05F) continue;
            float fy = Math.max(y + 0.05F, py);
            f.feather(
                    p(px, fy, pz),
                    0.13F * s,
                    0.04F * s,
                    rot(0.6F + sin(age * 3.0F + k) * 0.7F, age * 1.3F + k, sin(age * 2.0F + k) * 0.4F),
                    Solid.Look.matte(k % 4 == 0 ? c.main() : c.light()));
            Solid.shadow(v, px, y, pz, 0.1F * s, fy - y, 0.4F * out);
        }
        f.draw(v, true);
    }

    /** A camera-facing quad with the texture flipped left to right (the second wing). */
    private static void mirrored(Show.Emit e, Show.View v, float x, float y, float z, float half, int c) {
        Vector3f l = v.left(), u = v.up();
        e.v(x - l.x * half - u.x * half, y - l.y * half - u.y * half, z - l.z * half - u.z * half, 1.0F, 1.0F, c);
        e.v(x + l.x * half - u.x * half, y + l.y * half - u.y * half, z + l.z * half - u.z * half, 0.0F, 1.0F, c);
        e.v(x + l.x * half + u.x * half, y + l.y * half + u.y * half, z + l.z * half + u.z * half, 0.0F, 0.0F, c);
        e.v(x - l.x * half + u.x * half, y - l.y * half + u.y * half, z - l.z * half + u.z * half, 1.0F, 0.0F, c);
    }

    // ---------------------------------------------------------------- 17. neon

    /** Neon rings climb the body one after another, widening and changing colour, and fly off the top. */
    private static void neon(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.5F);
        int[] cols = {c.main(), c.deep(), c.light()};
        for (int k = 0; k < 9; k++) {
            float te = t - k * 0.13F;
            if (te < 0.0F) continue;
            float u = span(te, 0.0F, 1.2F);
            if (u >= 1.0F) continue;
            float py = y + Show.easeIn(u) * (d.height + 1.4F * s);
            float r = (0.45F + 0.9F * u) * s;
            float k2 = (1.0F - u) * Show.smooth(te / 0.1F);
            if (k2 > 0.3F) {
                Solid ring = new Solid();
                ring.torus(
                        p(x, py, z),
                        r,
                        0.03F * s,
                        rot(0.12F * sin(te * 3.0F + k), te, 0.0F),
                        Solid.Look.shiny(Fx.lerp(cols[k % 3], 0xFFFFFFFF, 0.2F)));
                ring.draw(v, true);
            }
            Show.flat(v, Fx.Tex.RING_NEON.id, x, py, z, r * 1.08F, te * 3.0F, a(cols[k % 3], k2), 0.0F, 1.0F);
        }
        Show.flat(v, Show.DISC, x, y + 0.03F, z, 1.2F * s, 0.0F, a(c.main(), 0.4F * tail(t, life, 0.6F)), 0.0F, 1.0F);
        if (t > 1.0F && d.once(1)) KillFx.sound(d, SoundEvents.BEACON_DEACTIVATE, 0.7F, 1.8F);
    }

    // ---------------------------------------------------------------- 18. bubbles

    /** Bubbles stream up out of the body, wobbling, and pop one by one into droplets. */
    private static void bubbles(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) KillFx.sound(d, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.0F, 1.0F);
        Batch film = new Batch(), drops = new Batch();
        Solid glass = new Solid();
        for (int k = 0; k < 36; k++) {
            float start = h(d, k) * 0.8F, popAt = 1.0F + h(d, k + 40) * 1.4F, age = t - start;
            if (age < 0.0F) continue;
            float a = h(d, k + 80) * TAU, r = (float) Math.sqrt(h(d, k + 120)) * d.width * 0.6F;
            float px = x + cos(a) * r + sin(age * 3.0F + k) * 0.12F * s;
            float pz = z + sin(a) * r + cos(age * 2.5F + k) * 0.12F * s;
            float py = y + h(d, k + 160) * d.height * 0.8F + age * (0.8F + 0.5F * h(d, k + 200)) * s;
            float half = (0.08F + 0.1F * h(d, k + 240)) * s * Show.backOut(span(age, 0.0F, 0.25F));
            int col = Fx.lerp(c.main(), c.deep(), h(d, k + 280));
            if (age < popAt) {
                glass.sphere(
                        p(px, py, pz), half, 6, 10, rot(0, age, 0), Solid.Look.glassy(Fx.lerp(col, 0xFFFFFFFF, 0.3F)));
                film.add(
                        px - v.left().x * half * 0.35F,
                        py + half * 0.4F,
                        pz - v.left().z * half * 0.35F,
                        half * 0.25F,
                        0.0F,
                        a(-1, 0.8F));
                continue;
            }
            float pe = age - popAt;
            if (pe < 0.06F && d.once(1 + k % 30))
                KillFx.sound(d, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.5F, 1.0F + h(d, k) * 0.6F);
            float u = span(pe, 0.0F, 0.35F);
            if (u >= 1.0F) continue;
            for (int j = 0; j < 6; j++) {
                float b = j * TAU / 6.0F + k;
                float dd = half * (1.0F + 2.5F * u);
                drops.add(
                        px + v.left().x * cos(b) * dd,
                        py + sin(b) * dd - u * u * 0.2F * s,
                        pz + v.left().z * cos(b) * dd,
                        0.025F * s,
                        0.0F,
                        a(c.light(), 1.0F - u));
            }
        }
        glass.draw(v, false);
        film.draw(v, Show.ORB, 0.0F, 1.0F);
        drops.draw(v, Show.ORB, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- 19. plasma

    /** Orbs of plasma circle the body and close in, arcing to each other, then discharge in one blast. */
    private static void plasma(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        float cy = y + d.height * 0.55F, hit = 0.9F;
        if (d.once(0)) KillFx.sound(d, SoundEvents.BEACON_AMBIENT, 1.0F, 2.0F);
        if (t < hit) {
            float close = Show.easeIn(t / hit);
            float[][] p = new float[5][];
            Batch orbs = new Batch();
            Solid shells = new Solid();
            for (int k = 0; k < 5; k++) {
                float a = k * TAU / 5.0F + t * 5.0F, r = (1.3F - 1.1F * close) * s;
                float py = cy + sin(t * 4.0F + k * 1.3F) * 0.4F * s * (1.0F - close);
                p[k] = new float[] {x + cos(a) * r, py, z + sin(a) * r};
                orbs.add(p[k][0], p[k][1], p[k][2], 0.12F * s, 0.0F, a(c.light(), 1.0F));
                orbs.add(p[k][0], p[k][1], p[k][2], 0.4F * s, 0.0F, a(c.main(), 0.45F));
                shells.sphere(
                        p(p[k][0], p[k][1], p[k][2]),
                        0.17F * s,
                        6,
                        10,
                        rot(t * 3.0F, t * 2.0F, 0),
                        Solid.Look.glassy(c.main()));
            }
            orbs.draw(v, Show.ORB, 0.0F, 1.0F);
            shells.draw(v, false);
            Random r = new Random(d.seed + (long) (t * 18.0F));
            for (int k = 0; k < 5; k++) {
                float[] a0 = p[k], b0 = p[(k + 1) % 5];
                float[] xs = new float[6], ys = new float[6], zs = new float[6];
                for (int j = 0; j < 6; j++) {
                    float f = j / 5.0F, jit = (j == 0 || j == 5) ? 0.0F : 0.15F * s;
                    xs[j] = a0[0] + (b0[0] - a0[0]) * f + (r.nextFloat() - 0.5F) * jit;
                    ys[j] = a0[1] + (b0[1] - a0[1]) * f + (r.nextFloat() - 0.5F) * jit;
                    zs[j] = a0[2] + (b0[2] - a0[2]) * f + (r.nextFloat() - 0.5F) * jit;
                }
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.08F * s, a(c.deep(), 0.9F * close), 1.0F);
            }
            return;
        }
        float te = t - hit, out = tail(t, life, 0.6F);
        if (d.once(1)) {
            KillFx.sound(d, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
            KillFx.jolt(d, 1.5F * s);
            flash(d, v, x, cy, z, 0.5F, c.deep());
            sparks(d, world(d, 0, d.height * 0.55, 0), 50, 6.0F, c, Fx.Tex.SPARK);
        }
        Show.sprite(v, Show.ORB, x, cy, z, 2.0F * s * (1.0F - span(te, 0.0F, 0.4F)), 0.0F, c.light(), 0.0F, 1.0F);
        Show.sprite(
                v,
                Fx.Tex.SHOCK.id,
                x,
                cy,
                z,
                (0.6F + 2.4F * Show.easeOut(span(te, 0.0F, 0.6F))) * s,
                te,
                a(c.main(), (1.0F - span(te, 0.0F, 0.6F)) * out),
                0.0F,
                1.0F);
        Show.groundRing(v, x, y, z, te, 0.0F, 0.8F, 2.8F * s, c.deep(), 1.0F);
    }

    // ---------------------------------------------------------------- 20. runes

    /** A rune circle burns into the ground, light columns rise around it, and the body is sealed away in a flash. */
    private static void runes(
            KillFx.Death d, float t, Show.View v, Show.Pal c, float x, float y, float z, float s, float life) {
        if (d.once(0)) {
            KillFx.sound(d, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 0.8F);
            KillFx.sound(d, SoundEvents.EVOKER_CAST_SPELL, 0.7F, 1.2F);
        }
        float open = Show.backOut(span(t, 0.0F, 0.5F)), out = tail(t, life, 0.7F), seal = 1.6F;
        Show.flat(v, RUNES, x, y + 0.04F, z, 1.6F * s * open, t * 0.8F, a(c.main(), out), 0.2F, 1.0F);
        Show.flat(
                v,
                RUNES,
                x,
                y + d.height + 0.4F * s,
                z,
                0.7F * s * open,
                -t * 1.4F,
                a(c.deep(), 0.8F * out),
                0.0F,
                1.0F);
        for (int k = 0; k < 6; k++) {
            float a = k * TAU / 6.0F + t * 0.8F, r = 1.1F * s * open;
            float hgt = (d.height + 0.6F * s) * span(t, 0.2F + k * 0.08F, 0.6F + k * 0.08F);
            if (hgt <= 0.01F) continue;
            float[] xs = {x + cos(a) * r, x + cos(a) * r, x + cos(a) * r};
            float[] zs = {z + sin(a) * r, z + sin(a) * r, z + sin(a) * r};
            float[] ys = {y, y + hgt * 0.5F, y + hgt};
            Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.18F * s, a(c.light(), 0.8F * out), 1.0F);
        }
        Batch motes = new Batch();
        for (int k = 0; k < 40; k++) {
            float yn = h(d, k), a0 = h(d, k + 40) * TAU, r0 = (float) Math.sqrt(h(d, k + 80)) * d.width * 0.5F;
            float lift = Show.easeIn(span(t, 0.6F, seal)) * 0.6F * s;
            motes.add(
                    x + cos(a0) * r0,
                    y + yn * d.height + lift + sin(t * 3.0F + k) * 0.05F,
                    z + sin(a0) * r0,
                    0.05F * s,
                    0.0F,
                    a(c.light(), (1.0F - span(t, seal, seal + 0.2F)) * 0.9F));
        }
        motes.draw(v, Show.ORB, 0.0F, 1.0F);
        Solid stones = new Solid();
        for (int k = 0; k < 4; k++) {
            float a = k * TAU / 4.0F - t * 0.9F, r = 1.25F * s * open;
            float sy =
                    y + 0.5F * s + sin(t * 2.0F + k) * 0.12F * s + Show.easeIn(span(t, seal - 0.3F, seal)) * 1.5F * s;
            float k2 = 1.0F - span(t, seal, seal + 0.15F);
            if (k2 <= 0.01F) continue;
            stones.box(
                    p(x + cos(a) * r, sy, z + sin(a) * r),
                    0.09F * s * k2,
                    0.14F * s * k2,
                    0.05F * s * k2,
                    rot(0.2F * sin(t + k), -a, 0.15F),
                    Solid.Look.matte(0xFF5A5866));
            Show.sprite(
                    v,
                    Show.ORB,
                    x + cos(a) * r,
                    sy,
                    z + sin(a) * r,
                    0.25F * s * k2,
                    0.0F,
                    a(c.main(), 0.5F * k2),
                    0.0F,
                    1.0F);
            Solid.shadow(v, x + cos(a) * r, y, z + sin(a) * r, 0.12F * s, sy - y, 0.5F * k2);
        }
        stones.draw(v, true);
        if (t >= seal) {
            float te = t - seal;
            if (d.once(1)) {
                KillFx.sound(d, SoundEvents.ILLUSIONER_CAST_SPELL, 1.0F, 0.9F);
                KillFx.jolt(d, 1.0F * s);
                flash(d, v, x, y + d.height * 0.5F, z, 0.45F, c.main());
            }
            float[] xs = {x, x, x}, zs = {z, z, z}, ys = {y, y + 3.0F * s, y + 6.0F * s};
            float k2 = 1.0F - span(te, 0.0F, 0.6F);
            Show.line(v, Show.BEAM, xs, ys, zs, 1.2F * s * k2, a(c.light(), k2), 1.0F);
            Show.groundRing(v, x, y, z, te, 0.0F, 0.8F, 2.6F * s, c.main(), 1.0F);
        }
    }
}
