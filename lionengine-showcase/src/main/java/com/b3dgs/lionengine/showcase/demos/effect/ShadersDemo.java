/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.demos.effect;

import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * One sprite drawn four times: as it is, then with the shaders of a flash, of an outline and of a dissolution.
 *
 * @since 11.0.0
 */
public final class ShadersDemo implements Demo
{
    /** Colors of the shaders. */
    private static final int[] COLORS =
    {
        0xFFA030, 0x40D0FF, 0xFF4060, 0x70FF70
    };
    /** Time of a change from nothing to everything and back, in seconds. */
    private static final double PERIOD = 4.0;
    /** Speed of the change by the player, by second. */
    private static final double SPEED = 0.8;
    /** Percents. */
    private static final double PERCENT = 100.0;
    /** Scale of the sprite. */
    private static final double SCALE = 5.0;
    /** Distance between two sprites, in pixels. */
    private static final double COLUMN = 150.0;
    /** Middle of the sprites, in pixels. */
    private static final double MIDDLE_Y = 160.0;
    /** Color behind. */
    private static final int BACK = 0xFF1A2038;
    /** Color of the stage. */
    private static final int STAGE = 0xFF2C3660;
    /** Top of the stage, in pixels. */
    private static final double STAGE_Y = 214.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The sprite without a shader, then one for each. */
    private final Sprite[] sprites = new Sprite[GameShader.values().length + 1];
    /** The shaders and their values. */
    private final Material[] materials = new Material[GameShader.values().length];
    /** The time, in seconds. */
    private double time;
    /** How much of the effects is shown, from {@code 0} to {@code 1}. */
    private double amount;
    /** Whether the amount waits for the player. */
    private boolean stopped;
    /** The color. */
    private int color;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ShadersDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < sprites.length; i++)
        {
            sprites[i] = new Sprite(kit.loadImage("shaders-robot"));
            sprites[i].setScale(SCALE, SCALE);
            sprites[i].setLayer(1);
        }
        for (final GameShader shader : GameShader.values())
        {
            final Material material = shader.createMaterial(COLORS[0]);
            materials[shader.ordinal()] = material;
            sprites[shader.ordinal() + 1].setMaterial(material);
        }
    }

    /**
     * Returns how much of the effects is shown.
     *
     * @return The amount, from {@code 0} to {@code 1}.
     */
    double getAmount()
    {
        return amount;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            color = (color + 1) % COLORS.length;
            for (final Material material : materials)
            {
                GameShader.setColor(material, COLORS[color]);
            }
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            stopped = !stopped;
        }
        final double steer = controls.getSteerX();
        if (Math.abs(steer) > 0.0)
        {
            stopped = true;
            amount = Math.clamp(amount + steer * SPEED * seconds, 0.0, 1.0);
        }
        if (!stopped)
        {
            time = (time + seconds) % PERIOD;
            amount = (1.0 - Turn.cos(time / PERIOD * Math.TAU)) / 2.0;
        }
        for (final Material material : materials)
        {
            material.setValue(GameShader.AMOUNT, (float) amount);
        }
        kit.getReport().set(0, "amount", Math.round(amount * PERCENT));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        kit.fill(commands, 0, STAGE, 0.0, STAGE_Y, DemoKit.WIDTH, DemoKit.HEIGHT - STAGE_Y);
        final double first = DemoKit.WIDTH / 2.0 - (sprites.length - 1) * COLUMN / 2.0;
        for (int i = 0; i < sprites.length; i++)
        {
            sprites[i].render(commands, first + i * COLUMN, MIDDLE_Y);
        }
    }
}
