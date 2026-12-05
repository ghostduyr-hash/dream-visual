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
package net.dreamvisual.cosmetic;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.dreamvisual.mixin.GuiGraphicsAccess;
import net.dreamvisual.mixin.RenderPipelinesAccess;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/**
 * A Custom Model drawn in a menu: the model turning slowly, breathing and, when {@code walk} is up, walking on the
 * spot; a picture bobbing. Projected here on the CPU and painted far to near, like the wardrobe's previews.
 */
public final class AvatarPreview {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(
                    RenderPipelinesAccess.dreamvisual$guiTextureSnippet())
            .withLocation(Identifier.fromNamespaceAndPath("dreamvisual", "pipeline/avatar_preview"))
            .withCull(false)
            .build();

    private AvatarPreview() {}

    /**
     * Draws the model with this key into the box; false while it is not ready (no texture yet, or a broken file).
     *
     * @param yaw degrees the model is turned (0 = facing the viewer)
     * @param walk 0 standing .. 1 walking on the spot
     */
    public static boolean draw(
            GuiGraphics g, String key, int x, int y, int w, int h, float yaw, float walk, int clipTop, int clipBottom) {
        Avatars.Loaded l = Avatars.load(key);
        if (l.texture == null) return false;
        long ms = System.currentTimeMillis();
        float sec = (ms % 3_600_000L) / 1000.0F;
        if (l.model == null) return picture(g, l, x, y, w, h, sec, walk);
        AvatarModel m = l.model;
        float[] q = new float[m.quadCount * 32];
        float[] look = {(float) Math.sin(sec * 0.7) * 18.0F, (float) Math.sin(sec * 0.45) * 8.0F};
        m.pose(new AvatarModel.Drive(sec, sec * 6.0F * walk, walk, look[0], look[1], false, false, 0), q);

        double yr = Math.toRadians(180.0 + yaw);
        double pitch = Math.toRadians(10.0);
        float cy = (float) Math.cos(yr), sy = (float) Math.sin(yr);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float[] b = m.bounds;
        float mx = (b[0] + b[3]) / 2, my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
        float rx = (b[3] - b[0]) / 2, ry = (b[4] - b[1]) / 2, rz = (b[5] - b[2]) / 2;
        float rh = (float) Math.sqrt(rx * rx + rz * rz);
        float scale = Math.min(w / 2.0F / Math.max(rh, 0.001F), h / 2.0F / Math.max(ry * cp + rh * sp, 0.001F)) * 0.9F;
        float ox = x + w / 2.0F, oy = y + h / 2.0F;
        int n = m.quadCount;
        float[] verts = new float[n * 16];
        int[] colours = new int[n * 4];
        long[] order = new long[n];
        int alpha = Math.round(Px.fade * 255.0F);
        for (int k = 0; k < n; k++) {
            int i = k * 32;
            float depth = 0;
            for (int c = 0; c < 4; c++) {
                int o = i + c * 8;
                float px = q[o] - mx, py = q[o + 1] - my, pz = q[o + 2] - mz;
                float x2 = px * cy - pz * sy;
                float z2 = px * sy + pz * cy;
                float y3 = py * cp + z2 * sp;
                float z3 = -py * sp + z2 * cp;
                verts[k * 16 + c * 4] = ox + x2 * scale;
                verts[k * 16 + c * 4 + 1] = oy - y3 * scale;
                verts[k * 16 + c * 4 + 2] = q[o + 3];
                verts[k * 16 + c * 4 + 3] = q[o + 4];
                depth += z3;
                // light from the upper front left, like an inventory
                float nx = q[o + 5], ny = q[o + 6], nz = q[o + 7];
                float n2 = nx * cy - nz * sy, nz2 = nx * sy + nz * cy;
                float n3 = ny * cp + nz2 * sp, nz3 = -ny * sp + nz2 * cp;
                float bright = 0.55F + 0.45F * Math.max(0.0F, -n2 * 0.35F + n3 * 0.7F - nz3 * 0.62F);
                int grey = Math.round(Math.min(1.0F, bright) * 255.0F);
                colours[k * 4 + c] = alpha << 24 | grey << 16 | grey << 8 | grey;
            }
            // far first (the viewer looks along -z here)
            order[k] = (long) Math.round((10000.0F + depth) * 100.0F) << 20 | k;
        }
        Arrays.sort(order);
        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(l.texture);
        Matrix3x2f matrix = new Matrix3x2f(g.pose());
        ScreenRectangle bounds = new ScreenRectangle(x, y, w, h).transformMaxBounds(matrix);
        ScreenRectangle clip =
                new ScreenRectangle(x, clipTop, w, Math.max(0, clipBottom - clipTop)).transformMaxBounds(matrix);
        bounds = bounds.intersection(clip);
        if (bounds == null || bounds.height() == 0) return true;
        ((GuiGraphicsAccess) g)
                .dreamvisual$state()
                .submitGuiElement(new State(
                        matrix,
                        verts,
                        colours,
                        order,
                        TextureSetup.singleTexture(tex.getTextureView(), tex.getSampler()),
                        bounds));
        return true;
    }

    private static boolean picture(GuiGraphics g, Avatars.Loaded l, int x, int y, int w, int h, float sec, float walk) {
        float hop = Math.abs((float) Math.sin(sec * 6.0F)) * walk;
        float breathe = (float) Math.sin(sec * 2.0) * 0.02F;
        float fit = Math.min(w / (float) l.texW, h * 0.9F / l.texH);
        int dw = Math.round(l.texW * fit * (1.0F - breathe)), dh = Math.round(l.texH * fit * (1.0F + breathe));
        int dx = x + (w - dw) / 2, dy = y + h - dh - Math.round(h * 0.05F) - Math.round(hop * h * 0.06F);
        g.blit(RenderPipelines.GUI_TEXTURED, l.texture, dx, dy, 0, 0, dw, dh, dw, dh, dw, dh);
        return true;
    }

    private record State(
            Matrix3x2f pose,
            float[] verts,
            int[] colours,
            long[] order,
            TextureSetup textureSetup,
            ScreenRectangle bounds)
            implements GuiElementRenderState {
        public RenderPipeline pipeline() {
            return AvatarPreview.PIPELINE;
        }

        public ScreenRectangle scissorArea() {
            return this.bounds;
        }

        public void buildVertices(VertexConsumer vc) {
            for (long key : this.order) {
                int k = (int) (key & 1048575L);
                int o = k * 16;
                for (int c = 0; c < 4; c++) {
                    vc.addVertexWith2DPose(this.pose, this.verts[o + c * 4], this.verts[o + c * 4 + 1])
                            .setUv(this.verts[o + c * 4 + 2], this.verts[o + c * 4 + 3])
                            .setColor(this.colours[k * 4 + c]);
                }
            }
        }
    }
}
