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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.UiSound;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Base of the Dream screens: drawn immediate-mode in window pixels. Each frame {@link #draw} paints and registers
 * the clickable areas with {@link #hit}; hover glows are animated per key.
 */
public abstract class DreamScreen extends Screen {
    protected final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private String hovered;
    protected int mx, my;
    protected float opened;
    private long openedAt;
    // leaving: the content fades out over a moment, then the next screen comes (the space backdrop stays put)
    private long leaveAt;
    private Runnable leaveTo;
    private static final float LEAVE_MS = 170.0F, ENTER_MS = 260.0F;

    protected DreamScreen(String title, Screen parent) {
        super(Component.literal(Lang.tr(title)));
        this.parent = parent;
    }

    protected static String tr(String ru) {
        return Lang.tr(ru);
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) this.openedAt = System.currentTimeMillis();
    }

    /** Shown (again): the content comes in afresh, also when coming back from another screen. */
    @Override
    public void added() {
        super.added();
        this.openedAt = System.currentTimeMillis();
        this.leaveAt = 0L;
        this.leaveTo = null;
    }

    /** Goes on to another screen after a short fade of this one; a second call while fading is ignored. */
    protected void leave(Runnable go) {
        if (this.leaveAt != 0L) return;
        this.leaveAt = System.currentTimeMillis();
        this.leaveTo = go;
    }

    /** Paints the screen in window pixels; {@link #hit} the clickable parts as they are drawn. */
    protected abstract void draw(GuiGraphics g, float dt);

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // drawn by draw(): the Dream night instead of the dirt or the blur
    }

    private long last;

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dt = this.last == 0L ? 0.016F : Math.min(0.1F, (now - this.last) / 1000.0F);
        this.last = now;
        this.opened = DreamUi.ease((now - this.openedAt) / 420.0F);
        this.mx = (int) Math.round(Px.px(mouseX));
        this.my = (int) Math.round(Px.px(mouseY));
        this.hits.clear();
        // the whole screen eases in and, when leaving, out: only while it is the screen shown (a page drawn inside
        // the Click GUI has its own)
        boolean top = this.minecraft != null && this.minecraft.screen == this;
        float k = 1.0F;
        if (top) {
            k = DreamUi.ease((now - this.openedAt) / ENTER_MS);
            if (this.leaveAt != 0L) {
                float out = (now - this.leaveAt) / LEAVE_MS;
                k *= 1.0F - DreamUi.ease(out);
                if (out >= 1.0F && this.leaveTo != null) {
                    Runnable go = this.leaveTo;
                    this.leaveTo = null;
                    this.minecraft.execute(go);
                }
            }
        }
        float before = Px.fade;
        Px.fade = before * k;
        Px.begin(g);
        try {
            this.draw(g, dt);
        } finally {
            Px.end(g);
            Px.fade = before;
        }
        String over = null;
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (h.contains(this.mx, this.my)) {
                over = h.key;
                break;
            }
        }
        if (over != null && !over.equals(this.hovered)) UiSound.play("hover", 1.0F, 0.5F);
        this.hovered = over;
        for (Map.Entry<String, Float> e : this.hover.entrySet()) {
            e.setValue(DreamUi.approach(e.getValue(), e.getKey().equals(over) ? 1.0F : 0.0F, dt * 12.0F));
        }
    }

    /** Hover amount (0..1) of the area with this key. */
    protected float hover(String key) {
        return this.hover.computeIfAbsent(key, k -> 0.0F);
    }

    /** A clickable area for this frame. */
    protected void hit(String key, int x, int y, int w, int h, Runnable run) {
        this.hover(key);
        this.hits.add(new Hit(key, x, y, w, h, run));
    }

    protected boolean over(int x, int y, int w, int h) {
        return this.mx >= x && this.my >= y && this.mx < x + w && this.my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (super.mouseClicked(e, doubleClick)) return true;
        if (e.button() != 0) return false;
        int x = (int) Math.round(Px.px(e.x())), y = (int) Math.round(Px.px(e.y()));
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (h.contains(x, y)) {
                UiSound.play("click");
                h.run.run();
                return true;
            }
        }
        return this.clickedNothing(x, y, doubleClick);
    }

    protected boolean clickedNothing(int x, int y, boolean doubleClick) {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        UiSound.play("close", 1.0F, 0.7F);
        this.leave(() -> this.minecraft.setScreen(this.parent));
    }

    /** Wall clock "HH:mm". */
    protected static String clock() {
        return java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }

    /** Development only (the screenshot tour): clicks the clickable area whose key ends with {@code suffix}. */
    boolean devClick(String suffix) {
        for (Hit h : new ArrayList<>(this.hits)) {
            if (h.key().endsWith(suffix)) {
                h.run().run();
                return true;
            }
        }
        return false;
    }

    /** Development only: a point inside the clickable area with this key, {@code fx} of the way across, in pixels. */
    double[] devPoint(String key, double fx) {
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (h.key().equals(key)) return new double[] {h.x() + h.w() * fx, h.y() + h.h() / 2.0};
        }
        return null;
    }

    private record Hit(String key, int x, int y, int w, int h, Runnable run) {
        boolean contains(int px, int py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }
}
