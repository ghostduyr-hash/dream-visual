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
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.dreamvisual.core.Modules;
import net.dreamvisual.fx.impact.ScreenFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

/**
 * Ambience weather, only on your screen, built to look like the real thing: a thunderstorm with branching lightning,
 * return strokes and thunder that arrives after the flash; a blizzard that eats the view; a sandstorm with grains
 * streaming low over the ground; fireflies that flash in their real rhythm; volcanic ash with cooling embers; and
 * meteors with tapering, coloured trails.
 */
public final class WeatherFx {
    private static final Random R = new Random();
    /** Blocks are metres, so this is the speed of sound in blocks per second. */
    private static final double SOUND = 343.0;

    /** One branch of a lightning flash: a polyline in world space and how thick and how deep in the tree it is. */
    private record Path(double[] xs, double[] ys, double[] zs, float width, int level) {}

    private static final class Bolt {
        final List<Path> paths = new ArrayList<>();
        final float[] strokes;
        final long start;
        final Vec3 ground;
        final float near;

        Bolt(Vec3 ground, float[] strokes, long start, float near) {
            this.ground = ground;
            this.strokes = strokes;
            this.start = start;
            this.near = near;
        }

        /** How bright the channel is t seconds in: each return stroke flares and dies within tens of ms. */
        float bright(float t) {
            float b = 0.0F;
            for (float s : this.strokes) if (t >= s) b += (float) Math.exp(-(t - s) / 0.04F);
            return Math.min(1.0F, b);
        }
    }

    private record Meteor(Vec3 from, Vec3 dir, float speed, long start, float life, int tint, boolean fireball) {}

    private record Sound(long at, Vec3 pos, SoundEvent ev, float vol, float pitch) {}

    private static final class Fly {
        double x, y, z, vx, vy, vz;
        float period, phase, born;
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final List<Meteor> METEORS = new ArrayList<>();
    private static final List<Sound> SOUNDS = new ArrayList<>();
    private static final List<Fly> FLIES = new ArrayList<>();
    private static long nextBolt, nextMeteor, lastFrame;
    private static boolean forceGround;

    /** Development only: the next tick strikes a cloud-to-ground bolt. */
    public static void forceStrike() {
        nextBolt = 0L;
        forceGround = true;
    }
    /** How far the weather has rolled in, 0..1, so it fades in and out instead of switching. */
    private static float mix;
    /** The weather the fog and colour belong to while it fades out. */
    private static String shown = "Выкл";
    /** Light from the last lightning, which lights up the rain and the overcast for a moment. */
    private static float flashLight;

    private WeatherFx() {}

    private static String mode() {
        Ambience a = Modules.AMBIENCE;
        return a != null && a.enabled() ? a.weather.get() : "Выкл";
    }

    private static float power() {
        return Modules.AMBIENCE.weatherPower.f() / 100.0F;
    }

    private static int ground(Minecraft mc, double x, double z) {
        return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** Wind that swells and dies down in gusts, 0.4..1. */
    private static float gust(double t) {
        return (float) (0.68 + 0.2 * Math.sin(t * 0.55) + 0.12 * Math.sin(t * 1.9 + 1.3));
    }

    /** The wind's direction, turning slowly. */
    private static double windAngle(double t) {
        return 0.4 + 0.35 * Math.sin(t * 0.03);
    }

    private static float night(Minecraft mc) {
        return Math.min(1.0F, mc.level.getSkyDarken() / 11.0F);
    }

    // ---------------------------------------------------------------- fog

    /**
     * The weather's say over the game's fog: how far you can see and in what colour. A blizzard or a sandstorm closes
     * the view to a few dozen blocks, a storm greys the distance, ash hangs as a brown haze. Null when there is none.
     */
    public static float[] fog(float renderEnd, Vector4f colour) {
        if (mix <= 0.002F || Modules.AMBIENCE == null) return null;
        float vis, start, lerp;
        int c;
        switch (shown) {
            case "Гроза" -> {
                vis = 105;
                start = 0.1F;
                c = 0x4E5662;
                lerp = 0.85F;
            }
            case "Метель" -> {
                vis = 30;
                start = 0.0F;
                c = 0xF4F7FA;
                lerp = 1.0F;
            }
            case "Песчаная буря" -> {
                vis = 26;
                start = 0.0F;
                c = 0xBE9560;
                lerp = 0.95F;
            }
            case "Пепел" -> {
                vis = 60;
                start = 0.05F;
                c = 0x6A625C;
                lerp = 0.9F;
            }
            default -> {
                return null;
            }
        }
        Minecraft mc = Minecraft.getInstance();
        float day = mc.level == null ? 1.0F : 1.0F - (shown.equals("Метель") ? 0.5F : 0.82F) * night(mc);
        float k = (float) Math.pow(Math.max(0.2F, power()), 0.6);
        float r = (c >> 16 & 255) / 255.0F * day, g = (c >> 8 & 255) / 255.0F * day, b = (c & 255) / 255.0F * day;
        // lightning lights the whole overcast for a moment
        r += (0.75F - r) * flashLight;
        g += (0.78F - g) * flashLight;
        b += (0.9F - b) * flashLight;
        float t = lerp * mix;
        colour.x += (r - colour.x) * t;
        colour.y += (g - colour.y) * t;
        colour.z += (b - colour.z) * t;
        float end = Math.min(renderEnd, vis / k);
        end = renderEnd + (end - renderEnd) * mix;
        return new float[] {end * start, Math.max(end * start + 2.0F, end)};
    }

    /** How much the weather covers the sky: overcast, snow, dust or ash hide it; 0 for clear-sky weather. */
    public static float overcast() {
        return switch (shown) {
            case "Гроза", "Метель", "Песчаная буря", "Пепел" -> mix;
            default -> 0.0F;
        };
    }

    /** The sky's own colour under the weather: the overcast is one grey (or white, or dust) from top to horizon. */
    public static int sky(int c) {
        if (overcast() <= 0.002F) return c;
        Vector4f v = new Vector4f((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, 1.0F);
        fog(1.0F, v);
        return c & 0xFF000000
                | Math.round(Math.min(1.0F, v.x) * 255) << 16
                | Math.round(Math.min(1.0F, v.y) * 255) << 8
                | Math.round(Math.min(1.0F, v.z) * 255);
    }

    // ---------------------------------------------------------------- tick

    /** Each client tick: new particles around you, new bolts and meteors when it is time, thunder when it arrives. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        String m = mode();
        if (!m.equals("Выкл")) shown = m;
        mix += ((m.equals("Выкл") ? 0.0F : 1.0F) - mix) * 0.04F;
        if (mix < 0.002F && m.equals("Выкл")) shown = "Выкл";
        if (p == null || mc.level == null || mc.isPaused()) return;
        long now = System.currentTimeMillis();
        Iterator<Sound> si = SOUNDS.iterator();
        while (si.hasNext()) {
            Sound s = si.next();
            if (now < s.at()) continue;
            si.remove();
            mc.level.playLocalSound(
                    s.pos().x, s.pos().y, s.pos().z, s.ev(), SoundSource.WEATHER, s.vol(), s.pitch(), false);
        }
        if (m.equals("Выкл")) return;
        float k = power() * Math.min(1.0F, mix * 1.5F);
        double t = now / 1000.0;
        Vec3 c = p.position();
        double ang = windAngle(t);
        float g = gust(t);
        switch (m) {
            case "Гроза" -> storm(mc, p, c, k, now, ang, g);
            case "Метель" -> blizzard(mc, c, k, ang, g);
            case "Песчаная буря" -> sandstorm(mc, c, k, ang, g);
            case "Пепел" -> ash(mc, c, k);
            case "Звездопад" -> meteors(p, c, k, now);
            default -> {}
        }
    }

    private static void storm(Minecraft mc, LocalPlayer p, Vec3 c, float k, long now, double ang, float g) {
        if (now >= nextBolt) {
            nextBolt = now + (long) ((2500 + R.nextInt(6000)) / Math.max(0.3F, k));
            if (!forceGround && R.nextFloat() < 0.35F) {
                // lightning inside the cloud: no channel, only the overcast flickering
                Bolt b = new Bolt(null, strokes(), now, 0.35F + R.nextFloat() * 0.3F);
                BOLTS.add(b);
                thunder(mc, c, p.getLookAngle(), 70 + R.nextDouble() * 60, now, false);
            } else {
                strike(mc, p, c, now);
                forceGround = false;
            }
        }
        double wx = Math.cos(ang) * 4.5 * g, wz = Math.sin(ang) * 4.5 * g;
        // heavy rain: thin streaks that stop where they hit, roofs included
        for (int i = 0; i < Math.round(70 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 30, z = c.z + (R.nextDouble() - 0.5) * 30;
            int gr = ground(mc, x, z);
            double top = Math.max(gr + 1, c.y + 3 + R.nextDouble() * 9);
            double speed = 16 + R.nextDouble() * 5;
            float life = (float) ((top - gr) / speed);
            if (life < 0.05F) continue;
            Fx.spawn()
                    .at(new Vec3(x - wx * life, top, z - wz * life))
                    .vel(wx, -speed, wz)
                    .tex(Fx.Tex.SPARK)
                    .mode(Fx.Mode.STRETCH)
                    .soft()
                    .size(0.07F + R.nextFloat() * 0.04F, 0.07F)
                    .life(life)
                    .drag(0.0F)
                    .fadeIn(0.15F)
                    .colour(0x90BCC8D6, 0x90BCC8D6);
        }
        // splashes: a spray of tiny drops thrown up where rain hits
        for (int i = 0; i < Math.round(22 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 22, z = c.z + (R.nextDouble() - 0.5) * 22;
            Vec3 at = new Vec3(x, ground(mc, x, z) + 0.02, z);
            for (int j = 0; j < 3; j++) {
                Fx.spawn()
                        .at(at)
                        .vel(R.nextGaussian() * 0.6, 1.4 + R.nextDouble() * 1.2, R.nextGaussian() * 0.6)
                        .tex(Fx.Tex.GLOW)
                        .soft()
                        .size(0.055F, 0.03F)
                        .life(0.22F + R.nextFloat() * 0.1F)
                        .drag(0.0F)
                        .gravity(14.0F)
                        .colour(0xA0D0DAE6, 0xD0DAE6);
            }
        }
    }

    /** Return-stroke times: one to four flares a few tens of ms apart, as a real flash flickers. */
    private static float[] strokes() {
        int n = 1 + R.nextInt(4);
        float[] s = new float[n];
        float at = 0.0F;
        for (int i = 0; i < n; i++) {
            s[i] = at;
            at += 0.045F + R.nextFloat() * 0.08F;
        }
        return s;
    }

    /** A cloud-to-ground bolt, mostly ahead of you: a crooked main channel and branches forking down from it. */
    private static void strike(Minecraft mc, LocalPlayer p, Vec3 c, long now) {
        Vec3 look = p.getLookAngle();
        double a = Math.atan2(look.z, look.x) + (R.nextDouble() - 0.5) * 2.0, d = 24 + R.nextDouble() * 52;
        double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
        int gr = ground(mc, x, z);
        double top = Math.max(gr + 45, c.y + 60 + R.nextDouble() * 25);
        float near = (float) Math.max(0.15, 1.0 - d / 90.0);
        Bolt b = new Bolt(new Vec3(x, gr, z), strokes(), now, near);
        double sx = x + (R.nextDouble() - 0.5) * 20, sz = z + (R.nextDouble() - 0.5) * 20;
        Path main = channel(sx, top, sz, x, gr, z, 34, 0.9, 1.0F, 0);
        b.paths.add(main);
        int forks = 3 + R.nextInt(5);
        for (int i = 0; i < forks; i++) {
            int at = 2 + R.nextInt((int) (main.xs().length * 0.65));
            branch(b, main, at, 1);
        }
        BOLTS.add(b);
        // the ground where it struck smokes for a moment
        for (int i = 0; i < 6; i++)
            Fx.spawn()
                    .at(new Vec3(x + R.nextGaussian() * 0.6, gr + 0.3, z + R.nextGaussian() * 0.6))
                    .vel(R.nextGaussian() * 0.3, 0.8 + R.nextDouble() * 0.6, R.nextGaussian() * 0.3)
                    .tex(Fx.Tex.SMOKE)
                    .soft()
                    .size(0.8F, 2.4F)
                    .life(2.2F)
                    .drag(0.3F)
                    .fadeIn(0.2F)
                    .colour(0x705A5A5E, 0x404044);
        thunder(mc, c, new Vec3(x - c.x, 0, z - c.z).normalize(), d, now, d < 45);
    }

    /** Thunder arrives after the flash, later the further it was: a crack for close strikes, then the roll. */
    private static void thunder(Minecraft mc, Vec3 c, Vec3 dir, double d, long now, boolean crack) {
        long delay = (long) (d / SOUND * 1000.0);
        Vec3 pos = c.add(dir.x * 10, 0, dir.z * 10);
        float vol = (float) Math.max(0.3, 1.5 - d / 100.0);
        if (crack) SOUNDS.add(new Sound(now + delay, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 0.9F));
        SOUNDS.add(new Sound(
                now + delay + (crack ? 120 : 0),
                pos,
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                vol,
                0.75F + R.nextFloat() * 0.3F));
    }

    /**
     * A crooked line from one point to another: a random walk sideways that is pulled back so it ends on target, the
     * way a stepped leader zig-zags down but still meets the ground.
     */
    private static Path channel(
            double x0, double y0, double z0, double x1, double y1, double z1, int n, double rough, float w, int level) {
        double[] xs = new double[n], ys = new double[n], zs = new double[n];
        double len = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        double step = len / (n - 1) * rough;
        double ox = 0, oz = 0;
        double[] wx = new double[n], wz = new double[n];
        for (int i = 1; i < n; i++) {
            ox += R.nextGaussian() * step;
            oz += R.nextGaussian() * step;
            wx[i] = ox;
            wz[i] = oz;
        }
        for (int i = 0; i < n; i++) {
            double f = i / (double) (n - 1);
            // a little unevenness in height too, so the steps are not all the same
            double fy = i == 0 || i == n - 1 ? f : f + (R.nextDouble() - 0.5) * 0.4 / n;
            xs[i] = x0 + (x1 - x0) * f + wx[i] - wx[n - 1] * f;
            ys[i] = y0 + (y1 - y0) * fy;
            zs[i] = z0 + (z1 - z0) * f + wz[i] - wz[n - 1] * f;
        }
        return new Path(xs, ys, zs, w, level);
    }

    /** A branch forking down and away from a point of its parent; it can fork once more. */
    private static void branch(Bolt b, Path parent, int at, int level) {
        double x = parent.xs()[at], y = parent.ys()[at], z = parent.zs()[at];
        double bottom = parent.ys()[parent.ys().length - 1];
        double drop = (y - bottom) * (0.25 + R.nextDouble() * 0.3) / level;
        if (drop < 3) return;
        double a = R.nextDouble() * Math.PI * 2, out = drop * (0.4 + R.nextDouble() * 0.5);
        int n = Math.max(5, (int) (14 / level));
        Path p = channel(x, y, z, x + Math.cos(a) * out, y - drop, z + Math.sin(a) * out, n, 0.8, 0.45F / level, level);
        b.paths.add(p);
        if (level < 2 && R.nextFloat() < 0.6F) branch(b, p, 1 + R.nextInt(n - 2), level + 1);
    }

    private static void blizzard(Minecraft mc, Vec3 c, float k, double ang, float g) {
        double wx = Math.cos(ang) * 9 * g, wz = Math.sin(ang) * 9 * g;
        // fine snow, blown in from upwind so it streams past you
        for (int i = 0; i < Math.round(80 * k); i++) {
            Vec3 at = c.add(
                    (R.nextDouble() - 0.5) * 30 - wx * 1.2,
                    -2 + R.nextDouble() * 12,
                    (R.nextDouble() - 0.5) * 30 - wz * 1.2);
            Fx.spawn()
                    .at(at)
                    .vel(wx + R.nextGaussian() * 1.4, -1.4 - R.nextDouble() * 0.9, wz + R.nextGaussian() * 1.4)
                    .tex(Fx.Tex.SNOW)
                    .soft()
                    .size(0.06F + R.nextFloat() * 0.06F, 0.06F)
                    .life(2.6F)
                    .drag(0.0F)
                    .spin(R.nextFloat() * 6, 3 + R.nextFloat() * 4)
                    .colour(0xF0FFFFFF, 0xEEF4FF);
        }
        // a few big flakes right by your face, soft and fast: they give the scene its depth
        for (int i = 0; i < Math.round(5 * k); i++) {
            Vec3 at = c.add(
                    (R.nextDouble() - 0.5) * 8 - wx * 0.4,
                    0.5 + R.nextDouble() * 2.5,
                    (R.nextDouble() - 0.5) * 8 - wz * 0.4);
            Fx.spawn()
                    .at(at)
                    .vel(wx * 1.1, -1.2, wz * 1.1)
                    .tex(Fx.Tex.SNOW)
                    .soft()
                    .size(0.11F + R.nextFloat() * 0.07F, 0.1F)
                    .life(0.9F)
                    .drag(0.0F)
                    .spin(R.nextFloat() * 6, 5)
                    .colour(0x90FFFFFF, 0xFFFFFF);
        }
        // drifting snow: streams racing low over the ground
        for (int i = 0; i < Math.round(30 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 26 - wx * 0.6, z = c.z + (R.nextDouble() - 0.5) * 26 - wz * 0.6;
            Fx.spawn()
                    .at(new Vec3(x, ground(mc, x, z) + 0.05 + R.nextDouble() * R.nextDouble() * 0.7, z))
                    .vel(wx * 1.5, R.nextGaussian() * 0.2, wz * 1.5)
                    .tex(Fx.Tex.SPARK)
                    .mode(Fx.Mode.STRETCH)
                    .soft()
                    .size(0.09F, 0.06F)
                    .life(0.9F)
                    .drag(0.0F)
                    .fadeIn(0.3F)
                    .colour(0x70FFFFFF, 0x50FFFFFF);
        }
        for (int i = 0; i < Math.round(4 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 26 - wx, z = c.z + (R.nextDouble() - 0.5) * 26 - wz;
            Fx.spawn()
                    .at(new Vec3(x, ground(mc, x, z) + 0.4 + R.nextDouble() * 2, z))
                    .vel(wx * 0.9, 0.1, wz * 0.9)
                    .tex(Fx.Tex.SMOKE)
                    .soft()
                    .size(1.6F, 3.2F)
                    .life(2.5F)
                    .drag(0.0F)
                    .fadeIn(0.5F)
                    .colour(0x48F0F4FA, 0xF0F4FA);
        }
    }

    private static void sandstorm(Minecraft mc, Vec3 c, float k, double ang, float g) {
        double wx = Math.cos(ang) * 12 * g, wz = Math.sin(ang) * 12 * g;
        // grains hop and stream mostly within a couple of blocks of the ground
        for (int i = 0; i < Math.round(75 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 28 - wx * 0.8, z = c.z + (R.nextDouble() - 0.5) * 28 - wz * 0.8;
            double h = R.nextDouble();
            Fx.spawn()
                    .at(new Vec3(x, ground(mc, x, z) + 0.05 + h * h * 5, z))
                    .vel(wx + R.nextGaussian(), R.nextGaussian() * 0.5, wz + R.nextGaussian())
                    .tex(Fx.Tex.SPARK)
                    .mode(Fx.Mode.STRETCH)
                    .soft()
                    .size(0.07F + R.nextFloat() * 0.04F, 0.06F)
                    .life(1.6F)
                    .drag(0.0F)
                    .fadeIn(0.2F)
                    .colour(0xC8D6B07A, 0x80C89A5E);
        }
        // rolling walls of dust
        for (int i = 0; i < Math.round(10 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 30 - wx, z = c.z + (R.nextDouble() - 0.5) * 30 - wz;
            Fx.spawn()
                    .at(new Vec3(x, ground(mc, x, z) + 0.6 + R.nextDouble() * 4, z))
                    .vel(wx * 0.85, 0.2 + R.nextGaussian() * 0.2, wz * 0.85)
                    .tex(Fx.Tex.SMOKE)
                    .soft()
                    .size(2.2F, 4.0F)
                    .life(2.6F)
                    .drag(0.0F)
                    .fadeIn(0.6F)
                    .colour(0x90C49A62, 0xB08A56);
        }
    }

    private static void ash(Minecraft mc, Vec3 c, float k) {
        // flakes of every grey, fluttering down slowly
        for (int i = 0; i < Math.round(24 * k); i++) {
            Vec3 at = c.add((R.nextDouble() - 0.5) * 30, 5 + R.nextDouble() * 9, (R.nextDouble() - 0.5) * 30);
            int grey = 0x40 + R.nextInt(0x70);
            int col = 0xE0000000 | grey << 16 | (grey - 4) << 8 | (grey - 6);
            Fx.spawn()
                    .at(at)
                    .vel(0.6 + R.nextGaussian() * 0.5, -0.5 - R.nextDouble() * 0.5, R.nextGaussian() * 0.5)
                    .tex(Fx.Tex.SNOW)
                    .soft()
                    .size(0.07F + R.nextFloat() * 0.08F, 0.07F)
                    .life(7.0F)
                    .drag(0.2F)
                    .spin(R.nextFloat() * 6, 1.0F + R.nextFloat() * 2)
                    .colour(col, col & 0xFFFFFF);
        }
        // embers still glowing as they fall, cooling to grey on the way
        for (int i = 0; i < Math.round(2 * k); i++) {
            Vec3 at = c.add((R.nextDouble() - 0.5) * 24, 4 + R.nextDouble() * 6, (R.nextDouble() - 0.5) * 24);
            Fx.spawn()
                    .at(at)
                    .vel(R.nextGaussian() * 0.4, -0.7 - R.nextDouble() * 0.4, R.nextGaussian() * 0.4)
                    .tex(Fx.Tex.GLOW)
                    .size(0.06F, 0.03F)
                    .life(4.0F)
                    .drag(0.2F)
                    .twinkle(0.4F)
                    .glow(0.9F)
                    .colour(0xFFFFA040, 0x3A2A22);
        }
        // and sparks drifting up from the ground
        for (int i = 0; i < Math.round(3 * k); i++) {
            double x = c.x + (R.nextDouble() - 0.5) * 24, z = c.z + (R.nextDouble() - 0.5) * 24;
            Fx.spawn()
                    .at(new Vec3(x, ground(mc, x, z) + 0.2, z))
                    .vel(R.nextGaussian() * 0.3, 0.8 + R.nextDouble(), R.nextGaussian() * 0.3)
                    .tex(Fx.Tex.GLOW)
                    .size(0.05F, 0.0F)
                    .life(2.5F)
                    .drag(0.6F)
                    .twinkle(0.6F)
                    .glow(1.0F)
                    .colour(0xFFFFB04A, 0xFF4A1A);
        }
    }

    private static void meteors(LocalPlayer p, Vec3 c, float k, long now) {
        if (now < nextMeteor) return;
        nextMeteor = now + (long) ((600 + R.nextInt(2000)) / Math.max(0.3F, k));
        Vec3 look = p.getLookAngle();
        double a = Math.atan2(look.z, look.x) + (R.nextDouble() - 0.5) * 2.2;
        Vec3 from = c.add(
                Math.cos(a) * (35 + R.nextDouble() * 25),
                42 + R.nextDouble() * 20,
                Math.sin(a) * (35 + R.nextDouble() * 25));
        double b = a + Math.PI * (0.5 + R.nextDouble());
        Vec3 dir = new Vec3(Math.cos(b), -0.25 - R.nextDouble() * 0.35, Math.sin(b)).normalize();
        // the colour of a meteor comes from what burns: magnesium green, sodium orange, iron yellow, plain white
        int[] tints = {0xFFB8FFD2, 0xFFFFC890, 0xFFFFF0A8, 0xFFE8F0FF, 0xFFE8F0FF};
        boolean fireball = R.nextFloat() < 0.1F;
        METEORS.add(new Meteor(
                from,
                dir,
                45.0F + R.nextFloat() * 40.0F,
                now,
                fireball ? 1.3F + R.nextFloat() * 0.6F : 0.3F + R.nextFloat() * 0.6F,
                tints[R.nextInt(tints.length)],
                fireball));
    }

    // ---------------------------------------------------------------- render

    /** In the world pass: lightning, meteors, fireflies, and the colour of the air. */
    public static void render(PoseStack ps) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        String m = mode();
        long now = System.currentTimeMillis();
        long nano = System.nanoTime();
        float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (nano - lastFrame) / 1.0E9F);
        lastFrame = nano;
        if (mc.isPaused()) dt = 0.0F;
        Show.View v = Show.view(ps);
        // overcast light is flat and colourless
        if (mix > 0.01F) {
            switch (shown) {
                case "Гроза" -> ScreenFx.grade(0.28F * mix, 0.18F * mix, 0.0F, 0.0F);
                case "Пепел" -> ScreenFx.grade(0.32F * mix, 0.2F * mix, 0.0F, 0.0F);
                case "Метель" -> ScreenFx.grade(0.2F * mix, 0.0F, 0.0F, 0.0F);
                default -> {}
            }
        }
        renderBolts(v, m, now);
        renderMeteors(mc, v, m, now);
        if (m.equals("Светлячки")) fireflies(mc, v, dt, now);
        else FLIES.clear();
    }

    private static void renderBolts(Show.View v, String m, long now) {
        float light = 0.0F;
        Iterator<Bolt> bi = BOLTS.iterator();
        while (bi.hasNext()) {
            Bolt b = bi.next();
            float t = (now - b.start) / 1000.0F;
            if (t > 0.8F || !m.equals("Гроза")) {
                bi.remove();
                continue;
            }
            float br = b.bright(t);
            light = Math.max(light, br * b.near);
            if (b.ground == null) continue;
            // the leader's branches only show in the first stroke; the channel keeps a faint afterglow
            float lead = (float) Math.exp(-t / 0.07F);
            float glow = Math.max(br, 0.18F * (float) Math.exp(-t / 0.2F));
            if (glow < 0.02F) continue;
            for (Path p : b.paths) {
                float a = p.level() == 0 ? glow : br * lead * (p.level() == 1 ? 0.85F : 0.6F);
                if (a < 0.02F) continue;
                int n = p.xs().length;
                float[] xs = new float[n], ys = new float[n], zs = new float[n];
                for (int i = 0; i < n; i++) {
                    xs[i] = v.x(p.xs()[i]);
                    ys[i] = v.y(p.ys()[i]);
                    zs[i] = v.z(p.zs()[i]);
                }
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 3.2F * p.width(), Show.alpha(0xFF9AA8FF, a * 0.8F), 1.0F);
                Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.8F * p.width(), Show.alpha(0xFFFFFFFF, a), 1.0F);
            }
            if (br > 0.05F) {
                float gx = v.x(b.ground.x), gy = v.y(b.ground.y + 0.5), gz = v.z(b.ground.z);
                Show.sprite(v, Show.ORB, gx, gy, gz, 4.0F, 0.0F, Show.alpha(0xFFDDE4FF, br * 0.8F), 0.0F, 1.0F);
            }
        }
        flashLight = light;
        if (light > 0.02F) ScreenFx.flash(0.22F * light, 0.82F, 0.86F, 1.0F);
    }

    private static void renderMeteors(Minecraft mc, Show.View v, String m, long now) {
        float sky = 0.3F + 0.7F * night(mc);
        Iterator<Meteor> mi = METEORS.iterator();
        while (mi.hasNext()) {
            Meteor me = mi.next();
            float t = (now - me.start()) / 1000.0F;
            if (t > me.life() || !m.equals("Звездопад")) {
                mi.remove();
                continue;
            }
            float u = t / me.life();
            // brightens fast as it hits the air, then burns out
            float a = (float) Math.pow(Math.sin(Math.PI * Math.pow(u, 0.7)), 0.8) * sky;
            Vec3 head = me.from().add(me.dir().scale(me.speed() * t));
            float tail = Math.min(me.speed() * t, me.fireball() ? 22.0F : 12.0F);
            int segs = 12;
            float width = me.fireball() ? 1.4F : 0.45F;
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs, f1 = (i + 1) / (float) segs;
                Vec3 p0 = head.subtract(me.dir().scale(tail * f0)),
                        p1 = head.subtract(me.dir().scale(tail * f1));
                float fade = (1.0F - f0) * (1.0F - f0);
                int col = i < 2 ? 0xFFFFFFFF : me.tint();
                Show.line(
                        v,
                        Fx.Tex.LINE_GLOW.id,
                        new float[] {v.x(p0.x), v.x(p1.x)},
                        new float[] {v.y(p0.y), v.y(p1.y)},
                        new float[] {v.z(p0.z), v.z(p1.z)},
                        width * (1.0F - 0.7F * f0),
                        Show.alpha(col, a * fade),
                        1.0F);
            }
            float hs = me.fireball() ? 2.2F + 0.6F * (float) Math.sin(t * 40) : 0.9F;
            Show.sprite(v, Show.ORB, v.x(head.x), v.y(head.y), v.z(head.z), hs, 0, Show.alpha(0xFFFFFFFF, a), 0, 1);
            if (me.fireball()) {
                Show.sprite(
                        v,
                        Show.ORB,
                        v.x(head.x),
                        v.y(head.y),
                        v.z(head.z),
                        hs * 2.5F,
                        0,
                        Show.alpha(me.tint(), a * 0.4F),
                        0,
                        1);
                if (u > 0.85F && R.nextFloat() < 0.5F)
                    Fx.spawn()
                            .at(head)
                            .vel(
                                    me.dir().x * 10 + R.nextGaussian() * 4,
                                    me.dir().y * 10 + R.nextGaussian() * 4,
                                    me.dir().z * 10 + R.nextGaussian() * 4)
                            .tex(Fx.Tex.GLOW)
                            .size(0.5F, 0.0F)
                            .life(0.6F)
                            .drag(1.5F)
                            .glow(1.0F)
                            .colour(me.tint(), me.tint() & 0xFFFFFF);
            }
        }
    }

    /**
     * Fireflies near the ground: each glows for about half a second, then stays dark for a few seconds. Most of the
     * swarm keeps the same beat, the way real ones fall into step, and a flashing firefly climbs a little.
     */
    private static void fireflies(Minecraft mc, Show.View v, float dt, long now) {
        LocalPlayer p = mc.player;
        float k = power();
        int want = Math.round(70 * k);
        double px = p.getX(), pz = p.getZ();
        float clock = (now % 3_600_000L) / 1000.0F;
        FLIES.removeIf(f -> (f.x - px) * (f.x - px) + (f.z - pz) * (f.z - pz) > 30 * 30);
        while (FLIES.size() < want) {
            Fly f = new Fly();
            double a = R.nextDouble() * Math.PI * 2, d = 3 + Math.sqrt(R.nextDouble()) * 24;
            f.x = px + Math.cos(a) * d;
            f.z = pz + Math.sin(a) * d;
            f.y = ground(mc, f.x, f.z) + 0.3 + R.nextDouble() * 1.8;
            boolean inStep = R.nextFloat() < 0.35F;
            f.period = inStep ? 2.6F : 1.6F + R.nextFloat() * 2.4F;
            // the swarm's beat ripples across it, so neighbours flash just after one another
            f.phase = inStep ? (float) (f.x * 0.04 + f.z * 0.03) % 1.0F * 0.6F : R.nextFloat() * f.period;
            f.born = clock;
            FLIES.add(f);
        }
        float dark = night(mc);
        float vis = 0.35F + 0.65F * dark;
        Show.twice(v.pose(), Show.ORB, 1.0F, 1.0F, e -> {
            for (Fly f : FLIES) {
                float cyc = ((clock + f.phase) % f.period + f.period) % f.period;
                float flash = cyc < 0.6F ? (float) Math.pow(Math.sin(Math.PI * cyc / 0.6F), 2) : 0.0F;
                // wander slowly; keep between a hand and a few blocks over the ground
                f.vx += R.nextGaussian() * 0.6 * dt;
                f.vy += R.nextGaussian() * 0.3 * dt + (flash > 0 ? 0.5 * dt : 0);
                f.vz += R.nextGaussian() * 0.6 * dt;
                double gr = ground(mc, f.x, f.z);
                if (f.y < gr + 0.25) f.vy += 1.5 * dt;
                if (f.y > gr + 2.8) f.vy -= 1.0 * dt;
                double damp = Math.pow(0.4, dt);
                f.vx *= damp;
                f.vy *= damp;
                f.vz *= damp;
                f.x += f.vx * dt;
                f.y += f.vy * dt;
                f.z += f.vz * dt;
                float fade = Math.min(1.0F, (clock - f.born) / 1.5F);
                float a = (0.14F + 0.86F * flash) * vis * fade;
                if (a < 0.01F) continue;
                float x = v.x(f.x), y = v.y(f.y), z = v.z(f.z);
                Show.quad(e, v, x, y, z, 0.05F + 0.03F * flash, 0, Show.alpha(0xFFF4FFB0, a));
                Show.quad(e, v, x, y, z, 0.45F * flash + 0.12F, 0, Show.alpha(0xFFB8F040, a * 0.5F));
            }
        });
    }
}
