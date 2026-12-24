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
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The fog, and the haze of a dust: veils before the far things, thicker with the distance, and banks that drift, one
 * far, one low behind the soldiers and a thin one on the ground before them. It thins around the fight: the soldiers
 * have nothing before them but that last one, under their knees.
 */
final class Haze
{
    /** Group of the color of the fog. */
    private static final String FOG = "fog";
    /** Group of the color of the dust. */
    private static final String DUST = "dust";

    /** Columns of the picture of a veil. */
    private static final double COLUMNS = 4.0;
    /** First line of the veil before the hills and the forest. */
    private static final double MIDDLE_TOP = 96.0;
    /** Strength in a dust, for that in a fog, of the veil before the mountains. */
    private static final double FAR_DUST = 0.84;
    /** The same of the veil before the forest. */
    private static final double MIDDLE_DUST = 0.72;
    /** Distance, line of the foot at the closest view, and strength in a fog then in a dust, of each bank. */
    private static final double[][] BANKS =
    {
        {
            34.0, 246.0, 0.85, 0.60
        },
        {
            15.0, 292.0, 0.42, 0.34
        },
        {
            8.2, 356.0, 0.22, 0.16
        }
    };
    /** Place of the strength in a dust in them. */
    private static final int IN_DUST = 3;
    /** First column of each bank: no two look alike. */
    private static final double[] SHIFTS =
    {
        0.0, -410.0, -730.0
    };
    /** Speed of each bank in a still air, in pixels per second. */
    private static final double[] DRIFTS =
    {
        5.0, -8.0, 12.0
    };
    /** Speed the strongest wind adds to each, in pixels per second. */
    private static final double[] GALES =
    {
        90.0, 260.0, 420.0
    };
    /** Height of the knees of the soldiers, in meters. */
    private static final double KNEES = 0.45;
    /** Bits before the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest value of a channel. */
    private static final double CHANNEL = 255.0;
    /** Bits of a channel. */
    private static final int BITS = 8;
    /** Mask of a channel. */
    private static final int MASK = 0xFF;

    /** The weather. */
    private final Weather weather;
    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The projection. */
    private final Projection projection;
    /** The veil before the sky and the mountains. */
    private final Sprite farVeil;
    /** The veil before the hills and the forest. */
    private final Sprite middleVeil;
    /** The banks, from the farthest to the nearest. */
    private final ParallaxLayer[] drifting = new ParallaxLayer[BANKS.length];
    /** Height of a bank, in pixels. */
    private final int height;
    /** Color of the haze at a frame, without its alpha. */
    private int color;

    /**
     * Loads the haze.
     *
     * @param pictures The pictures.
     * @param weather The weather.
     * @param cycle The cycle of the hours.
     * @param projection The projection.
     */
    Haze(Pictures pictures, Weather weather, ThemeCycle cycle, Projection projection)
    {
        super();

        this.weather = weather;
        this.cycle = cycle;
        this.projection = projection;
        farVeil = veil(pictures, "veil-far");
        middleVeil = veil(pictures, "veil-near");
        final Image mist = pictures.load("mist");
        height = mist.getHeight();
        for (int i = 0; i < drifting.length; i++)
        {
            drifting[i] = new ParallaxLayer(mist);
        }
    }

    /**
     * Loads a veil as wide as the frame.
     *
     * @param pictures The pictures.
     * @param name The name of its file.
     * @return The veil, placed by its upper left corner.
     */
    private static Sprite veil(Pictures pictures, String name)
    {
        final Sprite veil = pictures.light(name);
        veil.setPivot(0.0, 0.0);
        veil.setScale(StageCamera.WIDTH / COLUMNS, 1.0);
        return veil;
    }

    /**
     * Moves the banks with the wind.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (int i = 0; i < drifting.length; i++)
        {
            drifting[i].setDrift(DRIFTS[i] + GALES[i] * weather.getWind() * weather.getDust(), 0.0);
            drifting[i].update(step);
        }
    }

    /**
     * Tells whether there is a haze.
     *
     * @return {@code true} in a fog and in a dust.
     */
    private boolean isThere()
    {
        return weather.getFog() + weather.getDust() > 0.0;
    }

    /**
     * Draws what is behind the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     */
    void renderBack(CommandBuffer commands, int layer)
    {
        if (isThere())
        {
            color = mix(cycle.getTintColor(FOG), cycle.getTintColor(DUST));
            renderVeil(commands, farVeil, FAR_DUST, layer + Layers.FAR_HAZE, 0.0);
            renderVeil(commands, middleVeil, MIDDLE_DUST, layer + Layers.MIDDLE_HAZE, MIDDLE_TOP);
            renderBank(commands, 0, layer + Layers.MIDDLE_HAZE, 0.0);
            renderBank(commands, 1, layer + Layers.LOW_HAZE, 0.0);
        }
    }

    /**
     * Draws what is before the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over them.
     */
    void renderFront(CommandBuffer commands, int layer)
    {
        if (isThere())
        {
            // A bank keeps its height in pixels: as the camera pulls back, that one goes down with the knees.
            final int index = BANKS.length - 1;
            final double lower = projection.toScreenY(KNEES, 0.0) - getTop(index);
            renderBank(commands, index, layer + Layers.NEAR_HAZE, Math.max(0.0, lower));
        }
    }

    /**
     * Mixes the color of the fog and that of the dust, for a weather that turns into the other.
     *
     * @param fog The first color.
     * @param dust The second one.
     * @return The color, without its alpha.
     */
    private int mix(int fog, int dust)
    {
        final double part = weather.getDust() / (weather.getFog() + weather.getDust());
        int mixed = 0;
        for (int shift = 2 * BITS; shift >= 0; shift -= BITS)
        {
            final double first = fog >> shift & MASK;
            final double second = dust >> shift & MASK;
            mixed |= (int) Math.rint(first + (second - first) * part) << shift;
        }
        return mixed;
    }

    /**
     * Draws a veil.
     *
     * @param commands The render commands.
     * @param veil The veil.
     * @param dusty Its strength in a dust, for that in a fog.
     * @param layer Its layer.
     * @param top Its first line.
     */
    private void renderVeil(CommandBuffer commands, Sprite veil, double dusty, int layer, double top)
    {
        veil.setTint(Argb.OPAQUE | color);
        veil.setAlpha(Math.min(1.0, weather.getFog() + weather.getDust() * dusty));
        veil.setLayer(layer);
        veil.render(commands, 0.0, top);
    }

    /**
     * Returns how far under the horizon the projection draws the ground at a distance.
     *
     * @param distance The distance, in meters.
     * @return The drop, in pixels.
     */
    private double getDrop(double distance)
    {
        return StageCamera.EYE / distance * StageCamera.DISTANCE * projection.getPixelsPerUnit();
    }

    /**
     * Returns the distance of a bank from the camera.
     *
     * @param index The bank.
     * @return The distance, in meters.
     */
    private double getDistance(int index)
    {
        return Math.max(1.0, BANKS[index][0] - projection.getCameraZ() - StageCamera.DISTANCE);
    }

    /**
     * Returns the line of the top of a bank, which follows the ground at its distance.
     *
     * @param index The bank.
     * @return The line.
     */
    private double getTop(int index)
    {
        final double[] place = BANKS[index];
        return place[1] - height + getDrop(getDistance(index)) - getDrop(place[0]);
    }

    /**
     * Draws a bank at its distance.
     *
     * @param commands The render commands.
     * @param index The bank.
     * @param layer Its layer.
     * @param lower The lines to lower it by.
     */
    private void renderBank(CommandBuffer commands, int index, int layer, double lower)
    {
        final double[] place = BANKS[index];
        final double strength = Math.min(1.0, weather.getFog() * place[2] + weather.getDust() * place[IN_DUST]);
        final double distance = getDistance(index);
        // The projection adds the drop of the ground at the distance to the offset, from the middle of the frame.
        final double middle = StageCamera.HORIZON - StageCamera.HEIGHT / 2.0;
        final ParallaxLayer bank = drifting[index];
        bank.setOffset(SHIFTS[index], getTop(index) + lower - getDrop(distance) - middle);
        bank.setTint((int) Math.rint(strength * CHANNEL) << ALPHA_SHIFT | color);
        bank.setLayer(layer);
        bank.render(commands, projection, distance);
    }
}
