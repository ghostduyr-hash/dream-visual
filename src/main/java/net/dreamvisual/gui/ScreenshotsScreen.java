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
package net.dreamvisual.gui;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Theme;
import net.dreamvisual.helper.Screenshots;
import net.dreamvisual.hud.DynamicIsland;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** All the screenshots on this computer: open, copy, delete. */
public final class ScreenshotsScreen extends Screen {
    private static final int TW = 256, TH = 144;
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Dream Visual screenshot thumbnails");
        t.setDaemon(true);
        return t;
    });

    private final Screen parent;
    private List<Path> files = new ArrayList<>();
    private final Map<Path, Identifier> thumbs = new HashMap<>();
    private final Set<Path> loading = new HashSet<>();
    private int selected = -1;
    private double scroll;
    private boolean confirmDelete;

    public ScreenshotsScreen(Screen parent) {
        super(Component.literal(Lang.tr("Скриншоты")));
        this.parent = parent;
    }

    private static Component t(String ru) {
        return Component.literal(Lang.tr(ru));
    }

    @Override
    protected void init() {
        this.files = Screenshots.all();
        int y = this.height - 28, x = 20, n = 4;
        // the actions share the row with Done, each as wide as fits (narrow windows and big GUI scales too)
        this.slotW = Math.max(40, Math.min(120, (this.width - 40 - 86 - (n - 1) * 6) / n));
        x = this.button(
                x, y, "Открыть", () -> this.withFile(p -> Util.getPlatform().openFile(p.toFile())));
        x = this.button(
                x,
                y,
                "Копировать",
                () -> this.withFile(p -> {
                    boolean ok = Screenshots.copyImage(p);
                    DynamicIsland.notice(
                            Lang.tr(ok ? "Скриншот скопирован" : "Копирование работает только в Windows"), ok);
                }));
        x = this.button(
                x,
                y,
                this.confirmDelete ? "Точно удалить?" : "Удалить",
                () -> this.withFile(p -> {
                    if (!this.confirmDelete) {
                        this.confirmDelete = true;
                        this.rebuildWidgets();
                        return;
                    }
                    try {
                        Files.deleteIfExists(p);
                    } catch (Exception ignored) {
                        // left as it was
                    }
                    this.confirmDelete = false;
                    this.selected = -1;
                    this.rebuildWidgets();
                }));
        this.button(x, y, "Папка", () -> Util.getPlatform()
                .openFile(Screenshots.folder().toFile()));
        this.addRenderableWidget(Button.builder(t("Готово"), b -> this.onClose())
                .bounds(this.width - 20 - 80, y, 80, 20)
                .build());
    }

    private int slotW = 100;

    private int button(int x, int y, String label, Runnable run) {
        int w = this.slotW;
        this.addRenderableWidget(
                Button.builder(t(label), b -> run.run()).bounds(x, y, w, 20).build());
        return x + w + 6;
    }

    private void withFile(java.util.function.Consumer<Path> what) {
        if (this.selected >= 0 && this.selected < this.files.size()) what.accept(this.files.get(this.selected));
        else DynamicIsland.notice(Lang.tr("Сначала выбери скриншот"), false);
    }

    // ------------------------------------------------------------------ the grid of this computer

    private int cols() {
        return Math.max(2, (this.width - 40 + 8) / (170 + 8));
    }

    private int cellW() {
        int c = this.cols();
        return (this.width - 40 - (c - 1) * 8) / c;
    }

    private int cellH() {
        return this.cellW() * 9 / 16 + 14;
    }

    private Identifier thumb(Path p) {
        Identifier id = this.thumbs.get(p);
        if (id != null || this.loading.contains(p) || this.loading.size() > 6) return id;
        this.loading.add(p);
        LOADER.execute(() -> {
            NativeImage small = null;
            try (InputStream in = Files.newInputStream(p);
                    NativeImage full = NativeImage.read(in)) {
                small = new NativeImage(TW, TH, false);
                float sx = full.getWidth() / (float) TW, sy = full.getHeight() / (float) TH;
                for (int y = 0; y < TH; y++)
                    for (int x = 0; x < TW; x++)
                        small.setPixel(
                                x,
                                y,
                                full.getPixel(
                                                Math.min(full.getWidth() - 1, (int) (x * sx)),
                                                Math.min(full.getHeight() - 1, (int) (y * sy)))
                                        | 0xFF000000);
            } catch (Exception e) {
                if (small != null) small.close();
                small = null;
            }
            NativeImage done = small;
            Minecraft.getInstance().execute(() -> {
                this.loading.remove(p);
                if (done == null) return;
                Identifier tex =
                        Identifier.fromNamespaceAndPath("dreamvisual", "shot/" + Integer.toHexString(p.hashCode()));
                Minecraft.getInstance()
                        .getTextureManager()
                        .register(tex, net.dreamvisual.render.GpuOnly.of(() -> "screenshot thumbnail", done));
                this.thumbs.put(p, tex);
            });
        });
        return null;
    }

    /** A solid dark backdrop: the game and the HUD stay out of sight behind the gallery. */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, this.width, this.height, 0xF00C0C10);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        int accent = Theme.accent() | 0xFF000000;
        g.drawString(this.font, Lang.tr("Скриншоты"), 20, 16, 0xFFFFFFFF, true);
        int top = 40, bottom = this.height - 36;
        if (this.files.isEmpty()) {
            g.drawCenteredString(
                    this.font,
                    Lang.tr("Скриншотов пока нет — нажми F2 в игре"),
                    this.width / 2,
                    this.height / 2,
                    0xFF9A9AA4);
            return;
        }
        int cols = this.cols(), cw = this.cellW(), ch = this.cellH();
        int rows = (this.files.size() + cols - 1) / cols;
        double max = Math.max(0, rows * (ch + 8) - (bottom - top));
        this.scroll = Math.max(0, Math.min(max, this.scroll));
        g.enableScissor(0, top, this.width, bottom);
        for (int i = 0; i < this.files.size(); i++) {
            int x = 20 + (i % cols) * (cw + 8), y = top + (i / cols) * (ch + 8) - (int) this.scroll;
            if (y + ch < top || y > bottom) continue;
            int ih = ch - 14;
            boolean over = mx >= x && mx < x + cw && my >= y && my < y + ch && my >= top && my < bottom;
            g.fill(x - 1, y - 1, x + cw + 1, y + ih + 1, i == this.selected ? accent : over ? 0x80FFFFFF : 0x30FFFFFF);
            Path p = this.files.get(i);
            Identifier tex = this.thumb(p);
            if (tex != null) g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, cw, ih, TW, TH, TW, TH);
            else g.fill(x, y, x + cw, y + ih, 0xFF18181E);
            String when =
                    new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT).format(new Date(Screenshots.modifiedAt(p)));
            g.drawString(this.font, when, x + 1, y + ih + 4, i == this.selected ? 0xFFFFFFFF : 0xFF9A9AA4, false);
        }
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (super.mouseClicked(e, twice)) return true;
        int top = 40, bottom = this.height - 36;
        double mx = e.x(), my = e.y();
        if (my < top || my >= bottom) return false;
        int cols = this.cols(), cw = this.cellW(), ch = this.cellH();
        int col = (int) ((mx - 20) / (cw + 8)), row = (int) ((my - top + this.scroll) / (ch + 8));
        int i = row * cols + col;
        if (mx >= 20 && col < cols && i >= 0 && i < this.files.size()) {
            if (twice && i == this.selected)
                Util.getPlatform().openFile(this.files.get(i).toFile());
            this.selected = i;
            if (this.confirmDelete) {
                this.confirmDelete = false;
                this.rebuildWidgets();
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        this.scroll -= dy * 40;
        return true;
    }

    @Override
    public void onClose() {
        for (Identifier id : this.thumbs.values())
            Minecraft.getInstance().getTextureManager().release(id);
        this.thumbs.clear();
        Minecraft.getInstance().setScreen(this.parent);
    }
}
