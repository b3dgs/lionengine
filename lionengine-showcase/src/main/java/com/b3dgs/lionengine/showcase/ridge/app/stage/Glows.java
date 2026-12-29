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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.CropData;
import com.b3dgs.lionengine.showcase.ridge.Flying;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The lights of the stage, drawn as a round glow added to the picture: a flash on each blast, wide as it, the spark of
 * the fuse of a chestnut and, on the bluffs by night, a lantern on each cart.
 */
final class Glows
{
    /** Flashes at once. */
    static final int FLASHES = 8;
    /** Time of a flash, in seconds. */
    static final double FLASH_TIME = 0.4;

    /** Width of a flash for a meter of the radius of the blast, in meters. */
    private static final double FLASH_WIDTH = 5.0;
    /** Opacity of a flash that starts. */
    private static final double FLASH_ALPHA = 0.8;
    /** Color of a flash. */
    private static final int FLASH_COLOR = 0xFFFFC070;
    /** Width of the light of a lantern, in meters. */
    private static final double LANTERN_WIDTH = 3.4;
    /** Height of a lantern over the ground, in meters. */
    private static final double LANTERN_Y = 0.55;
    /** Opacity of a lantern. */
    private static final double LANTERN_ALPHA = 0.36;
    /** Color of a lantern. */
    private static final int LANTERN_COLOR = 0xFFFFB050;
    /** Width of the spark of a fuse that starts, in meters. */
    private static final double SPARK_WIDTH = 0.8;
    /** Width the spark gains until the burst, in meters. */
    private static final double SPARK_GROWTH = 1.4;
    /** Opacity of a spark. */
    private static final double SPARK_ALPHA = 0.85;
    /** Color of a spark. */
    private static final int SPARK_COLOR = 0xFFFFE070;
    /** Speed of the flicker of a flame, in radians per second. */
    private static final double FLICKER = 17.0;
    /** Second speed of the flicker, in radians per second. */
    private static final double FLICKER_FAST = 41.0;
    /** Part of the light that flickers. */
    private static final double FLICKER_PART = 0.08;

    /** The round light. */
    private final Image glow;
    /** Numbers of the chestnut. */
    private final CropData chestnut;
    /** Horizontal place of each flash, in meters. */
    private final double[] xs = new double[FLASHES];
    /** Vertical place of each flash, in meters. */
    private final double[] ys = new double[FLASHES];
    /** Width of each flash, in meters. */
    private final double[] widths = new double[FLASHES];
    /** Time left to each flash, in seconds. */
    private final double[] lefts = new double[FLASHES];
    /** The next flash. */
    private int next;
    /** Time of the flames, in seconds. */
    private double time;

    /**
     * Creates the lights.
     *
     * @param glow The round light.
     * @param chestnut The numbers of the chestnut.
     */
    Glows(Image glow, CropData chestnut)
    {
        super();

        this.glow = glow;
        this.chestnut = chestnut;
    }

    /**
     * Puts the flashes out.
     */
    void start()
    {
        for (int i = 0; i < FLASHES; i++)
        {
            lefts[i] = 0.0;
        }
    }

    /**
     * Lights a blast.
     *
     * @param radius Its radius, in meters.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void flash(double radius, double x, double y)
    {
        xs[next] = x;
        ys[next] = y;
        widths[next] = radius * FLASH_WIDTH;
        lefts[next] = FLASH_TIME;
        next = (next + 1) % FLASHES;
    }

    /**
     * Lets the flashes fade.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
        for (int i = 0; i < FLASHES; i++)
        {
            lefts[i] = Math.max(0.0, lefts[i] - stepSeconds);
        }
    }

    /**
     * Draws the lights, in the viewport of the world.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void render(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        for (int i = 0; i < FLASHES; i++)
        {
            if (lefts[i] > 0.0)
            {
                final double part = lefts[i] / FLASH_TIME;
                draw(commands, lens, xs[i], ys[i], widths[i], FLASH_ALPHA * part * part, FLASH_COLOR);
            }
        }
        if (match.getLandscape() == Landscape.BLUFFS)
        {
            renderLanterns(commands, lens, match, alpha);
        }
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            if (flying.getCrop() == Crop.CHESTNUT)
            {
                final double width = SPARK_WIDTH + SPARK_GROWTH * flying.getFuse(chestnut);
                final double light = SPARK_ALPHA * getFlicker(i);
                draw(commands, lens, flying.getX(alpha), flying.getY(alpha), width, light, SPARK_COLOR);
            }
        }
    }

    /**
     * Draws the lantern of each living cart.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    private void renderLanterns(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            if (cart.isAlive())
            {
                final double y = cart.getY(alpha) + LANTERN_Y;
                final double light = LANTERN_ALPHA * getFlicker(i);
                draw(commands, lens, cart.getX(alpha), y, LANTERN_WIDTH, light, LANTERN_COLOR);
            }
        }
    }

    /**
     * Returns the part of its light a flame gives now.
     *
     * @param rank The rank of the flame, so that two do not flicker together.
     * @return The part, near {@code 1}.
     */
    private double getFlicker(int rank)
    {
        return 1.0 - FLICKER_PART + FLICKER_PART * Math.sin(time * FLICKER + rank) * Math.cos(time * FLICKER_FAST);
    }

    /**
     * Draws a light.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param width The width, in meters.
     * @param light The opacity.
     * @param color The color.
     */
    private void draw(CommandBuffer commands, Lens lens, double x, double y, double width, double light, int color)
    {
        final float scale = (float) (width * Lens.PIXELS / glow.getWidth());
        glow.draw(commands)
            .pivot((float) (glow.getWidth() / 2.0), (float) (glow.getHeight() / 2.0))
            .position((float) lens.toMapX(x), (float) lens.toMapY(y))
            .scale(scale, scale)
            .tint(color)
            .alpha((float) light)
            .blend(BlendMode.ADDITIVE)
            .layer(StageLayers.AIR);
    }
}
