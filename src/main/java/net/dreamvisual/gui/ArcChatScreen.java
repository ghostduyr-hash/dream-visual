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

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.dreamvisual.core.ArcChat;
import net.dreamvisual.core.Social;
import net.dreamvisual.core.UiSound;
import net.dreamvisual.render.Anim;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The friends chat: groups and friends on the left, the conversation and the line to write on the right. */
public final class ArcChatScreen extends Screen {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static String lastConv;

    /** Opens on this conversation next time (the self-test's picture). */
    public static void preselect(String c) {
        lastConv = c;
    }

    private final Screen parent;
    private final Anim anim = new Anim();
    private final List<Hit> hits = new ArrayList<>();
    private PromptScreen.Kit k = new PromptScreen.Kit();
    private EditBox input;
    private EditBox groupName;
    private int cx, cy, cw, ch, side;
    private String conv = lastConv;
    private boolean making; // choosing friends for a new group
    private final Set<String> picked = new HashSet<>();
    private float scroll; // from the bottom of the conversation
    private String loaded;

    public ArcChatScreen(Screen parent) {
        super(Component.literal("Чат друзей"));
        this.parent = parent;
        this.anim.set("open", 0.0F);
        ArcChat.open();
    }

    @Override
    protected void init() {
        String text = this.input != null ? this.input.getValue() : "";
        String name = this.groupName != null ? this.groupName.getValue() : "";
        this.clearWidgets();
        this.k = new PromptScreen.Kit();
        this.cw = Math.min(this.k.S(820.0), Px.width() - this.k.S(40.0));
        this.ch = Math.min(this.k.S(580.0), Px.height() - this.k.S(40.0));
        this.cx = (Px.width() - this.cw) / 2;
        this.cy = (Px.height() - this.ch) / 2;
        this.side = this.k.S(250.0);
        int pad = this.k.S(20.0);
        int rx = this.cx + this.side + this.k.S(16.0);
        int rw = this.cw - this.side - this.k.S(16.0) - pad;
        this.input = new EditBox(
                this.font,
                PromptScreen.Kit.logical(rx),
                PromptScreen.Kit.logical(this.cy + this.ch - pad - this.k.S(34.0)),
                PromptScreen.Kit.logical(rw - this.k.S(40.0)),
                PromptScreen.Kit.logical(this.k.S(32.0)),
                Component.literal("Сообщение"));
        this.input.setMaxLength(300);
        this.input.setBordered(false);
        this.input.setValue(text);
        this.addWidget(this.input);
        this.groupName = new EditBox(
                this.font,
                PromptScreen.Kit.logical(rx),
                PromptScreen.Kit.logical(this.cy + this.k.S(70.0)),
                PromptScreen.Kit.logical(rw),
                PromptScreen.Kit.logical(this.k.S(32.0)),
                Component.literal("Название группы"));
        this.groupName.setMaxLength(32);
        this.groupName.setBordered(false);
        this.groupName.setValue(name);
        this.addWidget(this.groupName);
        this.setInitialFocus(this.making ? this.groupName : this.input);
    }

    private String title(String c) {
        if (c == null) return "";
        if (c.startsWith("g:")) {
            ArcChat.Group g = ArcChat.group(c.substring(2));
            return g == null ? "" : g.name();
        }
        Social.Friend f = Social.friend(c.substring(2));
        return f == null ? c.substring(2) : f.name();
    }

    private void choose(String c) {
        this.conv = lastConv = c;
        this.making = false;
        this.scroll = 0;
        this.loaded = null;
        ArcChat.read(c);
        this.setFocused(this.input);
        UiSound.play("click");
    }

    private void sendLine() {
        if (this.conv == null || !ArcChat.premium()) return;
        if (ArcChat.send(this.conv, this.input.getValue())) {
            this.input.setValue("");
            this.scroll = 0;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 256) {
            this.onClose();
            return true;
        }
        if (event.key() == 257 || event.key() == 335) {
            if (this.making) this.create();
            else this.sendLine();
            return true;
        }
        return super.keyPressed(event);
    }

    private void create() {
        if (this.picked.isEmpty()) return;
        String name = this.groupName.getValue().strip();
        ArcChat.newGroup(name.isEmpty() ? "Группа" : name, new ArrayList<>(this.picked));
        this.picked.clear();
        this.groupName.setValue("");
        this.making = false;
        UiSound.play("select");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        double mx = Px.px(ev.x());
        double my = Px.px(ev.y());
        if (!PromptScreen.Kit.in(mx, my, this.cx, this.cy, this.cw, this.ch)) {
            this.onClose();
            return true;
        }
        if (ev.button() == 0)
            for (int i = this.hits.size() - 1; i >= 0; --i) {
                Hit h = this.hits.get(i);
                if (PromptScreen.Kit.in(mx, my, h.x(), h.y(), h.w(), h.h())) {
                    h.run().run();
                    return true;
                }
            }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        this.scroll = Math.max(0.0F, this.scroll + (float) sy * this.k.S(40.0));
        return true;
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
        int mx = (int) Px.px(mx0);
        int my = (int) Px.px(my0);
        int pad = this.k.S(20.0);
        Px.begin(g);
        float old = Px.fade;
        try {
            Px.fade = open;
            Px.rect(g, 0, 0, Px.width(), Px.height(), 0x99000000);
            this.k.card(g, this.cx, this.cy, this.cw, this.ch);
            Px.text(
                    g,
                    "Чат друзей",
                    this.cx + pad,
                    this.cy + this.k.S(20.0),
                    Px.Weight.SEMIBOLD,
                    this.k.S(16.0),
                    PromptScreen.Kit.T().text());
            this.premiumPill(
                    g,
                    this.cx + pad + Px.textWidth("Чат друзей", Px.Weight.SEMIBOLD, this.k.S(16.0)) + this.k.S(10.0),
                    this.cy + this.k.S(19.0));
            int cs = this.k.S(28.0);
            int clx = this.cx + this.cw - pad - cs;
            int cly = this.cy + this.k.S(14.0);
            this.k.close(g, clx, cly, mx, my, this.anim);
            this.hits.add(new Hit(clx, cly, cs, cs, this::onClose));
            if (!net.dreamvisual.core.Sync.signedIn() && !ArcChat.known()) {
                this.centre(
                        g, "Войди в Dream Visual", "Чат работает через аккаунт Dream Visual: меню → Друзья → Войти");
            } else if (!ArcChat.known()) {
                this.centre(g, "Подключаемся к Dream Visual…", "Чат появится через пару секунд");
            } else if (!ArcChat.premium()) {
                this.locked(g);
            } else {
                this.left(g, mx, my, pad);
                if (this.making) this.maker(g, mx, my, pad);
                else this.conversation(g, mx, my, pad);
            }
            String note = ArcChat.note();
            if (!note.isEmpty())
                Px.textCenter(
                        g,
                        note,
                        this.cx + this.cw / 2,
                        this.cy + this.ch - this.k.S(14.0),
                        Px.Weight.MEDIUM,
                        this.k.S(11.0),
                        0xFFFF8A80);
        } finally {
            Px.fade = old;
            Px.end(g);
        }
    }

    /** Without Premium: what the chat is, with the gold mark. */
    private void locked(GuiGraphics g) {
        int mid = this.cy + this.ch / 2, cxm = this.cx + this.cw / 2;
        int fs = this.k.S(9.0), h = this.k.S(18.0);
        int w = Px.textWidth("PREMIUM", Px.Weight.SEMIBOLD, fs) + this.k.S(16.0);
        this.premiumPill(g, cxm - w / 2, mid - this.k.S(62.0));
        Px.textCenter(
                g,
                "Чат друзей",
                cxm,
                mid - this.k.S(30.0),
                Px.Weight.SEMIBOLD,
                this.k.S(18.0),
                PromptScreen.Kit.T().text());
        String[] lines = {
            "Личные сообщения и группы до 10 друзей",
            "Идут через Dream Visual — мут на игровом сервере им не мешает",
            "Ответ прямо из игрового чата: @@ текст"
        };
        for (int i = 0; i < lines.length; i++)
            Px.textCenter(
                    g,
                    lines[i],
                    cxm,
                    mid + this.k.S(4.0) + i * this.k.S(20.0),
                    Px.Weight.MEDIUM,
                    this.k.S(12.0),
                    PromptScreen.Kit.dim());
        Px.textCenter(
                g,
                "Доступно с Premium-аккаунтом Dream Visual",
                cxm,
                mid + this.k.S(76.0),
                Px.Weight.SEMIBOLD,
                this.k.S(12.0),
                0xFFFFD9A0);
    }

    private void centre(GuiGraphics g, String title, String sub) {
        int mid = this.cy + this.ch / 2;
        Px.textCenter(
                g,
                title,
                this.cx + this.cw / 2,
                mid - this.k.S(14.0),
                Px.Weight.SEMIBOLD,
                this.k.S(15.0),
                PromptScreen.Kit.T().text());
        Px.textCenter(
                g,
                sub,
                this.cx + this.cw / 2,
                mid + this.k.S(10.0),
                Px.Weight.MEDIUM,
                this.k.S(12.0),
                PromptScreen.Kit.dim());
    }

    private static final int[] AVATARS = {0xFF7C5CFF, 0xFF3E8BFF, 0xFF22B8A6, 0xFFE0749B, 0xFFE39B4A, 0xFF5BB45B};
    private static final int GOLD = 0xFFD9A0;

    /** A round avatar: the first letter on a colour that is always the same for that name. */
    private void avatar(GuiGraphics g, int x, int y, int s, String name, boolean group, boolean online) {
        int c = AVATARS[Math.floorMod(name.hashCode(), AVATARS.length)];
        Px.round(g, x, y, s, s, s / 2, c);
        String letter =
                group ? "#" : name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        int fs = Math.max(8, s * 46 / 100);
        Px.textCenter(g, letter, x + s / 2, y + (s - fs) / 2, Px.Weight.SEMIBOLD, fs, 0xFFFFFFFF);
        if (online) {
            int d = Math.max(6, s * 30 / 100);
            Px.round(g, x + s - d, y + s - d, d, d, d / 2, 0xFF15151B);
            Px.round(g, x + s - d + 2, y + s - d + 2, d - 4, d - 4, (d - 4) / 2, 0xFF34C759);
        }
    }

    /** The gold PREMIUM pill beside the window's title. */
    private void premiumPill(GuiGraphics g, int x, int y) {
        int fs = this.k.S(9.0), h = this.k.S(18.0);
        int w = Px.textWidth("PREMIUM", Px.Weight.SEMIBOLD, fs) + this.k.S(16.0);
        Px.round(g, x, y, w, h, h / 2, Px.a(GOLD, 46));
        Px.outline(g, x, y, w, h, h / 2, Px.a(GOLD, 190));
        Px.text(g, "PREMIUM", x + this.k.S(8.0), y + (h - fs) / 2, Px.Weight.SEMIBOLD, fs, 0xFFFFD9A0);
    }

    /** The groups and the friends: a panel of rows with an avatar, the last message and what is unread. */
    private void left(GuiGraphics g, int mx, int my, int pad) {
        int x = this.cx + this.k.S(12.0);
        int w = this.side - this.k.S(12.0);
        int top = this.cy + this.k.S(54.0);
        int bottom = this.cy + this.ch - this.k.S(12.0);
        Px.round(g, x, top, w, bottom - top, this.k.S(14.0), PromptScreen.Kit.inset(false));
        int ix = x + this.k.S(8.0), iw = w - this.k.S(16.0);
        int y = top + this.k.S(8.0);
        int bh = this.k.S(32.0);
        boolean nh = PromptScreen.Kit.in(mx, my, ix, y, iw, bh);
        Px.round(g, ix, y, iw, bh, this.k.S(10.0), Px.a(Style.acc(), nh ? 70 : 40));
        Px.outline(g, ix, y, iw, bh, this.k.S(10.0), Px.a(Style.acc(), 150));
        Px.textCenter(
                g,
                "+  Новая группа",
                ix + iw / 2,
                y + (bh - this.k.S(12.0)) / 2,
                Px.Weight.SEMIBOLD,
                this.k.S(12.0),
                PromptScreen.Kit.T().text());
        this.hits.add(new Hit(ix, y, iw, bh, () -> {
            this.making = true;
            this.picked.clear();
            this.setFocused(this.groupName);
            UiSound.play("click");
        }));
        y += bh + this.k.S(10.0);
        int rh = this.k.S(46.0);
        if (!ArcChat.groups().isEmpty()) {
            Px.text(g, "ГРУППЫ", ix + this.k.S(4.0), y, Px.Weight.SEMIBOLD, this.k.S(9.0), PromptScreen.Kit.dim());
            y += this.k.S(16.0);
        }
        for (ArcChat.Group gr : ArcChat.groups()) {
            if (y + rh > bottom - this.k.S(6.0)) break;
            this.row(
                    g,
                    mx,
                    my,
                    ix,
                    y,
                    iw,
                    rh,
                    "g:" + gr.id(),
                    gr.name(),
                    gr.members().size() + " участн.",
                    true,
                    false);
            y += rh + this.k.S(2.0);
        }
        if (!Social.friends().isEmpty() && y + this.k.S(20.0) < bottom) {
            y += this.k.S(6.0);
            Px.text(g, "ДРУЗЬЯ", ix + this.k.S(4.0), y, Px.Weight.SEMIBOLD, this.k.S(9.0), PromptScreen.Kit.dim());
            y += this.k.S(16.0);
        }
        for (Social.Friend f : Social.friends()) {
            if (y + rh > bottom - this.k.S(6.0)) break;
            this.row(
                    g,
                    mx,
                    my,
                    ix,
                    y,
                    iw,
                    rh,
                    "d:" + f.account(),
                    f.name(),
                    f.online() ? "в сети" : "не в сети",
                    false,
                    f.online());
            y += rh + this.k.S(2.0);
        }
        if (ArcChat.groups().isEmpty() && Social.friends().isEmpty())
            Px.textCenter(
                    g,
                    "Добавь друзей в меню «Друзья»",
                    x + w / 2,
                    y + this.k.S(30.0),
                    Px.Weight.MEDIUM,
                    this.k.S(11.0),
                    PromptScreen.Kit.dim());
    }

    private void row(
            GuiGraphics g,
            int mx,
            int my,
            int x,
            int y,
            int w,
            int h,
            String c,
            String name,
            String sub,
            boolean group,
            boolean online) {
        boolean on = c.equals(this.conv) && !this.making;
        boolean hv = PromptScreen.Kit.in(mx, my, x, y, w, h);
        float hk = this.anim.to("row:" + c, on ? 1.0F : hv ? 0.5F : 0.0F, 18.0F);
        if (hk > 0.01F) Px.round(g, x, y, w, h, this.k.S(10.0), Px.a(Style.acc(), (int) (80 * hk)));
        int as = this.k.S(30.0);
        this.avatar(g, x + this.k.S(8.0), y + (h - as) / 2, as, name, group, online);
        int tx = x + this.k.S(46.0);
        int n = ArcChat.unread(c);
        int room = w - this.k.S(54.0) - (n > 0 ? this.k.S(28.0) : 0);
        Px.text(
                g,
                Px.ellipsize(name, Px.Weight.SEMIBOLD, this.k.S(12.5), room),
                tx,
                y + this.k.S(9.0),
                Px.Weight.SEMIBOLD,
                this.k.S(12.5),
                PromptScreen.Kit.T().text());
        List<ArcChat.Message> hist = ArcChat.history(c);
        String preview = sub;
        if (!hist.isEmpty()) {
            ArcChat.Message last = hist.get(hist.size() - 1);
            preview = (last.account().equals(ArcChat.me()) ? "Ты: " : group ? last.name() + ": " : "") + last.text();
        }
        Px.text(
                g,
                Px.ellipsize(preview, Px.Weight.MEDIUM, this.k.S(10.5), room),
                tx,
                y + this.k.S(26.0),
                Px.Weight.MEDIUM,
                this.k.S(10.5),
                n > 0 ? PromptScreen.Kit.T().text() : PromptScreen.Kit.dim());
        if (n > 0) {
            String s = n > 99 ? "99+" : String.valueOf(n);
            int bh = this.k.S(18.0);
            int bw = Math.max(bh, Px.textWidth(s, Px.Weight.SEMIBOLD, this.k.S(10.0)) + this.k.S(10.0));
            int bx = x + w - bw - this.k.S(8.0);
            Px.round(g, bx, y + (h - bh) / 2, bw, bh, bh / 2, Style.acc());
            Px.textCenter(g, s, bx + bw / 2, y + (h - this.k.S(10.0)) / 2, Px.Weight.SEMIBOLD, this.k.S(10.0), -1);
        }
        this.hits.add(new Hit(x, y, w, h, () -> this.choose(c)));
    }

    private record Bubble(ArcChat.Message m, boolean mine, boolean head, List<String> lines, int w, int h) {}

    /** The open conversation as bubbles, newest at the bottom, and the line to write on. */
    private void conversation(GuiGraphics g, int mx, int my, int pad) {
        int x = this.cx + this.side + this.k.S(16.0);
        int w = this.cw - this.side - this.k.S(16.0) - pad;
        int top = this.cy + this.k.S(54.0);
        if (this.conv == null || this.title(this.conv).isEmpty() && this.conv.startsWith("g:")) {
            int mid = this.cy + this.ch / 2;
            this.avatar(
                    g, x + w / 2 - this.k.S(24.0), mid - this.k.S(56.0), this.k.S(48.0), "Dream Visual", false, false);
            Px.textCenter(
                    g,
                    "Выбери друга или группу",
                    x + w / 2,
                    mid + this.k.S(4.0),
                    Px.Weight.SEMIBOLD,
                    this.k.S(14.0),
                    PromptScreen.Kit.T().text());
            Px.textCenter(
                    g,
                    "Сообщения идут через Dream Visual — мут на сервере им не мешает",
                    x + w / 2,
                    mid + this.k.S(26.0),
                    Px.Weight.MEDIUM,
                    this.k.S(11.5),
                    PromptScreen.Kit.dim());
            return;
        }
        if (!this.conv.equals(this.loaded)) {
            this.loaded = this.conv;
            ArcChat.load(this.conv);
        }
        ArcChat.read(this.conv);
        boolean group = this.conv.startsWith("g:");
        String name = this.title(this.conv);
        // the header: who this is, and what can be done with it
        int as = this.k.S(34.0);
        Social.Friend friend = group ? null : Social.friend(this.conv.substring(2));
        this.avatar(g, x, top, as, name, group, friend != null && friend.online());
        Px.text(
                g,
                Px.ellipsize(name, Px.Weight.SEMIBOLD, this.k.S(14.0), w - this.k.S(160.0)),
                x + as + this.k.S(10.0),
                top + this.k.S(2.0),
                Px.Weight.SEMIBOLD,
                this.k.S(14.0),
                PromptScreen.Kit.T().text());
        String sub;
        if (group) {
            ArcChat.Group gr = ArcChat.group(this.conv.substring(2));
            StringBuilder names = new StringBuilder();
            if (gr != null)
                for (ArcChat.Member mb : gr.members())
                    names.append(names.length() > 0 ? ", " : "").append(mb.name());
            sub = names.toString();
        } else sub = friend == null ? "" : friend.status();
        Px.text(
                g,
                Px.ellipsize(sub, Px.Weight.MEDIUM, this.k.S(11.0), w - this.k.S(160.0)),
                x + as + this.k.S(10.0),
                top + this.k.S(20.0),
                Px.Weight.MEDIUM,
                this.k.S(11.0),
                PromptScreen.Kit.dim());
        if (group) {
            String id = this.conv.substring(2);
            int bw = this.k.S(84.0), bh = this.k.S(28.0), bx = x + w - bw, by = top + this.k.S(3.0);
            this.k.secondary(g, "Выйти", bx, by, bw, PromptScreen.Kit.in(mx, my, bx, by, bw, bh), this.anim, "leave");
            this.hits.add(new Hit(bx, by, bw, bh, () -> {
                ArcChat.leave(id);
                this.conv = lastConv = null;
                UiSound.play("pop");
            }));
        }
        int line = top + as + this.k.S(10.0);
        Px.round(g, x, line, w, 1, 0, Px.a(0xFFFFFF, 20));
        // the bubbles
        int inputH = this.k.S(36.0);
        int listTop = line + this.k.S(8.0);
        int listBottom = this.cy + this.ch - pad - inputH - this.k.S(12.0);
        int fs = this.k.S(12.0), lh = this.k.S(16.0), bp = this.k.S(10.0), gap = this.k.S(6.0);
        int small = this.k.S(22.0);
        int maxText = Math.round(w * 0.62F);
        List<Bubble> bubbles = new ArrayList<>();
        String prev = null;
        int total = 0;
        for (ArcChat.Message m : ArcChat.history(this.conv)) {
            boolean mine = m.account().equals(ArcChat.me());
            boolean head = !mine && !m.account().equals(prev); // the first of a run from someone: their name and face
            prev = m.account();
            List<String> lines = wrap(m.text(), fs, maxText);
            int tw = Px.textWidth(TIME.format(Instant.ofEpochMilli(m.at())), Px.Weight.MEDIUM, this.k.S(9.0))
                    + this.k.S(8.0);
            int bw = tw;
            for (String l : lines) bw = Math.max(bw, Px.textWidth(l, Px.Weight.MEDIUM, fs));
            int bh = lines.size() * lh + bp * 2 - this.k.S(4.0) + this.k.S(12.0) + (head && group ? this.k.S(15.0) : 0);
            Bubble b = new Bubble(m, mine, head, lines, bw + bp * 2, bh);
            bubbles.add(b);
            total += bh + (head ? gap + this.k.S(4.0) : this.k.S(3.0));
        }
        total += this.k.S(6.0); // air under the newest message
        int view = listBottom - listTop;
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, total - view)));
        if (bubbles.isEmpty())
            Px.textCenter(
                    g,
                    "Здесь пока пусто — напиши первым",
                    x + w / 2,
                    (listTop + listBottom) / 2,
                    Px.Weight.MEDIUM,
                    this.k.S(12.0),
                    PromptScreen.Kit.dim());
        g.enableScissor(x, listTop, x + w, listBottom);
        int y = listBottom - total + (int) this.scroll;
        int acc = Style.acc();
        for (Bubble b : bubbles) {
            y += b.head() ? gap + this.k.S(4.0) : this.k.S(3.0);
            if (y + b.h() >= listTop && y <= listBottom) {
                int bx = b.mine() ? x + w - b.w() : x + small + this.k.S(8.0);
                if (b.head()) this.avatar(g, x, y, small, b.m().name(), false, false);
                int r = this.k.S(12.0);
                Px.round(g, bx, y, b.w(), b.h(), r, b.mine() ? Px.a(acc, 225) : PromptScreen.Kit.inset(true));
                int ty = y + bp - this.k.S(2.0);
                if (b.head() && group) {
                    Px.text(
                            g,
                            b.m().name(),
                            bx + bp,
                            ty,
                            Px.Weight.SEMIBOLD,
                            this.k.S(10.5),
                            AVATARS[Math.floorMod(b.m().name().hashCode(), AVATARS.length)]);
                    ty += this.k.S(15.0);
                }
                int textC = b.mine() ? 0xFFFFFFFF : PromptScreen.Kit.T().text();
                for (String l : b.lines()) {
                    Px.text(g, l, bx + bp, ty, Px.Weight.MEDIUM, fs, textC);
                    ty += lh;
                }
                Px.textRight(
                        g,
                        TIME.format(Instant.ofEpochMilli(b.m().at())),
                        bx + b.w() - bp,
                        ty,
                        Px.Weight.MEDIUM,
                        this.k.S(9.0),
                        b.mine() ? 0xB3FFFFFF : PromptScreen.Kit.dim());
            }
            y += b.h();
        }
        g.disableScissor();
        // the line to write on, and the round button that sends it
        int iy = this.cy + this.ch - pad - inputH;
        int sb = this.k.S(32.0);
        this.k.field(
                g,
                this.input,
                x,
                iy + (inputH - this.k.S(32.0)) / 2,
                w - sb - this.k.S(8.0),
                "Сообщение — Enter отправит",
                "chat",
                false,
                this.anim,
                "msg");
        int sx = x + w - sb, sy = iy + (inputH - sb) / 2;
        boolean can = !this.input.getValue().isBlank();
        boolean sh = PromptScreen.Kit.in(mx, my, sx, sy, sb, sb);
        Px.round(
                g,
                sx,
                sy,
                sb,
                sb,
                sb / 2,
                can ? Px.mix(acc, 0xFFFFFFFF, sh ? 0.15F : 0.0F) : PromptScreen.Kit.inset(false));
        Style.glyph(
                g,
                "chevron-right",
                sx + (sb - this.k.S(14.0)) / 2,
                sy + (sb - this.k.S(14.0)) / 2,
                this.k.S(14.0),
                can ? 0xFFFFFFFF : PromptScreen.Kit.dim());
        this.hits.add(new Hit(sx, sy, sb, sb, this::sendLine));
    }

    /** A new group: its name and the friends in it (only those with Premium can be in it). */
    private void maker(GuiGraphics g, int mx, int my, int pad) {
        int x = this.cx + this.side + pad;
        int w = this.cw - this.side - pad * 2;
        Px.text(
                g,
                "Новая группа",
                x,
                this.cy + this.k.S(46.0),
                Px.Weight.SEMIBOLD,
                this.k.S(14.0),
                PromptScreen.Kit.T().text());
        this.k.field(
                g, this.groupName, x, this.cy + this.k.S(70.0), w, "Название группы", "users", false, this.anim, "gn");
        int y = this.cy + this.k.S(116.0);
        Px.text(
                g,
                "Кого позвать (до 9 друзей с Premium):",
                x,
                y,
                Px.Weight.MEDIUM,
                this.k.S(11.5),
                PromptScreen.Kit.dim());
        y += this.k.S(22.0);
        int rh = this.k.S(28.0);
        int bottom = this.cy + this.ch - this.k.S(80.0);
        for (Social.Friend f : Social.friends()) {
            if (y + rh > bottom) break;
            boolean on = this.picked.contains(f.account());
            boolean hv = PromptScreen.Kit.in(mx, my, x, y, w, rh);
            if (hv) Px.round(g, x, y, w, rh, this.k.S(7.0), PromptScreen.Kit.inset(true));
            int box = this.k.S(16.0);
            Px.round(
                    g,
                    x + this.k.S(8.0),
                    y + (rh - box) / 2,
                    box,
                    box,
                    this.k.S(5.0),
                    on ? Style.acc() : PromptScreen.Kit.inset(false));
            Px.text(
                    g,
                    f.name(),
                    x + this.k.S(32.0),
                    y + (rh - this.k.S(12.0)) / 2,
                    Px.Weight.MEDIUM,
                    this.k.S(12.0),
                    PromptScreen.Kit.T().text());
            this.hits.add(new Hit(x, y, w, rh, () -> {
                if (!this.picked.remove(f.account()) && this.picked.size() < 9) this.picked.add(f.account());
                UiSound.play("click");
            }));
            y += rh + this.k.S(3.0);
        }
        int bw = this.k.S(150.0), by = this.cy + this.ch - pad - this.k.S(34.0);
        this.k.button(
                g,
                "Создать (" + this.picked.size() + ")",
                x + w - bw,
                by,
                bw,
                !this.picked.isEmpty(),
                PromptScreen.Kit.in(mx, my, x + w - bw, by, bw, this.k.S(34.0)),
                this.anim,
                "mk");
        this.hits.add(new Hit(x + w - bw, by, bw, this.k.S(34.0), this::create));
        int cw2 = this.k.S(110.0);
        this.k.secondary(
                g,
                "Отмена",
                x + w - bw - this.k.S(10.0) - cw2,
                by,
                cw2,
                PromptScreen.Kit.in(mx, my, x + w - bw - this.k.S(10.0) - cw2, by, cw2, this.k.S(34.0)),
                this.anim,
                "cn");
        this.hits.add(new Hit(x + w - bw - this.k.S(10.0) - cw2, by, cw2, this.k.S(34.0), () -> this.making = false));
    }

    private static List<String> wrap(String text, int fs, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (Px.textWidth(next, Px.Weight.MEDIUM, fs) <= max) {
                line.setLength(0);
                line.append(next);
                continue;
            }
            if (line.length() > 0) out.add(line.toString());
            line.setLength(0);
            String w = word;
            while (Px.textWidth(w, Px.Weight.MEDIUM, fs) > max && w.length() > 1) { // a very long word: cut it
                int n = w.length() - 1;
                while (n > 1 && Px.textWidth(w.substring(0, n), Px.Weight.MEDIUM, fs) > max) n--;
                out.add(w.substring(0, n));
                w = w.substring(n);
            }
            line.append(w);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private record Hit(int x, int y, int w, int h, Runnable run) {}
}
