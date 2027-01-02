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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * Eight knights from one image: colors swapped, graded, masked or tinted.
 *
 * @since 11.0.0
 */
public final class ColorsDemo implements Demo
{
    /** Knights of a row. */
    private static final int COLUMNS = 4;
    /** Distance between two knights, in pixels. */
    private static final double COLUMN = 140.0;
    /** Distance between the rows, in pixels. */
    private static final double ROW = 134.0;
    /** Middle of the first row, in pixels. */
    private static final double FIRST_Y = 98.0;
    /** Height of the ground under a knight, in pixels. */
    private static final double FEET = 46.0;
    /** Height of a step under a knight, in pixels. */
    private static final double STEP = 8.0;
    /** Color of the background. */
    private static final int BACK = 0xFF2A3350;
    /** Color of the steps. */
    private static final int STONE = 0xFF566284;
    /** Color of a hit. */
    private static final int HIT_COLOR = 0xFFFFFF;
    /** Time of a hit, in seconds. */
    private static final double HIT_TIME = 0.15;
    /** Speed of the tints, in radians per second. */
    private static final double SPEED = 1.5;
    /** Half of the values of a channel. */
    private static final double HALF = 127.5;
    /** Bits of a channel. */
    private static final int CHANNEL = 8;
    /** Number of channels. */
    private static final int CHANNELS = 3;
    /** Time without a choice before the next way, in seconds. */
    private static final double WAIT = 6.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The ways. */
    private final Coloring[] ways = Coloring.values();
    /** The knights of each way. */
    private final Sprite[][] knights = new Sprite[ways.length][Coloring.VARIANTS];
    /** The knight in one color. */
    private final Sprite hit;
    /** The way. */
    private int way;
    /** Seconds before the end of the hit. */
    private double left;
    /** Angle of the tints, in radians. */
    private double angle;
    /** Seconds since the last choice. */
    private double idle;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ColorsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final Image knight = kit.loadImage("colors-knight");
        for (final Coloring coloring : ways)
        {
            for (int i = 0; i < Coloring.VARIANTS; i++)
            {
                knights[coloring.ordinal()][i] = bake(knight, coloring.getTransform(i));
            }
        }
        hit = bake(knight, ColorTransform.NONE.withMask(HIT_COLOR, 1.0));
    }

    /**
     * Bakes the colors of a knight.
     *
     * @param knight The image.
     * @param transform The change of colors.
     * @return The knight.
     */
    private Sprite bake(Image knight, ColorTransform transform)
    {
        final Image image = kit.getImages().bake(knight, transform);
        kit.own(image::release);
        final Sprite sprite = new Sprite(image);
        sprite.setLayer(1);
        return sprite;
    }

    /**
     * Returns the way of the colors.
     *
     * @return The way.
     */
    Coloring getWay()
    {
        return ways[way];
    }

    /**
     * Returns a color of the rainbow.
     *
     * @param turn The place in the rainbow, in radians.
     * @return The opaque color.
     */
    private static int getRainbow(double turn)
    {
        int color = 1;
        for (int i = 0; i < CHANNELS; i++)
        {
            color = color << CHANNEL | (int) (HALF + HALF * Turn.sin(turn + i * Math.TAU / CHANNELS));
        }
        return DemoKit.OPAQUE | color;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        idle += seconds;
        if (controls.wasPressed(DemoControls.FIRST) || idle >= WAIT)
        {
            idle = 0.0;
            way = (way + 1) % ways.length;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            left = HIT_TIME;
        }
        left = Math.max(0.0, left - seconds);
        angle = (angle + SPEED * seconds) % Math.TAU;
        for (int i = 0; i < Coloring.VARIANTS; i++)
        {
            knights[Coloring.TINT.ordinal()][i].setTint(getRainbow(angle + i * Math.TAU / Coloring.VARIANTS));
        }
        kit.getReport().set(0, "way", getWay().getWord());
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        for (int i = 0; i < Coloring.VARIANTS; i++)
        {
            final double x = DemoKit.WIDTH / 2.0 + (i % COLUMNS - (COLUMNS - 1) / 2.0) * COLUMN;
            final int row = i / COLUMNS;
            final double y = FIRST_Y + row * ROW;
            kit.fill(commands, 0, STONE, x - COLUMN / 2.0 + STEP, y + FEET, COLUMN - 2.0 * STEP, STEP);
            final Sprite knight = left > 0.0 ? hit : knights[way][i];
            knight.render(commands, x, y);
        }
    }
}
