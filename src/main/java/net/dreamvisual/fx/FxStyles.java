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

import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * Twenty-four looks for particles that follow something: what they are drawn with, their colours and how they move
 * once let go. Shared by Pearl Particles and the particle modes of the trail, so a look means the same everywhere.
 */
final class FxStyles {
    enum Move {
        /** Hangs where it was left and fades. */
        STAY,
        /** Drifts slowly upwards, like embers. */
        RISE,
        /** Falls under gravity, like sparks or snow. */
        FALL,
        /** Turns round the path it was left on. */
        SPIRAL,
        /** Flies out in every direction. */
        BURST,
        /** Sways side to side as it sinks, like a petal. */
        FLUTTER,
        /** Swells and fades in place, like smoke. */
        PUFF
    }

    record Style(
            String name,
            Fx.Tex tex,
            int c0,
            int c1,
            Move move,
            float size,
            float life,
            boolean additive,
            boolean rainbow) {}

    private static Style s(String n, Fx.Tex t, int c0, int c1, Move m, float size, float life) {
        return new Style(n, t, c0, c1, m, size, life, true, false);
    }

    static final Style[] STYLES = {
        s("Искры", Fx.Tex.SPARK, 0xFFFFF3B0, 0xFFFF7A1A, Move.FALL, 0.16F, 0.7F),
        s("Звёзды", Fx.Tex.STAR, 0xFFFFFFFF, 0xFFFFD45A, Move.STAY, 0.2F, 0.9F),
        s("Блёстки", Fx.Tex.SPARKLE, 0xFFFFFFFF, 0xFFB794FF, Move.STAY, 0.18F, 0.8F),
        s("Пламя", Fx.Tex.FLAME, 0xFFFFE08A, 0xFFFF4A12, Move.RISE, 0.26F, 0.6F),
        s("Синее пламя", Fx.Tex.FLAME, 0xFFCFF6FF, 0xFF2F7BFF, Move.RISE, 0.26F, 0.6F),
        s("Дым", Fx.Tex.SMOKE, 0xFFB8B8C8, 0xFF3A3A48, Move.PUFF, 0.4F, 1.1F),
        s("Снег", Fx.Tex.SNOW, 0xFFFFFFFF, 0xFFCFEFFF, Move.FALL, 0.16F, 1.2F),
        s("Сакура", Fx.Tex.SAKURA, 0xFFFFE3EE, 0xFFFF8FB8, Move.FLUTTER, 0.2F, 1.4F),
        s("Сердечки", Fx.Tex.HEART, 0xFFFFD0DE, 0xFFFF3F7A, Move.RISE, 0.2F, 1.0F),
        s("Перья", Fx.Tex.FEATHER, 0xFFFFFFFF, 0xFFE8E2D6, Move.FLUTTER, 0.24F, 1.4F),
        s("Деньги", Fx.Tex.DOLLAR, 0xFFD8FFC8, 0xFF3BCB5A, Move.FALL, 0.22F, 1.1F),
        s("Неон", Fx.Tex.GLOW, 0xFF2AF5FF, 0xFFFF2FD1, Move.STAY, 0.22F, 0.7F),
        s("Плазма", Fx.Tex.GLOW, 0xFFE6D8FF, 0xFF6A2BD6, Move.SPIRAL, 0.2F, 0.8F),
        s("Токсин", Fx.Tex.GLOW, 0xFFEFFFD6, 0xFF6BFF2E, Move.RISE, 0.2F, 0.9F),
        s("Лёд", Fx.Tex.SPARKLE, 0xFFF2FBFF, 0xFF5BC8FF, Move.FALL, 0.18F, 1.0F),
        s("Золото", Fx.Tex.SPARK, 0xFFFFF4C8, 0xFFFFB800, Move.BURST, 0.16F, 0.7F),
        s("Кровь", Fx.Tex.GLOW, 0xFFFF8A80, 0xFF8A0A12, Move.FALL, 0.16F, 0.8F),
        s("Тень", Fx.Tex.SMOKE, 0xFF5A5A6A, 0xFF0A0A10, Move.PUFF, 0.36F, 1.0F),
        s("Пузыри", Fx.Tex.RING_SOFT, 0xFFE6FBFF, 0xFF3FC8FF, Move.RISE, 0.18F, 1.2F),
        s("Кольца", Fx.Tex.RING_NEON, 0xFFFFFFFF, 0xFF7C8CFF, Move.PUFF, 0.3F, 0.7F),
        s("Молния", Fx.Tex.SHOCK, 0xFFF4F1FF, 0xFFA48BFF, Move.BURST, 0.22F, 0.35F),
        s("Космос", Fx.Tex.STAR, 0xFFFFE6FF, 0xFF6A4BFF, Move.SPIRAL, 0.18F, 1.1F),
        s("Светлячки", Fx.Tex.MOTE, 0xFFFFFFC0, 0xFFB8FF3A, Move.FLUTTER, 0.12F, 1.6F),
        new Style("Радуга", Fx.Tex.SPARKLE, 0xFFFF4D6D, 0xFF3EE6FF, Move.SPIRAL, 0.18F, 1.0F, true, true),
    };

    private static final int[] RAINBOW = {0xFFFF4D6D, 0xFFFFD23F, 0xFF7CFF6B, 0xFF3EE6FF, 0xFF5B8CFF, 0xFFB57BFF};
    private static final Random R = new Random();

    static String[] names() {
        String[] out = new String[STYLES.length];
        for (int i = 0; i < out.length; i++) out[i] = STYLES[i].name();
        return out;
    }

    static Style byName(String name) {
        for (Style s : STYLES) if (s.name().equals(name)) return s;
        return null;
    }

    /** The colour of the style at a moment, as two ends; a custom colour (non-zero) replaces the style's own. */
    private static int[] colours(Style s, int custom) {
        if (custom != 0) return new int[] {Fx.lerp(custom | 0xFF000000, -1, 0.35F), custom | 0xFF000000};
        if (s.rainbow()) {
            int i = (int) (System.currentTimeMillis() / 120L % RAINBOW.length);
            return new int[] {RAINBOW[i], RAINBOW[(i + 2) % RAINBOW.length]};
        }
        return new int[] {s.c0(), s.c1()};
    }

    /**
     * Lets go of {@code n} particles of the style at a point. {@code along} is the direction the thing moves in (it
     * may be zero), {@code scale} sizes them, {@code custom} is 0 or a colour to use instead of the style's.
     */
    static void emit(Style s, Vec3 at, Vec3 along, int n, float scale, float lifeScale, int custom) {
        int[] c = colours(s, custom);
        for (int i = 0; i < n; i++) {
            double jx = R.nextGaussian() * 0.06, jy = R.nextGaussian() * 0.06, jz = R.nextGaussian() * 0.06;
            Fx.P p = Fx.spawn()
                    .at(at.add(jx, jy, jz))
                    .tex(s.tex())
                    .colour(c[0], c[1])
                    .life(s.life() * lifeScale * (0.8F + R.nextFloat() * 0.4F))
                    .size(s.size() * scale * (0.8F + R.nextFloat() * 0.4F), 0.0F)
                    .spin(R.nextFloat() * 6.28F, (R.nextFloat() - 0.5F) * 4.0F)
                    .blend(s.additive());
            double bx = -along.x * 0.15, by = -along.y * 0.15, bz = -along.z * 0.15;
            switch (s.move()) {
                case STAY ->
                    p.vel(bx + R.nextGaussian() * 0.05, by + R.nextGaussian() * 0.05, bz + R.nextGaussian() * 0.05)
                            .drag(4.0F)
                            .twinkle(0.6F);
                case RISE ->
                    p.vel(bx + R.nextGaussian() * 0.08, 0.35 + R.nextFloat() * 0.3, bz + R.nextGaussian() * 0.08)
                            .drag(1.5F)
                            .gravity(-0.4F);
                case FALL ->
                    p.vel(bx + R.nextGaussian() * 0.25, 0.3 + R.nextFloat() * 0.4, bz + R.nextGaussian() * 0.25)
                            .drag(1.2F)
                            .gravity(2.2F);
                case SPIRAL -> {
                    double a = (System.nanoTime() / 1.0E8) % (Math.PI * 2) + i * 2.1;
                    p.vel(bx + Math.cos(a) * 0.5, by + Math.sin(a * 0.7) * 0.2, bz + Math.sin(a) * 0.5)
                            .drag(2.5F);
                }
                case BURST ->
                    p.vel(R.nextGaussian() * 1.2, R.nextGaussian() * 1.2, R.nextGaussian() * 1.2)
                            .drag(3.5F);
                case FLUTTER ->
                    p.vel(bx + R.nextGaussian() * 0.3, 0.1, bz + R.nextGaussian() * 0.3)
                            .drag(1.8F)
                            .gravity(0.45F)
                            .spin(R.nextFloat() * 6.28F, (R.nextFloat() - 0.5F) * 8.0F);
                case PUFF ->
                    p.vel(bx + R.nextGaussian() * 0.06, 0.08, bz + R.nextGaussian() * 0.06)
                            .drag(2.0F)
                            .size(s.size() * scale * 0.6F, s.size() * scale * 1.6F);
            }
            if (s.tex() == Fx.Tex.SMOKE) p.soft();
        }
    }
}
