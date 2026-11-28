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

import com.google.gson.JsonObject;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Sync;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A title over the nick: a short line in a colour of your own that every Dream Visual player sees over your head. Premium:
 * the sync server passes a title on only for Premium accounts, so switching this on without Premium shows nothing to
 * anyone. Other players' titles are drawn whether or not this is on (a setting hides them).
 */
public final class NickTitle extends Module {
    private final Setting.Text text = this.add(new Setting.Text("text", "Текст титула", "Premium", "", 24));
    private final Setting.Colour colour = this.add(new Setting.Colour("colour", "Цвет титула", false, 0xFFFFD9A0));
    private final Setting.Mode style =
            this.add(new Setting.Mode("style", "Стиль титула", "Обычный", "Обычный", "Градиент", "Радуга", "Пульс"));
    private final Setting.Bool others = this.add(new Setting.Bool("others", "Показывать титулы других", true));

    public NickTitle() {
        super(
                "nick_title",
                "Титул над ником",
                "Свой цветной титул над ником — его видят все игроки Dream Visual. Premium",
                Category.PLAYERS,
                false);
    }

    /** What goes to the sync server with the rest of the look, or null while the title is off or empty. */
    public JsonObject mine() {
        String t = this.text.get() == null ? "" : this.text.get().strip();
        if (!this.enabled() || t.isEmpty()) return null;
        JsonObject o = new JsonObject();
        o.addProperty("text", t.length() > 24 ? t.substring(0, 24) : t);
        o.addProperty("color", this.colour.argb() & 0xFFFFFF);
        return o;
    }

    /** How the title is drawn, for the sync service: null for the plain one or while the title is off. */
    public String style() {
        if (!this.enabled()) return null;
        return switch (this.style.get()) {
            case "Градиент" -> "grad";
            case "Радуга" -> "rainbow";
            case "Пульс" -> "pulse";
            default -> null;
        };
    }

    private static void styled(GuiGraphics g, String t, int cx, int y, int fs, int c, String style) {
        long now = System.currentTimeMillis();
        if (style == null) {
            Px.textCenter(g, t, cx, y, Px.Weight.SEMIBOLD, fs, c);
            return;
        }
        if (style.equals("pulse")) {
            float k = 0.5F + 0.5F * (float) Math.sin(now / 260.0);
            Px.textCenter(g, t, cx, y, Px.Weight.SEMIBOLD, fs, Px.mix(c, 0xFFFFFFFF, k * 0.65F));
            return;
        }
        int x = cx - Px.textWidth(t, Px.Weight.SEMIBOLD, fs) / 2;
        for (int i = 0; i < t.length(); i++) { // letter by letter: the colour runs along the word
            String ch = t.substring(i, i + 1);
            float f = t.length() < 2 ? 0.0F : i / (float) (t.length() - 1);
            int col = style.equals("rainbow")
                    ? 0xFF000000 | net.minecraft.util.Mth.hsvToRgb((f * 0.6F + now / 2400.0F) % 1.0F, 0.55F, 1.0F)
                    : Px.mix(c, 0xFFFFFFFF, 0.5F + 0.5F * (float) Math.sin(f * 3.0 + now / 300.0));
            Px.text(g, ch, x, y, Px.Weight.SEMIBOLD, fs, col);
            x += Px.textWidth(ch, Px.Weight.SEMIBOLD, fs);
        }
    }

    public void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui || !this.others.on()) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Player p : mc.level.players()) {
            if (p == mc.player || p.isInvisible() || p.isCrouching() || p.distanceToSqr(mc.player) > 40.0 * 40.0)
                continue;
            Sync.Remote r = Sync.of(p);
            if (r == null || r.title() == null || r.title().isBlank()) continue;
            Vec3 at = p.getPosition(pt).add(0.0, p.getBbHeight() + 0.62, 0.0);
            double[] s = Projection.toScreen(at, Px.width(), Px.height());
            if (s == null) continue;
            int c = 0xFF000000 | r.titleColor();
            String t = r.title();
            int fs = 11;
            int w = Px.textWidth(t, Px.Weight.SEMIBOLD, fs) + 18;
            int x = (int) s[0] - w / 2, y = (int) s[1] - 9;
            Px.round(g, x, y, w, 18, 9, 0xB3101014);
            Px.outline(g, x, y, w, 18, 9, (c & 0x00FFFFFF) | 0x8C000000);
            styled(g, t, (int) s[0], y + 3, fs, c, Sync.look(p).get("tstyle"));
        }
    }
}
