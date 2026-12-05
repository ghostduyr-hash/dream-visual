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

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Custom Model: your player drawn as a model of your choice instead of the skin. A Blockbench model (.bbmodel) moves
 * with you, smoothly: its own idle and walk animations if it has them, else the arms and legs by their names; a
 * picture (.png, .jpg) stands where you are, turned to the camera, and bobs with your steps. The files live in
 * config/dreamvisual/models; three models of our own come with the mod. Only you see it: other players see your skin.
 */
public final class Avatars extends Module {
    private static final Logger LOGGER = LoggerFactory.getLogger("dreamvisual");

    public final Setting.Text file = this.add(new Setting.Text("file", "Модель", "builtin:astronaut", "", 120));
    public final Setting.Num size = this.add(new Setting.Num("size", "Размер", 100.0, 40.0, 200.0, 5.0, "%"));

    /** The built-in models, in the jar under assets/dreamvisual/models. */
    public static final String[][] BUILTIN = {
        {"astronaut", "Космонавт"},
        {"bigguy", "Здоровяк"},
        {"robobear", "Робомишка"}
    };

    private static Avatars instance;

    public Avatars() {
        super(
                "custom_model",
                "Своя модель",
                "Ты в игре в виде своей модели: из Blockbench (.bbmodel) с плавными анимациями или из картинки."
                        + " Файлы клади в config/dreamvisual/models. Видишь только ты.",
                Category.COSMETICS,
                false);
        instance = this;
    }

    public static Avatars get() {
        return instance;
    }

    /** One model to pick: a built-in one, a .bbmodel or a picture. */
    public record Entry(String key, String title, boolean picture) {}

    /** What is loaded: a Blockbench model with its texture, or a picture. */
    public static final class Loaded {
        public AvatarModel model;
        public Identifier texture;
        public int texW = 1, texH = 1;
        float[] quads;
        String error;
    }

    private static final Map<String, Loaded> CACHE = new HashMap<>();

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("dreamvisual").resolve("models");
    }

    /** The built-in models, then every .bbmodel and picture in the folder. */
    public static List<Entry> entries() {
        List<Entry> list = new ArrayList<>();
        for (String[] b : BUILTIN) list.add(new Entry("builtin:" + b[0], b[1], false));
        try {
            Files.createDirectories(folder());
            try (Stream<Path> s = Files.list(folder())) {
                s.sorted().forEach(p -> {
                    String n = p.getFileName().toString();
                    String l = n.toLowerCase(Locale.ROOT);
                    if (l.endsWith(".bbmodel")) list.add(new Entry(n, n.substring(0, n.length() - 8), false));
                    else if (l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg"))
                        list.add(new Entry(n, n.substring(0, n.lastIndexOf('.')), true));
                });
            }
        } catch (Exception e) {
            LOGGER.warn("Custom Model: models folder unreadable", e);
        }
        return list;
    }

    /** Reads the folder again (new files, changed models). */
    public static void refresh() {
        CACHE.clear();
    }

    /** The model with this key, loaded once (client thread: it registers the texture). */
    public static Loaded load(String key) {
        Loaded have = CACHE.get(key);
        if (have != null) return have;
        Loaded l = new Loaded();
        CACHE.put(key, l);
        try {
            String lower = key.toLowerCase(Locale.ROOT);
            byte[] picture = null;
            if (key.startsWith("builtin:")) {
                try (InputStream in = Avatars.class.getResourceAsStream(
                        "/assets/dreamvisual/models/" + key.substring(8) + ".bbmodel")) {
                    l.model = AvatarModel.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            } else if (lower.endsWith(".bbmodel")) {
                l.model = AvatarModel.parse(Files.readString(folder().resolve(key)));
            } else {
                picture = Files.readAllBytes(folder().resolve(key));
            }
            byte[] png = l.model != null ? l.model.texturePng : picture;
            if (png != null) {
                NativeImage img = readImage(png);
                l.texW = img.getWidth();
                l.texH = img.getHeight();
                l.texture = Identifier.fromNamespaceAndPath(
                        "dreamvisual",
                        "avatar/" + Integer.toHexString(key.hashCode()) + "_" + System.nanoTime() % 100000);
                Minecraft.getInstance()
                        .getTextureManager()
                        .register(l.texture, new DynamicTexture(() -> "avatar", img));
            }
            if (l.model != null) l.quads = new float[l.model.quadCount * 32];
        } catch (Exception e) {
            LOGGER.warn("Custom Model: {} did not load", key, e);
            l.error = e.getMessage();
            l.model = null;
        }
        return l;
    }

    /** PNG straight away; JPEG through Java's own reader, turned into a PNG first. */
    private static NativeImage readImage(byte[] bytes) throws Exception {
        try {
            return NativeImage.read(bytes);
        } catch (Exception notPng) {
            java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (bi == null) throw notPng;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(bi, "png", out);
            return NativeImage.read(out.toByteArray());
        }
    }

    // ------------------------------------------------------------------ in the world

    private static long lastNanos;
    private static float smoothSpeed;

    /**
     * Draws your model in place of your player, if you wear one: true when it did (the skin is then not drawn). The
     * pose stack stands at your feet.
     */
    public static boolean render(AvatarRenderState a, PoseStack pose, SubmitNodeCollector collector) {
        Avatars m = instance;
        Minecraft mc = Minecraft.getInstance();
        if (m == null || !m.enabled() || mc.player == null || a.id != mc.player.getId() || a.isInvisible) return false;
        Loaded l = load(m.file.get());
        if (l.texture == null) return false;
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1e9F);
        lastNanos = now;
        smoothSpeed += (Math.min(1.0F, a.walkAnimationSpeed) - smoothSpeed) * Math.min(1.0F, dt * 10.0F);
        float scale = (float) (m.size.get() / 100.0);
        AvatarModel.Drive d = new AvatarModel.Drive(
                (now % 3_600_000_000_000L) / 1e9F,
                a.walkAnimationPos,
                smoothSpeed,
                a.yRot,
                a.xRot,
                a.isCrouching,
                !mc.player.onGround() && !mc.player.isInWater(),
                a.attackTime);
        pose.pushPose();
        if (l.model == null) picture(l, a, pose, collector, d, scale);
        else model(l, a, pose, collector, d, scale);
        pose.popPose();
        return true;
    }

    private static void model(
            Loaded l,
            AvatarRenderState a,
            PoseStack pose,
            SubmitNodeCollector collector,
            AvatarModel.Drive d,
            float s) {
        l.model.pose(d, l.quads);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - a.bodyRot));
        if (a.isCrouching) pose.translate(0.0F, -0.12F, 0.0F);
        pose.scale(s / 16.0F, s / 16.0F, s / 16.0F);
        float[] q = l.quads;
        int light = a.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(l.texture), (pp, vc) -> {
            for (int i = 0; i < q.length; i += 8) {
                vc.addVertex(pp, q[i], q[i + 1], q[i + 2])
                        .setColor(-1)
                        .setUv(q[i + 3], q[i + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pp, q[i + 5], q[i + 6], q[i + 7]);
            }
        });
    }

    /** A picture standing up, turned to the camera, with a little hop and squash on each step and a slow breath. */
    private static void picture(
            Loaded l,
            AvatarRenderState a,
            PoseStack pose,
            SubmitNodeCollector collector,
            AvatarModel.Drive d,
            float s) {
        float camYaw = Minecraft.getInstance().gameRenderer.getMainCamera().yRot();
        float step = d.walkPos() * 0.6662F;
        float hop = Math.abs((float) Math.sin(step)) * 0.12F * d.walkSpeed();
        float breathe = (float) Math.sin(d.seconds() * 2.0) * 0.015F * (1.0F - d.walkSpeed());
        float sway = (float) Math.cos(step) * 6.0F * d.walkSpeed();
        pose.translate(0.0F, hop, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - camYaw));
        pose.mulPose(Axis.ZP.rotationDegrees(sway));
        float h = 2.0F * s * (a.isCrouching ? 0.85F : 1.0F);
        float w = h * l.texW / Math.max(1.0F, l.texH);
        pose.scale(1.0F - breathe, 1.0F + breathe - hop * 0.4F, 1.0F);
        int light = a.lightCoords;
        float x0 = -w / 2, x1 = w / 2;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(l.texture), (pp, vc) -> {
            vertex(vc, pp, x1, h, 0, 1, light);
            vertex(vc, pp, x0, h, 1, 1, light);
            vertex(vc, pp, x0, 0, 1, 0, light);
            vertex(vc, pp, x1, 0, 0, 0, light);
        });
    }

    private static void vertex(
            com.mojang.blaze3d.vertex.VertexConsumer vc,
            PoseStack.Pose pp,
            float x,
            float y,
            float u,
            float v,
            int light) {
        vc.addVertex(pp, x, y, 0)
                .setColor(-1)
                .setUv(u, 1.0F - v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pp, 0, 0, 1);
    }
}
