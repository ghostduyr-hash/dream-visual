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
package net.dreamvisual.core;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    public final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    /** Not part of this edition (the lite jar has no Utilities): hidden and never runs. */
    boolean stripped;

    public int bind = -1;
    public boolean expanded = true;
    public float knob;

    protected Module(String id, String name, String description, Category category, boolean enabled) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.enabled = enabled;
        this.knob = enabled ? 1.0F : 0.0F;
    }

    // What the menu marks: the whole function is Premium, or it works for everyone and has Premium parts in it.
    private static final java.util.Set<String> PREMIUM_ONLY = java.util.Set.of(
            "friend_chat", "nick_title", "premium_aura", "premium_trail", "invisible_mode", "cloud_config");
    private static final java.util.Set<String> PREMIUM_PARTS =
            java.util.Set.of("session", "minimap", "arc_melee", "arc_bow", "wings", "backpacks", "headwear");

    /** 0 free, 1 has Premium parts, 2 Premium only. The server is what gives Premium; this is only the label. */
    public int premium() {
        return 0; // Dream Visual has no Premium: everything is free
    }

    public String title() {
        return Names.of(this);
    }

    /** Size and amount of this module's particles, in percent; null for modules without particles. */
    public Setting.Num particleSize, particleCount;

    /** Gives the module the two particle sliders (added once, at the end of its settings). */
    public final void particleControls() {
        if (this.particleSize != null) return;
        this.particleSize = this.add(new Setting.Num("particle_size", "Размер частиц", 100.0, 25.0, 300.0, 5.0, "%"));
        this.particleCount =
                this.add(new Setting.Num("particle_count", "Количество частиц", 100.0, 0.0, 300.0, 10.0, "%"));
    }

    protected <S extends Setting<?>> S add(S s) {
        this.settings.add(s);
        return s;
    }

    public boolean enabled() {
        return this.enabled && !Trust.blocks(this);
    }

    /** On or off as the player chose it, also while trust mode keeps the module off. */
    public boolean chosen() {
        return this.enabled;
    }

    public void setEnabled(boolean on) {
        if (Trust.blocks(this)) {
            this.enabled = on; // kept for a normal start, never runs now
            return;
        }
        if (on != this.enabled) {
            this.enabled = on;
            if (on) {
                this.onEnable();
            } else {
                this.onDisable();
            }
        }
    }

    void initial(boolean on) {
        this.enabled = on;
        this.knob = on ? 1.0F : 0.0F;
    }

    public void toggle() {
        if (Trust.blocks(this)) return;
        this.setEnabled(!this.enabled());
    }

    protected void onEnable() {}

    protected void onDisable() {}

    public void tick() {}

    public boolean modified() {
        for (Setting<?> s : this.settings) {
            if (s.visible() && s.modified()) {
                return true;
            }
        }

        return false;
    }

    public void resetSettings() {
        for (Setting<?> s : this.settings) {
            s.reset();
        }
    }
}
