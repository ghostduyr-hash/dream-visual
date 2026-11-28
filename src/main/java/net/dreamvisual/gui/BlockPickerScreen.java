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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.UiSound;
import net.dreamvisual.hud.HudElements;
import net.dreamvisual.render.Anim;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** Every block as a small icon, as in the creative inventory: click to pick, click again to drop. */
public final class BlockPickerScreen extends Screen {
    private static final List<Entry> ALL = new ArrayList<>();
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private final Screen parent;
    private final Setting.Blocks set;
    private final Anim anim = new Anim();
    private final List<Hit> hits = new ArrayList<>();
    private PromptScreen.Kit k = new PromptScreen.Kit();
    private EditBox field;
    private int cx, cy, cw, ch, listTop, listBottom;
    private float scroll, shown;
    private Entry hovered;

    public BlockPickerScreen(Screen parent, String title, Setting.Blocks set) {
        super(Component.literal(title));
        this.parent = parent;
        this.set = set;
        this.anim.set("open", 0.0F);
        all();
    }

    /** The icon of a block id: its item, or a barrier for a block that has none. */
    public static ItemStack stack(String id) {
        return STACKS.computeIfAbsent(id, k -> {
            Identifier at = Identifier.tryParse(k);
            Item it = at == null
                    ? Items.AIR
                    : BuiltInRegistries.BLOCK.getValue(at).asItem();
            return new ItemStack(it == Items.AIR ? Items.BARRIER : it);
        });
    }

    private static List<Entry> all() {
        if (ALL.isEmpty()) {
            for (Block b : BuiltInRegistries.BLOCK) {
                Item it = b.asItem();
                if (it == Items.AIR) continue; // water, fire, air... have nothing to show
                String id = BuiltInRegistries.BLOCK.getKey(b).toString();
                ItemStack st = new ItemStack(it);
                STACKS.put(id, st);
                ALL.add(new Entry(id, st.getHoverName().getString(), st));
            }
        }
        return ALL;
    }

    @Override
    protected void init() {
        String was = this.field != null ? this.field.getValue() : "";
        this.clearWidgets();
        this.k = new PromptScreen.Kit();
        this.cw = Math.min(this.k.S(760.0), Px.width() - this.k.S(40.0));
        this.ch = Math.min(this.k.S(620.0), Px.height() - this.k.S(40.0));
        this.cx = (Px.width() - this.cw) / 2;
        this.cy = (Px.height() - this.ch) / 2;
        int pad = this.k.S(20.0);
        this.field = new EditBox(
                this.font,
                PromptScreen.Kit.logical(this.cx + pad),
                PromptScreen.Kit.logical(this.cy + this.k.S(58.0)),
                PromptScreen.Kit.logical(this.cw - pad * 2),
                PromptScreen.Kit.logical(this.k.S(32.0)),
                Component.literal(Lang.tr("Найти блок")));
        this.field.setMaxLength(40);
        this.field.setBordered(false);
        this.field.setValue(was);
        this.addWidget(this.field);
        this.setInitialFocus(this.field);
        this.listTop = this.cy + this.k.S(58.0) + this.k.S(32.0) + this.k.S(12.0);
        this.listBottom = this.cy + this.ch - this.k.S(66.0);
    }

    private int cell() {
        return this.k.S(38.0);
    }

    /** Headings and icon cells; y is relative to the top of the list. */
    private List<Cell> layout(int[] height) {
        String q = this.field == null ? "" : this.field.getValue().trim().toLowerCase(Locale.ROOT);
        int pad = this.k.S(20.0);
        int x0 = this.cx + pad;
        int w = this.cw - pad * 2 - this.k.S(14.0);
        int c = this.cell();
        int gap = this.k.S(4.0);
        int cols = Math.max(1, (w + gap) / (c + gap));
        List<Cell> out = new ArrayList<>();
        List<Entry> picked = new ArrayList<>();
        List<Entry> found = new ArrayList<>();
        for (Entry e : all()) {
            if (q.isEmpty()) {
                if (this.set.on(e.id())) picked.add(e);
                found.add(e);
            } else if (e.name().toLowerCase(Locale.ROOT).contains(q) || e.id().contains(q.replace(' ', '_'))) {
                found.add(e);
            }
        }
        int y = 0;
        y = this.group(out, Lang.tr("Выбрано"), picked, x0, y, cols, c, gap);
        y = this.group(out, q.isEmpty() ? Lang.tr("Все блоки") : Lang.tr("Найдено"), found, x0, y, cols, c, gap);
        height[0] = y + this.k.S(6.0);
        return out;
    }

    private int group(List<Cell> out, String head, List<Entry> in, int x0, int y, int cols, int c, int gap) {
        if (in.isEmpty()) return y;
        if (y > 0) y += this.k.S(10.0);
        out.add(new Cell(head + "  " + in.size(), null, x0, y));
        y += this.k.S(28.0);
        for (int i = 0; i < in.size(); i++) {
            out.add(new Cell(null, in.get(i), x0 + (i % cols) * (c + gap), y + (i / cols) * (c + gap)));
        }
        return y + ((in.size() + cols - 1) / cols) * (c + gap);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        double mx = Px.px(ev.x());
        double my = Px.px(ev.y());
        if (!PromptScreen.Kit.in(mx, my, this.cx, this.cy, this.cw, this.ch)) {
            this.onClose();
            return true;
        }
        if (ev.button() == 0) {
            for (int i = this.hits.size() - 1; i >= 0; --i) {
                Hit h = this.hits.get(i);
                if (PromptScreen.Kit.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                    h.run().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        this.scroll -= (float) sy * (float) this.k.S(60.0);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 257 || event.key() == 335) {
            this.onClose();
            return true;
        }
        boolean r = super.keyPressed(event);
        this.scroll = 0.0F;
        return r;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        if (this.parent != null) this.parent.render(g, -1, -1, delta);
    }

    @Override
    public void render(GuiGraphics g, int mx0, int my0, float delta) {
        this.renderBackground(g, mx0, my0, delta);
        g.nextStratum();
        this.anim.frame();
        this.hits.clear();
        float open = this.anim.to("open", 1.0F, 15.0F);
        float e1 = Style.ease(open);
        int mx = (int) Px.px((double) mx0);
        int my = (int) Px.px((double) my0);
        int pad = this.k.S(20.0);
        Px.begin(g);
        float old = Px.fade;
        try {
            Px.fade = open;
            Px.rect(g, 0, 0, Px.width(), Px.height(), 0x99000000);
            g.pose().pushMatrix();
            float sc = 0.94F + 0.06F * e1;
            g.pose().translate((float) this.cx + this.cw / 2.0F, (float) this.cy + this.ch / 2.0F);
            g.pose().scale(sc, sc);
            g.pose().translate(-(float) this.cx - this.cw / 2.0F, -(float) this.cy - this.ch / 2.0F);
            this.k.card(g, this.cx, this.cy, this.cw, this.ch);
            Px.text(
                    g,
                    this.getTitle().getString(),
                    this.cx + pad,
                    this.cy + this.k.S(20.0),
                    Px.Weight.SEMIBOLD,
                    this.k.S(16.0),
                    PromptScreen.Kit.T().text());
            int cs = this.k.S(28.0);
            int clx = this.cx + this.cw - pad - cs;
            int cly = this.cy + this.k.S(14.0);
            this.k.close(g, clx, cly, mx, my, this.anim);
            this.hits.add(new Hit(clx, cly, cs, cs, () -> {
                UiSound.play("pop", 0.85F, 0.7F);
                this.onClose();
            }));
            this.k.field(
                    g,
                    this.field,
                    this.cx + pad,
                    this.cy + this.k.S(58.0),
                    this.cw - pad * 2,
                    Lang.tr("Найти блок"),
                    "search",
                    false,
                    this.anim,
                    "f");
            this.list(g, mx, my);
            this.footer(g, mx, my, pad);
            g.pose().popMatrix();
        } finally {
            Px.fade = old;
            Px.end(g);
        }
    }

    private void footer(GuiGraphics g, int mx, int my, int pad) {
        int by = this.cy + this.ch - this.k.S(20.0) - this.k.S(34.0);
        int bw = this.k.S(130.0);
        int n = this.set.get().size();
        String info;
        int col;
        if (this.hovered != null) {
            info = this.hovered.name() + "   " + this.hovered.id().replace("minecraft:", "");
            col = PromptScreen.Kit.T().text();
        } else {
            info = n == 0 ? Lang.tr("Ничего не выбрано") : Lang.tr("Выбрано") + ": " + n;
            col = n == 0 ? PromptScreen.Kit.dim() : PromptScreen.Kit.T().text();
        }
        int okX = this.cx + this.cw - pad - bw;
        Px.text(
                g,
                Px.ellipsize(info, Px.Weight.MEDIUM, this.k.S(12.0), okX - bw - this.k.S(30.0) - this.cx - pad),
                this.cx + pad,
                by + (this.k.S(34.0) - this.k.S(12.0)) / 2,
                Px.Weight.MEDIUM,
                this.k.S(12.0),
                col);
        this.k.button(
                g,
                Lang.tr("Готово"),
                okX,
                by,
                bw,
                true,
                PromptScreen.Kit.in(mx, my, okX, by, bw, this.k.S(34.0)),
                this.anim,
                "ok");
        this.hits.add(new Hit(okX, by, bw, this.k.S(34.0), () -> {
            UiSound.play("select");
            this.onClose();
        }));
        if (n > 0) {
            int clrX = okX - this.k.S(10.0) - bw;
            this.k.secondary(
                    g,
                    Lang.tr("Сбросить"),
                    clrX,
                    by,
                    bw,
                    PromptScreen.Kit.in(mx, my, clrX, by, bw, this.k.S(34.0)),
                    this.anim,
                    "clr");
            this.hits.add(new Hit(clrX, by, bw, this.k.S(34.0), () -> {
                this.set.clear();
                this.changed();
                UiSound.play("reset");
            }));
        }
    }

    private void changed() {
        Config.dirty(); // script modules save their settings on their own every couple of seconds
    }

    private void list(GuiGraphics g, int mx, int my) {
        int[] height = {0};
        List<Cell> cells = this.layout(height);
        int view = this.listBottom - this.listTop;
        float max = (float) Math.max(0, height[0] - view);
        this.scroll = Math.max(0.0F, Math.min(max, this.scroll));
        this.shown += (this.scroll - this.shown) * 0.3F;
        if (Math.abs(this.scroll - this.shown) < 0.5F) this.shown = this.scroll;
        this.hovered = null;
        if (cells.isEmpty()) {
            Px.textCenter(
                    g,
                    Lang.tr("Ничего не найдено"),
                    this.cx + this.cw / 2,
                    this.listTop + this.k.S(40.0),
                    Px.Weight.MEDIUM,
                    this.k.S(12.0),
                    PromptScreen.Kit.dim());
            return;
        }
        int c = this.cell();
        int acc = Style.acc();
        boolean inList = my >= this.listTop && my < this.listBottom;
        g.enableScissor(this.cx, this.listTop, this.cx + this.cw, this.listBottom);
        for (Cell cell : cells) {
            int y = Math.round(this.listTop + cell.y() - this.shown);
            if (y + c < this.listTop || y > this.listBottom) continue;
            if (cell.head() != null) {
                Px.text(
                        g,
                        cell.head(),
                        cell.x(),
                        y + this.k.S(8.0),
                        Px.Weight.SEMIBOLD,
                        this.k.S(13.0),
                        PromptScreen.Kit.T().text());
                continue;
            }
            Entry e = cell.e();
            boolean on = this.set.on(e.id());
            boolean hv = inList && PromptScreen.Kit.in(mx, my, cell.x(), y, c, c);
            if (hv) this.hovered = e;
            int bg = on ? Px.a(acc, 70) : (hv ? PromptScreen.Kit.inset(true) : PromptScreen.Kit.inset(false));
            Px.round(g, cell.x(), y, c, c, this.k.S(7.0), bg);
            if (on) Px.outline(g, cell.x(), y, c, c, this.k.S(7.0), Px.a(acc, 220));
            int is = this.k.S(hv ? 24.0 : 22.0);
            HudElements.item(g, e.stack(), cell.x() + (c - is) / 2, y + (c - is) / 2, is);
            g.nextStratum();
            int top = Math.max(y, this.listTop);
            int bottom = Math.min(y + c, this.listBottom);
            if (bottom > top) {
                this.hits.add(new Hit(cell.x(), top, c, bottom - top, () -> {
                    this.set.toggle(e.id());
                    this.changed();
                    UiSound.play(on ? "toggle_off" : "toggle_on");
                }));
            }
        }
        g.disableScissor();
    }

    private record Entry(String id, String name, ItemStack stack) {}

    private record Cell(String head, Entry e, int x, int y) {}

    private record Hit(int x, int y, int w, int h, Runnable run) {}
}
