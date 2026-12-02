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
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * The animated skies are smooth and costly per pixel (the caustics run ten sines and cosines for each), and they used
 * to be shaded over the whole screen at full size. They are now shaded at half the width and height, a quarter of the
 * pixels, into a target of their own, and laid over the frame with linear filtering: the same look for a quarter of
 * the work.
 */
final class SkyHalfRes {
    private static TextureTarget half;
    private static RenderPipeline upscale;

    private SkyHalfRes() {}

    /** Clears the small target and returns it to shade the sky into; its size is half the frame's. */
    static GpuTextureView begin() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (half == null) {
            half = new TextureTarget("Dream Visual sky (half size)", w, h, false);
        } else if (half.width != w || half.height != h) {
            half.resize(w, h);
        }
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(half.getColorTexture(), 0);
        return half.getColorTextureView();
    }

    static int width() {
        return half == null ? 1 : half.width;
    }

    static int height() {
        return half == null ? 1 : half.height;
    }

    /** Lays the small target over the frame (it holds colour already multiplied by its alpha). */
    static void finish() {
        if (half == null) return;
        if (upscale == null) {
            upscale = RenderPipeline.builder()
                    .withLocation(Identifier.fromNamespaceAndPath("dreamvisual", "pipeline/sky_upscale"))
                    .withVertexShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/theme_sky"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/sky_upscale"))
                    .withSampler("Sampler0")
                    .withVertexFormat(DefaultVertexFormat.EMPTY, Mode.TRIANGLES)
                    .withBlend(new BlendFunction(
                            SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE))
                    .withCull(false)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build();
        }
        if (!RenderSystem.getDevice().precompilePipeline(upscale).isValid()) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "Dream Visual sky upscale", main.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(upscale);
            pass.bindTexture(
                    "Sampler0",
                    half.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    static void release() {
        if (half != null) {
            half.destroyBuffers();
            half = null;
        }
    }
}
