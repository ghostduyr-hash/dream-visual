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
import net.dreamvisual.core.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector4f;

/**
 * The fog of each Ambience season, in two kinds. At the edges: a bank of soft cloud standing on the horizon, plus the
 * game's own distance fog pulled in and tinted. Near the player: low clouds drifting over the ground around you.
 */
public final class SeasonFog {
    private static final float TAU = (float) Math.PI * 2.0F;
    /** A soft white puff: the smoke texture is dark grey, which turned every fog colour grey. */
    private static final net.minecraft.resources.Identifier PUFF =
            net.minecraft.resources.Identifier.fromNamespaceAndPath("dreamvisual", "textures/effect/fog_puff.png");

    private SeasonFog() {}

    private static Ambience.Fog fog() {
        Ambience a = Modules.AMBIENCE;
        return a == null ? null : a.fog();
    }

    /** The edge fog's say over the game's distance fog: start and end pulled in, colour tinted. Null when off. */
    public static float[] distance(float renderEnd, Vector4f colour) {
        Ambience.Fog f = fog();
        if (f == null || !f.edge.on() || Modules.CUSTOM_FOG.active()) return null;
        float density = f.edgeDensity.f() / 100.0F, size = f.edgeSize.f() / 100.0F;
        int c = f.argb();
        float k = 0.55F + 0.45F * density;
        colour.x += ((c >> 16 & 255) / 255.0F - colour.x) * k;
        colour.y += ((c >> 8 & 255) / 255.0F - colour.y) * k;
        colour.z += ((c & 255) / 255.0F - colour.z) * k;
        float start = renderEnd * (1.0F - size);
        float end = renderEnd * (1.0F - 0.45F * density * size);
        return new float[] {start, Math.max(start + 4.0F, end)};
    }

    /** In the world pass. */
    public static void render(PoseStack ps) {
        Ambience.Fog f = fog();
        Minecraft mc = Minecraft.getInstance();
        if (f == null || mc.level == null || mc.player == null) return;
        Show.View v = Show.view(ps);
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        float light = 1.0F - 0.75F * mc.level.getSkyDarken() / 11.0F;
        int c = Show.alpha(shade(f.argb() | 0xFF000000, light), 1.0F);
        if (f.edge.on()) edge(v, f, c, time, mc);
        if (f.near.on()) near(v, f, c, time, mc);
    }

    private static int shade(int c, float k) {
        int r = Math.round((c >> 16 & 255) * k), g = Math.round((c >> 8 & 255) * k), b = Math.round((c & 255) * k);
        return c & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** A ring of large soft clouds standing on the horizon, edgeHeight tall. */
    private static void edge(Show.View v, Ambience.Fog f, int c, float time, Minecraft mc) {
        float density = f.edgeDensity.f() / 100.0F, size = f.edgeSize.f() / 100.0F, height = f.edgeHeight.f();
        float reach = mc.options.getEffectiveRenderDistance() * 16.0F;
        float radius = Math.max(32.0F, reach * (1.0F - 0.5F * size));
        int n = 56;
        float half = radius * (0.12F + 0.1F * size);
        int layers = Math.max(1, Math.round(height / (half * 0.9F)) + 1);
        float base = (float) (mc.player.getY() - v.cam().y) - 8.0F;
        Show.twice(v.pose(), PUFF, 1.0F, 0.0F, e -> {
            for (int l = 0; l < layers; l++) {
                float y = base + l * (height / Math.max(1, layers - 1 == 0 ? 1 : layers - 1));
                float fade = 1.0F - 0.35F * l / (float) layers;
                for (int i = 0; i < n; i++) {
                    float a = i * TAU / n + time * 0.004F + l * 0.37F;
                    float wob = 1.0F + 0.08F * (float) Math.sin(i * 1.7F + l);
                    float x = (float) Math.cos(a) * radius * wob, z = (float) Math.sin(a) * radius * wob;
                    Show.quad(
                            e,
                            v,
                            x,
                            y,
                            z,
                            half * (0.9F + 0.3F * (float) Math.sin(i * 2.3F + l)),
                            time * 0.02F + i,
                            Show.alpha(c, 0.45F * density * fade));
                }
            }
        });
    }

    /** Low clouds over the ground within nearSize blocks, each sitting on the ground under it and drifting. */
    private static void near(Show.View v, Ambience.Fog f, int c, float time, Minecraft mc) {
        float density = f.nearDensity.f() / 100.0F, radius = f.nearSize.f(), height = f.nearHeight.f();
        double px = mc.player.getX(), pz = mc.player.getZ();
        float cell = 2.6F;
        int span = (int) Math.ceil(radius / cell);
        float driftX = time * 0.35F, driftZ = time * 0.18F;
        int gx0 = (int) Math.floor((px - driftX) / cell), gz0 = (int) Math.floor((pz - driftZ) / cell);
        Show.twice(v.pose(), PUFF, 1.0F, 0.0F, e -> {
            for (int gx = gx0 - span; gx <= gx0 + span; gx++) {
                for (int gz = gz0 - span; gz <= gz0 + span; gz++) {
                    long h = gx * 73856093L ^ gz * 19349663L;
                    h = h * 0x9E3779B97F4A7C15L;
                    float r0 = ((h >>> 40) & 1023) / 1023.0F;
                    if (r0 > density) continue;
                    float ox = ((h >>> 20) & 255) / 255.0F, oz = ((h >>> 28) & 255) / 255.0F;
                    double wx = (gx + ox) * cell + driftX, wz = (gz + oz) * cell + driftZ;
                    double dx = wx - px, dz = wz - pz;
                    float dist = (float) Math.sqrt(dx * dx + dz * dz);
                    if (dist > radius) continue;
                    int ground = mc.level.getHeight(
                            Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(wx), (int) Math.floor(wz));
                    float lift = ((h >>> 12) & 255) / 255.0F * height;
                    float wy = ground + 0.3F + lift;
                    float edge = 1.0F - Show.smooth((dist - radius * 0.65F) / (radius * 0.35F));
                    float close = Show.smooth((dist - 1.2F) / 2.5F);
                    float a = (0.22F + 0.3F * density) * edge * close;
                    if (a <= 0.01F) continue;
                    float half = 1.6F + height * 0.5F + ((h >>> 50) & 15) / 15.0F;
                    Show.quad(e, v, v.x(wx), v.y(wy), v.z(wz), half, time * 0.05F + ox * 6.0F, Show.alpha(c, a));
                }
            }
        });
    }
}
