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
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The seasons of Ambience, all of it only on this screen: winter (snowfall, snow on the ground and on roofs) and
 * sakura (pink leaves, petals falling from the trees and the sky, petals lying on the ground).
 */
public final class Seasons {
    private static final String NS = "dreamvisual";
    static final Identifier FLAKE = Identifier.fromNamespaceAndPath(NS, "textures/season/flake_soft.png");
    static final Identifier BALL = Identifier.fromNamespaceAndPath(NS, "textures/season/flake_ball.png");
    static final Identifier PETAL = Identifier.fromNamespaceAndPath(NS, "textures/season/petal.png");
    static final Identifier FLOWER = Identifier.fromNamespaceAndPath(NS, "textures/season/flower.png");
    static final Identifier MAPLE = Identifier.fromNamespaceAndPath(NS, "textures/season/leaf_maple.png");
    static final Identifier OAK = Identifier.fromNamespaceAndPath(NS, "textures/season/leaf_oak.png");
    private static boolean autumnLeaves;
    static final Identifier COVER = Identifier.fromNamespaceAndPath(NS, "textures/season/snow_cover.png");
    static final Identifier FOOT = Identifier.fromNamespaceAndPath(NS, "textures/season/footprint.png");
    private static final int MAX_PRINTS = 900;
    private static final float PRINT_LIFE = 60.0F;
    private static final List<Print> PRINTS = new ArrayList<>();
    private static final java.util.Map<Integer, double[]> STEPS = new java.util.HashMap<>();

    private static final int MAX_SNOW = 6000;
    private static final int MAX_PETALS = 2500;
    private static final int KIND_FLAKE = 0, KIND_BALL = 1, KIND_PETAL = 2, KIND_FLOWER = 3;

    private static final List<Bit> BITS = new ArrayList<>();
    private static final Random RND = new Random();
    private static final org.joml.Quaternionf FLUT_Q = new org.joml.Quaternionf();
    private static final Vector3f FLUT_N = new Vector3f();
    private static ClientLevel level;
    private static long lastFrame;

    // the ground: one entry per column around the player
    private static Column[] columns = new Column[0];
    private static Column[] grid = new Column[0];
    private static int builtX = Integer.MIN_VALUE, builtZ = Integer.MIN_VALUE, builtRadius, builtSeason;
    private static int builtAge;

    // leaves
    private static boolean leavesHooked;
    private static boolean leavesOn;
    private static int leafColour;

    private Seasons() {}

    /** 0 off, 1 winter, 2 sakura, 3 autumn (falling leaves like sakura, in autumn colours). */
    static int season() {
        Ambience a = Modules.AMBIENCE;
        return a.enabled() ? a.season.index() : 0;
    }

    // ------------------------------------------------------------------ tick

    /** Every client tick, also with Ambience off (so the leaves go back to green). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            BITS.clear();
            columns = new Column[0];
            grid = new Column[0];
            level = null;
            return;
        }
        if (mc.level != level) {
            level = mc.level;
            BITS.clear();
            PRINTS.clear();
            STEPS.clear();
            columns = new Column[0];
            grid = new Column[0];
            builtX = Integer.MIN_VALUE;
        }
        hookLeaves();
        updateLeaves(mc);

        int season = season();
        if (season == 0) {
            if (!BITS.isEmpty()) BITS.clear();
            columns = new Column[0];
            grid = new Column[0];
            return;
        }
        if (mc.isPaused()) return;
        Ambience a = Modules.AMBIENCE;
        Vec3 eye = mc.player.getEyePosition();
        rebuildGround(mc.level, eye, season, a);
        if (season == 1) {
            if (a.snowCover.on() && a.footprints.on()) footprints(mc.level, eye);
            else PRINTS.clear();
            if (a.snowfall.on()) spawnSky(mc.level, eye, (int) Math.round(14.0 * a.snowDensity.get() / 100.0), true);
        } else {
            spawnSky(mc.level, eye, (int) Math.round(2.5 * a.petalsSky.get() / 100.0 + RND.nextDouble()), false);
            spawnFromTrees(mc.level, eye, a.petalsTrees.get() / 100.0);
        }
    }

    /** A print under each foot of every player walking on the snow, left and right in turn. */
    private static void footprints(ClientLevel lv, Vec3 eye) {
        float now = clock();
        PRINTS.removeIf(p -> now - p.born > PRINT_LIFE);
        for (net.minecraft.world.entity.player.Player pl : lv.players()) {
            if (pl.isSpectator() || pl.distanceToSqr(eye) > 48.0 * 48.0) continue;
            double[] last = STEPS.get(pl.getId());
            double x = pl.getX(), z = pl.getZ();
            if (last == null) {
                STEPS.put(pl.getId(), new double[] {x, z, 0});
                continue;
            }
            double dx = x - last[0], dz = z - last[1];
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 4.0) { // teleported
                last[0] = x;
                last[1] = z;
                continue;
            }
            if (!pl.onGround() || dist < (pl.isSprinting() ? 0.85 : 0.6)) continue;
            float fx = (float) (dx / dist), fz = (float) (dz / dist);
            float side = last[2] == 0 ? 1.0F : -1.0F;
            last[0] = x;
            last[1] = z;
            last[2] = 1 - last[2];
            double px = x - fz * 0.15F * side, pz = z + fx * 0.15F * side;
            if (Double.isNaN(snowAt(px, pz))) continue;
            if (Math.abs(snowAt(px, pz) - pl.getY()) > 0.6) continue; // flying over it, not walking in it
            PRINTS.add(new Print(px, pz, fx, fz, now, side));
            if (PRINTS.size() > MAX_PRINTS) PRINTS.remove(0);
        }
    }

    private static float clock() {
        return (System.currentTimeMillis() % 86_400_000L) / 1000.0F;
    }

    private static void spawnSky(ClientLevel lv, Vec3 eye, int count, boolean snow) {
        int cap = snow ? MAX_SNOW : MAX_PETALS;
        for (int i = 0; i < count && BITS.size() < cap; i++) {
            double ang = RND.nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(RND.nextDouble()) * 30.0;
            double x = eye.x + Math.cos(ang) * r;
            double z = eye.z + Math.sin(ang) * r;
            int bx = Mth.floor(x), bz = Mth.floor(z);
            if (!lv.isLoaded(new BlockPos(bx, (int) eye.y, bz))) continue;
            int top = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
            double lo = Math.max(top + 0.5, eye.y - 12.0), hi = eye.y + 24.0;
            if (lo >= hi) continue; // under a roof or a cliff: nothing falls here
            double y = lo + RND.nextDouble() * (hi - lo);
            if (snow) {
                Bit b = new Bit(RND.nextFloat() < 0.18F ? KIND_BALL : KIND_FLAKE, x, y, z);
                b.vy = -(0.9F + RND.nextFloat() * 0.8F);
                b.size = (b.kind == KIND_BALL ? 0.05F : 0.08F) + RND.nextFloat() * 0.05F;
                BITS.add(b);
            } else {
                BITS.add(petal(x, y, z));
            }
        }
    }

    private static void spawnFromTrees(ClientLevel lv, Vec3 eye, double amount) {
        if (amount <= 0.0) return;
        int samples = (int) Math.round(90.0 * amount);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < samples && BITS.size() < MAX_PETALS; i++) {
            int x = Mth.floor(eye.x + (RND.nextDouble() - 0.5) * 44.0);
            int z = Mth.floor(eye.z + (RND.nextDouble() - 0.5) * 44.0);
            int y = Mth.floor(eye.y + (RND.nextDouble() - 0.35) * 30.0);
            p.set(x, y, z);
            if (!lv.isLoaded(p)) continue;
            if (!(lv.getBlockState(p).getBlock() instanceof LeavesBlock)) continue;
            p.setY(y - 1);
            if (!lv.getBlockState(p).isAir()) continue;
            if (RND.nextFloat() > 0.6F) continue;
            Bit b = petal(x + RND.nextDouble(), y - 0.05, z + RND.nextDouble());
            b.vy = -0.15F;
            BITS.add(b);
        }
    }

    private static Bit petal(double x, double y, double z) {
        Bit b = new Bit(RND.nextFloat() < (season() == 3 ? 0.45F : 0.08F) ? KIND_FLOWER : KIND_PETAL, x, y, z);
        b.vy = -(0.45F + RND.nextFloat() * 0.35F);
        b.size = (b.kind == KIND_FLOWER ? 0.17F : 0.13F) + RND.nextFloat() * 0.05F;
        b.axis = new Vector3f(RND.nextFloat() - 0.5F, RND.nextFloat() - 0.5F, RND.nextFloat() - 0.5F).normalize();
        b.spin = (1.6F + RND.nextFloat() * 2.4F) * (RND.nextBoolean() ? 1 : -1);
        b.turn = RND.nextFloat() * 6.28F;
        return b;
    }

    // ------------------------------------------------------------------ ground

    private static void rebuildGround(ClientLevel lv, Vec3 eye, int season, Ambience a) {
        boolean wants = season == 1 ? a.snowCover.on() : a.groundPetals.on();
        if (!wants) {
            columns = new Column[0];
            grid = new Column[0];
            builtX = Integer.MIN_VALUE;
            return;
        }
        int radius = (int) Math.round(season == 1 ? a.snowRadius.get() : Math.min(40.0, a.snowRadius.get()));
        int px = Mth.floor(eye.x), pz = Mth.floor(eye.z);
        builtAge++;
        boolean moved = Math.abs(px - builtX) >= 3 || Math.abs(pz - builtZ) >= 3;
        if (!moved && builtRadius == radius && builtSeason == season && builtAge < 40) return;
        builtX = px;
        builtZ = pz;
        builtRadius = radius;
        builtSeason = season;
        builtAge = 0;

        List<Column> out = new ArrayList<>(radius * radius * 4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int r2 = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > r2) continue;
                int x = px + dx, z = pz + dz;
                int h = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                p.set(x, h - 1, z);
                if (!lv.isLoaded(p)) continue;
                BlockState st = lv.getBlockState(p);
                if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                VoxelShape shape = st.getShape(lv, p);
                if (shape.isEmpty()) continue;
                float top = (float) (h - 1 + shape.max(Direction.Axis.Y));
                p.setY(h);
                out.add(new Column(
                        x, z, top, lv.getBrightness(LightLayer.SKY, p), lv.getBrightness(LightLayer.BLOCK, p)));
            }
        }
        // neighbours for the snow's sides
        Column[] arr = out.toArray(new Column[0]);
        java.util.HashMap<Long, Column> at = new java.util.HashMap<>(arr.length * 2);
        for (Column c : arr) at.put(key(c.x, c.z), c);
        for (Column c : arr) c.k = drift(c.x, c.z);
        for (Column c : arr) {
            c.n = at.get(key(c.x, c.z - 1));
            c.s = at.get(key(c.x, c.z + 1));
            c.w = at.get(key(c.x - 1, c.z));
            c.e = at.get(key(c.x + 1, c.z));
            // each corner: the mean drift of the columns around it that sit on the same level, so flat ground
            // gets smooth heaps instead of steps
            c.kc[0] = corner(at, c, c.x - 1, c.z - 1); // x0 z0
            c.kc[1] = corner(at, c, c.x - 1, c.z); //     x0 z1
            c.kc[2] = corner(at, c, c.x, c.z); //         x1 z1
            c.kc[3] = corner(at, c, c.x, c.z - 1); //     x1 z0
        }
        Column[] g = new Column[(2 * radius + 1) * (2 * radius + 1)];
        for (Column c : arr) g[(c.x - px + radius) * (2 * radius + 1) + (c.z - pz + radius)] = c;
        grid = g;
        columns = arr;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /** The corner whose four columns start at (x, z): mean drift of those on the same level as {@code c}. */
    private static float corner(java.util.HashMap<Long, Column> at, Column c, int x, int z) {
        float sum = 0.0F;
        int n = 0;
        for (int i = 0; i < 4; i++) {
            Column o = at.get(key(x + (i & 1), z + (i >> 1)));
            if (o != null && Math.abs(o.top - c.top) < 0.01F) {
                sum += o.k;
                n++;
            }
        }
        return n == 0 ? c.k : sum / n;
    }

    /** Smooth noise over the ground, 0.55..1.45: how deep the snow lies on this column. */
    private static float drift(int x, int z) {
        float v = 0.0F, w = 0.0F;
        for (int o = 0; o < 2; o++) {
            float scale = o == 0 ? 7.0F : 3.0F, weight = o == 0 ? 0.7F : 0.3F;
            float fx = x / scale, fz = z / scale;
            int x0 = Mth.floor(fx), z0 = Mth.floor(fz);
            float tx = fx - x0, tz = fz - z0;
            tx = tx * tx * (3 - 2 * tx);
            tz = tz * tz * (3 - 2 * tz);
            float a = hash(x0, z0, o), b = hash(x0 + 1, z0, o), c = hash(x0, z0 + 1, o), d = hash(x0 + 1, z0 + 1, o);
            v += weight * Mth.lerp(tz, Mth.lerp(tx, a, b), Mth.lerp(tx, c, d));
            w += weight;
        }
        return 0.55F + 0.9F * (v / w);
    }

    private static float hash(int x, int z, int salt) {
        long h = x * 73856093L ^ z * 19349663L ^ salt * 83492791L;
        h = (h ^ (h >>> 13)) * 0x5DEECE66DL;
        return ((h >>> 20) & 1023) / 1023.0F;
    }

    /** Height of the snow's surface at a point (between the corners of its column), or NaN off the snow. */
    static double snowAt(double x, double z) {
        Column c = columnAt(Mth.floor(x), Mth.floor(z));
        if (c == null) return Double.NaN;
        float depth = Modules.AMBIENCE.snowDepth.f() / 160.0F; // a real dusting: a tenth of what it was
        float tx = (float) (x - c.x), tz = (float) (z - c.z);
        float k = Mth.lerp(tx, Mth.lerp(tz, c.kc[0], c.kc[1]), Mth.lerp(tz, c.kc[3], c.kc[2]));
        return c.top + depth * k;
    }

    // ------------------------------------------------------------------ leaves

    /** Wraps the colour of every tinted leaves block once, so sakura can paint them pink. */
    private static void hookLeaves() {
        if (leavesHooked) return;
        leavesHooked = true;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof LeavesBlock)) continue;
            BlockColor original = ColorProviderRegistry.BLOCK.get(block);
            if (original == null) continue;
            ColorProviderRegistry.BLOCK.register(
                    (state, getter, pos, tint) -> leavesOn ? pink(pos) : original.getColor(state, getter, pos, tint),
                    block);
        }
    }

    private static int pink(BlockPos pos) {
        int c = leafColour;
        if (pos == null) return c;
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        // some leaves deeper, some lighter, all clearly pink: from afar they must not wash out to white
        float k = ((h >>> 40) & 255) / 255.0F;
        if (autumnLeaves) {
            // a mixed autumn crown: the chosen colour, with deep reds and golden yellows among it
            float j = ((h >>> 24) & 255) / 255.0F;
            int base = c | 0xFF000000;
            if (j < 0.3F) return Fx.lerp(base, 0xFFB8261A, 0.7F * (1.0F - j / 0.3F) + 0.2F);
            if (j > 0.7F) return Fx.lerp(base, 0xFFF2C12E, 0.8F * (j - 0.7F) / 0.3F + 0.2F);
            return Fx.lerp(base, k < 0.5F ? 0xFF9A3A12 : 0xFFFFA040, Math.abs(k - 0.5F) * 0.6F);
        }
        return k < 0.5F
                ? Fx.lerp(c | 0xFF000000, 0xFFD63A84, (0.5F - k) * 0.6F)
                : Fx.lerp(c | 0xFF000000, 0xFFFFA6CF, (k - 0.5F) * 0.4F);
    }

    private static void updateLeaves(Minecraft mc) {
        Ambience a = Modules.AMBIENCE;
        boolean autumn = season() == 3;
        boolean on = (season() == 2 && a.sakuraLeaves.on()) || (autumn && a.autumnLeaves.on());
        int colour = (autumn ? a.autumnColour.argb() : a.leafColour.argb()) | 0xFF000000;
        if (on != leavesOn || (on && (colour != leafColour || autumn != autumnLeaves))) {
            leavesOn = on;
            leafColour = colour;
            autumnLeaves = autumn;
            if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
        }
    }

    // ------------------------------------------------------------------ render

    /** In the world pass, after the entities. */
    public static void render(PoseStack ps, float pt) {
        int season = season();
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        if (season == 0 || mc.level == null || mc.player == null) return;
        if (mc.isPaused()) dt = 0.0F;
        Ambience a = Modules.AMBIENCE;
        Show.View v = Show.view(ps);
        float darken = mc.level.getSkyDarken();
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;

        if (season == 1) {
            if (a.snowCover.on()) {
                drawCover(v, darken, a.snowDepth.f() / 160.0F, a.snowRadius.f());
                drawPrints(v, darken);
            }
        } else if (a.groundPetals.on()) {
            drawGroundPetals(v, darken, a.groundDensity.f() / 100.0F, a.petalSize.f() / 100.0F);
        }

        simulate(mc.level, dt, time, season == 1 ? a.snowWind.f() / 100.0F : a.petalWind.f() / 100.0F);
        BlockPos eye = BlockPos.containing(v.cam());
        float light = light(
                mc.level.getBrightness(LightLayer.SKY, eye), mc.level.getBrightness(LightLayer.BLOCK, eye), darken);
        if (season == 1) {
            float size = a.snowSize.f() / 100.0F;
            drawFalling(v, FLAKE, KIND_FLAKE, size, light, 0.95F);
            drawFalling(v, BALL, KIND_BALL, size, light, 1.0F);
        } else {
            float size = a.petalSize.f() / 100.0F;
            boolean autumn = season == 3;
            drawPetals(v, autumn ? MAPLE : PETAL, KIND_PETAL, size * (autumn ? 1.3F : 1.0F), light);
            drawPetals(v, autumn ? OAK : FLOWER, KIND_FLOWER, size * (autumn ? 1.2F : 1.0F), light);
        }
    }

    private static float light(int sky, int block, float darken) {
        float l = Math.max(block, sky - darken) / 15.0F;
        return 0.16F + 0.84F * Mth.clamp(l, 0.0F, 1.0F);
    }

    private static int grey(float l, float a, int tint) {
        int r = Math.round((tint >> 16 & 255) * l),
                g = Math.round((tint >> 8 & 255) * l),
                b = Math.round((tint & 255) * l);
        return Math.round(Mth.clamp(a, 0.0F, 1.0F) * 255.0F) << 24 | r << 16 | g << 8 | b;
    }

    private static void simulate(ClientLevel lv, float dt, float time, float wind) {
        if (dt <= 0.0F) return;
        // gusts: the wind rises and falls every few seconds
        float gust = 0.7F + 0.45F * Math.max(0.0F, Mth.sin(time * 0.41F) * Mth.sin(time * 0.17F + 1.0F));
        float wx = wind * gust * (1.4F + 0.6F * Mth.sin(time * 0.13F)),
                wz = wind * gust * (0.9F + 0.5F * Mth.cos(time * 0.09F));
        Iterator<Bit> it = BITS.iterator();
        while (it.hasNext()) {
            Bit b = it.next();
            b.age += dt;
            if (b.landed >= 0.0F) {
                b.landed += dt;
                float stay = b.kind <= KIND_BALL ? 1.2F : 10.0F;
                if (b.landed > stay + 1.5F) it.remove();
                continue;
            }
            boolean petal = b.kind >= KIND_PETAL;
            float sway = petal ? 0.9F : 0.35F;
            // each flake swings at its own pace, so the snow does not sway in step
            float fq = 1.1F + b.phase * 0.12F;
            b.vx += ((wx - b.vx) * 0.8F + Mth.sin(time * fq + b.phase) * sway) * dt;
            b.vz += ((wz - b.vz) * 0.8F + Mth.cos(time * fq * 0.8F + b.phase) * sway) * dt;
            float fall = petal ? -0.6F : -1.3F;
            if (petal) {
                // a real leaf: lying flat it catches the air, slows and glides toward its low side; on edge it drops
                FLUT_Q.identity().rotateAxis(b.angle, b.axis);
                FLUT_N.set(0.0F, 0.0F, 1.0F);
                FLUT_Q.transform(FLUT_N);
                float flat = Math.abs(FLUT_N.y);
                fall = -0.22F - 1.05F * (1.0F - flat);
                float glide = 2.6F * flat * (1.0F - flat) * Math.signum(FLUT_N.y);
                b.vx += FLUT_N.x * glide * dt * 2.0F;
                b.vz += FLUT_N.z * glide * dt * 2.0F;
            }
            b.vy += (fall - b.vy) * 0.9F * dt;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            b.z += b.vz * dt;
            b.angle += b.spin * dt;
            int bx = Mth.floor(b.x), bz = Mth.floor(b.z);
            float ground = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
            Column c = columnAt(bx, bz);
            if (c != null) ground = c.top;
            double surface = builtSeason == 1 && Modules.AMBIENCE.snowCover.on() ? snowAt(b.x, b.z) : Double.NaN;
            if (Double.isNaN(surface)) surface = ground;
            if (b.y <= surface + 0.02) {
                b.y = surface + 0.02;
                b.landed = 0.0F;
                BlockPos at = BlockPos.containing(b.x, b.y + 0.5, b.z);
                b.sky = lv.getBrightness(LightLayer.SKY, at);
                b.block = lv.getBrightness(LightLayer.BLOCK, at);
            }
            if (b.age > 40.0F) it.remove();
        }
    }

    private static Column columnAt(int x, int z) {
        Column[] g = grid;
        int r = builtRadius, side = 2 * r + 1, dx = x - builtX + r, dz = z - builtZ + r;
        if (g.length != side * side || dx < 0 || dz < 0 || dx >= side || dz >= side) return null;
        return g[dx * side + dz];
    }

    private static void drawFalling(
            Show.View v, net.minecraft.resources.Identifier tex, int kind, float size, float light, float alpha) {
        Show.twice(v.pose(), tex, 1.0F, 0.0F, (e) -> {
            for (Bit b : BITS) {
                if (b.kind != kind) continue;
                float a = alpha;
                float l = light;
                if (b.landed >= 0.0F) {
                    a *= 1.0F - Mth.clamp((b.landed - 0.2F) / 1.0F, 0.0F, 1.0F);
                    l = light(b.sky, b.block, Minecraft.getInstance().level.getSkyDarken());
                }
                a *= Mth.clamp(b.age / 0.6F, 0.0F, 1.0F);
                if (a <= 0.01F) continue;
                Show.quad(e, v, v.x(b.x), v.y(b.y), v.z(b.z), b.size * size, b.phase, grey(l, a, 0xF4F8FF));
            }
        });
    }

    private static void drawPetals(
            Show.View v, net.minecraft.resources.Identifier tex, int kind, float size, float light) {
        Quaternionf q = new Quaternionf();
        float darken = Minecraft.getInstance().level.getSkyDarken();
        Show.twice(v.pose(), tex, 1.0F, 0.0F, (e) -> {
            for (Bit b : BITS) {
                if (b.kind != kind) continue;
                float a = Mth.clamp(b.age / 0.5F, 0.0F, 1.0F);
                float l = light;
                float r = b.size * size;
                float px = v.x(b.x), py = v.y(b.y), pz = v.z(b.z);
                if (b.landed >= 0.0F) {
                    a *= 1.0F - Mth.clamp((b.landed - 10.0F) / 1.5F, 0.0F, 1.0F);
                    l = light(b.sky, b.block, darken);
                    if (a <= 0.01F) continue;
                    int c = grey(l, a, 0xFFFFFF);
                    float cr = Mth.cos(b.turn) * r, sr = Mth.sin(b.turn) * r;
                    e.v(px - cr + sr, py, pz - sr - cr, 0.0F, 0.0F, c);
                    e.v(px - cr - sr, py, pz - sr + cr, 0.0F, 1.0F, c);
                    e.v(px + cr - sr, py, pz + sr + cr, 1.0F, 1.0F, c);
                    e.v(px + cr + sr, py, pz + sr - cr, 1.0F, 0.0F, c);
                } else {
                    int c = grey(l, a, 0xFFFFFF);
                    q.identity().rotateAxis(b.angle, b.axis);
                    Vector3f a0 = q.transform(new Vector3f(-r, r, 0.0F));
                    Vector3f a1 = q.transform(new Vector3f(-r, -r, 0.0F));
                    Vector3f a2 = q.transform(new Vector3f(r, -r, 0.0F));
                    Vector3f a3 = q.transform(new Vector3f(r, r, 0.0F));
                    e.v(px + a0.x, py + a0.y, pz + a0.z, 0.0F, 0.0F, c);
                    e.v(px + a1.x, py + a1.y, pz + a1.z, 0.0F, 1.0F, c);
                    e.v(px + a2.x, py + a2.y, pz + a2.z, 1.0F, 1.0F, c);
                    e.v(px + a3.x, py + a3.y, pz + a3.z, 1.0F, 0.0F, c);
                }
            }
        });
    }

    /**
     * The snow cover: a soft heap on every column (its corners shared with the neighbours on the same level, so the
     * ground looks like one blanket), and walls where the next column lies lower.
     */
    private static void drawCover(Show.View v, float darken, float depth, float radius) {
        Column[] cs = columns;
        if (cs.length == 0) return;
        float fadeFrom = Math.max(4.0F, radius - 6.0F);
        Show.twice(v.pose(), COVER, 1.0F, 0.0F, (e) -> {
            float[] hy = new float[4];
            int[] hc = new int[4];
            for (Column c : cs) {
                float dx = (float) (c.x + 0.5 - v.cam().x), dz = (float) (c.z + 0.5 - v.cam().z);
                float d = Mth.sqrt(dx * dx + dz * dz);
                float a = 1.0F - Mth.clamp((d - fadeFrom) / 6.0F, 0.0F, 1.0F);
                if (a <= 0.01F) continue;
                float l = light(c.sky, c.block, darken);
                float x0 = v.x(c.x), x1 = x0 + 1.0F, z0 = v.z(c.z), z1 = z0 + 1.0F;
                float base = v.y(c.top);
                for (int i = 0; i < 4; i++) {
                    hy[i] = base + 0.004F + depth * (0.55F + 0.45F * c.kc[i]);
                    // hollows a touch darker and bluer: the heaps read as volume
                    float shade = 0.84F + 0.16F * Mth.clamp((c.kc[i] - 0.55F) / 0.9F, 0.0F, 1.0F);
                    hc[i] = grey(l * shade, a, shade > 0.92F ? 0xFAFCFF : 0xEAF0FF);
                }
                float u0 = (c.x & 3) / 4.0F, u1 = u0 + 0.25F, w0 = (c.z & 3) / 4.0F, w1 = w0 + 0.25F;
                e.v(x0, hy[0], z0, u0, w0, hc[0]);
                e.v(x0, hy[1], z1, u0, w1, hc[1]);
                e.v(x1, hy[2], z1, u1, w1, hc[2]);
                e.v(x1, hy[3], z0, u1, w0, hc[3]);
                int side = grey(l * 0.78F, a, 0xE4ECFA);
                float vs = depth / 2.0F;
                // -z edge: corners 0 (x0) and 3 (x1)
                float bn = bottom(c, c.n, depth, base, v);
                if (!Float.isNaN(bn)) quadSide(e, x0, z0, hy[0], x1, z0, hy[3], bn, u0, u1, vs, side);
                float bs = bottom(c, c.s, depth, base, v);
                if (!Float.isNaN(bs)) quadSide(e, x1, z1, hy[2], x0, z1, hy[1], bs, u1, u0, vs, side);
                float bw = bottom(c, c.w, depth, base, v);
                if (!Float.isNaN(bw)) quadSide(e, x0, z1, hy[1], x0, z0, hy[0], bw, w1, w0, vs, side);
                float be = bottom(c, c.e, depth, base, v);
                if (!Float.isNaN(be)) quadSide(e, x1, z0, hy[3], x1, z1, hy[2], be, w0, w1, vs, side);
            }
        });
    }

    /** Where this column's snow wall towards {@code next} ends below, or NaN when no wall is needed. */
    private static float bottom(Column c, Column next, float depth, float base, Show.View v) {
        if (next == null) return base;
        if (next.top > c.top - 0.01F) return Float.NaN; // same level (shared corners) or the next one is higher
        return Math.max(base, v.y(next.top) + depth * next.k);
    }

    private static void quadSide(
            Show.Emit e,
            float ax,
            float az,
            float ay,
            float bx,
            float bz,
            float by,
            float bottom,
            float ua,
            float ub,
            float vs,
            int c) {
        if (ay <= bottom + 0.001F && by <= bottom + 0.001F) return;
        e.v(ax, ay, az, ua, 0.0F, c);
        e.v(bx, by, bz, ub, 0.0F, c);
        e.v(bx, bottom, bz, ub, vs, c);
        e.v(ax, bottom, az, ua, vs, c);
    }

    /** Petals scattered on the ground: the same ones every time for a column, so they do not jump about. */
    private static void drawGroundPetals(Show.View v, float darken, float density, float size) {
        Column[] cs = columns;
        if (cs.length == 0) return;
        for (int pass = 0; pass < 2; pass++) {
            boolean flowers = pass == 1;
            boolean autumn = season() == 3;
            Show.twice(v.pose(), flowers ? (autumn ? OAK : FLOWER) : (autumn ? MAPLE : PETAL), 1.0F, 0.0F, (e) -> {
                for (Column c : cs) {
                    long h = (c.x * 3129871L) ^ (c.z * 116129781L);
                    h = h * h * 42317861L + h * 11L;
                    int n = (int) ((h >>> 8) & 1023);
                    int count = n < density * 700 ? (n < density * 250 ? 2 : 1) : 0;
                    if (count == 0) continue;
                    float dx = (float) (c.x + 0.5 - v.cam().x), dz = (float) (c.z + 0.5 - v.cam().z);
                    float a = 1.0F - Mth.clamp((Mth.sqrt(dx * dx + dz * dz) - 28.0F) / 8.0F, 0.0F, 1.0F);
                    if (a <= 0.01F) continue;
                    int col = grey(light(c.sky, c.block, darken), a, 0xFFFFFF);
                    for (int i = 0; i < count; i++) {
                        long k = h * (31L + i * 17L) + i * 0x9E3779B9L;
                        boolean flower = autumn ? ((k >>> 20) & 1) == 0 : ((k >>> 20) & 31) == 0;
                        if (flower != flowers) continue;
                        float ox = ((k >>> 24) & 255) / 255.0F * 0.8F + 0.1F;
                        float oz = ((k >>> 32) & 255) / 255.0F * 0.8F + 0.1F;
                        float rot = ((k >>> 40) & 255) / 255.0F * 6.28F;
                        float r = (flower ? 0.16F : 0.12F)
                                * (autumn ? 1.4F : 1.0F)
                                * size
                                * (0.8F + ((k >>> 48) & 63) / 160.0F);
                        float px = v.x(c.x + ox), py = v.y(c.top) + 0.012F + i * 0.002F, pz = v.z(c.z + oz);
                        float cr = Mth.cos(rot) * r, sr = Mth.sin(rot) * r;
                        e.v(px - cr + sr, py, pz - sr - cr, 0.0F, 0.0F, col);
                        e.v(px - cr - sr, py, pz - sr + cr, 0.0F, 1.0F, col);
                        e.v(px + cr - sr, py, pz + sr + cr, 1.0F, 1.0F, col);
                        e.v(px + cr + sr, py, pz + sr - cr, 1.0F, 0.0F, col);
                    }
                }
            });
        }
    }

    // ------------------------------------------------------------------ data

    private static final class Bit {
        final int kind;
        double x, y, z;
        float vx, vy, vz;
        float size, angle, spin, turn, phase, age;
        float landed = -1.0F;
        int sky = 15, block;
        Vector3f axis = new Vector3f(0.0F, 0.0F, 1.0F);

        Bit(int kind, double x, double y, double z) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.phase = RND.nextFloat() * 6.28F;
        }
    }

    /** Footprints: pressed into the snow, they fill in again after a minute. */
    private static void drawPrints(Show.View v, float darken) {
        if (PRINTS.isEmpty()) return;
        float now = clock();
        Show.twice(v.pose(), FOOT, 1.0F, 0.0F, (e) -> {
            for (Print p : PRINTS) {
                double y = snowAt(p.x, p.z);
                if (Double.isNaN(y)) continue;
                float age = now - p.born;
                float a = 0.7F * (1.0F - Mth.clamp((age - PRINT_LIFE * 0.6F) / (PRINT_LIFE * 0.4F), 0.0F, 1.0F));
                if (a <= 0.01F) continue;
                Column c = columnAt(Mth.floor(p.x), Mth.floor(p.z));
                float l = c == null ? 1.0F : light(c.sky, c.block, darken);
                int col = grey(l * 0.62F, a, 0xB4C4DE);
                float cx = v.x(p.x), cy = (float) (y - v.cam().y) + 0.006F, cz = v.z(p.z);
                float len = 0.19F, w = 0.095F;
                float fx = p.fx * len, fz = p.fz * len, rx = -p.fz * w, rz = p.fx * w;
                e.v(cx + fx - rx, cy, cz + fz - rz, 0.0F, 0.0F, col);
                e.v(cx + fx + rx, cy, cz + fz + rz, 1.0F, 0.0F, col);
                e.v(cx - fx + rx, cy, cz - fz + rz, 1.0F, 1.0F, col);
                e.v(cx - fx - rx, cy, cz - fz - rz, 0.0F, 1.0F, col);
            }
        });
    }

    private record Print(double x, double z, float fx, float fz, float born, float side) {}

    private static final class Column {
        final int x, z, sky, block;
        final float top;
        Column n, s, w, e;
        float k = 1.0F;
        final float[] kc = {1.0F, 1.0F, 1.0F, 1.0F};

        Column(int x, int z, float top, int sky, int block) {
            this.x = x;
            this.z = z;
            this.top = top;
            this.sky = sky;
            this.block = block;
        }
    }
}
