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

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.Optional;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.dreamvisual.render.GpuOnly;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Use progress, fall damage, glint colour and the landing camera: small touches other visual mods ship too. */
public final class Extras2 {
    private Extras2() {}

    /** A ring round the crosshair that fills while you eat, drink, draw a bow or load a crossbow. */
    public static final class UseProgress extends Module {
        final Setting.Bool percent = this.add(new Setting.Bool("percent", "Проценты", false));
        private float shown;

        public UseProgress() {
            super(
                    "use_progress",
                    "Прогресс использования",
                    "Кольцо у прицела: сколько осталось есть, пить или натягивать лук",
                    Category.HUD,
                    false);
        }

        private static float progress(LocalPlayer p) {
            if (!p.isUsingItem()) return -1.0F;
            ItemStack st = p.getUseItem();
            int used = p.getTicksUsingItem();
            if (st.getItem() instanceof BowItem) return Math.min(1.0F, BowItem.getPowerForTime(used));
            if (st.getItem() instanceof CrossbowItem) {
                int need = CrossbowItem.getChargeDuration(st, p);
                return need <= 0 ? -1.0F : Math.min(1.0F, used / (float) need);
            }
            int total = st.getUseDuration(p);
            return total <= 0 || total >= 72000 ? -1.0F : Math.min(1.0F, used / (float) total);
        }

        public void render(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (!this.enabled() || p == null || mc.options.hideGui) return;
            float want = progress(p);
            if (want < 0.0F) {
                this.shown = 0.0F;
                return;
            }
            this.shown += (want - this.shown) * 0.35F;
            Px.begin(g);
            try {
                float gs = (float) mc.getWindow().getGuiScale();
                float cx = Px.width() / 2.0F, cy = Px.height() / 2.0F, r = 11.0F * gs, th = Math.max(2.0F, 1.6F * gs);
                int accent = Theme.accent() | 0xFF000000, n = 64;
                for (int i = 0; i < n; i++) {
                    float a0 = (float) (-Math.PI / 2 + i * Math.PI * 2 / n),
                            a1 = (float) (-Math.PI / 2 + (i + 1) * Math.PI * 2 / n);
                    boolean done = (i + 1) / (float) n <= this.shown + 1e-3F;
                    int c = done ? (want >= 1.0F ? 0xFF6BFF8A : accent) : 0x40FFFFFF;
                    Px.seg(
                            g,
                            cx + (float) Math.cos(a0) * r,
                            cy + (float) Math.sin(a0) * r,
                            cx + (float) Math.cos(a1) * r,
                            cy + (float) Math.sin(a1) * r,
                            th,
                            c);
                }
                if (this.percent.on()) {
                    String s = Math.round(this.shown * 100) + "%";
                    int fs = Math.round(5 * gs);
                    Px.text(
                            g,
                            s,
                            Math.round(cx - Px.textWidth(s, Px.Weight.SEMIBOLD, fs) / 2.0F),
                            Math.round(cy + r + 3 * gs),
                            Px.Weight.SEMIBOLD,
                            fs,
                            0xE0FFFFFF);
                }
            } finally {
                Px.end(g);
            }
        }
    }

    /** While you fall: how much the landing will hurt, in hearts, red when it would kill you. */
    public static final class FallDamage extends Module {
        public FallDamage() {
            super(
                    "fall_damage",
                    "Урон от падения",
                    "Под прицелом: сколько сердец отнимет приземление, красным если смертельно",
                    Category.HUD,
                    false);
        }

        public void render(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (!this.enabled() || p == null || mc.level == null || mc.options.hideGui) return;
            if (p.onGround()
                    || p.getAbilities().flying
                    || p.getAbilities().invulnerable
                    || p.isFallFlying()
                    || p.isInWater()
                    || p.getDeltaMovement().y >= -0.08) return;
            Vec3 from = p.position();
            BlockHitResult hit = mc.level.clip(
                    new ClipContext(from, from.add(0, -96, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            if (hit.getType() == HitResult.Type.MISS) return;
            if (!mc.level.getFluidState(hit.getBlockPos()).isEmpty()
                    && mc.level.getFluidState(hit.getBlockPos()).is(Fluids.WATER)) return;
            double total = p.fallDistance + (from.y - hit.getLocation().y);
            float damage = (float) Math.max(0, Math.ceil(total - 3.0));
            if (damage <= 0) return;
            boolean lethal = damage >= p.getHealth() + p.getAbsorptionAmount();
            String hearts = String.format(java.util.Locale.ROOT, "%.1f", damage / 2.0F);
            // plain words: the interface fonts have no heart or skull glyphs
            String s = lethal
                    ? net.dreamvisual.core.Lang.tr("Смертельно") + " · −" + hearts
                    : "−" + hearts + " " + net.dreamvisual.core.Lang.tr("серд.");
            Px.begin(g);
            try {
                float gs = (float) mc.getWindow().getGuiScale();
                int fs = Math.round(7 * gs);
                int w = Px.textWidth(s, Px.Weight.BOLD, fs) + Math.round(10 * gs), h = Math.round(12 * gs);
                int x = (Px.width() - w) / 2, y = Px.height() / 2 + Math.round(16 * gs);
                Px.round(g, x, y, w, h, h / 2, lethal ? 0xD0A0101C : 0xC0101018);
                Px.outline(g, x, y, w, h, h / 2, lethal ? 0xFFFF3B4A : 0x40FFFFFF);
                Px.text(
                        g,
                        s,
                        x + Math.round(5 * gs),
                        y + (h - fs) / 2,
                        Px.Weight.BOLD,
                        fs,
                        lethal ? 0xFFFFFFFF : 0xFFFFB84D);
            } finally {
                Px.end(g);
            }
        }
    }

    /** The colour of the enchantment glint on items and armour. */
    public static final class GlintColour extends Module {
        final Setting.Colour colour = this.add(new Setting.Colour("color", "Цвет блеска", true));
        private static final Identifier ITEM =
                Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
        private static final Identifier ARMOR =
                Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png");
        private int applied;

        public GlintColour() {
            super(
                    "glint_colour",
                    "Цвет зачарования",
                    "Свой цвет блеска зачарованных предметов и брони",
                    Category.HANDS,
                    false);
        }

        public void tick() {
            int c = (this.colour.followsTheme() ? Theme.accent() : this.colour.argb()) | 0xFF000000;
            if (c == this.applied) return;
            this.applied = c;
            tint(ITEM, c);
            tint(ARMOR, c);
        }

        protected void onDisable() {
            if (this.applied != 0) {
                Minecraft.getInstance().getTextureManager().release(ITEM);
                Minecraft.getInstance().getTextureManager().release(ARMOR);
            }
            this.applied = 0;
        }

        /** Repaints the game's glint texture in our colour, keeping its brightness pattern. */
        private static void tint(Identifier id, int c) {
            Optional<Resource> res =
                    Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) return;
            try (InputStream in = res.get().open()) {
                NativeImage img = NativeImage.read(in);
                float r = (c >> 16 & 255) / 255.0F, gr = (c >> 8 & 255) / 255.0F, b = (c & 255) / 255.0F;
                for (int y = 0; y < img.getHeight(); y++)
                    for (int x = 0; x < img.getWidth(); x++) {
                        int p = img.getPixel(x, y);
                        float l = Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)) / 255.0F * 1.25F;
                        int nr = Math.min(255, Math.round(255 * r * l)),
                                ng = Math.min(255, Math.round(255 * gr * l)),
                                nb = Math.min(255, Math.round(255 * b * l));
                        img.setPixel(x, y, p & 0xFF000000 | nr << 16 | ng << 8 | nb);
                    }
                var t = GpuOnly.of(() -> "dream glint", img);
                Minecraft.getInstance().getTextureManager().register(id, t);
            } catch (Exception e) {
                System.err.println("[DreamVisual] glint colour: " + e);
            }
        }
    }

    /** The camera dips when you land, deeper the higher you fell, and springs back. */
    public static final class LandingCamera extends Module {
        final Setting.Num strength = this.add(new Setting.Num("strength", "Сила", 1.0, 0.2, 2.5, 0.1, "×"));
        private boolean wasOnGround = true;
        private float fall;
        private float power;
        private long at;

        public LandingCamera() {
            super(
                    "landing_camera",
                    "Камера при приземлении",
                    "Камера мягко проседает при приземлении: чем выше падал, тем сильнее",
                    Category.HANDS,
                    false);
        }

        public void tick() {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p == null) return;
            if (!p.onGround()) this.fall = Math.max(this.fall, (float) p.fallDistance);
            if (p.onGround() && !this.wasOnGround && this.fall > 0.8F) {
                this.power = Math.min(1.0F, this.fall / 10.0F);
                this.at = System.currentTimeMillis();
            }
            if (p.onGround()) this.fall = 0.0F;
            this.wasOnGround = p.onGround();
        }

        /** The bob matrix with the landing dip added. */
        public Matrix4fc apply(Matrix4fc bob) {
            if (!this.enabled() || this.power <= 0.0F) return bob;
            float t = (System.currentTimeMillis() - this.at) / 1000.0F;
            if (t > 0.6F) return bob;
            // down fast, back up softly
            float k = t < 0.08F
                    ? t / 0.08F
                    : (float) Math.exp(-(t - 0.08F) * 7.0F) * (float) Math.cos((t - 0.08F) * 9.0F);
            float d = this.power * this.strength.f() * k;
            return new Matrix4f(bob).translate(0.0F, d * 0.18F, 0.0F).rotateX(d * 0.06F);
        }
    }
}
