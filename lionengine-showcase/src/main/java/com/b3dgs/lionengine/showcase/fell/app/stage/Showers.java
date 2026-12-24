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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * What the weather carries: the rain with its splashes, the snow, which dies where it lands so that the moor stays
 * green, and the dust, which runs along the ground.
 */
final class Showers
{
    /** Group of the color of what a dust carries. */
    private static final String GUST = "gust";
    /** Bits before the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest value of a channel. */
    private static final double CHANNEL = 255.0;
    /** The color of a light without its alpha. */
    private static final int COLOR = 0xFFFFFF;
    /** Depths of the splashes of each rain, from the nearest to the farthest, in meters. */
    private static final double[][] WET =
    {
        {
            4.0, 18.0
        },
        {
            0.6, 5.0
        },
        {
            -4.0, 0.4
        }
    };
    /** Layer of each depth behind the soldiers. */
    private static final int[] LAYERS =
    {
        Layers.FAR_FALL, Layers.MIDDLE_FALL
    };
    /** Speed of the strongest wind on the rain, in meters per second. */
    private static final double RAIN_WIND = 8.5;
    /** Speed of the strongest wind on the snow, in meters per second. */
    private static final double SNOW_WIND = 3.2;
    /** Speed of the strongest wind on the grains of the dust, in meters per second. */
    private static final double GRIT_WIND = 15.0;
    /** Speed of the strongest wind on the puffs of the dust, in meters per second. */
    private static final double PUFF_WIND = 6.5;

    /** What is carried. */
    private static final Falling[] KINDS = Falling.values();

    /** The falls, in the order of the kinds. */
    private final Fall[] falls = new Fall[KINDS.length];
    /** The splashes. */
    private final Splashes splashes;
    /** The weather. */
    private final Weather weather;
    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The projection. */
    private final Projection projection;

    /**
     * Loads what falls.
     *
     * @param resources The resources of the game.
     * @param pictures The pictures.
     * @param weather The weather.
     * @param cycle The cycle of the hours.
     * @param projection The projection.
     */
    Showers(Resources resources, Pictures pictures, Weather weather, ThemeCycle cycle, Projection projection)
    {
        super();

        this.weather = weather;
        this.cycle = cycle;
        this.projection = projection;
        final SpriteSheet drop = pictures.sheet("raindrop");
        final SpriteSheet flake = pictures.sheet("snowflakes");
        final SpriteSheet grain = pictures.sheet("grit");
        final SpriteSheet puff = pictures.sheet("dust-puffs");
        for (int i = 0; i < falls.length; i++)
        {
            final Falling kind = KINDS[i];
            final SpriteSheet wet = kind.isRain() ? drop : flake;
            final SpriteSheet dry = kind.isPuff() ? puff : grain;
            falls[i] = new Fall(resources, kind, isWet(kind) ? wet : dry);
        }
        splashes = new Splashes(new Sprite(pictures.sheet("splash")));
    }

    /**
     * Tells whether a kind falls from the sky.
     *
     * @param kind The kind.
     * @return {@code true} for a rain and a snow, {@code false} for a dust.
     */
    private static boolean isWet(Falling kind)
    {
        return kind.isRain() || kind.isSnow();
    }

    /**
     * Clears the air.
     */
    void start()
    {
        for (final Fall fall : falls)
        {
            fall.clear();
        }
    }

    /**
     * Advances what falls by a step, the projection set to the camera at the end of the step.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        splashes.update(step);
        for (int i = 0; i < falls.length; i++)
        {
            final Falling kind = KINDS[i];
            falls[i].update(step, projection, getStrength(kind), weather.getWind() * getSpeed(kind));
            if (kind.isRain())
            {
                final double[] wet = WET[kind.getDepth()];
                splashes.add(falls[i].getEmitter(), wet[0], wet[1]);
            }
        }
    }

    /**
     * Returns the strength of what falls.
     *
     * @param kind What falls.
     * @return The strength, in {@code [0, 1]}.
     */
    private double getStrength(Falling kind)
    {
        final double strength;
        if (kind.isRain())
        {
            strength = weather.getRain();
        }
        else if (kind.isSnow())
        {
            strength = weather.getSnow();
        }
        else
        {
            strength = weather.getDust();
        }
        return strength;
    }

    /**
     * Returns the speed of the strongest wind on what falls.
     *
     * @param kind What falls.
     * @return The speed, in meters per second.
     */
    private static double getSpeed(Falling kind)
    {
        final double wet = kind.isRain() ? RAIN_WIND : SNOW_WIND;
        final double dry = kind.isPuff() ? PUFF_WIND : GRIT_WIND;
        return isWet(kind) ? wet : dry;
    }

    /**
     * Returns the light on what falls: that of the hour, without the shade of the weather, so that it shows. A dust
     * that ends thins out where it is, since no wind is left to carry it away.
     *
     * @param kind What falls.
     * @return The color to multiply with.
     */
    private int getTint(Falling kind)
    {
        final boolean wet = isWet(kind);
        final int hour = cycle.getTintColor(wet ? Motes.PARTICLES : GUST);
        final int light = weather.getFlash() > 0.0 ? weather.getLight() : hour;
        final double left = wet ? 1.0 : weather.getDust();
        return light & COLOR | (int) Math.rint(left * CHANNEL) << ALPHA_SHIFT;
    }

    /**
     * Draws what falls behind the soldiers, and the splashes.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param alpha The position of the frame between the last two steps.
     */
    void renderBack(CommandBuffer commands, int layer, double alpha)
    {
        splashes.render(commands, projection, layer + Layers.SPLASHES, getTint(Falling.RAIN_FAR));
        for (int i = 0; i < falls.length; i++)
        {
            final Falling kind = KINDS[i];
            if (kind.getDepth() != Falling.NEAR)
            {
                falls[i].render(commands, projection, layer + LAYERS[kind.getDepth()], getTint(kind), alpha);
            }
        }
    }

    /**
     * Draws what falls nearer than the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over the soldiers.
     * @param alpha The position of the frame between the last two steps.
     */
    void renderFront(CommandBuffer commands, int layer, double alpha)
    {
        for (int i = 0; i < falls.length; i++)
        {
            if (KINDS[i].getDepth() == Falling.NEAR)
            {
                falls[i].render(commands, projection, layer + Layers.NEAR_FALL, getTint(KINDS[i]), alpha);
            }
        }
    }

    /**
     * Counts what the falls had no room for, for the tests.
     *
     * @return The number of drops, flakes, grains and puffs dropped since the creation.
     */
    long getDropped()
    {
        long dropped = 0L;
        for (final Fall fall : falls)
        {
            dropped += fall.getEmitter().getDropped();
        }
        return dropped;
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        for (final Fall fall : falls)
        {
            fall.release();
        }
    }
}
