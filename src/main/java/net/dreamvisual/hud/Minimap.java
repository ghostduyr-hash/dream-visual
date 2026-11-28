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
package net.dreamvisual.hud;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.helper.Waypoints;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * The minimap: the ground around you from above, in the colours of the game's own maps, with your marks on it.
 *
 * <p>It shows the land only, never other players or mobs. Each chunk is coloured once (a few a tick, nearest first)
 * and kept; the picture is put together from those colours, turned with the camera and cut round in one pass, so the
 * GPU only gets one small texture a frame.
 */
public final class Minimap extends HudModule {
    private static final int N = 128;
    private static final float SIZE = 64.0F; // units
    private static final Identifier TEX = Identifier.fromNamespaceAndPath("dreamvisual", "minimap");
    private static final String[] LOOKS = {"", "minimap_neon", "minimap_gold", "minimap_ice", "minimap_flame"};

    final Setting.Mode zoom = this.add(new Setting.Mode("zoom", "Масштаб", "Средний", "Крупный", "Средний", "Мелкий"));
    final Setting.Bool round = this.add(new Setting.Bool("round", "Круглая", true));
    final Setting.Bool rotate = this.add(new Setting.Bool("rotate", "Поворачивать с камерой", true));
    final Setting.Bool marks = this.add(new Setting.Bool("marks", "Метки", true));
    final Setting.Bool north = this.add(new Setting.Bool("north", "Север", true));
    final Setting.Mode look =
            this.add(new Setting.Mode("look", "Рамка", "Обычная", "Обычная", "Неон", "Золото", "Лёд", "Пламя"));

    private NativeImage image;
    private DynamicTexture texture;
    private final Map<Long, int[]> chunks = new HashMap<>();
    private Object level;
    private int band = Integer.MIN_VALUE;
    private long refreshAt;

    public Minimap() {
        super(
                "minimap",
                "Миникарта",
                "Местность вокруг сверху, твои метки и север. Двигается в редакторе HUD, размер - ползунком «Размер». Только земля - без игроков и мобов",
                false,
                0.86,
                0.6);
    }

    private float blocksPerPixel() {
        return switch (this.zoom.index()) {
            case 0 -> 0.5F;
            case 2 -> 2.0F;
            default -> 1.0F;
        };
    }

    private static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static boolean cave(ClientLevel level) {
        return level.dimensionType().hasCeiling();
    }

    // ------------------------------------------------------------------ the colours of the ground

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel lv = mc.level;
        LocalPlayer p = mc.player;
        if (lv == null || p == null) {
            this.chunks.clear();
            return;
        }
        int b = cave(lv) ? p.getBlockY() >> 3 : 0;
        if (lv != this.level || b != this.band) { // a new world, or a new floor of a cave world
            this.level = lv;
            this.band = b;
            this.chunks.clear();
        }
        int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4;
        int reach = (int) Math.ceil(N / 2.0 * this.blocksPerPixel() * 1.42 / 16.0) + 1;
        // the far ones go, so the cache never grows
        this.chunks
                .keySet()
                .removeIf(
                        k -> Math.abs((int) (k >> 32) - pcx) > reach + 3 || Math.abs((int) (long) k - pcz) > reach + 3);
        // the nearest missing chunks first, a few a tick
        int budget = 6;
        for (int r = 0; r <= reach && budget > 0; r++) {
            for (int dx = -r; dx <= r && budget > 0; dx++) {
                for (int dz = -r; dz <= r && budget > 0; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    long k = key(pcx + dx, pcz + dz);
                    if (this.chunks.containsKey(k)) continue;
                    int[] c = this.colour(lv, pcx + dx, pcz + dz, p.getBlockY());
                    if (c != null) {
                        this.chunks.put(k, c);
                        budget--;
                    }
                }
            }
        }
        // what changed nearby (a house, a dug hole) shows within a few seconds
        long now = System.currentTimeMillis();
        if (now > this.refreshAt) {
            this.refreshAt = now + 1500L;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int[] c = this.colour(lv, pcx + dx, pcz + dz, p.getBlockY());
                    if (c != null) this.chunks.put(key(pcx + dx, pcz + dz), c);
                }
        }
    }

    /** The 16x16 colours of a chunk (ARGB), or null while it is not loaded. */
    private int[] colour(ClientLevel lv, int cx, int cz, int playerY) {
        if (!lv.hasChunk(cx, cz)) return null;
        int[] out = new int[256];
        int[] height = new int[256];
        boolean cave = cave(lv);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = lv.getMinY();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = (cx << 4) + dx, z = (cz << 4) + dz;
                int y = cave ? playerY + 1 : lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                BlockState s = null;
                MapColor mc = MapColor.NONE;
                for (int steps = 0; y >= minY && steps < (cave ? 72 : 64); y--, steps++) {
                    pos.set(x, y, z);
                    s = lv.getBlockState(pos);
                    if (!s.isAir()) {
                        mc = s.getMapColor(lv, pos);
                        if (mc != MapColor.NONE) break;
                    }
                }
                int i = dz * 16 + dx;
                height[i] = y;
                if (mc == MapColor.NONE || s == null) {
                    out[i] = 0;
                    continue;
                }
                MapColor.Brightness light;
                if (s.getFluidState().is(FluidTags.WATER)) {
                    int depth = 0;
                    BlockPos.MutableBlockPos d = new BlockPos.MutableBlockPos(x, y - 1, z);
                    while (depth < 10
                            && d.getY() >= minY
                            && lv.getBlockState(d).getFluidState().is(FluidTags.WATER)) {
                        depth++;
                        d.move(0, -1, 0);
                    }
                    light = depth < 2
                            ? MapColor.Brightness.HIGH
                            : depth < 5
                                    ? MapColor.Brightness.NORMAL
                                    : depth < 9 ? MapColor.Brightness.LOW : MapColor.Brightness.LOWEST;
                } else {
                    // slopes, as on the game's maps: lit facing north-up when higher than the block to the north
                    int northY = dz > 0
                            ? height[i - 16]
                            : cave ? y : lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - 1) - 1;
                    light = y > northY
                            ? MapColor.Brightness.HIGH
                            : y < northY ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                }
                out[i] = mc.calculateARGBColor(light) | 0xFF000000;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the picture

    /** Puts the picture together: turned with the camera when asked, cut round, the unknown dark. */
    private void compose(LocalPlayer p, float pt) {
        if (this.image == null) {
            this.image = new NativeImage(N, N, true);
            this.texture = new DynamicTexture(() -> "dream minimap", this.image);
            Minecraft.getInstance().getTextureManager().register(TEX, this.texture);
        }
        double px = p.getX(), pz = p.getZ();
        float bpp = this.blocksPerPixel();
        double yaw = Math.toRadians(p.getViewYRot(pt));
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // forward on the ground
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw); // the right hand
        boolean turn = this.rotate.on(), cut = this.round.on();
        float half = N / 2.0F;
        long lastKey = Long.MIN_VALUE;
        int[] last = null;
        for (int j = 0; j < N; j++) {
            for (int i = 0; i < N; i++) {
                float u = i - half + 0.5F, v = j - half + 0.5F;
                float edge = 1.0F;
                if (cut) {
                    float d = (float) Math.sqrt(u * u + v * v);
                    if (d > half) {
                        this.image.setPixel(i, j, 0);
                        continue;
                    }
                    edge = Math.min(1.0F, half - d); // a soft rim, one pixel wide
                }
                double wx, wz;
                if (turn) {
                    wx = px + (rx * u - fx * v) * bpp;
                    wz = pz + (rz * u - fz * v) * bpp;
                } else {
                    wx = px + u * bpp;
                    wz = pz + v * bpp;
                }
                int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
                long k = key(bx >> 4, bz >> 4);
                if (k != lastKey) {
                    lastKey = k;
                    last = this.chunks.get(k);
                }
                int c = last == null ? 0 : last[((bz & 15) << 4) | (bx & 15)];
                if (c == 0) c = 0xFF16161C;
                int a = Math.round(((c >>> 24) & 0xFF) * edge * 0.96F);
                this.image.setPixel(i, j, (a << 24) | (c & 0xFFFFFF));
            }
        }
        this.texture.upload();
    }

    /** Where a point of the world falls on the map, in its pixels from the middle. */
    private float[] onMap(LocalPlayer p, float pt, double x, double z) {
        float bpp = this.blocksPerPixel();
        double dx = (x - p.getX()) / bpp, dz = (z - p.getZ()) / bpp;
        if (!this.rotate.on()) return new float[] {(float) dx, (float) dz};
        double yaw = Math.toRadians(p.getViewYRot(pt));
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        return new float[] {(float) (dx * rx + dz * rz), (float) -(dx * fx + dz * fz)};
    }

    @Override
    public void render(GuiGraphics g, boolean editing) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        int side = Math.round(this.u(SIZE));
        this.w = side;
        this.h = side;
        boolean cut = this.round.on();
        float r = cut ? SIZE / 2.0F : RADIUS;
        this.panel(g, 0.0F, 0.0F, SIZE, SIZE, r);
        if (p == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        this.compose(p, pt);
        int inset = Math.round(this.u(2.0F));
        int inner = side - inset * 2;
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, inset, inset, 0.0F, 0.0F, inner, inner, N, N, N, N);
        float scale = inner / (float) N; // map pixels to screen pixels
        float c0 = side / 2.0F;
        float reach = N / 2.0F - 3.0F;
        // the marks: on the map, or at its edge in their direction
        if (this.marks.on() && Modules.MARKS != null) {
            for (Waypoints.Point m : Modules.MARKS.points()) {
                float[] at = this.onMap(p, pt, m.x(), m.z());
                float d = (float) Math.hypot(at[0], at[1]);
                boolean far = cut ? d > reach : Math.max(Math.abs(at[0]), Math.abs(at[1])) > reach;
                if (far) {
                    float k = reach / (cut ? d : Math.max(Math.abs(at[0]), Math.abs(at[1])));
                    at[0] *= k;
                    at[1] *= k;
                }
                int dot = Math.max(4, Math.round(this.u(far ? 2.0F : 2.6F)));
                int x = Math.round(c0 + at[0] * scale) - dot / 2, y = Math.round(c0 + at[1] * scale) - dot / 2;
                Px.round(g, x - 1, y - 1, dot + 2, dot + 2, (dot + 2) / 2, 0xC0000000);
                Px.round(g, x, y, dot, dot, dot / 2, far ? Px.am(m.colour(), 0.7F) : m.colour());
            }
        }
        // north: an N on the rim
        if (this.north.on()) {
            float[] n = this.onMap(p, pt, p.getX(), p.getZ() - 1000.0);
            float d = (float) Math.hypot(n[0], n[1]);
            float edge = cut ? reach - 4.0F : reach - 4.0F;
            float k = d == 0 ? 0 : edge / (cut ? d : Math.max(Math.abs(n[0]), Math.abs(n[1])));
            String letter = Lang.english() ? "N" : "С";
            int fs = Math.max(8, Math.round(this.u(4.6F)));
            int nx = Math.round(c0 + n[0] * k * scale), ny = Math.round(c0 + n[1] * k * scale);
            int bs = Math.round(fs * 1.5F);
            Px.round(g, nx - bs / 2, ny - bs / 2, bs, bs, bs / 2, 0xD0101014);
            Px.textCenter(g, letter, nx, ny - fs / 2, Px.Weight.BOLD, fs, accentInk());
        }
        // you: an arrow in the middle, pointing where you look (always up on a turning map)
        int s = Math.max(10, Math.round(this.u(7.0F)));
        g.pose().pushMatrix();
        g.pose().translate(c0, c0);
        if (!this.rotate.on()) g.pose().rotate((float) Math.toRadians(p.getViewYRot(pt) + 180.0F));
        Px.round(g, -s / 2 + 1, -s / 2 + 1, s - 2, s - 2, (s - 2) / 2, 0x90000000);
        Px.icon(g, "w.chev-up", -s / 2, -s / 2, s, 0xFFFFFFFF);
        g.pose().popMatrix();
        // the rim, and a Premium frame over it
        Px.outline(g, inset, inset, inner, inner, cut ? inner / 2 : Math.round(this.u(RADIUS - 2.0F)), 0x33FFFFFF);
        int li = this.look.index();
        Identifier frame = li > 0 && li < LOOKS.length ? HudLooks.get(LOOKS[li]) : null;
        if (frame != null) {
            int out = Math.round(side * 0.08F);
            g.blit(
                    RenderPipelines.GUI_TEXTURED,
                    frame,
                    -out,
                    -out,
                    0.0F,
                    0.0F,
                    side + out * 2,
                    side + out * 2,
                    512,
                    512,
                    512,
                    512);
        }
        this.glare(g, 0.0F, 0.0F, SIZE, SIZE, r);
    }

    /** The chunks and the picture go when the module is switched off. */
    @Override
    protected void onDisable() {
        this.chunks.clear();
        this.level = null;
    }
}
