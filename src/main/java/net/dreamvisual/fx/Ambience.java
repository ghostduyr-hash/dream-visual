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

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;

public final class Ambience extends Module {
    private static final int NIGHT_BLUE = 0xFF5078DC;
    public final Setting.Bool sky = this.add(new Setting.Bool("sky", "Цвет неба", true));
    public final Setting.Bool clouds = this.add(new Setting.Bool("clouds", "Цвет облаков", true));
    public final Setting.Bool stars = this.add(new Setting.Bool("stars", "Цвет звёзд", true));
    public final Setting.Bool themeSync = this.add(new Setting.Bool("theme_sync", "Цвет темы", true));
    public final Setting.Colour skyColour = (this.add(new Setting.Colour("sky_colour", "Цвет неба", false, 0xFF5078DC)))
            .showIf(() -> !this.themeSync.on() && this.sky.on());
    public final Setting.Colour cloudColour = (this.add(
                    new Setting.Colour("cloud_colour", "Цвет облаков", false, 0xFF5078DC)))
            .showIf(() -> !this.themeSync.on() && this.clouds.on());
    public final Setting.Colour starColour = (this.add(
                    new Setting.Colour("star_colour", "Цвет звёзд", false, 0xFF5078DC)))
            .showIf(() -> !this.themeSync.on() && this.stars.on());
    public final Setting.Bool night = this.add(new Setting.Bool("night", "Ночной режим", true));
    public final Setting.Bool nightSync;
    public final Setting.Colour nightColour;
    public final Setting.Num nightStrength;
    public final Setting.Bool wet;
    public final Setting.Num wetReflection;
    public final Setting.Num wetAmount;
    public final Setting.Mode wetQuality;
    public final Setting.Bool shadows;
    public final Setting.Num shadowStrength;
    public final Setting.Num shadowLength;
    public final Setting.Mode shadowQuality;
    public final Setting.Bool shadowOcclusion;
    public final Setting.Bool sunRays;
    public final Setting.Num raysStrength;
    public final Setting.Num raysLength;
    public final Setting.Bool moonRays;
    public final Setting.Bool shaderSky;
    public final Setting.Num skyStrength;
    public final Setting.Bool skyClouds;
    public final Setting.Num cloudCover;
    public final Setting.Num haze;
    public final Setting.Bool water;
    public final Setting.Num waterReflect;
    public final Setting.Num waterWaves;
    public final Setting.Colour waterColour;
    public final Setting.Mode weather;
    public final Setting.Num weatherPower;
    public final Setting.Bool rain;
    public final Setting.Num rainDensity;
    public final Setting.Num rainOpacity;
    public final Setting.Num rainDrops;
    public final Setting.Num rainSplashes;
    public final Setting.Bool crystals;
    public final Setting.Mode crystalShape;
    public final Setting.Colour crystalColour;
    public final Setting.Mode season;
    public final Setting.Bool snowfall;
    public final Setting.Num snowDensity;
    public final Setting.Num snowSize;
    public final Setting.Num snowWind;
    public final Setting.Bool snowCover;
    public final Setting.Num snowDepth;
    public final Setting.Num snowRadius;
    public final Setting.Bool footprints;
    public final Setting.Bool sakuraLeaves;
    public final Setting.Colour leafColour;
    public final Setting.Num petalsSky;
    public final Setting.Num petalsTrees;
    public final Setting.Bool groundPetals;
    public final Setting.Num groundDensity;
    public final Setting.Num petalSize;
    public final Setting.Num petalWind;
    public final Setting.Bool autumnLeaves;
    public final Setting.Colour autumnColour;
    public final Fog[] fogs = new Fog[4];
    public static int drawnSky = 0xFF78A7FF;
    private static final RenderPipeline NIGHT;
    private static final ByteBuffer DATA;
    private static GpuBuffer uniforms;
    private static boolean failed;

    public void tick() {
        if (this.crystals.on()) {
            Modules.FLOATING_CRYSTALS.tick();
        } else {
            Modules.FLOATING_CRYSTALS.clear();
        }
    }

    public Ambience() {
        super(
                "ambience",
                "Ambience",
                "Небо, облака и звёзды в цвет темы, синяя ночь, кристаллы и сезоны: зима, сакура и осень, у каждого свой туман",
                Category.WORLD,
                false);
        this.nightSync = this.add(new Setting.Bool("night_sync", "Ночь цветом темы", true))
                .showIf(this.night::on);
        this.nightColour = (this.add(new Setting.Colour("night_colour", "Цвет ночи", false, 0xFF5078DC)))
                .showIf(() -> this.night.on() && !this.nightSync.on());
        this.nightStrength = this.add(new Setting.Num("night_strength", "Сила ночи", 70.0, 0.0, 100.0, 1.0, "%"))
                .showIf(this.night::on);
        this.wet = this.add(new Setting.Bool("wet", "Мокрый мир", false));
        this.wetReflection = this.add(new Setting.Num("wet_reflection", "Отражения", 70.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.wet::on);
        this.wetAmount = this.add(new Setting.Num("wet_amount", "Влажность", 60.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.wet::on);
        Setting.Mode mode = this.add(
                new Setting.Mode("wet_quality", "Качество отражений", "Среднее", "Низкое", "Среднее", "Высокое"));
        this.wetQuality = (Setting.Mode) mode.showIf(this.wet::on);
        // shader-style light and water, drawn over the finished frame from its depth
        this.shadows = this.add(new Setting.Bool("shader_shadows", "Тени как в шейдерах", false));
        this.shadowStrength = this.add(new Setting.Num("shadow_strength", "Сила теней", 70.0, 10.0, 100.0, 5.0, "%"))
                .showIf(this.shadows::on);
        this.shadowLength = this.add(new Setting.Num("shadow_length", "Длина теней", 16.0, 4.0, 32.0, 1.0, " бл."))
                .showIf(this.shadows::on);
        this.shadowQuality = (Setting.Mode) this.add(
                        new Setting.Mode("shadow_quality", "Качество теней", "Среднее", "Низкое", "Среднее", "Высокое"))
                .showIf(this.shadows::on);
        this.shadowOcclusion = this.add(new Setting.Bool("shadow_ao", "Затенение в углах", true))
                .showIf(this.shadows::on);
        this.sunRays = this.add(new Setting.Bool("sun_rays", "Лучи от солнца", false));
        this.raysStrength = this.add(new Setting.Num("rays_strength", "Сила лучей", 60.0, 5.0, 150.0, 5.0, "%"))
                .showIf(this.sunRays::on);
        this.raysLength = this.add(new Setting.Num("rays_length", "Длина лучей", 70.0, 20.0, 100.0, 5.0, "%"))
                .showIf(this.sunRays::on);
        this.moonRays =
                this.add(new Setting.Bool("moon_rays", "Лучи от луны", true)).showIf(this.sunRays::on);
        this.shaderSky = this.add(new Setting.Bool("shader_sky", "Небо как в шейдерах", false));
        this.skyStrength = this.add(new Setting.Num("shader_sky_strength", "Сила неба", 100.0, 10.0, 100.0, 5.0, "%"))
                .showIf(this.shaderSky::on);
        this.skyClouds = this.add(new Setting.Bool("shader_clouds", "Облака шейдеров", true))
                .showIf(this.shaderSky::on);
        this.cloudCover = this.add(new Setting.Num("cloud_cover", "Облачность", 45.0, 5.0, 100.0, 5.0, "%"))
                .showIf(() -> this.shaderSky.on() && this.skyClouds.on());
        this.haze = this.add(new Setting.Num("haze", "Дымка вдали", 60.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.shaderSky::on);
        this.water = this.add(new Setting.Bool("shader_water", "Вода как в шейдерах", false));
        this.waterReflect = this.add(new Setting.Num("water_reflect", "Отражения в воде", 85.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.water::on);
        this.waterWaves = this.add(new Setting.Num("water_waves", "Волны", 60.0, 0.0, 150.0, 5.0, "%"))
                .showIf(this.water::on);
        this.waterColour = this.add(new Setting.Colour("water_colour", "Цвет воды", false, 0xFF1E7A9C))
                .showIf(this.water::on);
        this.weather = this.add(new Setting.Mode(
                "weather",
                "Погода",
                "Выкл",
                "Выкл",
                "Гроза",
                "Метель",
                "Песчаная буря",
                "Светлячки",
                "Пепел",
                "Звездопад"));
        this.weatherPower = this.add(new Setting.Num("weather_power", "Сила погоды", 100.0, 20.0, 250.0, 10.0, "%"))
                .showIf(() -> !this.weather.is("Выкл"));
        this.rain = this.add(new Setting.Bool("rain", "Дождь", false));
        this.rainDensity = this.add(new Setting.Num("rain_density", "Плотность дождя", 100.0, 10.0, 200.0, 5.0, "%"))
                .showIf(this.rain::on);
        this.rainOpacity = this.add(new Setting.Num("rain_opacity", "Прозрачность дождя", 45.0, 5.0, 100.0, 5.0, "%"))
                .showIf(this.rain::on);
        this.rainDrops = this.add(new Setting.Num("rain_drops", "Капли на экране", 60.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.rain::on);
        this.rainSplashes = this.add(new Setting.Num("rain_splashes", "Всплески", 60.0, 0.0, 100.0, 5.0, "%"))
                .showIf(this.rain::on);
        this.crystals = this.add(new Setting.Bool("crystals", "Парящие кристаллы", false));
        Setting.Mode mode2 = this.add(new Setting.Mode(
                "crystal_shape", "Фигура кристаллов", "Кристалл", "Кристалл", "Пирамида", "Звезда", "Икосаэдр"));
        this.crystalShape = (Setting.Mode) mode2.showIf(this.crystals::on);
        this.crystalColour = this.add(new Setting.Colour("crystal_colour", "Цвет кристаллов", true))
                .showIf(this.crystals::on);
        // seasons: only what you see changes, the world itself stays as it is
        this.season =
                (Setting.Mode) this.add(new Setting.Mode("season", "Сезон", "Выкл", "Выкл", "Зима", "Сакура", "Осень"))
                        .showIf(() -> true);
        java.util.function.BooleanSupplier winter = () -> this.season.index() == 1;
        // sakura and autumn share the falling-leaves settings; only the colours differ
        java.util.function.BooleanSupplier sakura = () -> this.season.index() >= 2;
        java.util.function.BooleanSupplier pinkOnly = () -> this.season.index() == 2;
        java.util.function.BooleanSupplier autumn = () -> this.season.index() == 3;
        this.snowfall = this.add(new Setting.Bool("snowfall", "Снегопад", true)).showIf(winter);
        this.snowDensity = this.add(new Setting.Num("snow_density", "Сила снегопада", 150.0, 10.0, 300.0, 5.0, "%"))
                .showIf(() -> winter.getAsBoolean() && this.snowfall.on());
        this.snowSize = this.add(new Setting.Num("snow_size", "Размер снежинок", 120.0, 40.0, 250.0, 5.0, "%"))
                .showIf(() -> winter.getAsBoolean() && this.snowfall.on());
        this.snowWind = this.add(new Setting.Num("snow_wind", "Ветер", 25.0, 0.0, 100.0, 5.0, "%"))
                .showIf(() -> winter.getAsBoolean() && this.snowfall.on());
        this.snowCover = this.add(new Setting.Bool("snow_cover", "Снег на земле и крышах", true))
                .showIf(winter);
        this.snowDepth = this.add(new Setting.Num("snow_depth", "Толщина снега", 5.0, 1.0, 16.0, 1.0, "px"))
                .showIf(() -> winter.getAsBoolean() && this.snowCover.on());
        this.snowRadius = this.add(new Setting.Num("snow_radius", "Дальность", 40.0, 16.0, 64.0, 4.0, " бл."))
                .showIf(() -> (winter.getAsBoolean() && this.snowCover.on()) || sakura.getAsBoolean());
        this.footprints = this.add(new Setting.Bool("footprints", "Следы на снегу", true))
                .showIf(() -> winter.getAsBoolean() && this.snowCover.on());
        this.sakuraLeaves = this.add(new Setting.Bool("sakura_leaves", "Розовая листва", true))
                .showIf(pinkOnly);
        this.leafColour = this.add(new Setting.Colour("leaf_colour2", "Цвет листвы", false, 0xFFFF6FAE))
                .showIf(() -> pinkOnly.getAsBoolean() && this.sakuraLeaves.on());
        this.autumnLeaves = this.add(new Setting.Bool("autumn_leaves", "Осенняя листва", true))
                .showIf(autumn);
        this.autumnColour = this.add(new Setting.Colour("autumn_colour", "Цвет листвы", false, 0xFFE8742A))
                .showIf(() -> autumn.getAsBoolean() && this.autumnLeaves.on());
        this.petalsTrees = this.add(new Setting.Num("petals_trees", "Лепестки с деревьев", 100.0, 0.0, 300.0, 5.0, "%"))
                .showIf(sakura);
        this.petalsSky = this.add(new Setting.Num("petals_sky", "Лепестки с неба", 60.0, 0.0, 300.0, 5.0, "%"))
                .showIf(sakura);
        this.groundPetals = this.add(new Setting.Bool("ground_petals", "Лепестки на земле", true))
                .showIf(sakura);
        this.groundDensity = this.add(new Setting.Num("ground_density", "Сколько на земле", 45.0, 5.0, 100.0, 5.0, "%"))
                .showIf(() -> sakura.getAsBoolean() && this.groundPetals.on());
        this.petalSize = this.add(new Setting.Num("petal_size", "Размер лепестков", 100.0, 40.0, 250.0, 5.0, "%"))
                .showIf(sakura);
        this.petalWind = this.add(new Setting.Num("petal_wind", "Ветер", 30.0, 0.0, 100.0, 5.0, "%"))
                .showIf(sakura);
        // without a season too: a fog of your chosen colour, off until you switch it on
        this.fogs[0] = new Fog("plain", 0, 0xFFF4F6FA, false);
        this.fogs[1] = new Fog("winter", 1, 0xFFDCEBFF, true);
        this.fogs[2] = new Fog("sakura", 2, 0xFFFFC7DD, true);
        this.fogs[3] = new Fog("autumn", 3, 0xFFE8B27A, true);
    }

    /** Ready fog colours: name, colour. */
    private static final Object[] PRESETS = {
        "Белый", 0xFFF4F6FA,
        "Молочный", 0xFFEDE6DA,
        "Серый", 0xFFA8AEB8,
        "Грозовой", 0xFF5E6672,
        "Голубой", 0xFFBFDCFF,
        "Небесный", 0xFF8EC5FF,
        "Морской", 0xFF4FB3C8,
        "Бирюзовый", 0xFF5FE0D0,
        "Мятный", 0xFFB8F2D6,
        "Изумрудный", 0xFF4FC88A,
        "Лесной", 0xFF6F8F5A,
        "Лимонный", 0xFFF4F0A0,
        "Золотой", 0xFFF2C66A,
        "Песочный", 0xFFD9B98A,
        "Персиковый", 0xFFFFC7A8,
        "Закатный", 0xFFFF9A6A,
        "Огненный", 0xFFE8603A,
        "Кровавый", 0xFFA82A2A,
        "Розовый", 0xFFFFB8D6,
        "Сакура", 0xFFFFC7DD,
        "Малиновый", 0xFFE0508A,
        "Лавандовый", 0xFFC8B8F2,
        "Фиолетовый", 0xFF9A6AE0,
        "Ночной", 0xFF2A3050,
        "Чёрный", 0xFF14161C
    };

    /** The fog of the season that is on, or null when no season is. */
    public Fog fog() {
        int i = this.enabled() ? this.season.index() : 0;
        return this.enabled() && i >= 0 && i < this.fogs.length ? this.fogs[i] : null;
    }

    /**
     * Each season keeps its own fog: one at the edges of the view (a bank on the horizon, which also tints the game's
     * own distance fog) and one close around the player (low drifting clouds). Both have density, size and height.
     */
    public final class Fog {
        public final Setting.Bool edge;
        public final Setting.Num edgeDensity, edgeSize, edgeHeight;
        public final Setting.Bool near;
        public final Setting.Num nearDensity, nearSize, nearHeight;

        /** The fog's colour now: your own, the theme's, a slowly turning rainbow or one of the ready ones. */
        public int argb() {
            String p = this.preset.get();
            if (p.equals("Свой")) return this.colour.argb() | 0xFF000000;
            if (p.equals("Тема")) return Theme.accent() | 0xFF000000;
            if (p.equals("Радуга")) {
                int c = net.dreamvisual.render.Draw.rainbow(0.0F, 0.15F);
                // a soft pastel, so the world stays readable through it
                return Fx.lerp(c | 0xFF000000, 0xFFFFFFFF, 0.45F);
            }
            for (int i = 0; i < PRESETS.length; i += 2) if (PRESETS[i].equals(p)) return (Integer) PRESETS[i + 1];
            return this.colour.argb() | 0xFF000000;
        }

        public final Setting.Colour colour;
        public final Setting.Mode preset;

        Fog(String id, int index, int colour, boolean on) {
            java.util.function.BooleanSupplier mine = () -> Ambience.this.season.index() == index;
            String[] names = new String[PRESETS.length / 2 + 3];
            names[0] = "Свой";
            names[1] = "Тема";
            names[2] = "Радуга";
            for (int i = 0; i < PRESETS.length / 2; i++) names[i + 3] = (String) PRESETS[i * 2];
            this.preset = (Setting.Mode) Ambience.this
                    .add(new Setting.Mode("fog_" + id + "_preset", "Цвет тумана", "Свой", names))
                    .showIf(mine);
            this.colour = Ambience.this
                    .add(new Setting.Colour("fog_" + id + "_colour", "Свой цвет", false, colour))
                    .showIf(() -> mine.getAsBoolean() && this.preset.is("Свой"));
            this.edge = Ambience.this
                    .add(new Setting.Bool("fog_" + id + "_edge", "Туман по краям", on))
                    .showIf(mine);
            java.util.function.BooleanSupplier e = () -> mine.getAsBoolean() && this.edge.on();
            this.edgeDensity = Ambience.this
                    .add(new Setting.Num("fog_" + id + "_edge_density", "Плотность (края)", 55.0, 5.0, 100.0, 5.0, "%"))
                    .showIf(e);
            this.edgeSize = Ambience.this
                    .add(new Setting.Num("fog_" + id + "_edge_size", "Размер (края)", 40.0, 10.0, 90.0, 5.0, "%"))
                    .showIf(e);
            this.edgeHeight = Ambience.this
                    .add(new Setting.Num("fog_" + id + "_edge_height", "Высота (края)", 24.0, 4.0, 80.0, 2.0, " бл."))
                    .showIf(e);
            this.near = Ambience.this
                    .add(new Setting.Bool("fog_" + id + "_near", "Туман возле игрока", on))
                    .showIf(mine);
            java.util.function.BooleanSupplier n = () -> mine.getAsBoolean() && this.near.on();
            this.nearDensity = Ambience.this
                    .add(new Setting.Num(
                            "fog_" + id + "_near_density", "Плотность (рядом)", 35.0, 5.0, 100.0, 5.0, "%"))
                    .showIf(n);
            this.nearSize = Ambience.this
                    .add(new Setting.Num("fog_" + id + "_near_size", "Размер (рядом)", 16.0, 4.0, 40.0, 1.0, " бл."))
                    .showIf(n);
            this.nearHeight = Ambience.this
                    .add(new Setting.Num("fog_" + id + "_near_height", "Высота (рядом)", 1.5, 0.3, 6.0, 0.1, " бл."))
                    .showIf(n);
        }
    }

    private int resolved(Setting.Colour own) {
        return 0xFF000000 | (this.themeSync.on() ? Theme.accent() : own.argb());
    }

    public int sky(int vanilla) {
        drawnSky = this.enabled() && this.sky.on() ? this.resolved(this.skyColour) : vanilla;
        if (this.enabled()) drawnSky = WeatherFx.sky(drawnSky);
        return drawnSky;
    }

    public int clouds(int vanilla) {
        return this.enabled() && this.clouds.on()
                ? vanilla & 0xFF000000 | this.resolved(this.cloudColour) & 0xFFFFFF
                : vanilla;
    }

    public Vector4f stars(float r, float g, float b, float a) {
        a *= 1.0F - WeatherFx.overcast(); // no stars through cloud, snow or dust
        if (this.enabled() && this.stars.on()) {
            int c = this.resolved(this.starColour);
            return new Vector4f(
                    (float) (c >> 16 & 255) / 255.0F * r,
                    (float) (c >> 8 & 255) / 255.0F * g,
                    (float) (c & 255) / 255.0F * b,
                    a);
        } else {
            return new Vector4f(r, g, b, a);
        }
    }

    private boolean nightActive() {
        return this.enabled() && this.night.on() && this.nightStrength.get() > 0.0;
    }

    public static void tintLightmap(GpuTextureView lightmap) {
        Ambience m = Modules.AMBIENCE;
        if (!failed && m.nightActive() && lightmap != null) {
            try {
                GpuDevice device = RenderSystem.getDevice();
                if (!device.precompilePipeline(NIGHT).isValid()) {
                    failed = true;
                    System.err.println("[DreamVisual] Ambience night shader failed");
                    return;
                }

                if (uniforms == null) {
                    uniforms = device.createBuffer(() -> "Ambience night", 136, 16L);
                }

                int c = m.nightSync.on() ? Theme.accent() : m.nightColour.argb();
                DATA.clear();
                DATA.putFloat((float) (c >> 16 & 255) / 255.0F)
                        .putFloat((float) (c >> 8 & 255) / 255.0F)
                        .putFloat((float) (c & 255) / 255.0F)
                        .putFloat(m.nightStrength.f() / 100.0F);
                DATA.flip();
                CommandEncoder encoder = device.createCommandEncoder();
                encoder.writeToBuffer(uniforms.slice(), DATA);

                try (RenderPass pass =
                        encoder.createRenderPass(() -> "Ambience night", lightmap, OptionalInt.empty())) {
                    pass.setPipeline(NIGHT);
                    pass.setUniform("NightPass", uniforms);
                    pass.draw(0, 3);
                }
            } catch (RuntimeException e) {
                failed = true;
                System.err.println("[DreamVisual] Ambience night off: " + e);
            }
        }
    }

    static {
        NIGHT = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("dreamvisual", "pipeline/ambience_night"))
                .withVertexShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/ambience_night"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("dreamvisual", "core/ambience_night"))
                .withUniform("NightPass", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.EMPTY, Mode.TRIANGLES)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withCull(false)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .build();
        DATA = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
    }
}
