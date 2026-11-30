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
package net.dreamvisual.arc;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class HandShaders extends Module {
    static final String[] MODES = {
        "Solid",
        "Rainbow",
        "Wave",
        "Pulse",
        "Cosmos",
        "Nebula",
        "Cobweb",
        "Plasma",
        "LiquidGlass",
        "Matrix",
        "CosmicBlast",
        "AlienNebula",
        "Aqua",
        "Purple",
        "Golden",
        "Flow",
        "Galaxy",
        "Smoky",
        "Homie",
        "Yippie",
        "HiDef",
        "Gang",
        "Holy",
        "Teal",
        "Gamer",
        "Techno",
        "Sheldon",
        "Network"
    };
    public final Setting.Mode mode;
    public final Setting.Colour colour;
    public final Setting.Num speed;
    public final Setting.Num opacity;
    public final Setting.Bool only;
    private static RenderTarget hand;
    private static RenderTarget scene;
    private static GpuBuffer uniforms;
    /** A second uniform block: with each hand on its own, the two halves are drawn with different settings. */
    private static GpuBuffer uniformsLeft;

    private static GpuTextureView oldColour;
    private static GpuTextureView oldDepth;
    private static boolean captured;
    private static final ByteBuffer DATA = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
    private static final RenderPipeline PIPELINE;

    public HandShaders() {
        super(
                "arc_hand_shader",
                "Подсветка рук и оружия",
                "Оригинальные шейдеры Dream Visual: космос, плазма, стекло и ещё 25 эффектов.",
                Category.HANDS,
                false);
        this.mode = this.add(new Setting.Mode("shader", "Шейдер Dream Visual", "Nebula", MODES));
        this.colour = this.add(new Setting.Colour("colour", "Цвет", true));
        this.speed = this.add(new Setting.Num("speed", "Скорость", 1.0, 0.0, 5.0, 0.1, ""));
        this.opacity = this.add(new Setting.Num("opacity", "Плотность", 1.0, 0.1, 1.0, 0.05, ""));
        this.only = this.add(new Setting.Bool("only", "Только рисунок шейдера", false));
    }

    protected void onDisable() {
        close();
    }

    public static void begin() {
        Minecraft mc = Minecraft.getInstance();
        if (Modules.HANDS_FX.shaderOn()
                && mc.player != null
                && mc.options.getCameraType().isFirstPerson()) {
            GpuDevice device = RenderSystem.getDevice();
            if (device.precompilePipeline(PIPELINE).isValid()) {
                RenderTarget main = mc.getMainRenderTarget();
                if (hand == null || hand.width != main.width || hand.height != main.height) {
                    close();
                    hand = new TextureTarget("Dream Visual hand", main.width, main.height, true);
                    scene = new TextureTarget("Dream Visual scene", main.width, main.height, false);
                }

                if (uniforms == null) {
                    uniforms = device.createBuffer(() -> "Dream Visual hand uniforms", 136, 48L);
                }
                if (uniformsLeft == null) {
                    uniformsLeft = device.createBuffer(() -> "Dream Visual left hand uniforms", 136, 48L);
                }

                device.createCommandEncoder()
                        .clearColorAndDepthTextures(hand.getColorTexture(), 0, hand.getDepthTexture(), 1.0);
                oldColour = RenderSystem.outputColorTextureOverride;
                oldDepth = RenderSystem.outputDepthTextureOverride;
                RenderSystem.outputColorTextureOverride = hand.getColorTextureView();
                RenderSystem.outputDepthTextureOverride = hand.getDepthTextureView();
                captured = true;
            }
        }
    }

    public static void finish() {
        if (captured) {
            captured = false;
            RenderSystem.outputColorTextureOverride = oldColour;
            RenderSystem.outputDepthTextureOverride = oldDepth;
            Minecraft mc = Minecraft.getInstance();
            Hands hands = Modules.HANDS_FX;
            RenderTarget main = mc.getMainRenderTarget();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            // only Liquid Glass reads the scene behind the hands: the full-screen copy is skipped otherwise
            boolean glass = hands.right.mode.is(Hands.GLASS) || (!hands.sync.on() && hands.left.mode.is(Hands.GLASS));
            if (glass) {
                encoder.copyTextureToTexture(
                        main.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
            }
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            GpuTextureView target = oldColour != null ? oldColour : main.getColorTextureView();
            if (hands.sync.on()) {
                side(encoder, 0, hands.right, main, sampler, target, -1);
            } else {
                // the right hand is drawn on the right half of the screen, the left one on the left half
                side(encoder, 3, hands.left, main, sampler, target, 0);
                side(encoder, 0, hands.right, main, sampler, target, 1);
            }
        }
    }

    /** One hand (or both): its main mode, then the glow and the fire round it when they are added on top. */
    private static void side(
            CommandEncoder encoder,
            int slot,
            Hands.Side side,
            RenderTarget main,
            GpuSampler sampler,
            GpuTextureView target,
            int half) {
        float time = (float) (System.nanoTime() % 100000000000L) / 1.0E9F * side.speed();
        pass(
                encoder,
                block(slot),
                side.colour(),
                side.opacity(),
                time,
                side.shaderMode(),
                side.extra(),
                main,
                sampler,
                target,
                half);
        if (side.glowOverlay()) {
            pass(
                    encoder,
                    block(slot + 1),
                    side.glowColour.argb(),
                    side.opacity(),
                    time,
                    43,
                    side.glowSize.f(),
                    main,
                    sampler,
                    target,
                    half);
        }
        if (side.fireOverlay()) {
            pass(
                    encoder,
                    block(slot + 2),
                    side.fireColour.argb(),
                    side.opacity(),
                    time,
                    44,
                    side.fireSize.f(),
                    main,
                    sampler,
                    target,
                    half);
        }
    }

    /** Six uniform blocks: three passes (main, glow, fire) for each hand. */
    private static final GpuBuffer[] BLOCKS = new GpuBuffer[6];

    private static GpuBuffer block(int i) {
        if (BLOCKS[i] == null) {
            BLOCKS[i] = RenderSystem.getDevice().createBuffer(() -> "Dream Visual hand uniforms " + i, 136, 48L);
        }
        return BLOCKS[i];
    }

    /** One composite of the captured hands; {@code half} is -1 for the whole screen, 0 the left half, 1 the right. */
    private static void pass(
            CommandEncoder encoder,
            GpuBuffer block,
            int c,
            float opacity,
            float time,
            int mode,
            float extra,
            RenderTarget main,
            GpuSampler sampler,
            GpuTextureView target,
            int half) {
        DATA.clear();
        DATA.putFloat((float) (c >> 16 & 255) / 255.0F)
                .putFloat((float) (c >> 8 & 255) / 255.0F)
                .putFloat((float) (c & 255) / 255.0F)
                .putFloat(opacity);
        DATA.putFloat((float) main.width)
                .putFloat((float) main.height)
                .putFloat(time)
                .putFloat((float) mode);
        DATA.putFloat(extra);
        DATA.position(48);
        DATA.flip();
        encoder.writeToBuffer(block.slice(), DATA);
        try (RenderPass pass = encoder.createRenderPass(() -> "Dream Visual hands", target, OptionalInt.empty())) {
            if (half >= 0) {
                int w = main.width / 2;
                pass.enableScissor(half == 0 ? 0 : w, 0, half == 0 ? w : main.width - w, main.height);
            }
            pass.setPipeline(PIPELINE);
            pass.setUniform("ArcHand", block);
            pass.bindTexture("Sampler0", hand.getColorTextureView(), sampler);
            pass.bindTexture("Sampler1", scene.getColorTextureView(), sampler);
            pass.draw(0, 3);
        }
    }

    public static void close() {
        if (captured) {
            RenderSystem.outputColorTextureOverride = oldColour;
            RenderSystem.outputDepthTextureOverride = oldDepth;
            captured = false;
        }

        if (hand != null) {
            hand.destroyBuffers();
            hand = null;
        }

        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
        }

        if (uniforms != null) {
            uniforms.close();
            uniforms = null;
        }

        if (uniformsLeft != null) {
            uniformsLeft.close();
            uniformsLeft = null;
        }

        for (int i = 0; i < BLOCKS.length; i++) {
            if (BLOCKS[i] != null) {
                BLOCKS[i].close();
                BLOCKS[i] = null;
            }
        }
    }

    static {
        PIPELINE = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("dreamvisual", "pipeline/arc_hand"))
                .withVertexShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/arc_hand"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/arc_hand"))
                .withUniform("ArcHand", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withSampler("Sampler1")
                .withVertexFormat(DefaultVertexFormat.EMPTY, Mode.TRIANGLES)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withCull(false)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .build();
    }
}
