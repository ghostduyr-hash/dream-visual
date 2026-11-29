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
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Multiplayer: your servers as live cards (who is on, how fast), one bar of actions under them. */
public final class DreamServers extends DreamScreen {
    private static final ExecutorService PINGS = Executors.newFixedThreadPool(5, r -> {
        Thread t = new Thread(r, "Dream Visual server ping");
        t.setDaemon(true);
        return t;
    });

    private ServerList servers;
    private final ServerStatusPinger pinger = new ServerStatusPinger();
    private final Map<String, FaviconTexture> icons = new HashMap<>();
    private final Map<String, byte[]> iconBytes = new HashMap<>();
    private int selected = -1;
    private float scroll, scrollTo;
    private boolean confirmDelete;
    private long lastClick;

    public DreamServers(Screen parent) {
        super("Сетевая игра", parent);
    }

    @Override
    protected void init() {
        super.init();
        if (this.servers == null) {
            this.servers = new ServerList(this.minecraft);
            this.servers.load();
            this.pingAll();
            if (this.servers.size() > 0) this.selected = 0;
        }
    }

    private void pingAll() {
        for (int i = 0; i < this.servers.size(); i++) this.ping(this.servers.get(i));
    }

    private void ping(ServerData d) {
        d.setState(ServerData.State.PINGING);
        d.motd = Component.empty();
        d.ping = -1L;
        PINGS.submit(() -> {
            try {
                this.pinger.pingServer(
                        d,
                        () -> this.minecraft.execute(() -> this.servers.save()),
                        () -> {},
                        EventLoopGroupHolder.remote(this.minecraft.options.useNativeTransport()));
            } catch (UnknownHostException e) {
                d.setState(ServerData.State.UNREACHABLE);
                d.motd = Component.literal(tr("Адрес не найден"));
            } catch (Exception e) {
                d.setState(ServerData.State.UNREACHABLE);
                d.motd = Component.literal(tr("Не удалось связаться"));
            }
        });
    }

    @Override
    public void tick() {
        this.pinger.tick();
    }

    @Override
    public void removed() {
        this.pinger.removeAll();
        for (FaviconTexture t : this.icons.values()) t.close();
        this.icons.clear();
        this.iconBytes.clear();
    }

    private ServerData current() {
        return this.servers != null && this.selected >= 0 && this.selected < this.servers.size()
                ? this.servers.get(this.selected)
                : null;
    }

    private void join(ServerData d) {
        if (d == null) return;
        ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString(d.ip), d, false, null);
    }

    private void add() {
        ServerData fresh = new ServerData(tr("Сервер Minecraft"), "", ServerData.Type.OTHER);
        this.minecraft.setScreen(new ManageServerScreen(
                this,
                Component.translatable("manageServer.add.title"),
                ok -> {
                    if (ok) {
                        this.servers.add(fresh, false);
                        this.servers.save();
                        this.selected = this.servers.size() - 1;
                        this.ping(fresh);
                    }
                    this.minecraft.setScreen(this);
                },
                fresh));
    }

    private void edit() {
        ServerData d = this.current();
        if (d == null) return;
        ServerData copy = new ServerData(d.name, d.ip, ServerData.Type.OTHER);
        copy.copyFrom(d);
        this.minecraft.setScreen(new ManageServerScreen(
                this,
                Component.translatable("manageServer.edit.title"),
                ok -> {
                    if (ok) {
                        d.name = copy.name;
                        d.ip = copy.ip;
                        d.copyFrom(copy);
                        this.servers.save();
                        this.ping(d);
                    }
                    this.minecraft.setScreen(this);
                },
                copy));
    }

    private void delete() {
        ServerData d = this.current();
        if (d == null) return;
        if (!this.confirmDelete) {
            this.confirmDelete = true;
            return;
        }
        this.confirmDelete = false;
        this.servers.remove(d);
        this.servers.save();
        FaviconTexture t = this.icons.remove(d.ip);
        if (t != null) t.close();
        this.selected = Math.min(this.selected, this.servers.size() - 1);
    }

    private void direct() {
        ServerData d = new ServerData(tr("Сервер Minecraft"), "", ServerData.Type.OTHER);
        this.minecraft.setScreen(new DirectJoinServerScreen(
                this,
                ok -> {
                    if (ok) this.join(d);
                    else this.minecraft.setScreen(this);
                },
                d));
    }

    private net.minecraft.resources.Identifier icon(ServerData d) {
        byte[] bytes = d.getIconBytes();
        FaviconTexture t = this.icons.get(d.ip);
        if (t == null) {
            t = FaviconTexture.forServer(this.minecraft.getTextureManager(), d.ip);
            this.icons.put(d.ip, t);
            this.iconBytes.put(d.ip, null);
            t.clear();
        }
        byte[] had = this.iconBytes.get(d.ip);
        if (bytes != null && !Arrays.equals(bytes, had)) {
            try {
                t.upload(NativeImage.read(bytes));
            } catch (Exception e) {
                t.clear();
            }
            this.iconBytes.put(d.ip, bytes);
        }
        return t.textureLocation();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        this.scrollTo -= (float) sy * DreamUi.u(110);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int n = this.servers == null ? 0 : this.servers.size();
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
            this.join(this.current());
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_F5) {
            this.pingAll();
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
        DreamUi.heading(g, side, top, tr("Сетевая игра"), tr("Серверы"));
        int listW = w - side * 2;

        // refresh, top right
        int rw = DreamUi.u(170), rh = DreamUi.u(46), rx = side + listW - rw, ry = top + DreamUi.u(30);
        DreamUi.secondary(g, rx, ry, rw, rh, tr("Обновить"), "rotate-ccw", this.hover("refresh"), true, false);
        this.hit("refresh", rx, ry, rw, rh, this::pingAll);

        // the account you join with, left of refresh: opens the account switcher
        String nick = this.minecraft.getUser().getName();
        int accW = Math.min(DreamUi.u(320), Px.textWidth(nick, Px.Weight.MEDIUM, DreamUi.u(16)) + DreamUi.u(90));
        int accX = rx - DreamUi.u(14) - accW;
        DreamUi.secondary(g, accX, ry, accW, rh, nick, "user-round", this.hover("account"), true, false);
        this.hit(
                "account",
                accX,
                ry,
                accW,
                rh,
                () -> this.minecraft.setScreen(new net.dreamvisual.gui.AccountManagerScreen(this)));

        int listTop = top + DreamUi.u(110);
        int barH = DreamUi.u(96);
        int listBottom = h - barH - DreamUi.u(40);
        int rowH = DreamUi.u(104), gap = DreamUi.u(12);
        int n = this.servers.size();
        if (n == 0) {
            int cy = (listTop + listBottom) / 2 - DreamUi.u(60);
            Px.icon(g, "a.server-s", w / 2 - DreamUi.u(20), cy, DreamUi.u(40), DreamUi.FAINT);
            Px.textCenter(
                    g,
                    tr("Серверов пока нет"),
                    w / 2,
                    cy + DreamUi.u(60),
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(26),
                    DreamUi.TEXT);
            Px.textCenter(
                    g,
                    tr("Добавь сервер или подключись по адресу"),
                    w / 2,
                    cy + DreamUi.u(98),
                    Px.Weight.MEDIUM,
                    DreamUi.u(16),
                    DreamUi.MUTED);
        } else {
            int total = n * (rowH + gap);
            float max = Math.max(0, total - (listBottom - listTop));
            this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
            this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
            g.enableScissor(side - DreamUi.u(30), listTop, w - side + DreamUi.u(30), listBottom);
            for (int i = 0; i < n; i++) {
                int y = listTop + i * (rowH + gap) - Math.round(this.scroll);
                if (y + rowH < listTop || y > listBottom) continue;
                float app = DreamUi.ease(this.opened * 1.8F - Math.min(i, 8) * 0.08F);
                this.row(
                        g,
                        this.servers.get(i),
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
        }

        // actions
        int by = h - barH - DreamUi.u(24);
        DreamUi.glass(g, side, by, listW, barH, DreamUi.u(28), 0.8F);
        ServerData s = this.current();
        int bh = DreamUi.u(56), bx = side + DreamUi.u(20), bcy = by + (barH - bh) / 2;
        int pw = DreamUi.u(240);
        DreamUi.primary(g, bx, bcy, pw, bh, tr("Подключиться"), "a.arrow-right", this.hover("join"), s != null);
        this.hit("join", bx, bcy, pw, bh, () -> this.join(this.current()));
        bx += pw + DreamUi.u(14);
        int sw = DreamUi.u(170);
        DreamUi.secondary(g, bx, bcy, sw, bh, tr("Добавить"), "a.plus", this.hover("add"), true, false);
        this.hit("add", bx, bcy, sw, bh, this::add);
        bx += sw + DreamUi.u(14);
        DreamUi.secondary(g, bx, bcy, sw, bh, tr("Изменить"), "a.settings", this.hover("edit"), s != null, false);
        this.hit("edit", bx, bcy, sw, bh, this::edit);
        bx += sw + DreamUi.u(14);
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
                s != null,
                true);
        this.hit("delete", bx, bcy, dw, bh, this::delete);
        bx += dw + DreamUi.u(14);
        int backW = DreamUi.u(150);
        int backX = side + listW - DreamUi.u(20) - backW;
        int dirW = DreamUi.u(190);
        if (bx + dirW < backX - DreamUi.u(14)) {
            DreamUi.secondary(g, bx, bcy, dirW, bh, tr("По адресу"), "a.search", this.hover("direct"), true, false);
            this.hit("direct", bx, bcy, dirW, bh, this::direct);
        }
        DreamUi.secondary(g, backX, bcy, backW, bh, tr("Назад"), "a.chev-left", this.hover("back"), true, false);
        this.hit("back", backX, bcy, backW, bh, this::onClose);
    }

    private void row(
            GuiGraphics g, ServerData d, int i, int x, int y, int w, int h, float app, int clipTop, int clipBottom) {
        String key = "server:" + i;
        float hv = this.hover(key);
        boolean sel = i == this.selected;
        float k = Px.fade;
        Px.fade = k * app;
        DreamUi.card(g, x, y, w, h, DreamUi.u(24), hv, sel);
        int pad = DreamUi.u(16), is = h - pad * 2;
        g.blit(
                RenderPipelines.GUI_TEXTURED,
                this.icon(d),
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
        int textW = w - is - DreamUi.u(340);
        Px.text(
                g,
                Px.ellipsize(d.name, Px.Weight.SEMIBOLD, DreamUi.u(24), textW),
                tx,
                y + DreamUi.u(18),
                Px.Weight.SEMIBOLD,
                DreamUi.u(24),
                DreamUi.TEXT);
        String motd = d.motd == null
                ? ""
                : d.motd.getString().replace('\n', ' ').replaceAll("\\s+", " ").trim();
        ServerData.State st = d.state();
        if (st == ServerData.State.PINGING || st == ServerData.State.INITIAL) motd = tr("Связываюсь…");
        int motdC = st == ServerData.State.UNREACHABLE ? DreamUi.DANGER : DreamUi.MUTED;
        Px.text(
                g,
                Px.ellipsize(motd, Px.Weight.MEDIUM, DreamUi.u(16), textW),
                tx,
                y + DreamUi.u(56),
                Px.Weight.MEDIUM,
                DreamUi.u(16),
                motdC);
        Px.text(g, d.ip, tx, y + DreamUi.u(80), Px.Weight.MEDIUM, DreamUi.u(12), DreamUi.FAINT);

        // right: players and the signal
        int right = x + w - DreamUi.u(26);
        this.signal(g, right - DreamUi.u(34), y + DreamUi.u(20), d);
        if (d.players != null && st == ServerData.State.SUCCESSFUL) {
            String pl = d.players.online() + " / " + d.players.max();
            Px.textRight(
                    g, pl, right - DreamUi.u(48), y + DreamUi.u(20), Px.Weight.SEMIBOLD, DreamUi.u(18), DreamUi.TEXT);
            Px.textRight(
                    g,
                    tr("игроков"),
                    right - DreamUi.u(48),
                    y + DreamUi.u(46),
                    Px.Weight.MEDIUM,
                    DreamUi.u(13),
                    DreamUi.FAINT);
        }
        if (st == ServerData.State.INCOMPATIBLE && d.version != null) {
            Px.textRight(
                    g, d.version.getString(), right, y + DreamUi.u(74), Px.Weight.MEDIUM, DreamUi.u(13), DreamUi.WARN);
        } else if (d.ping >= 0 && st == ServerData.State.SUCCESSFUL) {
            Px.textRight(g, d.ping + " ms", right, y + DreamUi.u(74), Px.Weight.MEDIUM, DreamUi.u(13), DreamUi.FAINT);
        }
        Px.fade = k;
        int hy = Math.max(y, clipTop), hh = Math.min(y + h, clipBottom) - hy;
        if (hh > 0) {
            this.hit(key, x, hy, w, hh, () -> {
                long now = System.currentTimeMillis();
                if (this.selected == i && now - this.lastClick < 350) this.join(d);
                else {
                    this.selected = i;
                    this.confirmDelete = false;
                }
                this.lastClick = now;
            });
        }
    }

    /** Four bars: green when quick, amber when slow, red when away; they breathe while pinging. */
    private void signal(GuiGraphics g, int x, int y, ServerData d) {
        ServerData.State st = d.state();
        int lit;
        int c;
        if (st == ServerData.State.SUCCESSFUL) {
            long p = d.ping;
            lit = p < 80 ? 4 : p < 150 ? 3 : p < 300 ? 2 : 1;
            c = lit >= 3 ? DreamUi.GOOD : lit == 2 ? DreamUi.WARN : DreamUi.DANGER;
        } else if (st == ServerData.State.UNREACHABLE || st == ServerData.State.INCOMPATIBLE) {
            lit = 0;
            c = DreamUi.DANGER;
        } else {
            lit = 1 + (int) (DreamUi.time() * 4) % 4;
            c = DreamUi.accent();
        }
        int bw = DreamUi.u(6), gap = DreamUi.u(3), full = DreamUi.u(24);
        for (int i = 0; i < 4; i++) {
            int bh = full * (i + 1) / 4;
            int bx = x + i * (bw + gap);
            Px.round(g, bx, y + full - bh, bw, bh, DreamUi.u(2), i < lit ? c : 0x26FFFFFF);
        }
        if (lit == 0) Px.icon(g, "a.x", x + DreamUi.u(4), y + DreamUi.u(2), DreamUi.u(18), DreamUi.DANGER);
    }
}
