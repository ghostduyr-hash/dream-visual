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
import net.dreamvisual.fx.impact.ImpactDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Thirty themes shared by Hit Effects, Mace Smash, Totem Effect and Swing Trail. A theme says what an effect is made of
 * (its colours, the 3D solid it throws, its particles and one signature extra); each module stages it its own way: a
 * burst where the blow lands, an eruption out of the ground, a spiral aura round the body, chips off the blade.
 */
final class FxBook {
    enum Shape {
        GEM,
        GLASS_GEM,
        CUBE,
        GLASS_CUBE,
        HEART,
        STAR,
        COIN,
        SPHERE,
        GLASS_SPHERE,
        FEATHER,
        TORUS,
        NONE
    }

    enum Extra {
        FLASH,
        RINGS,
        SPIRAL,
        VORTEX,
        BEAM,
        LIGHTNING,
        SMOKE,
        PILLAR
    }

    record Theme(String name, Show.Pal pal, Shape shape, Fx.Tex particle, Extra extra, boolean rainbow) {}

    private static Theme t(String n, int l, int m, int d, Shape s, Fx.Tex p, Extra e) {
        return new Theme(n, new Show.Pal(l, m, d), s, p, e, false);
    }

    static final Theme[] THEMES = {
        t("Рубин", 0xFFFFD6DC, 0xFFE8274B, 0xFF7A0F25, Shape.GEM, Fx.Tex.SPARK, Extra.FLASH),
        t("Сапфир", 0xFFDCEBFF, 0xFF2F6BFF, 0xFF132E8A, Shape.GLASS_GEM, Fx.Tex.SPARKLE, Extra.RINGS),
        t("Изумруд", 0xFFDDFFE8, 0xFF1FBF6A, 0xFF0B5B34, Shape.GEM, Fx.Tex.STAR, Extra.SPIRAL),
        t("Аметист", 0xFFF1E2FF, 0xFFA05CFF, 0xFF4A1F8F, Shape.GLASS_GEM, Fx.Tex.SPARKLE, Extra.VORTEX),
        t("Золото", 0xFFFFF4C8, 0xFFFFC42E, 0xFFB57A0E, Shape.COIN, Fx.Tex.SPARK, Extra.FLASH),
        t("Лёд", 0xFFF2FBFF, 0xFF9BE3FF, 0xFF3A8DFF, Shape.GLASS_GEM, Fx.Tex.SNOW, Extra.RINGS),
        t("Пламя", 0xFFFFF0C2, 0xFFFF7A1A, 0xFFD02A12, Shape.NONE, Fx.Tex.FLAME, Extra.PILLAR),
        t("Магма", 0xFFFFC27A, 0xFFE0481A, 0xFF5A1A0E, Shape.CUBE, Fx.Tex.FLAME, Extra.SMOKE),
        t("Бездна", 0xFFE6D8FF, 0xFF6A2BD6, 0xFF14062E, Shape.GLASS_SPHERE, Fx.Tex.GLOW, Extra.VORTEX),
        t("Неон", 0xFFEFFFFF, 0xFF2AF5FF, 0xFFFF2FD1, Shape.TORUS, Fx.Tex.SPARK, Extra.RINGS),
        t("Сердца", 0xFFFFE3EC, 0xFFFF5C8A, 0xFFD6246E, Shape.HEART, Fx.Tex.HEART, Extra.FLASH),
        t("Звездопад", 0xFFFFFFFF, 0xFFFFE27A, 0xFF7A8CFF, Shape.STAR, Fx.Tex.STAR, Extra.BEAM),
        t("Сакура", 0xFFFFF0F5, 0xFFFF9EC4, 0xFFE0568F, Shape.FEATHER, Fx.Tex.SAKURA, Extra.SPIRAL),
        t("Листопад", 0xFFFFE6B0, 0xFFF07A1F, 0xFFB8261A, Shape.FEATHER, Fx.Tex.SPARK, Extra.SPIRAL),
        t("Ангел", 0xFFFFFFFF, 0xFFF4F1EA, 0xFFFFD45A, Shape.FEATHER, Fx.Tex.FEATHER, Extra.BEAM),
        t("Пиксели", 0xFFE8FFFA, 0xFF2EE6C5, 0xFFFF4FD8, Shape.CUBE, Fx.Tex.SPARK, Extra.FLASH),
        t("Гроза", 0xFFF4F1FF, 0xFFA48BFF, 0xFF4A35FF, Shape.NONE, Fx.Tex.SPARK, Extra.LIGHTNING),
        t("Токсин", 0xFFEFFFD6, 0xFF9CFF2E, 0xFF2E7A0E, Shape.GLASS_SPHERE, Fx.Tex.GLOW, Extra.SMOKE),
        t("Кровавая луна", 0xFFFFD0C4, 0xFFC0201C, 0xFF3A0608, Shape.GEM, Fx.Tex.SMOKE, Extra.VORTEX),
        t("Океан", 0xFFE6FBFF, 0xFF3FC8FF, 0xFF0F4F9E, Shape.GLASS_SPHERE, Fx.Tex.GLOW, Extra.RINGS),
        t("Призма", 0xFFFFFFFF, 0xFFE8F0FF, 0xFFB794FF, Shape.GLASS_GEM, Fx.Tex.SPARKLE, Extra.BEAM),
        t("Хрусталь", 0xFFFFFFFF, 0xFFDDF4FF, 0xFF9AC8FF, Shape.GLASS_CUBE, Fx.Tex.SPARKLE, Extra.RINGS),
        t("Ночь", 0xFFDDE4FF, 0xFF5A6BFF, 0xFF141A4A, Shape.STAR, Fx.Tex.STAR, Extra.SPIRAL),
        t("Карамель", 0xFFFFEBD0, 0xFFE0943A, 0xFF7A4316, Shape.SPHERE, Fx.Tex.SPARK, Extra.FLASH),
        t("Мята", 0xFFEFFFF7, 0xFF5CF2B8, 0xFF1F8F6A, Shape.CUBE, Fx.Tex.SPARKLE, Extra.SPIRAL),
        t("Тень", 0xFFB8B8C8, 0xFF3A3A48, 0xFF0A0A10, Shape.SPHERE, Fx.Tex.SMOKE, Extra.VORTEX),
        t("Солнце", 0xFFFFFBEA, 0xFFFFC23A, 0xFFFF6A00, Shape.TORUS, Fx.Tex.FLAME, Extra.BEAM),
        t("Кибер", 0xFFEFFFE6, 0xFF39FF14, 0xFF0B6B2E, Shape.CUBE, Fx.Tex.SPARK, Extra.LIGHTNING),
        t("Галактика", 0xFFFFE6FF, 0xFFD46BFF, 0xFF3A1A8F, Shape.STAR, Fx.Tex.STAR, Extra.VORTEX),
        new Theme(
                "Радуга",
                new Show.Pal(0xFFFFFFFF, 0xFFFF4D6D, 0xFF3EE6FF),
                Shape.GEM,
                Fx.Tex.SPARKLE,
                Extra.RINGS,
                true)
    };

    static String[] names() {
        String[] out = new String[THEMES.length];
        for (int i = 0; i < out.length; i++) out[i] = THEMES[i].name();
        return out;
    }

    private static final int[] RAINBOW = {0xFFFF4D6D, 0xFFFFD23F, 0xFF7CFF6B, 0xFF3EE6FF, 0xFF5B8CFF, 0xFFB57BFF};
    private static final float TAU = (float) Math.PI * 2.0F;

    private enum Kind {
        HIT,
        MACE,
        TOTEM,
        CHIPS
    }

    private record Ev(
            Kind kind,
            Theme th,
            Show.Pal pal,
            Vec3 at,
            Vec3 dir,
            float scale,
            float height,
            boolean crit,
            boolean sound,
            boolean studio,
            long start,
            long seed,
            float life) {}

    private static final List<Ev> WORLD = new ArrayList<>();
    private static final List<Ev> STUDIO = new ArrayList<>();

    private FxBook() {}

    private static long now(boolean studio) {
        return studio ? Studio.clockMs() : System.currentTimeMillis();
    }

    private static void add(Ev e) {
        List<Ev> list = e.studio() ? STUDIO : WORLD;
        list.add(e);
        while (list.size() > 24) list.remove(0);
    }

    // ---------------------------------------------------------------- the modules' entry points

    static void hit(
            int theme, Vec3 at, Vec3 dir, float scale, boolean crit, Show.Pal pal, boolean sound, boolean studio) {
        Theme th = THEMES[Math.floorMod(theme, THEMES.length)];
        Ev e = new Ev(
                Kind.HIT, th, pal, at, dir, scale, 0, crit, sound, studio, now(studio), new Random().nextLong(), 1.3F);
        add(e);
        burst(e, at, crit ? 22 : 14, 3.0F * scale, 0.07F * scale);
        hear(e, chime(th), 0.7F, 1.2F + (crit ? 0.2F : 0.0F));
    }

    static void mace(int theme, Vec3 ground, float power, float scale, Show.Pal pal, boolean studio) {
        Theme th = THEMES[Math.floorMod(theme, THEMES.length)];
        float s = scale * (0.8F + 0.6F * power);
        Ev e = new Ev(
                Kind.MACE,
                th,
                pal,
                ground,
                new Vec3(0, 1, 0),
                s,
                0,
                power > 0.45F,
                true,
                studio,
                now(studio),
                new Random().nextLong(),
                2.4F);
        add(e);
        burst(e, ground.add(0, 0.2, 0), 40, 7.0F * s, 0.1F * s);
        hear(e, power > 0.45F ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, 1.0F, 1.0F);
        hear(e, chime(th), 0.8F, 0.8F);
        if (studio) ImpactDraw.studioShake(1.6F * s);
        else ImpactDraw.shake(1.6F * s * Show.reach(ground, 24.0F));
    }

    static void totem(int theme, Vec3 feet, float height, float scale, Show.Pal pal, boolean studio) {
        Theme th = THEMES[Math.floorMod(theme, THEMES.length)];
        Ev e = new Ev(
                Kind.TOTEM,
                th,
                pal,
                feet,
                new Vec3(0, 1, 0),
                scale,
                height,
                true,
                true,
                studio,
                now(studio),
                new Random().nextLong(),
                2.8F);
        add(e);
        burst(e, feet.add(0, height * 0.6, 0), 36, 4.0F * scale, 0.09F * scale);
        hear(e, chime(th), 1.0F, 1.0F);
    }

    private static final Vec3[] LAST_TIP = new Vec3[2];
    private static final long[] LAST_CHIP = new long[2];

    /** Each frame of a swing: particles off the blade's tip and, now and then, a small solid chip flying off it. */
    static void swing(int theme, Vec3 tip, float scale, Show.Pal pal, boolean studio) {
        Theme th = THEMES[Math.floorMod(theme, THEMES.length)];
        int k = studio ? 1 : 0;
        Vec3 last = LAST_TIP[k];
        LAST_TIP[k] = tip;
        if (last == null || last.distanceToSqr(tip) > 9.0) return;
        Vec3 vel = tip.subtract(last).scale(20.0);
        boolean was = Fx.studio;
        Fx.studio = studio;
        try {
            Random r = new Random();
            for (int i = 0; i < 1; i++) {
                Fx.spawn()
                        .at(tip.add(r.nextGaussian() * 0.05, r.nextGaussian() * 0.05, r.nextGaussian() * 0.05))
                        .vel(
                                vel.x * 0.15 + r.nextGaussian() * 0.4,
                                vel.y * 0.15 + r.nextGaussian() * 0.4 + 0.3,
                                vel.z * 0.15 + r.nextGaussian() * 0.4)
                        .tex(th.particle())
                        .size(0.06F * scale, 0.0F)
                        .life(0.4F + r.nextFloat() * 0.4F)
                        .drag(2.0F)
                        .gravity(th.particle() == Fx.Tex.FLAME || th.particle() == Fx.Tex.SMOKE ? -0.5F : 2.5F)
                        .glow(0.7F)
                        .colour(colour(th, pal, i, true), pal.main() & 0xFFFFFF);
            }
        } finally {
            Fx.studio = was;
        }
        long now = now(studio);
        if (now - LAST_CHIP[k] > 35L) {
            LAST_CHIP[k] = now;
            // the theme's own 3D particles off the blade: coins, petals, flames, bubbles, shards...
            Motes.emit(th.name(), tip, vel.scale(0.22), scale, pal, studio, 2);
        }
    }

    // ---------------------------------------------------------------- drawing

    static void world(PoseStack ps) {
        if (Minecraft.getInstance().level == null) return;
        Show.View v = Show.view(ps);
        Motes.world(v);
        if (!WORLD.isEmpty()) draw(WORLD, v);
    }

    static void studio(Show.View v) {
        Motes.studio(v);
        if (!STUDIO.isEmpty()) draw(STUDIO, v);
    }

    static void clearStudio() {
        STUDIO.clear();
        Motes.clearStudio();
    }

    private static void draw(List<Ev> list, Show.View v) {
        Solid opaque = new Solid(), glass = new Solid();
        Iterator<Ev> it = list.iterator();
        while (it.hasNext()) {
            Ev e = it.next();
            float t = (now(e.studio()) - e.start()) / 1000.0F;
            if (t > e.life() || t < -0.05F) {
                it.remove();
                continue;
            }
            t = Math.max(0.0F, t);
            Solid s = glassy(e.th().shape()) ? glass : opaque;
            switch (e.kind()) {
                case HIT -> drawHit(e, t, v, s);
                case MACE -> drawMace(e, t, v, s);
                case TOTEM -> drawTotem(e, t, v, s);
                case CHIPS -> drawChip(e, t, v, s);
            }
        }
        opaque.draw(v, true);
        glass.draw(v, false);
    }

    // ---------------------------------------------------------------- helpers

    private static boolean glassy(Shape s) {
        return s == Shape.GLASS_GEM || s == Shape.GLASS_CUBE || s == Shape.GLASS_SPHERE;
    }

    private static float h(Ev e, int i) {
        long x = e.seed() * -7046029254386353131L + (long) i * -4417276706812531889L;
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

    private static int a(int c, float k) {
        return Show.alpha(c, k);
    }

    private static int colour(Theme th, Show.Pal pal, int i, boolean light) {
        if (th.rainbow()) return RAINBOW[Math.floorMod(i, RAINBOW.length)];
        return i % 3 == 0 && light ? pal.light() : (i % 3 == 1 ? pal.deep() : pal.main());
    }

    private static SoundEvent chime(Theme th) {
        return switch (th.extra()) {
            case LIGHTNING -> SoundEvents.LIGHTNING_BOLT_IMPACT;
            case PILLAR, SMOKE -> SoundEvents.FIRECHARGE_USE;
            case VORTEX -> SoundEvents.ENDERMAN_TELEPORT;
            case BEAM -> SoundEvents.BEACON_ACTIVATE;
            default ->
                glassy(th.shape()) || th.shape() == Shape.GEM
                        ? SoundEvents.AMETHYST_BLOCK_BREAK
                        : SoundEvents.AMETHYST_BLOCK_CHIME;
        };
    }

    private static void hear(Ev e, SoundEvent s, float vol, float pitch) {
        if (!e.sound() || s == null) return;
        if (e.studio()) ImpactDraw.studioSound(s, vol, pitch);
        else Show.play(e.at(), s, vol, pitch);
    }

    /** One-shot particles of the theme flying out from a point. */
    private static void burst(Ev e, Vec3 at, int n, float speed, float size) {
        boolean was = Fx.studio;
        Fx.studio = e.studio();
        try {
            Random r = new Random(e.seed());
            boolean rising = e.th().particle() == Fx.Tex.FLAME || e.th().particle() == Fx.Tex.SMOKE;
            for (int i = 0; i < n; i++) {
                Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian() + 0.5, r.nextGaussian()).normalize();
                if (e.kind() == Kind.HIT && d.dot(e.dir()) > 0)
                    d = d.subtract(e.dir().scale(2 * d.dot(e.dir())));
                Vec3 vel = d.scale(speed * (0.4 + r.nextDouble() * 0.6));
                Fx.spawn()
                        .at(at)
                        .vel(vel.x, vel.y, vel.z)
                        .tex(e.th().particle())
                        .mode(e.th().particle() == Fx.Tex.SPARK ? Fx.Mode.STRETCH : Fx.Mode.BILLBOARD)
                        .size(size * (0.7F + r.nextFloat() * 0.6F), 0.0F)
                        .life(0.5F + r.nextFloat() * 0.6F)
                        .drag(2.2F)
                        .gravity(rising ? -1.0F : 4.0F)
                        .glow(0.8F)
                        .colour(colour(e.th(), e.pal(), i, true), e.pal().main() & 0xFFFFFF);
            }
        } finally {
            Fx.studio = was;
        }
    }

    /** Adds one solid of the theme's shape. */
    private static void solid(Solid s, Theme th, Show.Pal pal, int i, Vector3f at, float size, Quaternionf q) {
        int c = colour(th, pal, i, false);
        switch (th.shape()) {
            case GEM -> s.gem(at, size * 0.45F, size, q, Solid.Look.shiny(c));
            case GLASS_GEM -> s.gem(at, size * 0.45F, size, q, Solid.Look.glassy(Fx.lerp(c, -1, 0.3F)));
            case CUBE -> s.box(at, size * 0.6F, size * 0.6F, size * 0.6F, q, Solid.Look.shiny(c));
            case GLASS_CUBE ->
                s.box(at, size * 0.6F, size * 0.6F, size * 0.6F, q, Solid.Look.glassy(Fx.lerp(c, -1, 0.3F)));
            case HEART -> s.heart(at, size, size * 0.4F, q, Solid.Look.shiny(c));
            case STAR -> s.star(at, size, size * 0.35F, q, Solid.Look.shiny(c));
            case COIN ->
                s.coin(
                        at,
                        size * 0.8F,
                        size * 0.13F,
                        q,
                        Solid.Look.shiny(c),
                        Solid.Look.shiny(Fx.lerp(c, 0xFF000000, 0.25F)));
            case SPHERE -> s.sphere(at, size * 0.6F, 6, 10, q, Solid.Look.shiny(c));
            case GLASS_SPHERE -> s.sphere(at, size * 0.6F, 6, 10, q, Solid.Look.glassy(Fx.lerp(c, -1, 0.3F)));
            case FEATHER -> s.feather(at, size * 1.2F, size * 0.4F, q, Solid.Look.matte(c));
            case TORUS -> s.torus(at, size * 0.7F, size * 0.15F, q, Solid.Look.shiny(c));
            case NONE -> {}
        }
    }

    /** The theme's signature extra around a centre point, for a given age and size. */
    private static void extra(
            Ev e, float t, Show.View v, float x, float y, float z, float size, float out, float ground) {
        Show.Pal p = e.pal();
        switch (e.th().extra()) {
            case FLASH ->
                Show.sprite(v, Show.ORB, x, y, z, size * 1.6F * (1.0F - span(t, 0.0F, 0.25F)), 0, p.light(), 0, 1);
            case RINGS -> {
                for (int k = 0; k < 3; k++) {
                    float u = span(t, k * 0.1F, k * 0.1F + 0.6F);
                    if (u <= 0 || u >= 1) continue;
                    Show.sprite(
                            v,
                            Show.RING,
                            x,
                            y,
                            z,
                            size * (0.3F + 1.6F * Show.easeOut(u)),
                            0,
                            a(colour(e.th(), p, k, true), (1 - u) * (1 - u)),
                            0,
                            1);
                }
            }
            case SPIRAL, VORTEX -> {
                boolean in = e.th().extra() == Extra.VORTEX;
                for (int k = 0; k < 18; k++) {
                    float f = (t * 1.2F + h(e, k)) % 1.0F;
                    float rr = size * (in ? 1.4F * (1 - f) : 0.2F + 1.2F * f);
                    float ang = h(e, k + 40) * TAU + f * 5.0F * (in ? -1 : 1);
                    Show.sprite(
                            v,
                            Show.ORB,
                            x + cos(ang) * rr,
                            y + (in ? 0 : f * size),
                            z + sin(ang) * rr,
                            0.05F * size,
                            0,
                            a(colour(e.th(), p, k, true), out * (in ? f : 1 - f)),
                            0,
                            1);
                }
                if (in) Show.sprite(v, Show.ORB, x, y, z, size * 0.5F, 0, a(p.deep(), 0.7F * out), 0.8F, 0.4F);
            }
            case BEAM -> {
                float k = (1 - span(t, 0.0F, 0.7F)) * out;
                if (k > 0.01F) {
                    float[] xs = {x, x, x}, zs = {z, z, z}, ys = {ground, ground + size * 3, ground + size * 6};
                    Show.line(v, Show.BEAM, xs, ys, zs, size * 0.8F * k, a(p.light(), k), 1.0F);
                }
            }
            case LIGHTNING -> {
                Random r = new Random(e.seed() + (long) (t * 18.0F));
                if (t < 0.6F) {
                    for (int b = 0; b < 3; b++) {
                        float ang = r.nextFloat() * TAU;
                        float[] xs = new float[6], ys = new float[6], zs = new float[6];
                        for (int j = 0; j < 6; j++) {
                            float f = j / 5.0F;
                            xs[j] = x + cos(ang) * size * 1.4F * f + (r.nextFloat() - 0.5F) * 0.2F * size;
                            ys[j] = y
                                    + size * 2.5F * (1 - f) * (e.kind() == Kind.MACE ? 1 : 0.3F)
                                    + (r.nextFloat() - 0.5F) * 0.2F;
                            zs[j] = z + sin(ang) * size * 1.4F * f + (r.nextFloat() - 0.5F) * 0.2F * size;
                        }
                        Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.1F * size, a(p.main(), 1 - t / 0.6F), 1.0F);
                        Show.line(v, Fx.Tex.LINE_GLOW.id, xs, ys, zs, 0.035F * size, a(-1, 1 - t / 0.6F), 1.0F);
                    }
                }
            }
            case SMOKE -> {
                for (int k = 0; k < 10; k++) {
                    float ang = h(e, k + 80) * TAU, rr = size * (0.3F + 0.8F * span(t, 0, 1));
                    Show.sprite(
                            v,
                            Fx.Tex.SMOKE.id,
                            x + cos(ang) * rr,
                            y + t * size * 0.8F,
                            z + sin(ang) * rr,
                            size * (0.4F + 0.4F * t),
                            t + k,
                            a(Fx.lerp(p.deep(), 0xFF202020, 0.5F), 0.6F * out),
                            1,
                            0);
                }
            }
            case PILLAR -> {
                for (int k = 0; k < 14; k++) {
                    float f = (h(e, k) + t * 1.4F) % 1.0F;
                    float ang = h(e, k + 30) * TAU + t * 3;
                    Show.sprite(
                            v,
                            Fx.Tex.FLAME.id,
                            x + cos(ang) * size * 0.25F * (1 - f),
                            ground + f * size * 3.0F,
                            z + sin(ang) * size * 0.25F * (1 - f),
                            size * (0.35F - 0.2F * f),
                            0,
                            a(Fx.lerp(p.light(), p.deep(), f), (1 - f) * out),
                            0,
                            1);
                }
            }
        }
    }

    private static void spark(Ev e, Vec3 at, int n, float speed, float size) {
        burst(e, at, n, speed, size);
    }

    // ---------------------------------------------------------------- stagings

    /** A burst at the struck point: solids fly back toward you and fall, the theme's extra plays on the spot. */
    private static void drawHit(Ev e, float t, Show.View v, Solid s) {
        float x = v.x(e.at().x), y = v.y(e.at().y), z = v.z(e.at().z), sc = e.scale();
        float out = 1.0F - Show.smooth((t - 0.8F) / 0.5F);
        int n = e.crit() ? 12 : 8;
        Vec3 back = e.dir().scale(-1);
        for (int i = 0; i < n; i++) {
            Vec3 d = new Vec3(h(e, i) - 0.5, h(e, i + 20) - 0.2, h(e, i + 40) - 0.5)
                    .normalize()
                    .add(back.scale(0.8))
                    .normalize();
            float sp = (1.5F + 1.5F * h(e, i + 60)) * sc;
            float px = x + (float) d.x * sp * t, pz = z + (float) d.z * sp * t;
            float py = y + (float) d.y * sp * t - 3.5F * t * t;
            float size = (0.06F + 0.04F * h(e, i + 80)) * sc * out;
            if (size < 0.004F) continue;
            solid(
                    s,
                    e.th(),
                    e.pal(),
                    i,
                    new Vector3f(px, py, pz),
                    size,
                    new Quaternionf().rotateXYZ(t * 8 + i, t * 6, i));
        }
        extra(e, t, v, x, y, z, 0.5F * sc, out, y - 1.0F);
        Show.sprite(
                v,
                Show.ORB,
                x,
                y,
                z,
                0.6F * sc * (1 - span(t, 0, 0.2F)),
                0,
                a(e.pal().main(), 0.8F),
                0,
                1);
    }

    /** An eruption out of the ground: a shockwave, solids thrown up and out that land with shadows, the extra huge. */
    private static void drawMace(Ev e, float t, Show.View v, Solid s) {
        float x = v.x(e.at().x), y = v.y(e.at().y), z = v.z(e.at().z), sc = e.scale();
        float out = 1.0F - Show.smooth((t - 1.6F) / 0.8F);
        Show.groundRing(v, x, y, z, t, 0.0F, 0.8F, 3.8F * sc, e.pal().main(), 1.0F);
        Show.groundRing(v, x, y, z, t, 0.12F, 1.0F, 2.6F * sc, e.pal().light(), 0.8F);
        Show.flat(v, Fx.Tex.GLOW.id, x, y + 0.02F, z, 2.2F * sc, 0, a(e.pal().deep(), 0.55F * out), 0.0F, 1.0F);
        for (int i = 0; i < 18; i++) {
            float ang = i * TAU / 18 + h(e, i) * 0.3F, sp = (1.2F + 1.6F * h(e, i + 20)) * sc;
            float up = (3.5F + 2.5F * h(e, i + 40)) * sc;
            float py = y + 0.1F + up * t - 7.0F * sc * t * t;
            float run = py < y ? up / (7.0F * sc) : t;
            float px = x + cos(ang) * sp * run, pz = z + sin(ang) * sp * run;
            py = Math.max(y + 0.08F * sc, py);
            float size = (0.1F + 0.07F * h(e, i + 60)) * sc * out;
            if (size < 0.005F) continue;
            solid(
                    s,
                    e.th(),
                    e.pal(),
                    i,
                    new Vector3f(px, py, pz),
                    size,
                    new Quaternionf().rotateXYZ(run * 7 + i, run * 5, i));
            Solid.shadow(v, px, y, pz, size * 1.4F, py - y, 0.5F * out);
        }
        extra(e, t, v, x, y + 0.3F * sc, z, 1.3F * sc, out, y);
    }

    /** An aura round the body: solids spiral up around it, a ring at the feet, a burst of light at the chest. */
    private static void drawTotem(Ev e, float t, Show.View v, Solid s) {
        float x = v.x(e.at().x), y = v.y(e.at().y), z = v.z(e.at().z), sc = e.scale(), hgt = e.height();
        float out = 1.0F - Show.smooth((t - 2.0F) / 0.8F);
        Show.groundRing(v, x, y, z, t, 0.0F, 1.2F, 2.4F * sc, e.pal().main(), 1.0F);
        for (int i = 0; i < 14; i++) {
            float f = span(t, i * 0.04F, i * 0.04F + 1.6F);
            float ang = i * TAU / 7.0F + t * 3.0F;
            float rr = (0.7F + 0.3F * sin(t * 2 + i)) * sc * (1.0F - 0.3F * f);
            float py = y + f * (hgt + 1.0F * sc);
            float size = 0.1F * sc * out * Show.backOut(span(t, i * 0.04F, i * 0.04F + 0.3F));
            if (size < 0.005F) continue;
            solid(
                    s,
                    e.th(),
                    e.pal(),
                    i,
                    new Vector3f(x + cos(ang) * rr, py, z + sin(ang) * rr),
                    size,
                    new Quaternionf().rotateXYZ(t * 4 + i, ang, 0));
        }
        extra(e, t, v, x, y + hgt * 0.6F, z, 0.9F * sc, out, y);
        Show.sprite(
                v,
                Show.ORB,
                x,
                y + hgt * 0.6F,
                z,
                1.4F * sc * (1 - span(t, 0, 0.35F)),
                0,
                e.pal().light(),
                0,
                1);
    }

    /** A small solid chip off the blade's tip, flung along the swing and falling. */
    private static void drawChip(Ev e, float t, Show.View v, Solid s) {
        float sp = 2.2F * e.scale();
        float x = v.x(e.at().x) + (float) e.dir().x * sp * t;
        float y = v.y(e.at().y) + (float) e.dir().y * sp * t + 1.2F * t - 4.0F * t * t;
        float z = v.z(e.at().z) + (float) e.dir().z * sp * t;
        float size = 0.05F * e.scale() * (1.0F - span(t, 0.4F, 0.9F));
        if (size < 0.004F) return;
        solid(
                s,
                e.th(),
                e.pal(),
                (int) (e.seed() & 7),
                new Vector3f(x, y, z),
                size,
                new Quaternionf().rotateXYZ(t * 10, t * 7, h(e, 1) * 6));
    }
}
