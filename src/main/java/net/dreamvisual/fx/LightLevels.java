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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where mobs can spawn: a mark on every block top around you with no light from blocks on it - red where they spawn at
 * any time, yellow where only at night (the sky lights it by day). Light up the red ones and nothing appears there.
 */
public final class LightLevels extends Module {
    final Setting.Num radius = this.add(new Setting.Num("radius", "Радиус", 16.0, 6.0, 32.0, 1.0, "бл"));
    final Setting.Bool night = this.add(new Setting.Bool("night", "Жёлтые: только ночью", true));

    private record Spot(int x, int y, int z, boolean always) {}

    private List<Spot> spots = new ArrayList<>();
    private int wait;

    public LightLevels() {
        super(
                "light_levels",
                "Уровень света",
                "Подсвечивает блоки, где могут появиться мобы: красные - всегда, жёлтые - ночью",
                Category.WORLD,
                false);
    }

    @Override
    public void tick() {
        if (--this.wait > 0) return;
        this.wait = 10; // twice a second is enough: light changes when you place a torch
        Minecraft mc = Minecraft.getInstance();
        ClientLevel lv = mc.level;
        LocalPlayer p = mc.player;
        if (lv == null || p == null) {
            this.spots = new ArrayList<>();
            return;
        }
        int r = this.radius.i(), px = p.getBlockX(), py = p.getBlockY(), pz = p.getBlockZ();
        List<Spot> out = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(), below = new BlockPos.MutableBlockPos();
        for (int x = px - r; x <= px + r; x++) {
            for (int z = pz - r; z <= pz + r; z++) {
                if ((x - px) * (x - px) + (z - pz) * (z - pz) > r * r) continue;
                for (int y = py + 6; y >= py - 10; y--) {
                    at.set(x, y, z);
                    below.set(x, y - 1, z);
                    BlockState here = lv.getBlockState(at), floor = lv.getBlockState(below);
                    if (here.blocksMotion() || !here.getFluidState().isEmpty()) continue;
                    if (!floor.isFaceSturdy(lv, below, Direction.UP)
                            || !floor.getFluidState().isEmpty()) continue;
                    if (lv.getBlockState(at.above()).blocksMotion()) continue; // no room for a mob
                    if (lv.getBrightness(LightLayer.BLOCK, at) > 0) continue;
                    boolean always = lv.getBrightness(LightLayer.SKY, at) == 0;
                    if (always || this.night.on()) out.add(new Spot(x, y, z, always));
                    if (out.size() > 6000) break;
                }
            }
        }
        this.spots = out;
    }

    public void render(WorldRenderContext ctx, Vec3 cam) {
        List<Spot> list = this.spots;
        if (list.isEmpty()) return;
        PoseStack.Pose pose = ctx.matrices().last();
        VertexConsumer vc = ctx.consumers().getBuffer(Fx.solid(false));
        float s = 0.32F;
        for (Spot sp : list) {
            int c = sp.always() ? 0x73FF3B3B : 0x66FFC83B;
            float x = (float) (sp.x() + 0.5 - cam.x),
                    y = (float) (sp.y() + 0.02 - cam.y),
                    z = (float) (sp.z() + 0.5 - cam.z);
            Fx.v(vc, pose, x - s, y, z - s, 0.0F, 0.0F, c);
            Fx.v(vc, pose, x - s, y, z + s, 0.0F, 1.0F, c);
            Fx.v(vc, pose, x + s, y, z + s, 1.0F, 1.0F, c);
            Fx.v(vc, pose, x + s, y, z - s, 1.0F, 0.0F, c);
        }
    }

    @Override
    protected void onDisable() {
        this.spots = new ArrayList<>();
    }
}
