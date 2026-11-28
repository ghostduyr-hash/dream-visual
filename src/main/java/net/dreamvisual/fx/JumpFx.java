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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The 3D jump circles: twenty animated rings built from lit solids ({@link Solid}) and glow. Each ring is drawn from its
 * age alone, so it plays the same in the world and in the studio.
 */
final class JumpFx {
    static final String[] NAMES = {
        "Кристальный круг", "Ледяные шипы", "Лотос", "Монеты", "Сердечки",
        "Звёзды", "Кубы", "Ударная волна", "Гироскоп", "Пузыри",
        "Перья", "Руны", "Пламя", "Молнии", "Портал",
        "Рябь", "Шестерня", "Пирамиды", "ДНК", "Сверхновая"
    };
    private static final List<String> LIST = Arrays.asList(NAMES);
    private static final float TAU = (float) Math.PI * 2.0F;
    private static final Identifier RUNES = Identifier.fromNamespaceAndPath("dream", "textures/targetesp/runes.png");
    private static final Identifier FLAME = Identifier.fromNamespaceAndPath("dream", "textures/targetesp/flame.png");
    private static final List<Ring> WORLD = new ArrayList<>();
    private static final List<Ring> STUDIO = new ArrayList<>();

    private record Ring(
            int style,
            Vec3 at,
            int colour,
            float radius,
            float life,
            boolean spin,
            boolean studio,
            long start,
            long seed) {}

    private JumpFx() {}

    private static long now(boolean studio) {
        return studio ? Studio.clockMs() : System.currentTimeMillis();
    }

    /** Starts a ring if the style is one of ours; false leaves it to the older styles. */
    static boolean spawn(String style, Vec3 at, int c, float radius, float life, boolean spin, boolean studio) {
        int i = LIST.indexOf(style);
        if (i < 0) return false;
        List<Ring> list = studio ? STUDIO : WORLD;
        list.add(new Ring(
                i,
                at,
                c | 0xFF000000,
                radius,
                Math.max(0.6F, life * 1.4F),
                spin,
                studio,
                now(studio),
                new Random().nextLong()));
        while (list.size() > 6) list.remove(0);
        return true;
    }

    static void world(PoseStack ps) {
        if (WORLD.isEmpty() || Minecraft.getInstance().level == null) return;
        draw(WORLD, Show.view(ps));
    }

    static void studio(Show.View v) {
        if (!STUDIO.isEmpty()) draw(STUDIO, v);
    }

    static void clearStudio() {
        STUDIO.clear();
    }

    private static void draw(List<Ring> rings, Show.View v) {
        Iterator<Ring> it = rings.iterator();
        while (it.hasNext()) {
            Ring r = it.next();
            float age = (now(r.studio()) - r.start()) / 1000.0F;
            if (age > r.life() || age < -0.05F) {
                it.remove();
                continue;
            }
            draw(r, Math.max(0.0F, age), v);
        }
    }

    // ---------------------------------------------------------------- helpers

    private static float h(Ring r, int i) {
        long x = r.seed() * -7046029254386353131L + (long) i * -4417276706812531889L;
        x ^= x >>> 31;
        x *= -4658895280553007687L;
        x ^= x >>> 29;
        return (float) (x >>> 40) / 1.6777216E7F;
    }

    private static float span(float t, float a, float b) {
        return Show.clamp((t - a) / (b - a));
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

    private static int a(int c, float k) {
        return Show.alpha(c, k);
    }

    private static int light(int c) {
        return Fx.lerp(c | 0xFF000000, 0xFFFFFFFF, 0.45F);
    }

    private static int deep(int c) {
        return Fx.lerp(c | 0xFF000000, 0xFF000000, 0.35F);
    }

    /** The soft coloured pool on the ground that every style stands in. */
    private static void pool(Show.View v, float x, float y, float z, float r, int c, float k) {
        Show.flat(v, Fx.Tex.GLOW.id, x, y + 0.005F, z, r, 0.0F, a(c, 0.45F * k), 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- styles

    private static void draw(Ring r, float age, Show.View v) {
        float x = v.x(r.at().x), y = v.y(r.at().y), z = v.z(r.at().z);
        float t = age / r.life(), R = r.radius(), out = 1.0F - Show.smooth((t - 0.65F) / 0.35F);
        float turn = r.spin() ? age * 1.6F : 0.0F;
        int c = r.colour();
        Solid s = new Solid();
        boolean opaque = true;
        switch (r.style()) {
            case 0 -> { // crystal circle: glass gems rise from the ground and sink back
                for (int i = 0; i < 8; i++) {
                    float a = i * TAU / 8.0F + turn, rise = Show.backOut(span(t, i * 0.03F, i * 0.03F + 0.3F)) * out;
                    s.gem(
                            p(x + cos(a) * R, y + 0.18F * rise, z + sin(a) * R),
                            0.06F * rise,
                            0.2F * rise,
                            rot(0.0F, a + age * 2.0F, 0.0F),
                            Solid.Look.glassy(light(c)));
                    Show.sprite(
                            v, Show.ORB, x + cos(a) * R, y + 0.15F, z + sin(a) * R, 0.2F * rise, 0, a(c, 0.5F), 0, 1);
                }
                opaque = false;
                pool(v, x, y, z, R * 1.2F, c, out);
            }
            case 1 -> { // ice spikes: a wave of spikes bursts outward from the feet
                for (int k = 0; k < 2; k++) {
                    for (int i = 0; i < 12; i++) {
                        float a = i * TAU / 12.0F + k * 0.26F, w = span(t, k * 0.12F, k * 0.12F + 0.25F);
                        float rr = R * (0.45F + 0.55F * k) * Show.easeOut(w);
                        float hgt = (0.32F - 0.1F * k) * Show.backOut(w) * out;
                        if (hgt <= 0.005F) continue;
                        Quaternionf lean = new Quaternionf().rotateY(-a).rotateZ(-0.35F);
                        s.gem(
                                p(x + cos(a) * rr, y + hgt * 0.4F, z + sin(a) * rr),
                                hgt * 0.25F,
                                hgt,
                                lean,
                                Solid.Look.glassy(Fx.lerp(c, 0xFFE8F6FF, 0.5F)));
                    }
                }
                opaque = false;
                pool(v, x, y, z, R * 1.3F, c, out);
            }
            case 2 -> { // lotus: petals unfold from closed to open around the feet
                float open = Show.easeOut(span(t, 0.0F, 0.45F)) * out;
                for (int i = 0; i < 10; i++) {
                    float a = i * TAU / 10.0F + turn * 0.3F;
                    float tilt = 0.2F + 1.2F * open;
                    float rr = R * (0.25F + 0.45F * open);
                    Quaternionf q =
                            new Quaternionf().rotateY(-a + (float) Math.PI / 2).rotateX(tilt);
                    s.feather(
                            p(x + cos(a) * rr, y + 0.12F, z + sin(a) * rr),
                            0.22F * R * Math.max(0.2F, out),
                            0.12F * R,
                            q,
                            Solid.Look.matte(i % 2 == 0 ? c : light(c)));
                }
                pool(v, x, y, z, R, c, out);
            }
            case 3 -> { // coins: gold coins orbit, flip, and rise in a spiral
                for (int i = 0; i < 10; i++) {
                    float a = i * TAU / 10.0F + age * 3.0F;
                    float rr = R * (0.6F + 0.4F * t), lift = 0.2F + t * 0.9F;
                    if (out < 0.05F) continue;
                    s.coin(
                            p(x + cos(a) * rr, y + lift, z + sin(a) * rr),
                            0.08F * R * out,
                            0.012F * R,
                            rot(age * 8.0F + i, a, 0.0F),
                            Solid.Look.shiny(0xFFFFCC33),
                            Solid.Look.shiny(0xFFC8921A));
                    Solid.shadow(v, x + cos(a) * rr, y, z + sin(a) * rr, 0.08F * R, lift, 0.4F * out);
                }
            }
            case 4 -> { // hearts: puffy hearts float up from the ring, turning
                for (int i = 0; i < 8; i++) {
                    float a = i * TAU / 8.0F + turn;
                    float lift = Show.easeOut(t) * 1.1F + 0.1F;
                    float k = Show.backOut(span(t, 0.0F, 0.25F)) * out;
                    if (k <= 0.02F) continue;
                    s.heart(
                            p(x + cos(a) * R, y + lift + sin(age * 4.0F + i) * 0.05F, z + sin(a) * R),
                            0.12F * k,
                            0.05F * k,
                            rot(0.0F, age * 3.0F + i, 0.0F),
                            Solid.Look.shiny(i % 2 == 0 ? c : light(c)));
                    Solid.shadow(v, x + cos(a) * R, y, z + sin(a) * R, 0.1F, lift, 0.35F * out);
                }
            }
            case 5 -> { // stars: stars leap from the feet in arcs and land on the ring
                for (int i = 0; i < 6; i++) {
                    float a = i * TAU / 6.0F + turn, f = span(t, 0.0F, 0.55F);
                    float rr = R * Show.easeOut(f), lift = 0.9F * f * (1.0F - f) * 4.0F * 0.35F + 0.08F;
                    if (out < 0.05F) continue;
                    s.star(
                            p(x + cos(a) * rr, y + lift, z + sin(a) * rr),
                            0.12F * out,
                            0.04F * out,
                            rot(age * 5.0F, a + age * 2.0F, 0.0F),
                            Solid.Look.shiny(light(c)));
                    Solid.shadow(v, x + cos(a) * rr, y, z + sin(a) * rr, 0.1F, lift, 0.4F * out);
                }
                pool(v, x, y, z, R * 1.1F, c, out);
            }
            case 6 -> { // cubes: blocks pop out of the ground, tumble up and fall
                for (int i = 0; i < 16; i++) {
                    float a = i * TAU / 16.0F + h(r, i) * 0.3F, up = 1.4F + h(r, i + 20) * 1.2F;
                    float tt = age, lift = Math.max(0.0F, up * tt - 4.5F * tt * tt);
                    float rr = R * (0.7F + 0.5F * span(t, 0.0F, 1.0F));
                    float sz = 0.06F * R * out;
                    if (sz < 0.004F) continue;
                    s.box(
                            p(x + cos(a) * rr, y + sz + lift, z + sin(a) * rr),
                            sz,
                            sz,
                            sz,
                            rot(tt * 6.0F + i, tt * 4.0F, 0),
                            Solid.Look.shiny(i % 3 == 0 ? light(c) : c));
                    Solid.shadow(v, x + cos(a) * rr, y, z + sin(a) * rr, sz * 1.5F, lift, 0.5F * out);
                }
            }
            case 7 -> { // shockwave: a glossy tube ring rushes outward and thins
                float u = Show.easeOut(t);
                s.torus(
                        p(x, y + 0.06F, z),
                        R * (0.15F + 1.1F * u),
                        0.06F * R * (1.0F - u) + 0.006F,
                        rot(0, turn, 0),
                        Solid.Look.shiny(light(c)));
                Show.flat(v, Fx.Tex.RING_SOFT.id, x, y + 0.02F, z, R * (0.2F + 1.2F * u), 0, a(c, 1.0F - u), 0, 1);
            }
            case 8 -> { // gyroscope: two rings spin around each other around the legs and lift away
                float lift = 0.5F + Show.easeIn(t) * 1.2F;
                float k = Show.backOut(span(t, 0.0F, 0.25F)) * out;
                if (k > 0.02F) {
                    s.torus(
                            p(x, y + lift, z),
                            0.55F * R * k,
                            0.03F * R,
                            rot(age * 4.0F, age * 2.0F, 0),
                            Solid.Look.shiny(c));
                    s.torus(
                            p(x, y + lift, z),
                            0.45F * R * k,
                            0.03F * R,
                            rot((float) Math.PI / 2 + age * 3.0F, 0, age * 5.0F),
                            Solid.Look.shiny(light(c)));
                    Show.sprite(v, Show.ORB, x, y + lift, z, 0.5F * R * k, 0, a(c, 0.5F), 0, 1);
                    Solid.shadow(v, x, y, z, 0.4F * R, lift, 0.4F * out);
                }
            }
            case 9 -> { // bubbles: glass bubbles rise from the ring and wobble
                for (int i = 0; i < 10; i++) {
                    float a = i * TAU / 10.0F + h(r, i), lift = t * (0.8F + 0.6F * h(r, i + 30)) + 0.1F;
                    float k = Show.backOut(span(t, 0.0F, 0.2F)) * out;
                    float rad = (0.06F + 0.06F * h(r, i + 60)) * k;
                    if (rad <= 0.005F) continue;
                    float bx = x + cos(a) * R + sin(age * 3.0F + i) * 0.05F, bz = z + sin(a) * R;
                    s.sphere(
                            p(bx, y + lift, bz),
                            rad,
                            6,
                            10,
                            rot(0, age, 0),
                            Solid.Look.glassy(Fx.lerp(c, 0xFFFFFFFF, 0.35F)));
                    Show.sprite(
                            v,
                            Show.ORB,
                            bx - v.left().x * rad * 0.35F,
                            y + lift + rad * 0.4F,
                            bz - v.left().z * rad * 0.35F,
                            rad * 0.3F,
                            0,
                            a(-1, 0.8F * k),
                            0,
                            1);
                }
                opaque = false;
            }
            case 10 -> { // feathers: a puff of feathers bursts out and drifts down
                for (int i = 0; i < 14; i++) {
                    float a = i * TAU / 14.0F + h(r, i) * 0.4F, f = Show.easeOut(span(t, 0.0F, 0.35F));
                    float rr = R * (0.2F + 0.9F * f), lift = Math.max(0.05F, 0.7F * f - 0.6F * span(t, 0.35F, 1.0F));
                    if (out < 0.05F) continue;
                    s.feather(
                            p(x + cos(a) * rr, y + lift, z + sin(a) * rr),
                            0.14F * R,
                            0.04F * R,
                            rot(0.8F + sin(age * 3.0F + i) * 0.5F, a + age, sin(age * 2.0F + i) * 0.4F),
                            Solid.Look.matte(i % 3 == 0 ? c : 0xFFF4F1EA));
                    Solid.shadow(v, x + cos(a) * rr, y, z + sin(a) * rr, 0.08F, lift, 0.35F * out);
                }
            }
            case 11 -> { // runes: a rune circle turns on the ground while stones float up around it
                float open = Show.backOut(span(t, 0.0F, 0.3F)) * out;
                Show.flat(v, RUNES, x, y + 0.02F, z, R * 1.1F * open, turn + age, a(c, 1.0F), 0.2F, 1.0F);
                for (int i = 0; i < 4; i++) {
                    float a = i * TAU / 4.0F - age * 1.5F, lift = 0.15F + 0.4F * Show.easeOut(t);
                    if (open <= 0.05F) continue;
                    s.box(
                            p(x + cos(a) * R, y + lift, z + sin(a) * R),
                            0.05F * open,
                            0.08F * open,
                            0.03F * open,
                            rot(0.2F, -a, 0.15F),
                            Solid.Look.matte(0xFF5A5866));
                    Solid.shadow(v, x + cos(a) * R, y, z + sin(a) * R, 0.08F, lift, 0.4F * out);
                }
            }
            case 12 -> { // flame: a ring of fire flares up and dies down
                float k = Show.backOut(span(t, 0.0F, 0.2F)) * out;
                for (int i = 0; i < 14; i++) {
                    float a = i * TAU / 14.0F + turn * 0.5F;
                    float hh = (0.25F + 0.12F * sin(age * 12.0F + i * 2.1F)) * k;
                    float fx = x + cos(a) * R, fz = z + sin(a) * R;
                    Show.sprite(v, FLAME, fx, y + hh, fz, hh, 0, a(Fx.lerp(c, 0xFFFF8A2A, 0.4F), k), 0, 1);
                    Show.sprite(v, FLAME, fx, y + hh * 0.6F, fz, hh * 0.5F, 0, a(light(c), k), 0, 1);
                }
                pool(v, x, y, z, R * 1.3F, Fx.lerp(c, 0xFFFF8A2A, 0.4F), out);
                opaque = false;
            }
            case 13 -> { // lightning: bolts jump from the feet to the ring, flickering
                Random rnd = new Random(r.seed() + (long) (age * 20.0F));
                for (int i = 0; i < 6; i++) {
                    if (rnd.nextFloat() < 0.3F) continue;
                    float a = i * TAU / 6.0F + turn;
                    float[] xs = new float[6], ys = new float[6], zs = new float[6];
                    for (int j = 0; j < 6; j++) {
                        float f = j / 5.0F, jit = (j == 0 || j == 5) ? 0 : 0.1F * R;
                        xs[j] = x + cos(a) * R * f + (rnd.nextFloat() - 0.5F) * jit;
                        ys[j] = y + 0.05F + 0.25F * sin(f * (float) Math.PI) + (rnd.nextFloat() - 0.5F) * jit;
                        zs[j] = z + sin(a) * R * f + (rnd.nextFloat() - 0.5F) * jit;
                    }
                    Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.08F, a(c, out), 1.0F);
                    Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.03F, a(-1, out), 1.0F);
                }
                Show.flat(v, Fx.Tex.RING_NEON.id, x, y + 0.02F, z, R, turn, a(c, out), 0, 1);
                opaque = false;
            }
            case 14 -> { // portal: a neon gate opens under the feet and pulls sparks into it
                float open = Show.backOut(span(t, 0.0F, 0.3F)) * out;
                Show.flat(v, Show.DISC, x, y + 0.01F, z, R * open, 0, a(deep(c), 0.9F), 0.8F, 0.4F);
                s.torus(p(x, y + 0.04F, z), R * open, 0.035F * R, rot(0, -age * 2.0F, 0), Solid.Look.shiny(c));
                for (int i = 0; i < 18; i++) {
                    float f = (age * 0.8F + h(r, i)) % 1.0F;
                    float a = h(r, i + 50) * TAU + f * 5.0F, rr = R * 1.4F * (1.0F - f);
                    Show.sprite(
                            v,
                            Show.ORB,
                            x + cos(a) * rr,
                            y + 0.05F + 0.4F * (1 - f),
                            z + sin(a) * rr,
                            0.04F,
                            0,
                            a(light(c), out * f),
                            0,
                            1);
                }
            }
            case 15 -> { // ripple: three glassy ripples run out across the ground like water
                for (int k = 0; k < 3; k++) {
                    float u = span(t, k * 0.15F, k * 0.15F + 0.75F);
                    if (u <= 0.0F || u >= 1.0F) continue;
                    s.torus(
                            p(x, y + 0.03F, z),
                            R * (0.15F + 1.1F * Show.easeOut(u)),
                            0.035F * (1.0F - u) + 0.005F,
                            rot(0, 0, 0),
                            Solid.Look.glassy(a(Fx.lerp(c, 0xFFFFFFFF, 0.3F), 1.0F - u)));
                }
                opaque = false;
                pool(v, x, y, z, R * 1.2F, c, out * 0.6F);
            }
            case 16 -> { // gear: a cog turns under the feet and rises a little
                float k = Show.backOut(span(t, 0.0F, 0.25F)) * out, lift = 0.08F + 0.15F * t;
                if (k > 0.02F) {
                    Quaternionf q = rot(0, age * 2.5F, 0);
                    s.torus(p(x, y + lift, z), R * 0.7F * k, 0.06F * R * k, q, Solid.Look.shiny(c));
                    for (int i = 0; i < 12; i++) {
                        float a = i * TAU / 12.0F;
                        Vector3f at =
                                new Quaternionf(q).transform(p(cos(a) * R * 0.82F * k, 0, sin(a) * R * 0.82F * k));
                        s.box(
                                at.add(x, y + lift, z),
                                0.06F * R * k,
                                0.05F * R * k,
                                0.05F * R * k,
                                new Quaternionf(q).rotateY(-a),
                                Solid.Look.shiny(deep(c)));
                    }
                    Solid.shadow(v, x, y, z, R, lift, 0.4F * out);
                }
            }
            case 17 -> { // pyramids: squat gems rise on the ring and tilt outward as they turn
                for (int i = 0; i < 6; i++) {
                    float a = i * TAU / 6.0F + turn, k = Show.backOut(span(t, i * 0.04F, i * 0.04F + 0.3F)) * out;
                    if (k <= 0.02F) continue;
                    s.gem(
                            p(x + cos(a) * R, y + 0.12F * k, z + sin(a) * R),
                            0.11F * k,
                            0.13F * k,
                            new Quaternionf().rotateY(-a).rotateZ(-0.3F * k).rotateY(age * 2.0F),
                            Solid.Look.shiny(i % 2 == 0 ? c : light(c)));
                }
                pool(v, x, y, z, R * 1.2F, c, out);
            }
            case 18 -> { // DNA: two strands of cubes wind up around the player
                for (int j = 0; j < 10; j++) {
                    float hy = y + 0.1F + j * 0.18F * Show.easeOut(span(t, 0.0F, 0.5F));
                    for (int strand = 0; strand < 2; strand++) {
                        float a = age * 3.0F + j * 0.6F + strand * (float) Math.PI;
                        float k = out * span(t, j * 0.03F, j * 0.03F + 0.2F);
                        if (k <= 0.02F) continue;
                        s.box(
                                p(x + cos(a) * R * 0.6F, hy, z + sin(a) * R * 0.6F),
                                0.035F * k,
                                0.035F * k,
                                0.035F * k,
                                rot(age * 3.0F + j, age * 2.0F, 0),
                                Solid.Look.shiny(strand == 0 ? c : light(c)));
                    }
                }
            }
            default -> { // supernova: a flash at the feet and a glass dome that blows outward
                float u = Show.easeOut(span(t, 0.0F, 0.7F));
                Show.sprite(v, Show.ORB, x, y + 0.2F, z, R * 1.5F * (1.0F - span(t, 0.0F, 0.25F)), 0, light(c), 0, 1);
                if (u < 1.0F) {
                    s.sphere(
                            p(x, y, z),
                            R * (0.2F + 1.2F * u),
                            8,
                            18,
                            rot(0, age, 0),
                            Solid.Look.glassy(a(c, 1.0F - u)));
                }
                Show.flat(v, Fx.Tex.RING_SOFT.id, x, y + 0.02F, z, R * (0.3F + 1.3F * u), 0, a(c, 1.0F - u), 0, 1);
                opaque = false;
            }
        }
        s.draw(v, opaque);
    }
}
