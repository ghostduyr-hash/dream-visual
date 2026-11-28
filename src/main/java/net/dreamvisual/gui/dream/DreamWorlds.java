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
package net.dreamvisual.gui.dream;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;

/** Single player: your worlds as cards, one bar of actions under them. */
public final class DreamWorlds extends DreamScreen {
    private List<LevelSummary> worlds;
    private String error;
    private int selected = -1;
    private float scroll, scrollTo;
    private boolean confirmDelete;
    private final Map<String, FaviconTexture> icons = new HashMap<>();

    public DreamWorlds(Screen parent) {
        super("Одиночная игра", parent);
    }

    @Override
    protected void init() {
        super.init();
        if (this.worlds == null) this.reload();
    }

    private void reload() {
        this.worlds = null;
        this.error = null;
        this.confirmDelete = false;
        try {
            LevelStorageSource src = this.minecraft.getLevelSource();
            src.loadLevelSummaries(src.findLevelCandidates())
                    .whenComplete((list, err) -> this.minecraft.execute(() -> {
                        if (err != null) {
                            this.error = tr("Не удалось прочитать миры");
                            this.worlds = new ArrayList<>();
                        } else {
                            List<LevelSummary> sorted = new ArrayList<>(list);
                            sorted.sort(null); // the last played first
                            this.worlds = sorted;
                        }
                        if (this.selected >= this.worlds.size()) this.selected = this.worlds.size() - 1;
                        if (this.selected < 0 && !this.worlds.isEmpty()) this.selected = 0;
                    }));
        } catch (Exception e) {
            this.error = tr("Не удалось прочитать миры");
            this.worlds = new ArrayList<>();
        }
    }

    private LevelSummary current() {
        return this.worlds != null && this.selected >= 0 && this.selected < this.worlds.size()
                ? this.worlds.get(this.selected)
                : null;
    }

    private void play() {
        LevelSummary s = this.current();
        if (s == null || !s.primaryActionActive()) return;
        this.minecraft.createWorldOpenFlows().openWorld(s.getLevelId(), () -> this.minecraft.setScreen(this));
    }

    private void create() {
        CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.setScreen(this));
    }

    private void edit() {
        LevelSummary s = this.current();
        if (s == null || !s.canEdit()) return;
        try {
            LevelStorageSource.LevelStorageAccess access =
                    this.minecraft.getLevelSource().validateAndCreateAccess(s.getLevelId());
            this.minecraft.setScreen(EditWorldScreen.create(this.minecraft, access, ok -> {
                access.safeClose();
                this.reload();
                this.minecraft.setScreen(this);
            }));
        } catch (Exception e) {
            this.error = tr("Мир сейчас нельзя изменить");
        }
    }

    private void delete() {
        LevelSummary s = this.current();
        if (s == null || !s.canDelete()) return;
        if (!this.confirmDelete) {
            this.confirmDelete = true;
            return;
        }
        try (LevelStorageSource.LevelStorageAccess access =
                this.minecraft.getLevelSource().createAccess(s.getLevelId())) {
            access.deleteLevel();
        } catch (Exception e) {
            this.error = tr("Не удалось удалить мир");
        }
        FaviconTexture icon = this.icons.remove(s.getLevelId());
        if (icon != null) icon.close();
        this.reload();
    }

    private net.minecraft.resources.Identifier icon(LevelSummary s) {
        FaviconTexture t = this.icons.get(s.getLevelId());
        if (t == null) {
            t = FaviconTexture.forWorld(this.minecraft.getTextureManager(), s.getLevelId());
            this.icons.put(s.getLevelId(), t);
            Path p = s.getIcon();
            try {
                if (p != null && Files.isRegularFile(p)) {
                    try (InputStream in = Files.newInputStream(p)) {
                        t.upload(NativeImage.read(in));
                    }
                } else {
                    t.clear();
                }
            } catch (Exception e) {
                t.clear();
            }
        }
        return t.textureLocation();
    }

    @Override
    public void removed() {
        for (FaviconTexture t : this.icons.values()) t.close();
        this.icons.clear();
    }

    private static String mode(LevelSummary s) {
        if (s.isHardcore()) return "Хардкор";
        return switch (s.getGameMode()) {
            case CREATIVE -> "Творчество";
            case ADVENTURE -> "Приключение";
            case SPECTATOR -> "Наблюдатель";
            default -> "Выживание";
        };
    }

    private static String ago(long when) {
        if (when <= 0L) return tr("ещё не играл");
        long min = Math.max(0L, (System.currentTimeMillis() - when) / 60000L);
        if (min < 1) return tr("только что");
        if (min < 60) return min + " " + tr("мин назад");
        long h = min / 60;
        if (h < 24) return h + " " + tr("ч назад");
        long d = h / 24;
        if (d < 30) return d + " " + tr("дн назад");
        return java.time.Instant.ofEpochMilli(when)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("d.MM.yyyy"));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        this.scrollTo -= (float) sy * DreamUi.u(110);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int n = this.worlds == null ? 0 : this.worlds.size();
        if (n > 0 && e.key() == GLFW.GLFW_KEY_DOWN) {
            this.selected = Math.min(n - 1, this.selected + 1);
            this.confirmDelete = false;
            return true;
        }
        if (n > 0 && e.key() == GLFW.GLFW_KEY_UP) {
            this.selected = Math.max(0, this.selected - 1);
            this.confirmDelete = false;
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_KP_ENTER) {
            this.play();
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    protected void draw(GuiGraphics g, float dt) {
        int w = Px.width(), h = Px.height();
        DreamUi.backdrop(g, 0.8F);
        int side = Math.max(DreamUi.u(80), (w - DreamUi.u(1180)) / 2);
        int top = DreamUi.u(70);
        DreamUi.heading(g, side, top, tr("Одиночная игра"), tr("Миры"));
        if (this.worlds != null) {
            Px.textRight(
                    g,
                    this.worlds.size() + " " + tr("всего"),
                    w - side,
                    top + DreamUi.u(46),
                    Px.Weight.MEDIUM,
                    DreamUi.u(16),
                    DreamUi.MUTED);
        }

        int listTop = top + DreamUi.u(110);
        int barH = DreamUi.u(96);
        int listBottom = h - barH - DreamUi.u(40);
        int listW = w - side * 2;
        int rowH = DreamUi.u(104), gap = DreamUi.u(12);

        if (this.worlds == null) {
            Px.textCenter(
                    g,
                    tr("Загружаю миры…"),
                    w / 2,
                    (listTop + listBottom) / 2,
                    Px.Weight.MEDIUM,
                    DreamUi.u(20),
                    DreamUi.MUTED);
        } else if (this.worlds.isEmpty()) {
            int cy = (listTop + listBottom) / 2 - DreamUi.u(60);
            Px.icon(g, "a.world", w / 2 - DreamUi.u(28), cy, DreamUi.u(40), DreamUi.FAINT);
            Px.textCenter(
                    g,
                    tr("Миров пока нет"),
                    w / 2,
                    cy + DreamUi.u(60),
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(26),
                    DreamUi.TEXT);
            Px.textCenter(
                    g,
                    tr("Создай первый — он появится здесь"),
                    w / 2,
                    cy + DreamUi.u(98),
                    Px.Weight.MEDIUM,
                    DreamUi.u(16),
                    DreamUi.MUTED);
        } else {
            int total = this.worlds.size() * (rowH + gap);
            float max = Math.max(0, total - (listBottom - listTop));
            this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
            this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
            g.enableScissor(side - DreamUi.u(30), listTop, w - side + DreamUi.u(30), listBottom);
            for (int i = 0; i < this.worlds.size(); i++) {
                int y = listTop + i * (rowH + gap) - Math.round(this.scroll);
                if (y + rowH < listTop || y > listBottom) continue;
                float app = DreamUi.ease(this.opened * 1.8F - Math.min(i, 8) * 0.08F);
                this.row(
                        g,
                        this.worlds.get(i),
                        i,
                        side + Math.round((1 - app) * DreamUi.u(30)),
                        y,
                        listW,
                        rowH,
                        app,
                        listTop,
                        listBottom);
            }
            g.disableScissor();
            // soft edges where the list runs under
            if (this.scroll > 1)
                Px.vgrad(g, side - DreamUi.u(30), listTop, listW + DreamUi.u(60), DreamUi.u(30), 0x66000000, 0);
        }

        // actions
        int by = h - barH - DreamUi.u(24);
        DreamUi.glass(g, side, by, listW, barH, DreamUi.u(28), 0.8F);
        LevelSummary s = this.current();
        int bh = DreamUi.u(56), bx = side + DreamUi.u(20), bcy = by + (barH - bh) / 2;
        int pw = DreamUi.u(220);
        boolean can = s != null && s.primaryActionActive();
        DreamUi.primary(g, bx, bcy, pw, bh, tr("Играть"), "a.arrow-right", this.hover("play"), can);
        this.hit("play", bx, bcy, pw, bh, this::play);
        bx += pw + DreamUi.u(14);
        int sw = DreamUi.u(190);
        DreamUi.secondary(g, bx, bcy, sw, bh, tr("Новый мир"), "a.plus", this.hover("new"), true, false);
        this.hit("new", bx, bcy, sw, bh, this::create);
        bx += sw + DreamUi.u(14);
        boolean editable = s != null && s.canEdit();
        DreamUi.secondary(
                g, bx, bcy, DreamUi.u(170), bh, tr("Изменить"), "a.settings", this.hover("edit"), editable, false);
        this.hit("edit", bx, bcy, DreamUi.u(170), bh, this::edit);
        bx += DreamUi.u(184);
        boolean deletable = s != null && s.canDelete();
        int dw = this.confirmDelete ? DreamUi.u(230) : DreamUi.u(160);
        DreamUi.secondary(
                g,
                bx,
                bcy,
                dw,
                bh,
                this.confirmDelete ? tr("Точно удалить?") : tr("Удалить"),
                "a.trash",
                this.confirmDelete ? 1.0F : this.hover("delete"),
                deletable,
                true);
        this.hit("delete", bx, bcy, dw, bh, this::delete);
        int backW = DreamUi.u(150);
        int backX = side + listW - DreamUi.u(20) - backW;
        DreamUi.secondary(g, backX, bcy, backW, bh, tr("Назад"), "a.chev-left", this.hover("back"), true, false);
        this.hit("back", backX, bcy, backW, bh, this::onClose);

        if (this.error != null) {
            Px.textCenter(g, this.error, w / 2, by - DreamUi.u(34), Px.Weight.SEMIBOLD, DreamUi.u(16), DreamUi.DANGER);
        }
    }

    private void row(
            GuiGraphics g, LevelSummary s, int i, int x, int y, int w, int h, float app, int clipTop, int clipBottom) {
        String key = "world:" + s.getLevelId();
        float hv = this.hover(key);
        boolean sel = i == this.selected;
        float k = Px.fade;
        Px.fade = k * app;
        DreamUi.card(g, x, y, w, h, DreamUi.u(24), hv, sel);
        int pad = DreamUi.u(16), is = h - pad * 2;
        // icon, rounded by a frame over it
        g.blit(
                RenderPipelines.GUI_TEXTURED,
                this.icon(s),
                x + pad,
                y + pad,
                0,
                0,
                is,
                is,
                64,
                64,
                64,
                64,
                Px.a(0xFFFFFF, Math.round(255 * Px.fade)));
        Px.outline(g, x + pad, y + pad, is, is, DreamUi.u(14), 0x33FFFFFF);
        int tx = x + pad + is + DreamUi.u(20);
        String name = s.getLevelName().isEmpty() ? s.getLevelId() : s.getLevelName();
        Px.text(
                g,
                Px.ellipsize(name, Px.Weight.SEMIBOLD, DreamUi.u(24), w - is - DreamUi.u(360)),
                tx,
                y + DreamUi.u(20),
                Px.Weight.SEMIBOLD,
                DreamUi.u(24),
                DreamUi.TEXT);
        int cx = tx;
        cx += DreamUi.chip(g, cx, y + DreamUi.u(60), tr(mode(s)), s.isHardcore() ? DreamUi.DANGER : DreamUi.accent())
                + DreamUi.u(8);
        if (s.hasCommands()) cx += DreamUi.chip(g, cx, y + DreamUi.u(60), tr("Читы"), DreamUi.WARN) + DreamUi.u(8);
        if (s.isExperimental())
            cx += DreamUi.chip(g, cx, y + DreamUi.u(60), tr("Эксперимент"), DreamUi.WARN) + DreamUi.u(8);
        Px.text(
                g,
                s.getLevelId(),
                cx + DreamUi.u(6),
                y + DreamUi.u(64),
                Px.Weight.MEDIUM,
                DreamUi.u(14),
                DreamUi.FAINT);
        Px.textRight(
                g,
                ago(s.getLastPlayed()),
                x + w - DreamUi.u(26),
                y + DreamUi.u(24),
                Px.Weight.MEDIUM,
                DreamUi.u(16),
                DreamUi.MUTED);
        Px.textRight(
                g,
                s.getWorldVersionName().getString(),
                x + w - DreamUi.u(26),
                y + DreamUi.u(62),
                Px.Weight.MEDIUM,
                DreamUi.u(14),
                DreamUi.FAINT);
        if (!s.isCompatible() || s.isLocked()) {
            Px.textRight(
                    g,
                    s.getInfo().getString(),
                    x + w - DreamUi.u(26),
                    y + DreamUi.u(82),
                    Px.Weight.MEDIUM,
                    DreamUi.u(13),
                    DreamUi.WARN);
        }
        Px.fade = k;
        int hy = Math.max(y, clipTop), hh = Math.min(y + h, clipBottom) - hy;
        if (hh > 0) {
            this.hit(key, x, hy, w, hh, () -> {
                long now = System.currentTimeMillis();
                if (this.selected == i && now - this.lastClick < 350) {
                    this.play();
                } else {
                    this.selected = i;
                    this.confirmDelete = false;
                }
                this.lastClick = now;
            });
        }
    }

    private long lastClick;
}
