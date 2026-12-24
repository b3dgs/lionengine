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
 * What falls from the sky, at three depths: far, behind the soldiers, and nearer than them, where it is sparse; and the
 * splashes of the rain. The snow dies where it lands: the moor stays green.
 */
final class Showers
{
    /** The rain far, behind the soldiers and near, then the snow. */
    private static final String[] NAMES =
    {
        "rain-far", "rain-middle", "rain-near", "snow-far", "snow-middle", "snow-near"
    };
    /** Depth and density of each. */
    private static final double[][] PLACES =
    {
        {
            10.0, 1.7
        },
        {
            2.5, 0.9
        },
        {
            -2.2, 0.45
        },
        {
            10.0, 1.7
        },
        {
            2.5, 1.2
        },
        {
            -2.2, 0.6
        }
    };
    /** Room for each. */
    private static final int[] CAPACITIES =
    {
        900, 300, 128, 900, 384, 160
    };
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
    /** Number of depths. */
    private static final int DEPTHS = 3;
    /** Layer of each depth behind the soldiers. */
    private static final int[] LAYERS =
    {
        Layers.FAR_FALL, Layers.MIDDLE_FALL
    };
    /** Speed of the strongest wind on the rain, in meters per second. */
    private static final double RAIN_WIND = 8.5;
    /** Speed of the strongest wind on the snow, in meters per second. */
    private static final double SNOW_WIND = 3.2;

    /** The falls, in the order of {@link #NAMES}. */
    private final Fall[] falls = new Fall[NAMES.length];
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
        for (int i = 0; i < falls.length; i++)
        {
            falls[i] = new Fall(resources, NAMES[i], i < DEPTHS ? drop : flake, CAPACITIES[i], PLACES[i]);
        }
        splashes = new Splashes(new Sprite(pictures.sheet("splash")));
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
            final boolean rain = i < DEPTHS;
            falls[i].update(step,
                            projection,
                            rain ? weather.getRain() : weather.getSnow(),
                            weather.getWind() * (rain ? RAIN_WIND : SNOW_WIND));
            if (rain)
            {
                splashes.add(falls[i].getEmitter(), WET[i][0], WET[i][1]);
            }
        }
    }

    /**
     * Returns the light on what falls: that of the hour, without the shade of the cover, so that the rain shows on it.
     *
     * @return The color to multiply with.
     */
    private int getTint()
    {
        return weather.getFlash() > 0.0 ? weather.getLight() : cycle.getTintColor(Motes.PARTICLES);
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
        final int tint = getTint();
        splashes.render(commands, projection, layer + Layers.SPLASHES, tint);
        for (int i = 0; i < falls.length; i++)
        {
            if (i % DEPTHS < LAYERS.length)
            {
                falls[i].render(commands, projection, layer + LAYERS[i % DEPTHS], tint, alpha);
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
        final int tint = getTint();
        for (int i = DEPTHS - 1; i < falls.length; i += DEPTHS)
        {
            falls[i].render(commands, projection, layer + Layers.NEAR_FALL, tint, alpha);
        }
    }

    /**
     * Counts what the falls had no room for, for the tests.
     *
     * @return The number of drops and flakes dropped since the creation.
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
