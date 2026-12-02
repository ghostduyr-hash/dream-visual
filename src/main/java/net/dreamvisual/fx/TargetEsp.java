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

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.dreamvisual.core.Modules;
import net.dreamvisual.hud.TargetHud;
import net.dreamvisual.mixin.RenderPipelinesAccess;
import net.dreamvisual.mixin.RenderTypeAccess;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

public final class TargetEsp {
    private static final BlendFunction GLOW;
    private static final RenderPipeline TRANSLUCENT;
    private static final RenderPipeline TRANSLUCENT_TOP;
    private static final RenderPipeline ADDITIVE;
    private static final RenderPipeline ADDITIVE_TOP;
    private static final Map<String, RenderType> TYPES;
    private static final Identifier ARCS;
    private static final Identifier TREFOIL;
    private static final Identifier DIAMONDS;
    private static final Identifier SIGHT;
    private static final Identifier TRIANGLE;
    private static final Identifier HALO;
    private static final Identifier LIGHT;
    private static final Identifier CRYSTAL = texture("crystal");
    private static final Identifier SOUL = texture("soul");
    private static final Identifier SOLID = texture("solid");
    private static final Identifier HEART = texture("heart");
    private static final Identifier RUNES = texture("runes");
    private static final Identifier WING = texture("wing");
    private static final Identifier FLAME = texture("flame");
    private static final Identifier BUBBLE = texture("bubble");
    private static final Identifier STAR = texture("star");
    private static final Identifier[] CARDS = {
        texture("card_0"), texture("card_1"), texture("card_2"), texture("card_3")
    };
    private static final Identifier PETAL = Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/petal.png");
    private static final Identifier FLOWER =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flower.png");
    private static final Identifier FLAKE =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flake_soft.png");
    private static final Identifier BALL =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flake_ball.png");
    private static final float TAU = ((float) Math.PI * 2F);
    private static final long START;
    private static LivingEntity last;
    private static float clock;
    private static float acquired;
    private static float step;
    private static float owed;
    private static long lastFrame;
    private static int lastHurt;
    private static final Random RANDOM;
    private static final float[] discSpin;
    private static final float[] discRock;
    private static final float[] discPhase;
    private static final float[] discLean;
    private static float markerTurn;
    private static float markerSpin;
    private static boolean markerBack;
    private static boolean sight;
    private static long sightAt;
    private static LivingEntity sightOf;
    private static float studioClock;
    private static float studioOwed;
    private static final float[][] ORBITS;
    private static final int TAIL = 16;

    private TargetEsp() {}

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("dream", "textures/targetesp/" + name + ".png");
    }

    private static RenderPipeline pipeline(String name, BlendFunction blend, boolean throughWalls) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelinesAccess.dreamvisual$entitySnippet())
                .withLocation(Identifier.fromNamespaceAndPath("dreamvisual", "pipeline/" + name))
                .withFragmentShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/arc_effect"))
                .withShaderDefine("EMISSIVE")
                .withShaderDefine("NO_OVERLAY")
                .withShaderDefine("NO_CARDINAL_LIGHTING")
                .withSampler("Sampler0")
                .withBlend(blend)
                .withDepthWrite(false)
                .withCull(false);
        if (throughWalls) {
            b = b.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
        }

        return b.build();
    }

    private static RenderType type(RenderPipeline pipeline, Identifier texture) {
        return (RenderType) TYPES.computeIfAbsent(pipeline.getLocation() + "|" + texture, (k) -> {
            Fx.irisAssign(pipeline);
            return RenderTypeAccess.dreamvisual$create(
                    "dreamvisual_target_esp",
                    RenderSetup.builder(pipeline)
                            .withTexture("Sampler0", texture, () -> RenderSystem.getSamplerCache()
                                    .getClampToEdge(FilterMode.LINEAR))
                            .sortOnUpload()
                            .createRenderSetup());
        });
    }

    private static VertexConsumer shape(MultiBufferSource buffers, Identifier tex, boolean top) {
        return buffers.getBuffer(type(top ? TRANSLUCENT_TOP : TRANSLUCENT, tex));
    }

    private static VertexConsumer glow(MultiBufferSource buffers, Identifier tex, boolean top) {
        return buffers.getBuffer(type(top ? ADDITIVE_TOP : ADDITIVE, tex));
    }

    private static boolean inSight(LivingEntity t) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) {
            return false;
        } else {
            long now = System.currentTimeMillis();
            if (t != sightOf || now - sightAt >= 100L) {
                sight = me.hasLineOfSight(t);
                sightAt = now;
                sightOf = t;
            }

            return sight;
        }
    }

    private static float seconds() {
        return (float) (System.nanoTime() - START) / 1.0E9F;
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    private static float smooth(float t) {
        t = clamp(t);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float backOut(float t) {
        t = clamp(t) - 1.0F;
        return 1.0F + t * t * (1.7F * t + 0.7F);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    private static LivingEntity target() {
        LivingEntity t = TargetHud.current();
        if (t != null && t != Minecraft.getInstance().player && !(TargetHud.presence() <= 0.01F)) {
            if (t != last) {
                last = t;
                acquired = seconds();
                lastHurt = t.hurtTime;
                roll();
            }

            return t;
        } else {
            return null;
        }
    }

    private static void roll() {
        for (int j = 0; j < 3; j++) {
            discSpin[j] = 0.75F + RANDOM.nextFloat() * 0.5F;
            discRock[j] = 0.8F + RANDOM.nextFloat() * 0.8F;
            discPhase[j] = RANDOM.nextFloat() * ((float) Math.PI * 2F);
        }

        for (int tries = 0; tries < 64; tries++) {
            for (int j = 0; j < 3; j++) {
                discLean[j] = -30.0F + RANDOM.nextFloat() * 60.0F;
            }

            if (Math.abs(discLean[0] - discLean[1]) >= 22.0F
                    && Math.abs(discLean[0] - discLean[2]) >= 22.0F
                    && Math.abs(discLean[1] - discLean[2]) >= 22.0F) {
                return;
            }
        }

        discLean[0] = -30.0F + RANDOM.nextFloat() * 4.0F;
        discLean[1] = -2.0F + RANDOM.nextFloat() * 4.0F;
        discLean[2] = 30.0F - RANDOM.nextFloat() * 4.0F;
    }

    private static void advance(float speed) {
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.0F : Math.max(0.0F, Math.min(0.1F, (float) (now - lastFrame) / 1.0E9F));
        lastFrame = now;
        step = Minecraft.getInstance().isPaused() ? 0.0F : dt;
        clock = (clock + dt * speed) % 3600.0F;
        swing(step, speed);
    }

    private static void swing(float dt, float speed) {
        float ticks = dt * 20.0F;
        if (markerSpin > 25.0F || markerSpin < -25.0F) {
            markerBack = markerSpin > 25.0F;
        }

        markerSpin += (markerBack ? -0.5F : 0.5F) * ticks;
        markerTurn = (markerTurn + markerSpin * ticks * speed) % 360.0F;
    }

    public static void world(WorldRenderContext ctx, Vec3 cam, Vector3f left, Vector3f up, float partialTick) {
        CombatFx.TargetMarker m = Modules.MARKER;
        advance(m.speed.f());
        LivingEntity t = target();
        if (t != null) {
            float since = seconds() - acquired;
            float fade = TargetHud.presence() * smooth(since / 0.3F);
            if (!(fade <= 0.01F)) {
                AABB box = t.getBoundingBox();
                double ix = t.xo + (t.getX() - t.xo) * (double) partialTick - t.getX();
                double iy = t.yo + (t.getY() - t.yo) * (double) partialTick - t.getY();
                double iz = t.zo + (t.getZ() - t.zo) * (double) partialTick - t.getZ();
                float hit = t.hurtTime > 0 ? (float) t.hurtTime / 10.0F : 0.0F;
                boolean struck = t.hurtTime > lastHurt;
                lastHurt = t.hurtTime;
                draw(new Mark(
                        ctx.consumers(),
                        ctx.matrices().last().pose(),
                        t,
                        left,
                        up,
                        cam,
                        (float) ((box.minX + box.maxX) * 0.5 + ix - cam.x),
                        (float) (box.minY + iy - cam.y),
                        (float) ((box.minZ + box.maxZ) * 0.5 + iz - cam.z),
                        (float) Math.max(box.getXsize(), box.getZsize()),
                        (float) box.getYsize(),
                        fade,
                        since,
                        m.size.f(),
                        hit * hit,
                        struck,
                        inSight(t)));
            }
        }
    }

    private static void draw(Mark mark) {
        switch ((String) Modules.MARKER.style.get()) {
            case "Трилистник" -> discs(mark, TREFOIL);
            case "Ромбы" -> discs(mark, DIAMONDS);
            case "Прицел" -> marker(mark, SIGHT);
            case "Треугольник" -> marker(mark, TRIANGLE);
            case "Спутники" -> satellites(mark);
            case "Ореол" -> halo(mark);
            case "Кристаллы" -> crystals(mark);
            case "Уно" -> cards(mark);
            case "Сакура" -> sakura(mark);
            case "Души" -> souls(mark);
            case "Снег" -> snow(mark);
            case "Сердечки" -> hearts(mark);
            case "Руны" -> runes(mark);
            case "Молнии" -> lightning(mark);
            case "Бабочки" -> butterflies(mark);
            case "Планеты" -> planets(mark);
            case "Огонь" -> fire(mark);
            case "Голограмма" -> hologram(mark);
            case "Созвездие" -> constellation(mark);
            case "Пузыри" -> bubbles(mark);
            case "ДНК" -> dna(mark);
            case "Мечи" -> swords(mark);
            case "Скитлс" -> skittles(mark);
            case "Мишура" -> tinsel(mark);
            case "Гирлянды" -> garlands(mark);
            case "Ёлка" -> tree(mark);
            case "Лазерные прицелы" -> lasers(mark);
            case "Мишень" -> archery(mark);
            case "Полицейская лента" -> policeTape(mark);
            case "Воздушные шары" -> balloons(mark);
            case "Свечи" -> candles(mark);
            default -> discs(mark, ARCS);
        }
    }

    public static void studio(
            MultiBufferSource buffers,
            Matrix4f pose,
            Vector3f left,
            Vector3f up,
            Vector3f forward,
            LivingEntity t,
            AABB box,
            float since,
            float hit,
            boolean struck,
            float dt) {
        CombatFx.TargetMarker m = Modules.MARKER;
        float worldClock = clock;
        float worldStep = step;
        float worldOwed = owed;
        studioClock = (studioClock + dt * m.speed.f()) % 3600.0F;
        clock = studioClock;
        step = dt;
        owed = studioOwed;

        try {
            draw(new Mark(
                    buffers,
                    pose,
                    t,
                    left,
                    up,
                    Vec3.ZERO,
                    (float) ((box.minX + box.maxX) * 0.5),
                    (float) box.minY,
                    (float) ((box.minZ + box.maxZ) * 0.5),
                    (float) Math.max(box.getXsize(), box.getZsize()),
                    (float) box.getYsize(),
                    smooth(since / 0.3F),
                    since,
                    m.size.f(),
                    hit * hit,
                    struck,
                    true));
        } finally {
            studioOwed = owed;
            clock = worldClock;
            step = worldStep;
            owed = worldOwed;
        }
    }

    private static void discs(Mark k, Identifier tex) {
        float half = k.width * 3.0F * k.size * (1.0F + 0.08F * k.hit);
        float y = k.y + k.height * 0.62F;
        Matrix4f[] at = new Matrix4f[3];
        float[] bright = new float[3];

        for (int j = 0; j < 3; j++) {
            bright[j] = 0.35F
                    + 0.65F * (sin((double) (clock * 3.4F + (float) j * ((float) Math.PI * 2F) / 3.0F)) + 1.0F) * 0.5F;
            float spin = -clock * 140.0F * discSpin[j] + discLean[j];
            float rock = sin((double) (clock * discRock[j] + discPhase[j])) * 30.0F;
            at[j] = (new Matrix4f(k.pose))
                    .translate(k.x, y + (float) j * 0.006F, k.z)
                    .rotateY((float) Math.toRadians((double) (90.0F + spin)))
                    .rotateX((float) Math.toRadians((double) rock));
        }

        VertexConsumer vc = shape(k.buffers, tex, false);

        for (int j = 0; j < 3; j++) {
            disc(vc, at[j], half, k.colour(j * 30, bright[j]));
        }

        vc = glow(k.buffers, tex, false);

        for (int j = 0; j < 3; j++) {
            disc(vc, at[j], half, k.colour(j * 30, bright[j] * (0.85F + 0.8F * k.hit)));
        }
    }

    private static void disc(VertexConsumer vc, Matrix4f m, float half, int c) {
        vertex(vc, m, -half, 0.0F, -half, 0.0F, 0.0F, c);
        vertex(vc, m, -half, 0.0F, half, 0.0F, 1.0F, c);
        vertex(vc, m, half, 0.0F, half, 1.0F, 1.0F, c);
        vertex(vc, m, half, 0.0F, -half, 1.0F, 0.0F, c);
    }

    private static void marker(Mark k, Identifier tex) {
        float half = (2.2F - k.fade) * 0.24F * k.size * (1.0F - 0.12F * k.hit);
        float cy = k.y + k.height * 0.5F;
        float angle = (float) Math.toRadians((double) markerTurn);
        int[] c = {k.colour(0, 1.0F), k.colour(0, 1.0F), k.colour(90, 1.0F), k.colour(180, 1.0F)};
        card(shape(k.buffers, tex, k.seen), k, k.x, cy, k.z, half, angle, c, 1.0F);
        card(glow(k.buffers, tex, k.seen), k, k.x, cy, k.z, half, angle, c, 0.45F + 0.8F * k.hit);
    }

    private static void card(
            VertexConsumer vc, Mark k, float x, float y, float z, float r, float angle, int[] c, float a) {
        float ca = cos((double) angle);
        float sa = sin((double) angle);
        Vector3f l = k.left;
        Vector3f u = k.up;
        float lx = (l.x * ca + u.x * sa) * r;
        float ly = (l.y * ca + u.y * sa) * r;
        float lz = (l.z * ca + u.z * sa) * r;
        float ux = (u.x * ca - l.x * sa) * r;
        float uy = (u.y * ca - l.y * sa) * r;
        float uz = (u.z * ca - l.z * sa) * r;
        vertex(vc, k.pose, x - lx + ux, y - ly + uy, z - lz + uz, 0.0F, 1.0F, alpha(c[0], a));
        vertex(vc, k.pose, x + lx + ux, y + ly + uy, z + lz + uz, 1.0F, 1.0F, alpha(c[1], a));
        vertex(vc, k.pose, x + lx - ux, y + ly - uy, z + lz - uz, 1.0F, 0.0F, alpha(c[2], a));
        vertex(vc, k.pose, x - lx - ux, y - ly - uy, z - lz - uz, 0.0F, 0.0F, alpha(c[3], a));
    }

    private static void satellites(Mark k) {
        float r = k.width * (0.9F + 0.5F * (1.0F - backOut(k.since / 0.5F))) * k.size * (1.0F + 0.25F * k.hit);
        float cy = k.y + k.height * 0.55F;
        float big = 0.2F * k.size * (1.0F + 0.5F * k.hit);
        VertexConsumer vc = glow(k.buffers, LIGHT, false);

        for (int o = 0; o < ORBITS.length; o++) {
            float[] orbit = ORBITS[o];
            Matrix4f m = (new Matrix4f())
                    .rotateY((float) Math.toRadians((double) orbit[1]) + clock * 0.2F)
                    .rotateX((float) Math.toRadians((double) orbit[0]));

            for (int s = 15; s >= 0; --s) {
                float f = 1.0F - (float) s / 16.0F;
                float a = clock * orbit[2] + (float) o * 2.1F - Math.signum(orbit[2]) * (float) s * 0.07F;
                Vector3f p = m.transformPosition(new Vector3f(cos((double) a) * r, 0.0F, sin((double) a) * r));
                sprite(
                        vc,
                        k.pose,
                        k.left,
                        k.up,
                        k.x + p.x,
                        cy + p.y,
                        k.z + p.z,
                        big * (0.25F + 0.75F * f) * 0.5F,
                        k.colour(o * 120 + s * 3, 0.75F * f * f));
                if (s == 0) {
                    sprite(
                            vc,
                            k.pose,
                            k.left,
                            k.up,
                            k.x + p.x,
                            cy + p.y,
                            k.z + p.z,
                            big * 0.22F,
                            whiter(k.colour(o * 120, 0.9F)));
                }
            }
        }
    }

    private static void halo(Mark k) {
        float settle = backOut(k.since / 0.5F);
        float r = 0.34F * k.size * (1.0F + 0.18F * k.hit) / 0.8F;
        float y = k.y + k.height + 0.3F * k.size + 0.05F * sin((double) (clock * 2.1F)) + (1.0F - settle) * 0.5F;
        Matrix4f m = (new Matrix4f(k.pose))
                .translate(k.x, y, k.z)
                .rotateY(clock * 0.6F)
                .rotateX((float) Math.toRadians((double) (8.0F * sin((double) (clock * 1.3F)))))
                .rotateZ((float) Math.toRadians((double) (8.0F * cos((double) (clock * 1.1F)))));
        disc(shape(k.buffers, HALO, false), m, r, k.colour(0, 0.9F));
        disc(glow(k.buffers, HALO, false), m, r, k.colour(90, 0.55F + 0.8F * k.hit));
        emit(4.0F, () -> {
            float a = RANDOM.nextFloat() * ((float) Math.PI * 2F);
            float rr = 0.34F * k.size;
            int c = whiter(k.colour(RANDOM.nextInt(360), 1.0F));
            Fx.spawn()
                    .at(k.world(k.x + cos((double) a) * rr, y, k.z + sin((double) a) * rr))
                    .vel(0.0, -0.25 - RANDOM.nextDouble() * 0.15, 0.0)
                    .tex(Fx.Tex.GLOW)
                    .size(0.03F * k.size, 0.0F)
                    .life(0.8F + RANDOM.nextFloat() * 0.4F)
                    .drag(0.5F)
                    .twinkle(0.5F)
                    .colour(c, c & 0xFFFFFF);
        });
    }

    // ---------------------------------------------------------------- 3D helpers

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    /** A camera-facing sprite, taller than wide. */
    private static void tall(VertexConsumer vc, Mark k, float x, float y, float z, float hw, float hh, int c) {
        Vector3f l = k.left, u = k.up;
        vertex(vc, k.pose, x - l.x * hw - u.x * hh, y - l.y * hw - u.y * hh, z - l.z * hw - u.z * hh, 0.0F, 1.0F, c);
        vertex(vc, k.pose, x + l.x * hw - u.x * hh, y + l.y * hw - u.y * hh, z + l.z * hw - u.z * hh, 1.0F, 1.0F, c);
        vertex(vc, k.pose, x + l.x * hw + u.x * hh, y + l.y * hw + u.y * hh, z + l.z * hw + u.z * hh, 1.0F, 0.0F, c);
        vertex(vc, k.pose, x - l.x * hw + u.x * hh, y - l.y * hw + u.y * hh, z - l.z * hw + u.z * hh, 0.0F, 0.0F, c);
    }

    /** Reddens a colour while the target flinches, keeping its alpha. */
    private static int hurt(Mark k, int c) {
        if (k.hit <= 0.01F || !Modules.MARKER.hurtTint.on()) return c;
        return c & 0xFF000000 | Fx.lerp(c | 0xFF000000, 0xFFFF3040, Math.min(1.0F, k.hit)) & 0xFFFFFF;
    }

    /** Light direction for the shaded solids (up, a little toward +x/+z). */
    private static final Vector3f SUN = new Vector3f(0.45F, 0.8F, 0.4F).normalize();

    /** Scales a colour's rgb by f, keeping its alpha. */
    private static int shade(int c, float f) {
        int r = Math.min(255, Math.round((c >> 16 & 255) * f));
        int g = Math.min(255, Math.round((c >> 8 & 255) * f));
        int b = Math.min(255, Math.round((c & 255) * f));
        return c & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** A flat-coloured triangle (drawn as a quad with a repeated corner) on the solid white texture. */
    private static void tri(
            VertexConsumer vc,
            Matrix4f m,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float cx,
            float cy,
            float cz,
            int c) {
        vertex(vc, m, ax, ay, az, 0.5F, 0.5F, c);
        vertex(vc, m, bx, by, bz, 0.5F, 0.5F, c);
        vertex(vc, m, cx, cy, cz, 0.5F, 0.5F, c);
        vertex(vc, m, cx, cy, cz, 0.5F, 0.5F, c);
    }

    /** How much a face with this (local, outward) normal faces the light once rotated by rot: 0..1. */
    private static float facing(Matrix4f rot, Vector3f n) {
        rot.transformDirection(n);
        return Math.max(0.0F, n.normalize().dot(SUN));
    }

    /** A soft dark spot on the ground under a floating element: it pins the element in depth. */
    private static void shadow(Mark k, float x, float z, float r, float a) {
        if (a <= 0.01F) return;
        Matrix4f m = new Matrix4f(k.pose).translate(x, k.y + 0.02F, z);
        disc(shape(k.buffers, LIGHT, false), m, r, alpha(0xFF000000, a * k.fade));
    }

    /** A pool of light on the ground (additive): the glowing modes' version of a shadow. */
    private static void pool(Mark k, float x, float z, float r, int c) {
        if (c >>> 24 == 0) return;
        Matrix4f m = new Matrix4f(k.pose).translate(x, k.y + 0.02F, z);
        disc(glow(k.buffers, LIGHT, false), m, r, c);
    }

    // ---------------------------------------------------------------- crystals, cards, sakura, souls, snow

    /**
     * A six-sided bipyramid gem: every facet is shaded by how it faces the light, so it reads as a solid as it turns;
     * the facets facing the light also flare on the additive pass.
     */
    private static void gem(
            VertexConsumer solid,
            VertexConsumer flare,
            Matrix4f pose,
            float x,
            float y,
            float z,
            float spin,
            float lean,
            float w,
            float h,
            int c,
            float flareA) {
        Matrix4f rot = new Matrix4f().rotateY(spin).rotateZ(lean);
        Matrix4f m = new Matrix4f(pose).translate(x, y, z).mul(rot);
        float top = h, bot = -h * 0.8F, ey = h * 0.12F;
        for (int i = 0; i < 6; i++) {
            float a0 = i * TAU / 6.0F, a1 = (i + 1) * TAU / 6.0F;
            float x0 = cos(a0) * w, z0 = sin(a0) * w, x1 = cos(a1) * w, z1 = sin(a1) * w;
            float mx = (x0 + x1) * 0.5F, mz = (z0 + z1) * 0.5F;
            for (int half = 0; half < 2; half++) {
                float ay = half == 0 ? top : bot;
                // outward normal: from the gem's axis through the facet, tipped up (top) or down (bottom)
                Vector3f n = new Vector3f(mx, 0.0F, mz)
                        .normalize()
                        .mul(Math.abs(ay - ey))
                        .add(0.0F, half == 0 ? w : -w, 0.0F);
                float lit = facing(rot, n);
                float b = (half == 0 ? 0.62F : 0.42F) + 0.55F * lit + (i % 2 == 0 ? 0.06F : 0.0F);
                tri(solid, m, 0.0F, ay, 0.0F, x0, ey, z0, x1, ey, z1, alpha(shade(c, b), 0.82F));
                float f = lit * lit * lit;
                if (f > 0.05F) tri(flare, m, 0.0F, ay, 0.0F, x0, ey, z0, x1, ey, z1, alpha(whiter(c), flareA * f));
            }
        }
    }

    /** Four solid gems circling the target on a tilted orbit, each turning on its own axis and bobbing. */
    private static void crystals(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.05F * k.size * (0.6F + 0.4F * settle) * (1.0F + 0.15F * k.hit);
        float w = 0.085F * k.size, h = 0.2F * k.size;
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer flare = glow(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float cy = k.y + k.height * 0.55F;
        for (int i = 0; i < 4; i++) {
            float a = clock * 1.1F + i * TAU / 4.0F;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float py = cy + 0.22F * r * sin(a) + 0.1F * k.size * sin(clock * 2.0F + i * 1.7F);
            int c = hurt(k, k.colour(i * 90, 1.0F));
            gem(solid, flare, k.pose, px, py, pz, clock * 2.4F + i, 0.2F * sin(clock * 1.3F + i), w, h, c, 0.9F);
            sprite(light, k.pose, k.left, k.up, px, py, pz, h * 1.7F, k.colour(i * 90, 0.3F + 0.4F * k.hit));
            shadow(k, px, pz, w * 2.2F, 0.35F * (1.0F - Math.min(1.0F, (py - k.y) / (k.height * 2.0F))));
            pool(k, px, pz, w * 3.0F, k.colour(i * 90, 0.12F));
        }
    }

    private static final int[] CARD_ORDER = {0, 1, 2, 3, 0, 2};

    /**
     * A ring of cards with real thickness: a printed face on each side and a white edge between them. Each card is lit
     * by how it faces the light, sways in 3D and drops a shadow.
     */
    private static void cards(Mark k) {
        float settle = backOut(k.since / 0.7F);
        float r = k.width * 1.1F * k.size * (0.4F + 0.6F * settle);
        float hw = 0.15F * k.size, hh = 0.225F * k.size, d = 0.014F * k.size;
        float cy = k.y + k.height * 0.5F;
        int n = CARD_ORDER.length;
        VertexConsumer edge = shape(k.buffers, SOLID, false);
        for (int i = 0; i < n; i++) {
            float a = clock * 0.8F + i * TAU / n;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float py = cy + 0.1F * k.size * sin(clock * 1.6F + i * 1.3F);
            float yaw = (float) Math.PI / 2.0F - a + 0.35F * sin(clock * 1.1F + i * 0.7F);
            float tilt = 0.18F * sin(clock * 1.9F + i);
            float pitch = 0.3F * sin(clock * 1.4F + i * 1.9F);
            Matrix4f rot = new Matrix4f().rotateY(yaw).rotateX(pitch).rotateZ(tilt);
            Matrix4f m = new Matrix4f(k.pose).translate(px, py, pz).mul(rot);
            float front = 0.72F + 0.38F * facing(rot, new Vector3f(0.0F, 0.0F, 1.0F));
            float back = 0.72F + 0.38F * facing(rot, new Vector3f(0.0F, 0.0F, -1.0F));
            VertexConsumer vc = shape(k.buffers, CARDS[CARD_ORDER[i]], false);
            int base = hurt(k, alpha(-1, k.fade));
            face(vc, m, hw, hh, d, shade(base, front), false);
            face(vc, m, hw, hh, -d, shade(base, back), true);
            // the edge: four thin white strips, a touch inside the rounded corners
            float ew = hw * 0.93F, eh = hh * 0.95F;
            int e = shade(base, 0.85F);
            int es = shade(base, 0.65F);
            quad(edge, m, -ew, eh, -d, ew, eh, -d, ew, eh, d, -ew, eh, d, e);
            quad(edge, m, -ew, -eh, -d, ew, -eh, -d, ew, -eh, d, -ew, -eh, d, es);
            quad(edge, m, -ew, -eh, -d, -ew, eh, -d, -ew, eh, d, -ew, -eh, d, es);
            quad(edge, m, ew, -eh, -d, ew, eh, -d, ew, eh, d, ew, -eh, d, e);
            shadow(k, px, pz, hw * 1.3F, 0.3F);
        }
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        sprite(light, k.pose, k.left, k.up, k.x, cy, k.z, r * 1.2F, k.colour(0, 0.1F + 0.3F * k.hit));
    }

    /** One printed face of a card at depth z; the back face is mirrored so its print reads the right way round. */
    private static void face(VertexConsumer vc, Matrix4f m, float hw, float hh, float z, int c, boolean mirror) {
        float u0 = mirror ? 1.0F : 0.0F, u1 = 1.0F - u0;
        vertex(vc, m, -hw, -hh, z, u0, 1.0F, c);
        vertex(vc, m, hw, -hh, z, u1, 1.0F, c);
        vertex(vc, m, hw, hh, z, u1, 0.0F, c);
        vertex(vc, m, -hw, hh, z, u0, 0.0F, c);
    }

    private static void quad(
            VertexConsumer vc,
            Matrix4f m,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float cx,
            float cy,
            float cz,
            float dx,
            float dy,
            float dz,
            int c) {
        vertex(vc, m, ax, ay, az, 0.5F, 0.5F, c);
        vertex(vc, m, bx, by, bz, 0.5F, 0.5F, c);
        vertex(vc, m, cx, cy, cz, 0.5F, 0.5F, c);
        vertex(vc, m, dx, dy, dz, 0.5F, 0.5F, c);
    }

    /**
     * Petals and blossoms spiralling up around the target. Each petal is cupped along its middle (two halves at an
     * angle that flutters) and each blossom is two layers apart, so they keep a volume as they tumble.
     */
    private static void sakura(Mark k) {
        int n = 16;
        float r0 = k.width * 0.9F * k.size;
        VertexConsumer petals = shape(k.buffers, PETAL, false);
        VertexConsumer flowers = shape(k.buffers, FLOWER, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        for (int i = 0; i < n; i++) {
            float p = frac(clock * 0.22F + i / (float) n);
            float a = clock * 1.3F + i * 2.39996F + p * 3.0F;
            float r = r0 * (0.85F + 0.25F * sin(i * 1.7F + clock));
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float py = k.y + p * k.height * 1.25F;
            float alpha = sin(p * Math.PI) * k.fade;
            if (alpha <= 0.01F) continue;
            boolean flower = i % 4 == 0;
            float s = (flower ? 0.11F : 0.09F) * k.size;
            Matrix4f rot = new Matrix4f().rotateY(a * 1.7F + i).rotateX(clock * 2.3F + i * 0.9F);
            Matrix4f m = new Matrix4f(k.pose).translate(px, py, pz).mul(rot);
            float lit = 0.7F
                    + 0.4F
                            * Math.max(
                                    facing(rot, new Vector3f(0.0F, 0.0F, 1.0F)),
                                    facing(rot, new Vector3f(0.0F, 0.0F, -1.0F)));
            int c = hurt(k, alpha(-1, alpha));
            if (flower) {
                Matrix4f back = new Matrix4f(m)
                        .translate(0.0F, 0.0F, -s * 0.35F)
                        .rotateZ(0.63F)
                        .scale(1.15F);
                plain(flowers, back, s, shade(c, lit * 0.78F));
                plain(flowers, m, s, shade(c, lit));
            } else {
                float fold = 0.55F + 0.3F * sin(clock * 4.0F + i * 1.3F);
                float fc = cos(fold) * s, fs = sin(fold) * s;
                int left = shade(c, lit * 0.82F), right = shade(c, lit);
                vertex(petals, m, -fc, -s, fs, 0.0F, 1.0F, left);
                vertex(petals, m, 0.0F, -s, 0.0F, 0.5F, 1.0F, left);
                vertex(petals, m, 0.0F, s, 0.0F, 0.5F, 0.0F, left);
                vertex(petals, m, -fc, s, fs, 0.0F, 0.0F, left);
                vertex(petals, m, 0.0F, -s, 0.0F, 0.5F, 1.0F, right);
                vertex(petals, m, fc, -s, fs, 1.0F, 1.0F, right);
                vertex(petals, m, fc, s, fs, 1.0F, 0.0F, right);
                vertex(petals, m, 0.0F, s, 0.0F, 0.5F, 0.0F, right);
            }
            sprite(light, k.pose, k.left, k.up, px, py, pz, s * 2.2F, alpha(0xFFFF6FAE, 0.35F * alpha));
            shadow(k, px, pz, s * 1.4F, 0.22F * alpha * (1.0F - p));
        }
    }

    private static void plain(VertexConsumer vc, Matrix4f m, float s, int c) {
        vertex(vc, m, -s, -s, 0.0F, 0.0F, 1.0F, c);
        vertex(vc, m, s, -s, 0.0F, 1.0F, 1.0F, c);
        vertex(vc, m, s, s, 0.0F, 1.0F, 0.0F, c);
        vertex(vc, m, -s, s, 0.0F, 0.0F, 0.0F, c);
    }

    /**
     * Wisps rising from the target's feet in a spiral. Each trails a ribbon that follows its helix in space (so the
     * spiral reads in depth from any side) and lights a pool on the ground under it.
     */
    private static void souls(Mark k) {
        int n = 6, segs = 14;
        VertexConsumer body = glow(k.buffers, SOUL, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        VertexConsumer ribbon = glow(k.buffers, LIGHT, false);
        Vector3f fwd = new Vector3f(k.left).cross(k.up);
        float[] xs = new float[segs + 1], ys = new float[segs + 1], zs = new float[segs + 1];
        for (int i = 0; i < n; i++) {
            float p = frac(clock * 0.3F + i / (float) n);
            float alpha = sin(p * Math.PI);
            for (int s = 0; s <= segs; s++) {
                float q = Math.max(0.0F, p - s * 0.014F);
                float a = i * TAU / n + q * 4.2F;
                float r = k.width * (1.0F - 0.45F * q) * k.size;
                xs[s] = k.x + cos(a) * r;
                zs[s] = k.z + sin(a) * r;
                ys[s] = k.y + q * k.height * 1.45F;
            }
            for (int s = 0; s < segs; s++) {
                float f0 = 1.0F - s / (float) segs, f1 = 1.0F - (s + 1) / (float) segs;
                Vector3f t = new Vector3f(xs[s] - xs[s + 1], ys[s] - ys[s + 1], zs[s] - zs[s + 1]);
                if (t.lengthSquared() < 1.0E-8F) continue;
                Vector3f side = t.cross(fwd, new Vector3f());
                if (side.lengthSquared() < 1.0E-8F) continue;
                side.normalize();
                float w0 = 0.07F * k.size * f0, w1 = 0.07F * k.size * f1;
                int c0 = k.colour(i * 60, 0.75F * f0 * alpha), c1 = k.colour(i * 60, 0.75F * f1 * alpha);
                vertex(ribbon, k.pose, xs[s] - side.x * w0, ys[s] - side.y * w0, zs[s] - side.z * w0, 0.0F, 0.5F, c0);
                vertex(ribbon, k.pose, xs[s] + side.x * w0, ys[s] + side.y * w0, zs[s] + side.z * w0, 1.0F, 0.5F, c0);
                vertex(
                        ribbon,
                        k.pose,
                        xs[s + 1] + side.x * w1,
                        ys[s + 1] + side.y * w1,
                        zs[s + 1] + side.z * w1,
                        1.0F,
                        0.5F,
                        c1);
                vertex(
                        ribbon,
                        k.pose,
                        xs[s + 1] - side.x * w1,
                        ys[s + 1] - side.y * w1,
                        zs[s + 1] - side.z * w1,
                        0.0F,
                        0.5F,
                        c1);
            }
            float hw = 0.12F * k.size * (0.7F + 0.3F * alpha), hh = hw * 1.5F;
            tall(body, k, xs[0], ys[0], zs[0], hw, hh, whiter(k.colour(i * 60, alpha * (0.9F + 0.6F * k.hit))));
            sprite(light, k.pose, k.left, k.up, xs[0], ys[0], zs[0], hw * 3.0F, k.colour(i * 60, 0.3F * alpha));
            pool(k, xs[0], zs[0], hw * 2.6F, k.colour(i * 60, 0.35F * alpha * (1.0F - p)));
        }
    }

    /**
     * Glow only: a crown of snowflakes that tumble in 3D around the target (each turns edge-on and back as it goes,
     * with a bright core so it never vanishes), glowing snow drifting down through it and a ring of light on the ground.
     */
    private static void snow(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.0F * k.size * (0.5F + 0.5F * settle);
        float cy = k.y + k.height * 0.62F;
        VertexConsumer flakes = glow(k.buffers, FLAKE, false);
        VertexConsumer balls = glow(k.buffers, BALL, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        int tint = Fx.lerp(-1, k.colour(0, 1.0F) | 0xFF000000, 0.3F);
        for (int i = 0; i < 8; i++) {
            float a = clock * 0.6F + i * TAU / 8.0F;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float py = cy + 0.2F * r * sin(a + 0.8F) + 0.08F * k.size * sin(clock * 1.5F + i * 2.1F);
            float half = 0.14F * k.size * (1.0F + 0.2F * k.hit);
            int c = hurt(k, alpha(tint, k.fade));
            Matrix4f m = new Matrix4f(k.pose)
                    .translate(px, py, pz)
                    .rotateY(clock * 1.2F + i * 0.8F)
                    .rotateX(clock * 0.9F + i * 1.7F)
                    .rotateZ(clock * 0.7F + i);
            plain(flakes, m, half, c);
            sprite(light, k.pose, k.left, k.up, px, py, pz, half * 0.7F, alpha(c, 0.45F));
        }
        float top = k.y + k.height + 0.7F * k.size;
        for (int i = 0; i < 22; i++) {
            float seed = i * 12.9898F;
            float p = frac(clock * (0.18F + 0.08F * frac(sin(seed) * 437.5F)) + frac(sin(seed * 1.3F) * 91.7F));
            float a = frac(sin(seed * 2.1F) * 263.1F) * TAU;
            float d = (float) Math.sqrt(frac(sin(seed * 3.7F) * 71.3F)) * r * 1.2F;
            float px = k.x + cos(a) * d + 0.08F * sin(clock * 1.3F + i);
            float pz = k.z + sin(a) * d + 0.08F * cos(clock * 1.1F + i);
            float py = top - p * (k.height + 0.7F * k.size);
            float alpha = Math.min(1.0F, Math.min(p * 5.0F, (1.0F - p) * 4.0F)) * k.fade;
            float s = (0.025F + 0.025F * frac(sin(seed * 5.1F) * 51.7F)) * k.size;
            sprite(balls, k.pose, k.left, k.up, px, py, pz, s, alpha(tint, 0.8F * alpha));
        }
        Matrix4f ring = new Matrix4f(k.pose).translate(k.x, k.y + 0.03F, k.z).rotateY(-clock * 0.3F);
        disc(glow(k.buffers, HALO, false), ring, r * 1.15F, alpha(tint, 0.35F * k.fade));
        sprite(light, k.pose, k.left, k.up, k.x, cy, k.z, r * 1.3F, alpha(tint, 0.1F * k.fade));
    }

    // ---------------------------------------------------------------- hearts, runes, lightning, butterflies, planets,
    // ---------------------------------------------------------------- fire, hologram, constellation, bubbles, dna

    private static float beat;

    private static float hash(float n) {
        return frac(sin(n * 12.9898F) * 43758.547F);
    }

    private static int hue(int deg) {
        return Math.floorMod(deg, 360);
    }

    /** A camera-facing strip from a to b on the soft light texture: the core of every line and bolt here. */
    private static void line(
            VertexConsumer vc,
            Mark k,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float w,
            int ca,
            int cb) {
        Vector3f fwd = new Vector3f(k.left).cross(k.up);
        Vector3f side = new Vector3f(bx - ax, by - ay, bz - az).cross(fwd);
        if (side.lengthSquared() < 1.0E-10F) return;
        side.normalize().mul(w);
        vertex(vc, k.pose, ax - side.x, ay - side.y, az - side.z, 0.0F, 0.5F, ca);
        vertex(vc, k.pose, ax + side.x, ay + side.y, az + side.z, 1.0F, 0.5F, ca);
        vertex(vc, k.pose, bx + side.x, by + side.y, bz + side.z, 1.0F, 0.5F, cb);
        vertex(vc, k.pose, bx - side.x, by - side.y, bz - side.z, 0.0F, 0.5F, cb);
    }

    /** A horizontal ring of light at height y. */
    private static void ring(VertexConsumer vc, Mark k, float y, float r, float w, int c, float turn) {
        int segs = 28;
        for (int i = 0; i < segs; i++) {
            float a0 = turn + i * TAU / segs, a1 = turn + (i + 1) * TAU / segs;
            line(vc, k, k.x + cos(a0) * r, y, k.z + sin(a0) * r, k.x + cos(a1) * r, y, k.z + sin(a1) * r, w, c, c);
        }
    }

    /** A card made of stacked layers: printed faces front and back, darker layers between, so it has thickness. */
    private static void slab(VertexConsumer vc, Matrix4f m, float hw, float hh, float d, int layers, int c) {
        for (int l = 0; l < layers; l++) {
            float z = -d + 2.0F * d * l / (float) (layers - 1);
            int cc = l == 0 || l == layers - 1 ? c : shade(c, 0.62F);
            vertex(vc, m, -hw, -hh, z, 0.0F, 1.0F, cc);
            vertex(vc, m, hw, -hh, z, 1.0F, 1.0F, cc);
            vertex(vc, m, hw, hh, z, 1.0F, 0.0F, cc);
            vertex(vc, m, -hw, hh, z, 0.0F, 0.0F, cc);
        }
    }

    /** A lit sphere on the solid texture; faint stripes show it turning. */
    /**
     * A unit sphere of lat x lon faces, worked out once: the grid points ((lat + 1) x (lon + 1), x y z each) and each
     * face's middle normal. Drawing one then is only multiplications; working the angles out anew every frame for every
     * bulb of a garland took a quarter of the frame in a crowd.
     */
    private record UnitSphere(int lat, int lon, float[] points, float[] normals) {
        static UnitSphere of(int lat, int lon) {
            float half = (float) Math.PI / 2.0F;
            float[] pts = new float[(lat + 1) * (lon + 1) * 3];
            for (int i = 0; i <= lat; i++) {
                float t = (float) Math.PI * i / lat - half;
                for (int j = 0; j <= lon; j++) {
                    float p = TAU * j / lon;
                    int o = (i * (lon + 1) + j) * 3;
                    pts[o] = cos(t) * cos(p);
                    pts[o + 1] = sin(t);
                    pts[o + 2] = cos(t) * sin(p);
                }
            }
            float[] nrm = new float[lat * lon * 3];
            for (int i = 0; i < lat; i++) {
                float tm = (float) Math.PI * (i + 0.5F) / lat - half;
                for (int j = 0; j < lon; j++) {
                    float pm = TAU * (j + 0.5F) / lon;
                    int o = (i * lon + j) * 3;
                    nrm[o] = cos(tm) * cos(pm);
                    nrm[o + 1] = sin(tm);
                    nrm[o + 2] = cos(tm) * sin(pm);
                }
            }
            return new UnitSphere(lat, lon, pts, nrm);
        }
    }

    private static final UnitSphere SPHERE_FINE = UnitSphere.of(7, 12);
    /** For the small ones (bulbs, beads): a few centimetres across, more faces would not show. */
    private static final UnitSphere SPHERE_SMALL = UnitSphere.of(4, 6);

    private static void sphere(
            VertexConsumer vc, Matrix4f pose, float x, float y, float z, float r, int c, float spin) {
        UnitSphere s = r < 0.06F ? SPHERE_SMALL : SPHERE_FINE;
        int lon = s.lon();
        float[] pts = s.points(), nrm = s.normals();
        Matrix4f m = new Matrix4f(pose).translate(x, y, z);
        // turning by spin about the vertical: the same grid, its x and z rotated
        float cs = spin == 0.0F ? 1.0F : cos(spin), sn = spin == 0.0F ? 0.0F : sin(spin);
        for (int i = 0; i < s.lat(); i++) {
            for (int j = 0; j < lon; j++) {
                int n = (i * lon + j) * 3;
                float nx = nrm[n] * cs - nrm[n + 2] * sn, ny = nrm[n + 1], nz = nrm[n + 2] * cs + nrm[n] * sn;
                float lit = 0.3F + 0.85F * Math.max(0.0F, nx * SUN.x + ny * SUN.y + nz * SUN.z);
                int cc = shade(c, lit * (j % 2 == 0 ? 1.0F : 0.9F));
                int a = (i * (lon + 1) + j) * 3, b = a + 3, d = a + (lon + 1) * 3, e = d + 3;
                quad(
                        vc,
                        m,
                        (pts[a] * cs - pts[a + 2] * sn) * r,
                        pts[a + 1] * r,
                        (pts[a + 2] * cs + pts[a] * sn) * r,
                        (pts[b] * cs - pts[b + 2] * sn) * r,
                        pts[b + 1] * r,
                        (pts[b + 2] * cs + pts[b] * sn) * r,
                        (pts[e] * cs - pts[e + 2] * sn) * r,
                        pts[e + 1] * r,
                        (pts[e + 2] * cs + pts[e] * sn) * r,
                        (pts[d] * cs - pts[d + 2] * sn) * r,
                        pts[d + 1] * r,
                        (pts[d + 2] * cs + pts[d] * sn) * r,
                        cc);
            }
        }
    }

    private static final float[][] CUBE = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** A lit cube turned by rot. */
    private static void cube(
            VertexConsumer vc, Matrix4f pose, float x, float y, float z, float s, Matrix4f rot, int c) {
        Matrix4f m = new Matrix4f(pose).translate(x, y, z).mul(rot);
        for (float[] f : CUBE) {
            int cc = shade(c, 0.42F + 0.7F * facing(rot, new Vector3f(f[0], f[1], f[2])));
            Vector3f u = Math.abs(f[1]) > 0.5F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            Vector3f v = new Vector3f(f[0], f[1], f[2]).cross(u);
            float cx = f[0] * s, cy = f[1] * s, cz = f[2] * s;
            float ux = u.x * s, uy = u.y * s, uz = u.z * s, vx = v.x * s, vy = v.y * s, vz = v.z * s;
            quad(
                    vc,
                    m,
                    cx - ux - vx,
                    cy - uy - vy,
                    cz - uz - vz,
                    cx + ux - vx,
                    cy + uy - vy,
                    cz + uz - vz,
                    cx + ux + vx,
                    cy + uy + vy,
                    cz + uz + vz,
                    cx - ux + vx,
                    cy - uy + vy,
                    cz - uz + vz,
                    cc);
        }
    }

    /** Thick hearts circling the target; they beat faster the less health it has left. */
    private static void hearts(Mark k) {
        float max = k.t.getMaxHealth();
        float hp = max > 0.0F ? clamp(k.t.getHealth() / max) : 1.0F;
        beat = (beat + step * (1.1F + 3.2F * (1.0F - hp)) * TAU) % (TAU * 1000.0F);
        float pulse = 1.0F + 0.22F * (float) Math.pow(Math.max(0.0F, sin(beat)), 6.0);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.05F * k.size * (0.5F + 0.5F * settle);
        VertexConsumer body = shape(k.buffers, HEART, false);
        VertexConsumer shine = glow(k.buffers, HEART, false);
        for (int i = 0; i < 5; i++) {
            float a = clock * 0.9F + i * TAU / 5.0F;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float py = k.y + k.height * 0.6F + 0.1F * k.size * sin(clock * 1.7F + i * 1.3F);
            float s = 0.13F * k.size * pulse;
            Matrix4f rot = new Matrix4f()
                    .rotateY((float) Math.PI / 2.0F - a + 0.4F * sin(clock + i))
                    .rotateZ(0.15F * sin(clock * 2.0F + i));
            Matrix4f m = new Matrix4f(k.pose).translate(px, py, pz).mul(rot);
            int base = Fx.lerp(k.colour(hue(i * 25), 1.0F) | 0xFF000000, 0xFFFF3B6B, 0.55F);
            int c = hurt(k, alpha(base, k.fade));
            float lit =
                    0.72F + 0.38F * Math.max(facing(rot, new Vector3f(0, 0, 1)), facing(rot, new Vector3f(0, 0, -1)));
            slab(body, m, s, s, 0.035F * k.size * pulse, 6, shade(c, lit));
            plain(shine, m, s * 1.02F, alpha(base, k.fade * (0.15F + 1.6F * (pulse - 1.0F) + 0.6F * k.hit)));
            shadow(k, px, pz, s * 1.2F, 0.3F);
        }
    }

    /** A turning circle of runes on the ground, light columns rising from it and a spark running round; hits flare it. */
    private static void runes(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.25F * k.size * settle;
        float flash = Math.min(1.0F, k.hit * 1.5F);
        VertexConsumer rv = glow(k.buffers, RUNES, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        Matrix4f ground = new Matrix4f(k.pose).translate(k.x, k.y + 0.03F, k.z).rotateY(clock * 0.5F);
        disc(rv, ground, r, hurt(k, k.colour(0, 0.85F)));
        if (flash > 0.01F) disc(rv, ground, r * (1.0F + 0.12F * flash), whiter(k.colour(0, flash)));
        Matrix4f crown = new Matrix4f(k.pose)
                .translate(k.x, k.y + k.height + 0.3F * k.size, k.z)
                .rotateX(0.3F * sin(clock * 0.8F))
                .rotateY(-clock * 0.8F);
        disc(rv, crown, r * 0.42F, k.colour(60, 0.75F));
        for (int i = 0; i < 6; i++) {
            float a = clock * 0.5F + i * TAU / 6.0F;
            float px = k.x + cos(a) * r * 0.7F, pz = k.z + sin(a) * r * 0.7F;
            float h = k.height * (0.55F + 0.25F * sin(clock * 2.0F + i * 1.1F)) * (1.0F + 0.4F * flash);
            line(
                    light,
                    k,
                    px,
                    k.y,
                    pz,
                    px,
                    k.y + h,
                    pz,
                    0.06F * k.size,
                    k.colour(i * 60, 0.6F + 0.4F * flash),
                    k.colour(i * 60, 0.0F));
        }
        for (int s = 0; s < 8; s++) {
            float a = clock * 3.0F - s * 0.07F;
            float f = 1.0F - s / 8.0F;
            sprite(
                    light,
                    k.pose,
                    k.left,
                    k.up,
                    k.x + cos(a) * r * 0.95F,
                    k.y + 0.06F,
                    k.z + sin(a) * r * 0.95F,
                    0.1F * k.size * f,
                    whiter(k.colour(0, f)));
        }
    }

    /** One jagged bolt from (sx, sy, sz) along dir, with a smaller branch off its middle. */
    private static void bolt(
            VertexConsumer vc,
            Mark k,
            float sx,
            float sy,
            float sz,
            Vector3f dir,
            float len,
            float seed,
            float a,
            boolean branch) {
        int segs = branch ? 4 : 7;
        float jit = 0.12F * k.size * (branch ? 0.7F : 1.0F);
        float px = sx, py = sy, pz = sz;
        for (int j = 1; j <= segs; j++) {
            float f = len * j / segs;
            float nx = sx + dir.x * f + (hash(seed + j * 3.1F) - 0.5F) * 2.0F * jit;
            float ny = sy + dir.y * f + (hash(seed + j * 5.7F) - 0.5F) * 2.0F * jit;
            float nz = sz + dir.z * f + (hash(seed + j * 7.3F) - 0.5F) * 2.0F * jit;
            float w = (branch ? 0.05F : 0.08F) * k.size * (1.0F - 0.5F * j / segs);
            line(vc, k, px, py, pz, nx, ny, nz, w, k.colour(0, a * 0.8F), k.colour(0, a * 0.8F));
            line(
                    vc,
                    k,
                    px,
                    py,
                    pz,
                    nx,
                    ny,
                    nz,
                    w * 0.35F,
                    alpha(0xFFFFFFFF, a * k.fade),
                    alpha(0xFFFFFFFF, a * k.fade));
            if (!branch && j == 3) {
                Vector3f d2 = new Vector3f(dir)
                        .add(hash(seed + 9) - 0.5F, 0.4F, hash(seed + 11) - 0.5F)
                        .normalize();
                bolt(vc, k, nx, ny, nz, d2, len * 0.5F, seed + 31.0F, a * 0.8F, true);
            }
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    /**
     * A storm round the target, never out of it: bolts strike the ground on a circle around it from above its head,
     * and a jagged ring of current runs round its waist. More bolts while it is being hit.
     */
    private static void lightning(Mark k) {
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.15F * k.size * (0.5F + 0.5F * settle);
        float rate = 6.0F;
        float slot = (float) Math.floor(clock * rate);
        float life = 1.0F - frac(clock * rate);
        float a = (float) Math.sqrt(life);
        int bolts = 3 + (k.hit > 0.2F ? 3 : 0);
        float top = k.y + k.height + 0.9F * k.size;
        for (int b = 0; b < bolts; b++) {
            float seed = slot * 17.3F + b * 5.1F;
            if (hash(seed + 0.5F) < 0.15F) continue;
            float ang = hash(seed) * TAU;
            float gx = k.x + cos(ang) * r, gz = k.z + sin(ang) * r;
            // from a point above and a little outside, down onto the circle
            float sx = k.x + cos(ang) * r * 1.25F, sz = k.z + sin(ang) * r * 1.25F;
            Vector3f dir = new Vector3f(gx - sx, k.y - top, gz - sz);
            float len = dir.length();
            dir.normalize();
            bolt(light, k, sx, top, sz, dir, len, seed, a, false);
            // where it lands
            sprite(light, k.pose, k.left, k.up, gx, k.y + 0.05F, gz, 0.35F * k.size, k.colour(0, 0.6F * a));
        }
        // the ring of current round the waist, redrawn jagged a few times a second
        float ringY = k.y + k.height * 0.55F;
        int segs = 26;
        float rr = r * 0.85F;
        float jag = 0.07F * k.size;
        float px = 0, py = 0, pz = 0;
        for (int i = 0; i <= segs; i++) {
            float ang = clock * 1.3F + i * TAU / segs;
            float seed = slot * 3.7F + (i % segs) * 1.9F;
            float x = k.x + cos(ang) * (rr + (hash(seed) - 0.5F) * jag * 2.0F);
            float y = ringY + (hash(seed + 4.0F) - 0.5F) * jag * 2.0F;
            float z = k.z + sin(ang) * (rr + (hash(seed + 2.0F) - 0.5F) * jag * 2.0F);
            if (i > 0) {
                line(light, k, px, py, pz, x, y, z, 0.05F * k.size, k.colour(i * 8, 0.55F), k.colour(i * 8 + 8, 0.55F));
                line(
                        light,
                        k,
                        px,
                        py,
                        pz,
                        x,
                        y,
                        z,
                        0.018F * k.size,
                        alpha(0xFFFFFFFF, 0.8F * k.fade),
                        alpha(0xFFFFFFFF, 0.8F * k.fade));
            }
            px = x;
            py = y;
            pz = z;
        }
        pool(k, k.x, k.z, r * 1.1F, k.colour(0, 0.22F * a));
    }

    // ---------------------------------------------------------------- real-life things round the target
    // Swords, skittles, tinsel, garlands, a Christmas tree, laser sights, an archery target, police tape, balloons and
    // candles: built as solid shapes with their real proportions, materials lit by one sun, and a little glint or
    // flicker where the real thing has one.

    private static final int[][] BOX_FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** A lit box, half sizes hx/hy/hz, centred at (x, y, z) of m and turned by rot. */
    private static void box(
            VertexConsumer vc,
            Matrix4f m,
            Matrix4f rot,
            float x,
            float y,
            float z,
            float hx,
            float hy,
            float hz,
            int c) {
        Matrix4f mm = new Matrix4f(m).mul(rot).translate(x, y, z);
        for (int[] f : BOX_FACES) {
            int cc = shade(c, 0.42F + 0.7F * facing(rot, new Vector3f(f[0], f[1], f[2])));
            float cx = f[0] * hx, cy = f[1] * hy, cz = f[2] * hz;
            float ux, uy, uz, vx, vy, vz;
            if (f[0] != 0) {
                ux = 0;
                uy = hy;
                uz = 0;
                vx = 0;
                vy = 0;
                vz = hz;
            } else if (f[1] != 0) {
                ux = hx;
                uy = 0;
                uz = 0;
                vx = 0;
                vy = 0;
                vz = hz;
            } else {
                ux = hx;
                uy = 0;
                uz = 0;
                vx = 0;
                vy = hy;
                vz = 0;
            }
            quad(
                    vc,
                    mm,
                    cx - ux - vx,
                    cy - uy - vy,
                    cz - uz - vz,
                    cx + ux - vx,
                    cy + uy - vy,
                    cz + uz - vz,
                    cx + ux + vx,
                    cy + uy + vy,
                    cz + uz + vz,
                    cx - ux + vx,
                    cy - uy + vy,
                    cz - uz + vz,
                    cc);
        }
    }

    /** A lit upright cylinder of radius r from y0 to y1, with a top cap, at the origin of m turned by rot. */
    private static void cylinder(
            VertexConsumer vc, Matrix4f m, Matrix4f rot, float r, float y0, float y1, int sides, int c, boolean cap) {
        Matrix4f mm = new Matrix4f(m).mul(rot);
        for (int i = 0; i < sides; i++) {
            float a0 = i * TAU / sides, a1 = (i + 1) * TAU / sides, am = (a0 + a1) * 0.5F;
            int cc = shade(c, 0.45F + 0.65F * facing(rot, new Vector3f(cos(am), 0.0F, sin(am))));
            quad(
                    vc,
                    mm,
                    cos(a0) * r,
                    y0,
                    sin(a0) * r,
                    cos(a1) * r,
                    y0,
                    sin(a1) * r,
                    cos(a1) * r,
                    y1,
                    sin(a1) * r,
                    cos(a0) * r,
                    y1,
                    sin(a0) * r,
                    cc);
            if (cap) {
                int top = shade(c, 0.45F + 0.65F * facing(rot, new Vector3f(0.0F, 1.0F, 0.0F)));
                tri(vc, mm, 0.0F, y1, 0.0F, cos(a1) * r, y1, sin(a1) * r, cos(a0) * r, y1, sin(a0) * r, top);
            }
        }
    }

    /**
     * A sword blade: a diamond cross-section (two bevels each side, a ridge down the middle) tapering to a point,
     * steel lit by the sun, with a glint sliding along it.
     */
    private static void blade(VertexConsumer vc, Matrix4f m, Matrix4f rot, float glint, int steel) {
        Matrix4f mm = new Matrix4f(m).mul(rot);
        float y0 = 0.08F, y1 = 0.80F, tip = 0.97F;
        float w0 = 0.045F, t0 = 0.011F, w1 = 0.036F, t1 = 0.009F;
        // the four corners of the cross-section: left edge, front ridge, right edge, back ridge
        float[][] s0 = {{-w0, y0, 0}, {0, y0, t0}, {w0, y0, 0}, {0, y0, -t0}};
        float[][] s1 = {{-w1, y1, 0}, {0, y1, t1}, {w1, y1, 0}, {0, y1, -t1}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            // the face's outward normal, for the shading: across the bevel, a little towards its side
            float nx = (s0[i][0] + s0[j][0]) * 20.0F, nz = (s0[i][2] + s0[j][2]) * 60.0F;
            float lit = 0.4F + 0.75F * facing(rot, new Vector3f(nx, 0.0F, nz));
            int body = shade(steel, lit);
            // the glint: a bright band near the point along the blade the light has reached
            float band = (float) Math.exp(-Math.pow((0.45F - glint) * 6.0F, 2.0));
            int shine = Fx.lerp(body, 0xFFFFFFFF, Math.min(0.85F, band * lit));
            quad(
                    vc, mm, s0[i][0], s0[i][1], s0[i][2], s0[j][0], s0[j][1], s0[j][2], s1[j][0], s1[j][1], s1[j][2],
                    s1[i][0], s1[i][1], s1[i][2], shine);
            tri(vc, mm, s1[i][0], s1[i][1], s1[i][2], s1[j][0], s1[j][1], s1[j][2], 0.0F, tip, 0.0F, body);
        }
    }

    /** Four longswords hovering round the target, blades up, that lunge at it on every hit. */
    private static void swords(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.05F * k.size * (0.4F + 0.6F * settle) * (1.0F - 0.35F * k.hit);
        float s = 0.85F * k.size;
        int steel = hurt(k, alpha(0xFFCBD3DD, k.fade));
        int brass = alpha(0xFFC9A04A, k.fade);
        int leatherA = alpha(0xFF4A2E1C, k.fade), leatherB = alpha(0xFF63402A, k.fade);
        for (int i = 0; i < 4; i++) {
            float ang = clock * 1.2F + i * TAU / 4.0F;
            float bob = sin(clock * 2.0F + i * 1.7F) * 0.08F * k.size;
            float x = k.x + cos(ang) * r, z = k.z + sin(ang) * r, y = k.y + k.height * 0.3F + bob;
            Matrix4f rot =
                    new Matrix4f().rotateY(-ang).rotateX(0.25F + 0.5F * k.hit).scale(s);
            Matrix4f at = new Matrix4f(k.pose).translate(x, y, z);
            blade(solid, at, rot, frac(clock * 0.45F + i * 0.25F), steel);
            // cross-guard: a bar with its ends swept up, a brass ring in the middle
            box(solid, at, rot, 0.0F, 0.06F, 0.0F, 0.03F, 0.02F, 0.024F, brass);
            Matrix4f armL = new Matrix4f(rot).translate(-0.085F, 0.068F, 0.0F).rotateZ(-0.25F);
            Matrix4f armR = new Matrix4f(rot).translate(0.085F, 0.068F, 0.0F).rotateZ(0.25F);
            box(solid, at, armL, 0.0F, 0.0F, 0.0F, 0.06F, 0.011F, 0.016F, brass);
            box(solid, at, armR, 0.0F, 0.0F, 0.0F, 0.06F, 0.011F, 0.016F, brass);
            // a leather-wrapped grip, the wraps in two shades
            for (int w = 0; w < 5; w++) {
                box(
                        solid,
                        at,
                        rot,
                        0.0F,
                        0.02F - 0.04F * w - 0.02F,
                        0.0F,
                        0.021F,
                        0.019F,
                        0.021F,
                        w % 2 == 0 ? leatherA : leatherB);
            }
            // round pommel
            sphere(solid, new Matrix4f(at).mul(rot), 0.0F, -0.21F, 0.0F, 0.035F, brass, 0.0F);
        }
        pool(k, k.x, k.z, r * 1.1F, k.colour(0, 0.15F));
    }

    private static final int[] CANDY = {0xFFE8283C, 0xFFFF8A1E, 0xFFFFD21E, 0xFF3CC83C, 0xFF8A3CC8};
    /** The printed "S", as points across the candy's top (x, z), drawn as strokes. */
    private static final float[][] S_LETTER = {
        {0.45F, -0.55F},
        {0.0F, -0.7F},
        {-0.4F, -0.5F},
        {-0.35F, -0.1F},
        {0.35F, 0.1F},
        {0.4F, 0.5F},
        {0.0F, 0.7F},
        {-0.45F, 0.55F}
    };

    /** Skittles: lentil-shaped candies with a printed white S, shiny shells, tumbling round the target in two rings. */
    private static void skittles(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.6F);
        float base = k.width * 0.95F * k.size * (0.4F + 0.6F * settle);
        float cr = 0.085F * k.size;
        int white = alpha(0xFFF8F8F8, k.fade);
        for (int ringIx = 0; ringIx < 2; ringIx++) {
            int n = 9;
            float r = base * (ringIx == 0 ? 1.0F : 0.8F);
            float y = k.y + k.height * (ringIx == 0 ? 0.35F : 0.85F);
            float dir = ringIx == 0 ? 1.0F : -1.3F;
            for (int i = 0; i < n; i++) {
                float ang = clock * 0.9F * dir + i * TAU / n + ringIx * 0.35F;
                float x = k.x + cos(ang) * r, z = k.z + sin(ang) * r;
                float yy = y + sin(clock * 2.4F + i) * 0.06F * k.size;
                int c = hurt(k, alpha(CANDY[(i + ringIx * 2) % CANDY.length], k.fade));
                Matrix4f m = new Matrix4f(k.pose)
                        .translate(x, yy, z)
                        .rotateY(clock * 2.0F + i)
                        .rotateX(clock * 1.3F + i * 0.7F)
                        .scale(1.0F, 0.55F, 1.0F);
                sphere(solid, m, 0.0F, 0.0F, 0.0F, cr, c, 0.0F);
                // the S printed on top, just above the shell
                float top = cr * 1.01F, ls = cr * 0.55F, lw = cr * 0.09F;
                for (int p = 0; p < S_LETTER.length - 1; p++) {
                    float ax = S_LETTER[p][0] * ls, az = S_LETTER[p][1] * ls;
                    float bx = S_LETTER[p + 1][0] * ls, bz = S_LETTER[p + 1][1] * ls;
                    float dx = bx - ax, dz = bz - az, len = (float) Math.sqrt(dx * dx + dz * dz);
                    if (len < 1.0E-5F) continue;
                    float px = -dz / len * lw, pz = dx / len * lw;
                    quad(
                            solid, m, ax - px, top, az - pz, bx - px, top, bz - pz, bx + px, top, bz + pz, ax + px, top,
                            az + pz, white);
                }
                // a gloss highlight
                sprite(light, k.pose, k.left, k.up, x, yy + cr * 0.3F, z, cr * 0.55F, alpha(0xFFFFFFFF, 0.3F * k.fade));
            }
        }
    }

    private static final int[] TINSEL = {0xFFE8C35A, 0xFFD8E0EA, 0xFFE0485F};

    /** Tinsel: three fluffy metallic garlands (a string with a fringe of foil strands) wound round the target. */
    private static void tinsel(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer stars = glow(k.buffers, STAR, false);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 0.85F * k.size * (0.4F + 0.6F * settle);
        int steps = 36;
        float fringe = 0.07F * k.size;
        for (int strand = 0; strand < 3; strand++) {
            int c = TINSEL[strand];
            float off = strand * TAU / 3.0F;
            for (int i = 0; i <= steps; i++) {
                float f = (float) i / steps;
                float ang = off + f * TAU * 1.6F + clock * 0.4F;
                float rr = r * (1.05F - 0.25F * f);
                float x = k.x + cos(ang) * rr;
                float y = k.y + 0.1F + f * (k.height + 0.2F);
                float z = k.z + sin(ang) * rr;
                // the foil strands stick out every way round the string; each catches the light on its own
                for (int st = 0; st < 8; st++) {
                    float seed = strand * 97.0F + i * 13.0F + st * 3.7F;
                    float ya = hash(seed) * TAU, pa = (hash(seed + 1.0F) - 0.5F) * 2.4F;
                    float dx = cos(pa) * cos(ya), dy = sin(pa), dz = cos(pa) * sin(ya);
                    float len = fringe * (0.6F + 0.6F * hash(seed + 2.0F));
                    float flash = 0.55F + 0.45F * sin(clock * 11.0F + seed * 5.0F);
                    int fc = alpha(shade(c, 0.6F + 0.7F * flash), k.fade);
                    line(solid, k, x, y, z, x + dx * len, y + dy * len, z + dz * len, 0.006F * k.size, fc, fc);
                }
                if (i % 4 == 0) {
                    float tw = Math.max(0.0F, sin(clock * 7.0F + i * 2.1F + strand * 3.0F));
                    sprite(
                            stars,
                            k.pose,
                            k.left,
                            k.up,
                            x,
                            y,
                            z,
                            0.06F * k.size * (0.4F + tw),
                            alpha(0xFFFFFFFF, tw * 0.8F * k.fade));
                }
            }
        }
    }

    private static final int[] BULBS = {0xFFFF3B4A, 0xFF3BFF6A, 0xFF3B8BFF, 0xFFFFD23B, 0xFFFF5BD6};

    /**
     * Christmas lights: a twisted green wire wound round the target with glass bulbs hanging from sockets, the lights
     * chasing along the string.
     */
    private static void garlands(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 0.9F * k.size * (0.4F + 0.6F * settle);
        int bulbs = 22, sub = 4;
        int wire = alpha(0xFF1F3A1A, k.fade), socket = alpha(0xFF234A22, k.fade);
        Matrix4f none = new Matrix4f();
        float px = 0, py = 0, pz = 0;
        for (int i = 0; i <= bulbs * sub; i++) {
            float f = (float) i / (bulbs * sub);
            float ang = f * TAU * 2.0F + clock * 0.3F;
            float x = k.x + cos(ang) * r, z = k.z + sin(ang) * r;
            // the wire sags between bulbs
            float sag = Math.abs(sin((float) Math.PI * (i % sub) / sub)) * 0.05F * k.size;
            float y = k.y + 0.15F + f * k.height * 0.95F - sag;
            if (i > 0) {
                // two strands twisted round each other
                float tw = sin(i * 2.4F) * 0.006F * k.size;
                line(solid, k, px, py + tw, pz, x, y - tw, z, 0.007F * k.size, wire, wire);
                line(solid, k, px, py - tw, pz, x, y + tw, z, 0.007F * k.size, wire, wire);
            }
            if (i % sub == 0) {
                int b = i / sub;
                int c = BULBS[b % BULBS.length];
                float on = 0.2F + 0.8F * Math.max(0.0F, sin(clock * 5.0F - b * 0.9F));
                Matrix4f at = new Matrix4f(k.pose).translate(x, y, z);
                box(
                        solid,
                        at,
                        none,
                        0.0F,
                        -0.018F * k.size,
                        0.0F,
                        0.012F * k.size,
                        0.016F * k.size,
                        0.012F * k.size,
                        socket);
                // the bulb: a glass drop pointing down, lit from inside when on
                int glass = alpha(Fx.lerp(shade(c, 0.45F), c, on), k.fade);
                Matrix4f drop =
                        new Matrix4f(at).translate(0.0F, -0.055F * k.size, 0.0F).scale(1.0F, 1.55F, 1.0F);
                sphere(solid, drop, 0.0F, 0.0F, 0.0F, 0.022F * k.size, hurt(k, glass), 0.0F);
                sprite(
                        light,
                        k.pose,
                        k.left,
                        k.up,
                        x,
                        y - 0.055F * k.size,
                        z,
                        0.14F * k.size * (0.4F + on),
                        alpha(c, on * 0.75F * k.fade));
            }
            px = x;
            py = y;
            pz = z;
        }
    }

    private static final int[] ORNAMENTS = {0xFFC81E32, 0xFFE0B23A, 0xFF2A5BD0, 0xFFE6EEF8, 0xFFB0245A};

    /** A five-pointed star with bevelled faces, standing up and turning: the top of the tree. */
    private static void star(VertexConsumer vc, Matrix4f m, Matrix4f rot, float r, int c) {
        Matrix4f mm = new Matrix4f(m).mul(rot);
        float depth = r * 0.28F;
        for (int i = 0; i < 10; i++) {
            float a0 = (float) Math.PI / 2.0F + i * TAU / 10.0F, a1 = (float) Math.PI / 2.0F + (i + 1) * TAU / 10.0F;
            float r0 = i % 2 == 0 ? r : r * 0.42F, r1 = i % 2 == 0 ? r * 0.42F : r;
            float x0 = cos(a0) * r0, y0 = sin(a0) * r0, x1 = cos(a1) * r1, y1 = sin(a1) * r1;
            float am = (a0 + a1) * 0.5F;
            int front = shade(c, 0.45F + 0.75F * facing(rot, new Vector3f(cos(am) * 0.6F, sin(am) * 0.6F, 1.0F)));
            int back = shade(c, 0.45F + 0.75F * facing(rot, new Vector3f(cos(am) * 0.6F, sin(am) * 0.6F, -1.0F)));
            tri(vc, mm, 0.0F, 0.0F, depth, x0, y0, 0.0F, x1, y1, 0.0F, front);
            tri(vc, mm, 0.0F, 0.0F, -depth, x1, y1, 0.0F, x0, y0, 0.0F, back);
        }
    }

    /**
     * A Christmas tree round the target: tiers of branches covered in needles, glossy baubles with metal caps, a gold
     * tinsel spiral with little lights, and a bevelled star on top.
     */
    private static void tree(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.6F);
        float grow = 0.3F + 0.7F * settle;
        float base = k.width * 1.2F * k.size * grow;
        float bottom = k.y + 0.15F;
        float apex = k.y + (k.height + 0.6F * k.size) * grow;
        float total = apex - bottom;
        float spin = clock * 0.15F;
        int tiers = 6, branches = 16;
        float needle = 0.11F * k.size;
        // the tree's body: a soft see-through green cone behind the branches, so it reads as one full tree
        int cone = alpha(0xFF2E7D3A, 0.35F * k.fade);
        for (int i = 0; i < 20; i++) {
            float a0 = spin + i * TAU / 20, a1 = spin + (i + 1) * TAU / 20;
            float rb = base * 0.85F;
            int cc = hurt(k, shade(cone, 0.7F + 0.3F * cos((a0 + a1) * 0.5F - 0.8F)));
            tri(
                    solid,
                    k.pose,
                    k.x + cos(a0) * rb,
                    bottom,
                    k.z + sin(a0) * rb,
                    k.x + cos(a1) * rb,
                    bottom,
                    k.z + sin(a1) * rb,
                    k.x,
                    apex,
                    k.z,
                    cc);
        }
        for (int t = 0; t < tiers; t++) {
            float ft = (float) t / tiers;
            float yRoot = bottom + total * (ft * 0.82F + 0.1F);
            float len = base * (1.0F - ft * 0.75F);
            for (int b = 0; b < branches; b++) {
                float a = spin + b * TAU / branches + t * 0.4F;
                // a branch: out from the middle and drooping a little at its tip
                float ex = k.x + cos(a) * len, ez = k.z + sin(a) * len, ey = yRoot - len * 0.35F;
                int twig = alpha(0xFF24502A, 0.95F * k.fade);
                line(solid, k, k.x, yRoot, k.z, ex, ey, ez, 0.01F * k.size, twig, twig);
                // needles along it, pointing out, down and up, in a few greens
                int nn = 9;
                for (int n = 1; n <= nn; n++) {
                    float f = (float) n / nn;
                    float bx = k.x + (ex - k.x) * f, by = yRoot + (ey - yRoot) * f, bz = k.z + (ez - k.z) * f;
                    for (int side = -1; side <= 1; side++) {
                        float seed = t * 131.0F + b * 17.0F + n * 3.0F + side;
                        float na = a + side * (0.9F + 0.3F * hash(seed));
                        float nl = needle * (0.7F + 0.5F * hash(seed + 1.0F)) * (1.1F - 0.4F * f);
                        int green = alpha(Fx.lerp(0xFF2E7D32, 0xFF66BB6A, hash(seed + 2.0F)), 0.95F * k.fade);
                        green = hurt(k, shade(green, 0.8F + 0.35F * cos(na - 0.8F)));
                        line(
                                solid,
                                k,
                                bx,
                                by,
                                bz,
                                bx + cos(na) * nl,
                                by - nl * (side == 0 ? -0.2F : 0.45F),
                                bz + sin(na) * nl,
                                0.016F * k.size,
                                green,
                                green);
                    }
                }
            }
            // baubles hanging at the tips of every other branch
            for (int b = 0; b < branches; b += 2) {
                float a = spin + b * TAU / branches + t * 0.4F;
                float bl = len * 0.92F;
                float bx = k.x + cos(a) * bl, bz = k.z + sin(a) * bl, by = yRoot - bl * 0.35F - 0.05F * k.size;
                int c = alpha(ORNAMENTS[(b + t) % ORNAMENTS.length], k.fade);
                float br = 0.038F * k.size * (1.0F - ft * 0.3F);
                sphere(solid, k.pose, bx, by, bz, br, c, clock);
                box(
                        solid,
                        new Matrix4f(k.pose).translate(bx, by + br, bz),
                        new Matrix4f(),
                        0.0F,
                        0.006F,
                        0.0F,
                        br * 0.35F,
                        br * 0.18F,
                        br * 0.35F,
                        alpha(0xFFC8B070, k.fade));
                sprite(
                        light,
                        k.pose,
                        k.left,
                        k.up,
                        bx - br * 0.3F,
                        by + br * 0.35F,
                        bz,
                        br * 0.45F,
                        alpha(0xFFFFFFFF, 0.4F * k.fade));
            }
        }
        // a gold tinsel spiral with small warm lights along it
        int spiral = 44;
        float px = 0, py = 0, pz = 0;
        for (int i = 0; i <= spiral; i++) {
            float f = (float) i / spiral;
            float a = spin * 2.0F + f * TAU * 3.0F;
            float rr = base * (1.02F - f * 0.9F);
            float x = k.x + cos(a) * rr, y = bottom + f * total * 0.9F, z = k.z + sin(a) * rr;
            if (i > 0) {
                int gold = alpha(0xFFE0B23A, 0.9F * k.fade);
                line(solid, k, px, py, pz, x, y, z, 0.01F * k.size, gold, gold);
            }
            if (i % 3 == 0) {
                float on = 0.5F + 0.5F * sin(clock * 4.0F + i * 1.3F);
                sprite(
                        light,
                        k.pose,
                        k.left,
                        k.up,
                        x,
                        y,
                        z,
                        0.06F * k.size * (0.6F + on),
                        alpha(0xFFFFD890, (0.3F + 0.6F * on) * k.fade));
            }
            px = x;
            py = y;
            pz = z;
        }
        // the star on top
        Matrix4f top = new Matrix4f(k.pose).translate(k.x, apex + 0.1F * k.size, k.z);
        star(solid, top, new Matrix4f().rotateY(clock * 0.8F), 0.13F * k.size, alpha(0xFFFFD45A, k.fade));
        float pulse = 0.8F + 0.2F * sin(clock * 3.0F);
        sprite(
                light,
                k.pose,
                k.left,
                k.up,
                k.x,
                apex + 0.1F * k.size,
                k.z,
                0.4F * k.size * pulse,
                alpha(0xFFFFE27A, 0.4F * k.fade));
    }

    /** Laser sights: four red beams from far round the target, swaying a little, each ending in a bright dot on it. */
    private static void lasers(Mark k) {
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        int red = 0xFFFF1A1A;
        float far = 7.0F * k.size;
        for (int i = 0; i < 4; i++) {
            float ang = clock * 0.12F + i * TAU / 4.0F + 0.4F;
            float sx = k.x + cos(ang) * far, sz = k.z + sin(ang) * far, sy = k.y + 1.6F + 0.4F * hash(i + 3.0F);
            // where it points: the chest, wandering slowly (a hand holding a gun is never quite still)
            float tx = k.x + sin(clock * 1.3F + i * 2.0F) * k.width * 0.18F;
            float ty = k.y + k.height * (0.55F + 0.12F * sin(clock * 0.9F + i));
            float tz = k.z + cos(clock * 1.1F + i * 1.3F) * k.width * 0.18F;
            // stop the beam on the side of the target facing the shooter
            float dx = tx - sx, dz = tz - sz, len = (float) Math.sqrt(dx * dx + dz * dz);
            float back = k.width * 0.45F / Math.max(len, 0.01F);
            float ex = tx - dx * back, ez = tz - dz * back, ey = ty;
            line(
                    light,
                    k,
                    sx,
                    sy,
                    sz,
                    ex,
                    ey,
                    ez,
                    0.045F * k.size,
                    alpha(red, 0.12F * k.fade),
                    alpha(red, 0.18F * k.fade));
            line(
                    light,
                    k,
                    sx,
                    sy,
                    sz,
                    ex,
                    ey,
                    ez,
                    0.01F * k.size,
                    alpha(red, 0.75F * k.fade),
                    alpha(red, 0.9F * k.fade));
            sprite(light, k.pose, k.left, k.up, ex, ey, ez, 0.05F * k.size, alpha(0xFFFFE0E0, k.fade));
            sprite(light, k.pose, k.left, k.up, ex, ey, ez, 0.16F * k.size, alpha(red, 0.6F * k.fade));
            sprite(light, k.pose, k.left, k.up, sx, sy, sz, 0.08F * k.size, alpha(red, 0.8F * k.fade));
        }
    }

    /** The colours of an archery target face from the outside in: white, black, blue, red, gold. */
    private static final int[] TARGET_RINGS = {0xFFF2F0EA, 0xFF1C1C1E, 0xFF2F7FD0, 0xFFD8282A, 0xFFF2C21A};

    /** An archery target painted on the ground under the target, with arrows stuck in it at an angle. */
    private static void archery(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        float settle = backOut(k.since / 0.6F);
        float big = k.width * 1.7F * k.size * (0.4F + 0.6F * settle);
        float y = k.y + 0.025F;
        float turn = clock * 0.1F;
        int segs = 40;
        Matrix4f m = new Matrix4f(k.pose);
        for (int ring = 0; ring < 5; ring++) {
            float r0 = big * (5 - ring) / 5.0F, r1 = big * (4 - ring) / 5.0F;
            int c = hurt(k, alpha(TARGET_RINGS[ring], 0.92F * k.fade));
            for (int i = 0; i < segs; i++) {
                float a0 = turn + i * TAU / segs, a1 = turn + (i + 1) * TAU / segs;
                // each ring in two halves of a zone, divided by a thin line, as printed faces are
                quad(
                        solid,
                        m,
                        k.x + cos(a0) * r0,
                        y,
                        k.z + sin(a0) * r0,
                        k.x + cos(a1) * r0,
                        y,
                        k.z + sin(a1) * r0,
                        k.x + cos(a1) * r1,
                        y,
                        k.z + sin(a1) * r1,
                        k.x + cos(a0) * r1,
                        y,
                        k.z + sin(a0) * r1,
                        c);
            }
        }
        // three arrows stuck in the face, leaning
        for (int i = 0; i < 3; i++) {
            float a = turn + hash(i * 7.0F) * TAU;
            float rr = big * (0.15F + 0.6F * hash(i * 7.0F + 1.0F));
            float ax = k.x + cos(a) * rr, az = k.z + sin(a) * rr;
            Matrix4f rot = new Matrix4f().rotateY(-a).rotateZ(0.5F + 0.2F * hash(i + 9.0F));
            Matrix4f at = new Matrix4f(k.pose).translate(ax, y, az);
            box(
                    solid,
                    at,
                    rot,
                    0.0F,
                    0.22F * k.size,
                    0.0F,
                    0.007F * k.size,
                    0.22F * k.size,
                    0.007F * k.size,
                    alpha(0xFF8A6A42, k.fade));
            // fletching: three vanes at the end
            Matrix4f vane = new Matrix4f(at).mul(rot).translate(0.0F, 0.4F * k.size, 0.0F);
            int feather = alpha(i == 0 ? 0xFFE02A2A : 0xFFF2F2F2, k.fade);
            for (int v = 0; v < 3; v++) {
                Matrix4f vm = new Matrix4f(vane).rotateY(v * TAU / 3.0F);
                quad(
                        solid,
                        vm,
                        0.0F,
                        -0.04F * k.size,
                        0.0F,
                        0.035F * k.size,
                        -0.02F * k.size,
                        0.0F,
                        0.03F * k.size,
                        0.04F * k.size,
                        0.0F,
                        0.0F,
                        0.04F * k.size,
                        0.0F,
                        feather);
            }
        }
    }

    /** Police tape: four striped posts round the target with yellow-and-black tape between them, fluttering. */
    private static void policeTape(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        float settle = backOut(k.since / 0.6F);
        float half = k.width * 1.4F * k.size * (0.4F + 0.6F * settle);
        float postH = 1.05F * k.size;
        float tapeY = k.y + postH * 0.9F;
        float th = 0.075F * k.size;
        float turn = clock * 0.05F;
        float[][] corners = new float[4][];
        for (int i = 0; i < 4; i++) {
            float a = turn + (float) Math.PI / 4.0F + i * TAU / 4.0F;
            corners[i] = new float[] {k.x + cos(a) * half * 1.41F, k.z + sin(a) * half * 1.41F};
            // a traffic post in black and yellow bands
            Matrix4f at = new Matrix4f(k.pose).translate(corners[i][0], k.y, corners[i][1]);
            for (int band = 0; band < 6; band++) {
                int c = alpha(band % 2 == 0 ? 0xFF1A1A1A : 0xFFFFC800, k.fade);
                cylinder(
                        solid,
                        at,
                        new Matrix4f(),
                        0.03F * k.size,
                        postH * band / 6.0F,
                        postH * (band + 1) / 6.0F,
                        10,
                        c,
                        band == 5);
            }
        }
        int yellow = hurt(k, alpha(0xFFFFD400, k.fade)), black = alpha(0xFF161616, k.fade);
        int segs = 14;
        for (int s = 0; s < 4; s++) {
            float[] p = corners[s], q = corners[(s + 1) % 4];
            float dx = q[0] - p[0], dz = q[1] - p[1], len = (float) Math.sqrt(dx * dx + dz * dz);
            // the tape's sideways normal, for the printed blocks on both faces
            float nx = -dz / len * 0.003F, nz = dx / len * 0.003F;
            for (int i = 0; i < segs; i++) {
                float f0 = (float) i / segs, f1 = (float) (i + 1) / segs;
                float sag0 = (float) Math.sin(Math.PI * f0) * 0.08F * k.size,
                        sag1 = (float) Math.sin(Math.PI * f1) * 0.08F * k.size;
                float fl0 = sin(clock * 6.0F + f0 * 9.0F + s) * 0.02F * k.size,
                        fl1 = sin(clock * 6.0F + f1 * 9.0F + s) * 0.02F * k.size;
                float x0 = p[0] + dx * f0, z0 = p[1] + dz * f0, x1 = p[0] + dx * f1, z1 = p[1] + dz * f1;
                float y0 = tapeY - sag0 + fl0, y1 = tapeY - sag1 + fl1;
                quad(solid, k.pose, x0, y0 - th, z0, x1, y1 - th, z1, x1, y1 + th, z1, x0, y0 + th, z0, yellow);
                if (i % 2 == 1) {
                    // the printed lettering, as black blocks on both faces
                    float m0 = 0.15F, m1 = 0.85F;
                    float bx0 = x0 + (x1 - x0) * m0, bz0 = z0 + (z1 - z0) * m0, by0 = y0 + (y1 - y0) * m0;
                    float bx1 = x0 + (x1 - x0) * m1, bz1 = z0 + (z1 - z0) * m1, by1 = y0 + (y1 - y0) * m1;
                    float bh = th * 0.55F;
                    for (int face = -1; face <= 1; face += 2) {
                        float ox = nx * face, oz = nz * face;
                        quad(
                                solid, k.pose, bx0 + ox, by0 - bh, bz0 + oz, bx1 + ox, by1 - bh, bz1 + oz, bx1 + ox,
                                by1 + bh, bz1 + oz, bx0 + ox, by0 + bh, bz0 + oz, black);
                    }
                }
            }
        }
    }

    private static final int[] BALLOONS = {0xFFE8283C, 0xFF2F7FD0, 0xFFF2C21A, 0xFF3CC85A, 0xFFFF6FB0};

    /** Balloons: five shiny rubber balloons above the target's head, their strings tied at its hand, bobbing in the air. */
    private static void balloons(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.8F);
        float tx = k.x + k.width * 0.35F, ty = k.y + k.height * 0.5F, tz = k.z;
        int string = alpha(0xFFE8E8E8, 0.9F * k.fade);
        for (int i = 0; i < BALLOONS.length; i++) {
            float a = i * TAU / BALLOONS.length + sin(clock * 0.5F + i) * 0.2F;
            float spread = 0.45F * k.size;
            float bx = tx + cos(a) * spread + sin(clock * 1.1F + i * 2.0F) * 0.06F;
            float bz = tz + sin(a) * spread + cos(clock * 0.9F + i * 1.7F) * 0.06F;
            float by =
                    k.y + k.height + (0.7F + 0.25F * hash(i + 4.0F)) * k.size * settle + sin(clock * 1.6F + i) * 0.05F;
            float br = 0.17F * k.size;
            // rubber balloons are bright even on their shaded side: a lighter base for the sphere's shading
            int c = hurt(k, alpha(Fx.lerp(BALLOONS[i], 0xFFFFFFFF, 0.22F), k.fade));
            // an egg shape, a little wider at the top, with the tied knot underneath
            Matrix4f m = new Matrix4f(k.pose)
                    .translate(bx, by, bz)
                    .rotateZ(sin(clock + i) * 0.12F)
                    .scale(1.0F, 1.18F, 1.0F);
            sphere(solid, m, 0.0F, 0.0F, 0.0F, br, c, 0.0F);
            float ky = by - br * 1.18F;
            box(
                    solid,
                    new Matrix4f(k.pose).translate(bx, ky, bz),
                    new Matrix4f().rotateY(0.785F),
                    0.0F,
                    -0.01F * k.size,
                    0.0F,
                    0.014F * k.size,
                    0.014F * k.size,
                    0.014F * k.size,
                    shade(c, 0.8F));
            // the rubber shine
            sprite(
                    light,
                    k.pose,
                    k.left,
                    k.up,
                    bx - br * 0.35F,
                    by + br * 0.45F,
                    bz,
                    br * 0.35F,
                    alpha(0xFFFFFFFF, 0.55F * k.fade));
            // the string, swaying a little on its way down
            int segs = 8;
            float sy = ky - 0.02F * k.size;
            float px = bx, py = sy, pz = bz;
            for (int sgi = 1; sgi <= segs; sgi++) {
                float f = (float) sgi / segs;
                float sway = sin(clock * 2.0F + f * 5.0F + i) * 0.04F * (1.0F - f) * k.size;
                float x = bx + (tx - bx) * f + sway, y = sy + (ty - sy) * f, z = bz + (tz - bz) * f;
                line(solid, k, px, py, pz, x, y, z, 0.004F * k.size, string, string);
                px = x;
                py = y;
                pz = z;
            }
        }
    }

    /** Candles: a ring of wax pillar candles on the ground round the target, their flames flickering and glowing warm. */
    private static void candles(Mark k) {
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer flame = glow(k.buffers, FLAME, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 1.15F * k.size * (0.4F + 0.6F * settle);
        int n = 8;
        int wax = alpha(0xFFF3E6C8, k.fade), wick = alpha(0xFF2A2420, k.fade);
        for (int i = 0; i < n; i++) {
            float a = i * TAU / n + clock * 0.05F;
            float x = k.x + cos(a) * r, z = k.z + sin(a) * r;
            float h = (0.16F + 0.12F * hash(i + 1.0F)) * k.size;
            float cr = 0.04F * k.size;
            Matrix4f at = new Matrix4f(k.pose).translate(x, k.y, z);
            cylinder(solid, at, new Matrix4f(), cr, 0.0F, h, 12, hurt(k, wax), true);
            // the wick and its flame: a tall drop that flickers and leans with the draught
            line(solid, k, x, k.y + h, z, x, k.y + h + 0.02F * k.size, z, 0.004F * k.size, wick, wick);
            float flick = 0.85F + 0.15F * sin(clock * 17.0F + i * 3.1F) * sin(clock * 7.0F + i);
            float lean = sin(clock * 3.0F + i) * 0.01F * k.size;
            float fy = k.y + h + 0.05F * k.size;
            tall(flame, k, x + lean, fy, z, 0.028F * k.size, 0.055F * k.size * flick, alpha(0xFFFF9A2A, 0.9F * k.fade));
            tall(
                    flame,
                    k,
                    x + lean * 0.5F,
                    fy - 0.01F * k.size,
                    z,
                    0.014F * k.size,
                    0.03F * k.size * flick,
                    alpha(0xFFFFF2B0, k.fade));
            sprite(light, k.pose, k.left, k.up, x, fy, z, 0.22F * k.size * flick, alpha(0xFFFFB050, 0.35F * k.fade));
            pool(k, x, z, 0.35F * k.size, alpha(0xFFFFA040, 0.25F * flick * k.fade));
        }
    }

    /** Glowing butterflies flying figure-eights around the target, flapping hinged wings. */
    private static void butterflies(Mark k) {
        VertexConsumer wings = glow(k.buffers, WING, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float big = k.width * 1.2F * k.size;
        float s = 0.15F * k.size;
        for (int i = 0; i < 5; i++) {
            float t = clock * 0.7F + i * TAU / 5.0F;
            Vector3f p0 = flutter(k, t, i, big), p1 = flutter(k, t + 0.02F, i, big);
            float yaw = (float) Math.atan2(p1.x - p0.x, p1.z - p0.z);
            float flap = 0.15F + 1.1F * Math.abs(sin(clock * 14.0F + i * 1.7F));
            int c = hurt(k, whiter(k.colour(hue(i * 72), 0.9F)));
            Matrix4f m = new Matrix4f(k.pose).translate(p0.x, p0.y, p0.z).rotateY(yaw);
            Matrix4f rw = new Matrix4f(m).rotateZ(flap);
            vertex(wings, rw, 0.0F, 0.0F, -s, 0.0F, 1.0F, c);
            vertex(wings, rw, s * 1.1F, 0.0F, -s, 1.0F, 1.0F, c);
            vertex(wings, rw, s * 1.1F, 0.0F, s, 1.0F, 0.0F, c);
            vertex(wings, rw, 0.0F, 0.0F, s, 0.0F, 0.0F, c);
            Matrix4f lw = new Matrix4f(m).rotateZ(-flap);
            vertex(wings, lw, 0.0F, 0.0F, -s, 0.0F, 1.0F, c);
            vertex(wings, lw, -s * 1.1F, 0.0F, -s, 1.0F, 1.0F, c);
            vertex(wings, lw, -s * 1.1F, 0.0F, s, 1.0F, 0.0F, c);
            vertex(wings, lw, 0.0F, 0.0F, s, 0.0F, 0.0F, c);
            sprite(light, k.pose, k.left, k.up, p0.x, p0.y, p0.z, s * 0.35F, alpha(-1, 0.9F * k.fade));
            sprite(light, k.pose, k.left, k.up, p0.x, p0.y, p0.z, s * 2.2F, k.colour(hue(i * 72), 0.22F));
            pool(k, p0.x, p0.z, s * 1.6F, k.colour(hue(i * 72), 0.18F));
        }
    }

    private static Vector3f flutter(Mark k, float t, int i, float big) {
        float lx = cos(t) * big, lz = sin(2.0F * t) * big * 0.5F;
        float turn = i * TAU / 5.0F;
        return new Vector3f(
                k.x + lx * cos(turn) - lz * sin(turn),
                k.y + k.height * (0.5F + 0.3F * sin(t * 1.5F + i)),
                k.z + lx * sin(turn) + lz * cos(turn));
    }

    private static final float[][] PLANETS = {
        {0.3F, 0.35F, 1.6F, 0.04F}, {0.48F, -0.5F, 1.0F, 0.055F}, {0.66F, 0.2F, 0.65F, 0.045F}
    };

    /** A small solar system over the head: a lit core, three moons on tilted orbits (one ringed), dotted orbit paths. */
    private static void planets(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float cx = k.x, cy = k.y + k.height + 0.55F * k.size, cz = k.z;
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float rc = 0.11F * k.size * (1.0F + 0.2F * k.hit);
        sphere(solid, k.pose, cx, cy, cz, rc, hurt(k, k.colour(0, 1.0F)), clock * 0.8F);
        sprite(light, k.pose, k.left, k.up, cx, cy, cz, rc * 3.2F, k.colour(0, 0.45F + 0.4F * k.hit));
        for (int o = 0; o < PLANETS.length; o++) {
            float[] p = PLANETS[o];
            Matrix4f rot = new Matrix4f().rotateY(o * 2.1F + clock * 0.1F).rotateX(p[1]);
            float big = p[0] * k.size * settle;
            float a = clock * p[2] + o * 2.0F;
            Vector3f q = rot.transformPosition(new Vector3f(cos(a) * big, 0.0F, sin(a) * big));
            int c = hurt(k, k.colour(hue(o * 100 + 60), 1.0F));
            float rs = p[3] * k.size;
            sphere(solid, k.pose, cx + q.x, cy + q.y, cz + q.z, rs, c, clock * 2.0F);
            sprite(
                    light,
                    k.pose,
                    k.left,
                    k.up,
                    cx + q.x,
                    cy + q.y,
                    cz + q.z,
                    rs * 2.5F,
                    k.colour(hue(o * 100 + 60), 0.3F));
            if (o == 1) {
                Matrix4f rm = new Matrix4f(k.pose)
                        .translate(cx + q.x, cy + q.y, cz + q.z)
                        .rotateX(0.5F)
                        .rotateZ(0.3F);
                disc(glow(k.buffers, HALO, false), rm, rs * 2.4F, k.colour(hue(o * 100 + 60), 0.8F));
            }
            for (int d = 0; d < 36; d++) {
                float ang = d * TAU / 36.0F;
                Vector3f e = rot.transformPosition(new Vector3f(cos(ang) * big, 0.0F, sin(ang) * big));
                sprite(
                        light,
                        k.pose,
                        k.left,
                        k.up,
                        cx + e.x,
                        cy + e.y,
                        cz + e.z,
                        0.014F * k.size,
                        k.colour(hue(o * 100 + 60), 0.4F));
            }
        }
    }

    /** A ring of flickering flames at the target's feet, embers rising from it and sparks bursting on every hit. */
    private static void fire(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 0.95F * k.size * (0.4F + 0.6F * settle);
        VertexConsumer flames = glow(k.buffers, FLAME, false);
        int warm = 0xFFFF7A1A;
        for (int i = 0; i < 16; i++) {
            float a = i * TAU / 16.0F + clock * 0.4F;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            float flick = 0.75F + 0.25F * sin(clock * 9.0F + i * 2.3F) + 0.15F * sin(clock * 15.7F + i * 4.1F);
            float hh = 0.36F * k.size * flick * (1.0F + 0.4F * k.hit), hw = 0.14F * k.size;
            int base = Fx.lerp(k.colour(hue(i * 20), 1.0F) | 0xFF000000, warm, 0.5F);
            int fc = hurt(k, alpha(base, k.fade));
            tall(flames, k, px, k.y + hh * 0.9F, pz, hw, hh, fc);
            tall(flames, k, px, k.y + hh * 0.8F, pz, hw * 0.8F, hh * 0.85F, fc);
            tall(flames, k, px, k.y + hh * 0.55F, pz, hw * 0.55F, hh * 0.6F, alpha(whiter(base), k.fade * 0.8F));
        }
        Matrix4f g = new Matrix4f(k.pose).translate(k.x, k.y + 0.03F, k.z).rotateY(clock * 0.2F);
        disc(glow(k.buffers, HALO, false), g, r * 1.15F, alpha(warm, 0.45F * k.fade));
        pool(k, k.x, k.z, r * 1.5F, alpha(warm, 0.25F * k.fade));
        int ember = whiter(Fx.lerp(k.colour(0, 1.0F) | 0xFF000000, warm, 0.5F));
        emit(10.0F + 40.0F * k.hit, () -> {
            float a = RANDOM.nextFloat() * TAU;
            Fx.spawn()
                    .at(k.world(k.x + cos(a) * r, k.y + 0.15F, k.z + sin(a) * r))
                    .vel(cos(a) * 0.1, 0.6 + RANDOM.nextDouble() * 0.5, sin(a) * 0.1)
                    .tex(Fx.Tex.GLOW)
                    .size(0.035F * k.size, 0.0F)
                    .life(0.7F + RANDOM.nextFloat() * 0.5F)
                    .drag(0.8F)
                    .twinkle(0.6F)
                    .colour(ember, warm & 0xFFFFFF);
        });
        if (k.struck) {
            for (int i = 0; i < 14; i++) {
                float a = RANDOM.nextFloat() * TAU;
                Fx.spawn()
                        .at(k.world(k.x, k.y + k.height * 0.5F, k.z))
                        .vel(cos(a) * 2.0, 0.5 + RANDOM.nextDouble() * 1.5, sin(a) * 2.0)
                        .tex(Fx.Tex.GLOW)
                        .size(0.05F * k.size, 0.0F)
                        .life(0.5F + RANDOM.nextFloat() * 0.3F)
                        .drag(2.5F)
                        .colour(ember, warm & 0xFFFFFF);
            }
        }
    }

    /** A cage of light lines around the target with a scanner band sweeping up and down it. */
    private static void hologram(Mark k) {
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        float grow = smooth(k.since / 0.5F);
        float r = k.width * 0.85F * k.size, h = k.height * 1.08F * grow, y0 = k.y;
        float turn = clock * 0.35F;
        int c = hurt(k, k.colour(0, 0.6F)), faint = hurt(k, k.colour(0, 0.25F));
        for (int i = 0; i < 10; i++) {
            float a = turn + i * TAU / 10.0F;
            float px = k.x + cos(a) * r, pz = k.z + sin(a) * r;
            line(light, k, px, y0, pz, px, y0 + h, pz, 0.02F * k.size, c, c);
        }
        for (int j = 0; j <= 4; j++) ring(light, k, y0 + h * j / 4.0F, r, 0.015F * k.size, faint, turn);
        float sy = y0 + h * (0.5F + 0.5F * sin(clock * 1.6F));
        ring(light, k, sy, r * 1.03F, 0.05F * k.size, whiter(k.colour(0, 0.9F)), turn);
        disc(light, new Matrix4f(k.pose).translate(k.x, sy, k.z), r * 1.15F, k.colour(0, 0.2F));
        if (hash((float) Math.floor(clock * 6.0F)) > 0.7F) {
            float gy = y0 + h * hash((float) Math.floor(clock * 6.0F) + 3.0F);
            ring(light, k, gy, r * 1.08F, 0.03F * k.size, k.colour(120, 0.5F), turn + 0.2F);
        }
        pool(k, k.x, k.z, r * 1.3F, k.colour(0, 0.2F));
    }

    /** Stars spread on a slowly turning sphere round the target, joined by faint lines, with drifting dust. */
    private static void constellation(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float big = k.width * 1.25F * k.size * (0.5F + 0.5F * settle);
        float cy = k.y + k.height * 0.55F;
        VertexConsumer stars = glow(k.buffers, STAR, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        Matrix4f rot = new Matrix4f().rotateY(clock * 0.3F).rotateX(0.2F * sin(clock * 0.4F));
        int n = 10;
        Vector3f[] p = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            float yy = 1.0F - 2.0F * (i + 0.5F) / n, rr = (float) Math.sqrt(1.0F - yy * yy), th = i * 2.39996F;
            p[i] = rot.transformPosition(new Vector3f(cos(th) * rr * big, yy * big * 1.1F, sin(th) * rr * big))
                    .add(k.x, cy, k.z);
        }
        for (int i = 0; i < n; i++) {
            int j = i + 1 < n ? i + 1 : -1;
            if (j >= 0)
                line(
                        light,
                        k,
                        p[i].x,
                        p[i].y,
                        p[i].z,
                        p[j].x,
                        p[j].y,
                        p[j].z,
                        0.014F * k.size,
                        k.colour(hue(i * 36), 0.35F),
                        k.colour(hue(j * 36), 0.35F));
            if (i % 3 == 0 && i + 3 < n)
                line(
                        light,
                        k,
                        p[i].x,
                        p[i].y,
                        p[i].z,
                        p[i + 3].x,
                        p[i + 3].y,
                        p[i + 3].z,
                        0.01F * k.size,
                        k.colour(hue(i * 36), 0.22F),
                        k.colour(hue(i * 36 + 108), 0.22F));
        }
        for (int i = 0; i < n; i++) {
            float tw = 0.6F + 0.4F * sin(clock * 5.0F + i * 2.7F);
            float s = 0.09F * k.size * tw * (i % 3 == 0 ? 1.4F : 1.0F) * (1.0F + 0.3F * k.hit);
            sprite(
                    stars,
                    k.pose,
                    k.left,
                    k.up,
                    p[i].x,
                    p[i].y,
                    p[i].z,
                    s,
                    hurt(k, whiter(k.colour(hue(i * 36), 0.95F))));
        }
        for (int i = 0; i < 18; i++) {
            float seed = i * 3.7F;
            float a = hash(seed) * TAU + clock * (0.2F + 0.3F * hash(seed + 1.0F));
            float d = big * (0.6F + 0.7F * hash(seed + 2.0F));
            float y = cy + (hash(seed + 3.0F) - 0.5F) * k.height * 1.2F + 0.1F * sin(clock + i);
            sprite(
                    light,
                    k.pose,
                    k.left,
                    k.up,
                    k.x + cos(a) * d,
                    y,
                    k.z + sin(a) * d,
                    0.02F * k.size,
                    k.colour(hue(i * 20), 0.5F * (0.5F + 0.5F * sin(clock * 3.0F + i))));
        }
    }

    /** Shimmering bubbles rising from the feet that pop into droplets at head height. */
    private static void bubbles(Mark k) {
        VertexConsumer film = shape(k.buffers, BUBBLE, false);
        VertexConsumer shine = glow(k.buffers, BUBBLE, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        for (int i = 0; i < 12; i++) {
            float seed = i * 7.31F;
            float p = frac(clock * (0.25F + 0.12F * hash(seed)) + hash(seed + 1.0F));
            float a = hash(seed + 2.0F) * TAU + clock * 0.4F;
            float d = (0.5F + 0.6F * hash(seed + 3.0F)) * k.width * k.size;
            float px = k.x + cos(a) * d + 0.06F * k.size * sin(clock * 2.1F + i);
            float pz = k.z + sin(a) * d + 0.06F * k.size * cos(clock * 1.7F + i);
            float py = k.y + p * k.height * 1.15F;
            float s = (0.05F + 0.05F * hash(seed + 4.0F)) * k.size * (0.6F + 0.4F * Math.min(1.0F, p * 4.0F));
            int off = hue(i * 30 + (int) (clock * 60.0F));
            if (p < 0.88F) {
                float in = Math.min(1.0F, p * 8.0F);
                sprite(film, k.pose, k.left, k.up, px, py, pz, s, hurt(k, whiter(k.colour(off, 0.85F * in))));
                sprite(shine, k.pose, k.left, k.up, px, py, pz, s, k.colour(hue(off + 120), 0.35F * in));
                shadow(k, px, pz, s * 1.1F, 0.18F * (1.0F - p) * in);
            } else {
                float pop = (p - 0.88F) / 0.12F;
                sprite(
                        shine,
                        k.pose,
                        k.left,
                        k.up,
                        px,
                        py,
                        pz,
                        s * (1.0F + 1.5F * pop),
                        k.colour(off, 0.8F * (1.0F - pop)));
                for (int j = 0; j < 6; j++) {
                    float b = j * TAU / 6.0F + i;
                    float dd = s * (1.0F + 3.0F * pop);
                    float dx = cos(b) * dd, dy = sin(b) * dd - pop * pop * 0.1F * k.size;
                    sprite(
                            light,
                            k.pose,
                            k.left,
                            k.up,
                            px + k.left.x * dx + k.up.x * dy,
                            py + k.left.y * dx + k.up.y * dy,
                            pz + k.left.z * dx + k.up.z * dy,
                            0.02F * k.size,
                            whiter(k.colour(off, 0.9F * (1.0F - pop))));
                }
            }
        }
    }

    /** A double helix of lit, tumbling cubes winding up around the target, the two strands joined by rungs. */
    private static void dna(Mark k) {
        float settle = backOut(k.since / 0.6F);
        float r = k.width * 0.85F * k.size * (0.4F + 0.6F * settle);
        float h = k.height * 1.1F;
        float s = 0.045F * k.size * (1.0F + 0.2F * k.hit);
        VertexConsumer solid = shape(k.buffers, SOLID, false);
        VertexConsumer light = glow(k.buffers, LIGHT, false);
        int n = 12;
        for (int j = 0; j < n; j++) {
            float py = k.y + 0.05F + h * j / (n - 1);
            float[] xs = new float[2], zs = new float[2];
            for (int strand = 0; strand < 2; strand++) {
                float a = clock * 1.4F + j * 0.62F + strand * (float) Math.PI;
                xs[strand] = k.x + cos(a) * r;
                zs[strand] = k.z + sin(a) * r;
                Matrix4f rot = new Matrix4f().rotateY(clock * 2.0F + j).rotateX(clock * 1.3F + j * 0.5F);
                int c = hurt(k, k.colour(hue(strand * 180 + j * 8), 1.0F));
                cube(solid, k.pose, xs[strand], py, zs[strand], s, rot, c);
                sprite(
                        light,
                        k.pose,
                        k.left,
                        k.up,
                        xs[strand],
                        py,
                        zs[strand],
                        s * 2.6F,
                        k.colour(hue(strand * 180 + j * 8), 0.25F));
            }
            if (j % 2 == 0)
                line(
                        light,
                        k,
                        xs[0],
                        py,
                        zs[0],
                        xs[1],
                        py,
                        zs[1],
                        0.016F * k.size,
                        k.colour(hue(j * 8), 0.45F),
                        k.colour(hue(180 + j * 8), 0.45F));
        }
        pool(k, k.x, k.z, r * 1.4F, k.colour(0, 0.15F));
    }

    private static void emit(float rate, Runnable one) {
        owed = Math.min(owed + step * rate, 8.0F);

        while (owed >= 1.0F) {
            --owed;
            one.run();
        }
    }

    private static void sprite(
            VertexConsumer vc, Matrix4f m, Vector3f left, Vector3f up, float x, float y, float z, float r, int c) {
        if (c >>> 24 != 0) {
            float lx = left.x * r;
            float ly = left.y * r;
            float lz = left.z * r;
            float ux = up.x * r;
            float uy = up.y * r;
            float uz = up.z * r;
            vertex(vc, m, x - lx - ux, y - ly - uy, z - lz - uz, 0.0F, 1.0F, c);
            vertex(vc, m, x + lx - ux, y + ly - uy, z + lz - uz, 1.0F, 1.0F, c);
            vertex(vc, m, x + lx + ux, y + ly + uy, z + lz + uz, 1.0F, 0.0F, c);
            vertex(vc, m, x - lx + ux, y - ly + uy, z - lz + uz, 0.0F, 0.0F, c);
        }
    }

    private static int whiter(int c) {
        return c & 0xFF000000 | Fx.lerp(c | 0xFF000000, -1, 0.45F) & 0xFFFFFF;
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, int c) {
        vc.addVertex((Matrix4fc) m, x, y, z)
                .setUv(u, v)
                .setColor(c)
                .setOverlay(0)
                .setLight(15728880)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    static int alpha(int c, float a) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, a)) * (float) (c >>> 24)) << 24 | c & 0xFFFFFF;
    }

    static {
        GLOW = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
        TRANSLUCENT = pipeline("target_esp", BlendFunction.TRANSLUCENT, false);
        TRANSLUCENT_TOP = pipeline("target_esp_top", BlendFunction.TRANSLUCENT, true);
        ADDITIVE = pipeline("target_esp_glow", GLOW, false);
        ADDITIVE_TOP = pipeline("target_esp_glow_top", GLOW, true);
        TYPES = new HashMap<>();
        ARCS = texture("disc_arcs");
        TREFOIL = texture("disc_trefoil");
        DIAMONDS = texture("disc_diamonds");
        SIGHT = texture("marker_sight");
        TRIANGLE = texture("marker_triangle");
        HALO = texture("halo");
        LIGHT = texture("glow");
        START = System.nanoTime();
        RANDOM = new Random();
        discSpin = new float[3];
        discRock = new float[3];
        discPhase = new float[3];
        discLean = new float[3];
        markerSpin = 1.0F;
        roll();
        ORBITS = new float[][] {{24.0F, 0.0F, 1.6F}, {-28.0F, 120.0F, -1.3F}, {62.0F, 240.0F, 1.1F}};
    }

    private static record Mark(
            MultiBufferSource buffers,
            Matrix4f pose,
            LivingEntity t,
            Vector3f left,
            Vector3f up,
            Vec3 cam,
            float x,
            float y,
            float z,
            float width,
            float height,
            float fade,
            float since,
            float size,
            float hit,
            boolean struck,
            boolean seen) {
        int colour(int offset, float alpha) {
            return Modules.MARKER.colour(this.t, offset, alpha * this.fade);
        }

        Vec3 world(float px, float py, float pz) {
            return new Vec3(this.cam.x + (double) px, this.cam.y + (double) py, this.cam.z + (double) pz);
        }
    }
}
