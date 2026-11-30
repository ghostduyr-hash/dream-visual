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

import java.util.function.BooleanSupplier;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;

/**
 * Hands: everything drawn over your first-person hands in one place. It took over the old "Hand shader" and "Hand glow"
 * modules: five modes (fire, a shader, glow, a solid fill, liquid glass) run through the hand shader, and the item
 * glow with its trail can be switched on on top. Both hands look the same, or each gets its own mode and colours.
 */
public final class Hands extends Module {
    static final String FIRE = "Огонь";
    static final String SHADER = "Шейдер";
    static final String GLOW = "Свечение";
    static final String FILL = "Заливка";
    static final String GLASS = "Liquid Glass";
    static final String NONE = "Без эффекта";
    private static final String[] MODES = {FIRE, SHADER, GLOW, FILL, GLASS, NONE};

    /** The settings of one hand (or of both, while they are in sync). */
    public final class Side {
        final Setting.Mode mode;
        final Setting.Mode shader;
        final Setting.Bool only;
        final Setting.Colour colour;
        final Setting.Num opacity;
        final Setting.Num speed;
        final Setting.Num size;
        /** Fire and glow on top of the main mode: they go round the hand, so they mix with any of them. */
        final Setting.Bool addFire;

        final Setting.Colour fireColour;
        final Setting.Num fireSize;
        final Setting.Bool addGlow;
        final Setting.Colour glowColour;
        final Setting.Num glowSize;

        Side(String key, String label, BooleanSupplier shown) {
            this.mode = Hands.this
                    .add(new Setting.Mode(key + "mode", label + "Основной режим", FIRE, MODES))
                    .showIf(shown);
            this.shader = Hands.this
                    .add(new Setting.Mode(key + "shader", label + "Шейдер", "Nebula", HandShaders.MODES))
                    .showIf(() -> shown.getAsBoolean() && this.mode.is(SHADER));
            this.only = Hands.this
                    .add(new Setting.Bool(key + "only", label + "Только рисунок шейдера", false))
                    .showIf(() -> shown.getAsBoolean() && this.mode.is(SHADER));
            this.colour = Hands.this
                    .add(new Setting.Colour(key + "color", label + "Цвет", false, 0xFFFF6A1A))
                    .showIf(() -> shown.getAsBoolean() && !this.mode.is(GLASS) && !this.mode.is(NONE));
            this.opacity = Hands.this
                    .add(new Setting.Num(key + "opacity", label + "Плотность", 1.0, 0.1, 1.0, 0.05, ""))
                    .showIf(() -> shown.getAsBoolean() && !this.mode.is(NONE));
            this.speed = Hands.this
                    .add(new Setting.Num(key + "speed", label + "Скорость", 1.0, 0.0, 5.0, 0.1, ""))
                    .showIf(() -> shown.getAsBoolean() && !this.mode.is(NONE) && !this.mode.is(FILL));
            this.size = Hands.this
                    .add(new Setting.Num(key + "size", label + "Размер", 1.0, 0.3, 3.0, 0.05, "×"))
                    .showIf(() -> shown.getAsBoolean() && (this.mode.is(FIRE) || this.mode.is(GLOW)));
            this.addFire = Hands.this
                    .add(new Setting.Bool(key + "add_fire", label + "+ Огонь вокруг", false))
                    .showIf(() -> shown.getAsBoolean() && !this.mode.is(FIRE));
            this.fireColour = Hands.this
                    .add(new Setting.Colour(key + "fire_color", label + "Цвет огня", false, 0xFFFF6A1A))
                    .showIf(() -> shown.getAsBoolean() && this.addFire.on() && !this.mode.is(FIRE));
            this.fireSize = Hands.this
                    .add(new Setting.Num(key + "fire_size", label + "Высота огня", 1.0, 0.3, 3.0, 0.05, "×"))
                    .showIf(() -> shown.getAsBoolean() && this.addFire.on() && !this.mode.is(FIRE));
            this.addGlow = Hands.this
                    .add(new Setting.Bool(key + "add_glow", label + "+ Свечение вокруг", false))
                    .showIf(() -> shown.getAsBoolean() && !this.mode.is(GLOW));
            this.glowColour = Hands.this
                    .add(new Setting.Colour(key + "glow_color", label + "Цвет свечения", false, 0xFF5BC8FF))
                    .showIf(() -> shown.getAsBoolean() && this.addGlow.on() && !this.mode.is(GLOW));
            this.glowSize = Hands.this
                    .add(new Setting.Num(key + "glow_size", label + "Размер свечения", 1.0, 0.3, 3.0, 0.05, "×"))
                    .showIf(() -> shown.getAsBoolean() && this.addGlow.on() && !this.mode.is(GLOW));
        }

        boolean active() {
            return !this.mode.is(NONE) || this.addFire.on() || this.addGlow.on();
        }

        /** Glow drawn round the hand on top of the main mode? (Not when the main mode is glow itself.) */
        boolean glowOverlay() {
            return this.addGlow.on() && !this.mode.is(GLOW);
        }

        boolean fireOverlay() {
            return this.addFire.on() && !this.mode.is(FIRE);
        }

        /** The hand shader's mode number for this side (see arc_hand.fsh). */
        int shaderMode() {
            return switch (this.mode.get()) {
                case FIRE -> 40;
                case GLOW -> 41;
                case FILL -> 0;
                case GLASS -> 8;
                case NONE -> 42;
                default -> {
                    int m = this.shader.index();
                    yield m >= 12 ? m + 2 : m; // the shader skips 12 and 13
                }
            };
        }

        /** What goes into the shader's "only" slot: the effect size for fire and glow, the switch otherwise. */
        float extra() {
            if (this.mode.is(FIRE) || this.mode.is(GLOW)) return this.size.f();
            if (this.mode.is(FILL)) return 1.0F; // a fill is the colour alone
            return this.only.on() ? 1.0F : 0.0F;
        }

        int colour() {
            return this.colour.argb();
        }

        float opacity() {
            return this.opacity.f();
        }

        float speed() {
            return this.speed.f();
        }
    }

    public final Setting.Bool sync = this.add(new Setting.Bool("sync", "Обе руки одинаково", true));
    /** Both hands while in sync, otherwise the right one. */
    public final Side right = new Side("", "", () -> true);

    public final Side left = new Side("l_", "Левая рука · ", () -> !this.sync.on());
    public final Setting.Bool itemGlow = this.add(new Setting.Bool("item_glow", "Свечение предмета и шлейф", false));

    public Hands() {
        super(
                "hands_fx",
                "Hands",
                "Эффекты на руках от 1-го лица: шейдер, заливка или Liquid Glass, и к ним огонь и свечение вокруг — для обеих рук или своё для каждой",
                Category.HANDS,
                false);
    }

    @Override
    protected void onDisable() {
        HandShaders.close();
    }

    /**
     * The settings of the old Hand glow module join this one, shown under "Свечение предмета и шлейф": its engine keeps
     * reading them from where they are.
     */
    public void adoptItemGlow(net.dreamvisual.fx.HandGlow glow) {
        for (Setting<?> st : glow.settings) {
            BooleanSupplier was = st.visibility(); // the old rule itself, not st::visible (that would call itself)
            st.showIf(() -> this.itemGlow.on() && was.getAsBoolean());
            this.settings.add(st);
        }
    }

    /** Is the hand shader wanted this frame? */
    public boolean shaderOn() {
        return this.enabled() && (this.right.active() || (!this.sync.on() && this.left.active()));
    }

    public boolean itemGlowOn() {
        return this.enabled() && this.itemGlow.on();
    }

    /** The side that draws the given half of the screen. */
    Side side(boolean rightHalf) {
        return this.sync.on() || rightHalf ? this.right : this.left;
    }

    static Hands get() {
        return Modules.HANDS_FX;
    }
}
