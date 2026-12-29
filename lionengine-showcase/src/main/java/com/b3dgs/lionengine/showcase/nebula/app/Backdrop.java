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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;

/**
 * The background of every scene: the nebula, far stars and near stars, each a {@link ParallaxLayer} of an image the
 * size of the frame, repeated side by side and drifting to the left, faster the nearer it is, so the moth seems to fly
 * to the right. Over and under the frame, where only the corners of a turned view look, the stars go on and the nebula
 * is its own reflection, since its top and its bottom do not meet.
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so the
 * sky keeps drifting at its speed in a pause and in the slow motion of a hit, and it changes nothing of the game.
 * </p>
 */
final class Backdrop
{
    /** Drift of each layer, in pixels per second, to the left. */
    private static final double[] DRIFTS =
    {
        -6.0, -22.0, -64.0
    };

    /** The nebula, the image of the farthest layer. */
    private final Image nebula;
    /** The layers, from the farthest. */
    private final ParallaxLayer[] layers = new ParallaxLayer[DRIFTS.length];
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** Time, in seconds. */
    private double time;

    /**
     * Creates the background.
     *
     * @param assets The images.
     * @param commands The render commands of the frame.
     */
    Backdrop(Assets assets, CommandBuffer commands)
    {
        this.commands = commands;
        nebula = assets.getLayer(0);
        for (int i = 0; i < layers.length; i++)
        {
            layers[i] = new ParallaxLayer(assets.getLayer(i));
            layers[i].setDrift(DRIFTS[i], 0.0);
            layers[i].setLayer(i);
            layers[i].setRepeat(true, i > 0);
        }
    }

    /**
     * Advances the drift.
     *
     * @param seconds The time of the frame, in seconds.
     */
    void advance(double seconds)
    {
        time += seconds;
        for (final ParallaxLayer layer : layers)
        {
            layer.update(seconds);
        }
    }

    /**
     * Returns the time of the background.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Draws the background, for a view that does not turn.
     */
    void render()
    {
        render(0, 0);
    }

    /**
     * Draws the background over the frame and a margin around it, which the corners of a turned view show.
     *
     * @param marginX The pixels also covered on the left and on the right.
     * @param marginY The pixels also covered over and under.
     */
    void render(int marginX, int marginY)
    {
        for (final ParallaxLayer layer : layers)
        {
            layer.render(commands, 0.0, 0.0, Game.WIDTH, Game.HEIGHT, marginX, marginY);
        }
        if (marginY > 0)
        {
            reflect(marginX, -Game.HEIGHT);
            reflect(marginX, Game.HEIGHT);
        }
    }

    /**
     * Draws the nebula upside down, side by side with its drift.
     *
     * @param marginX The pixels also covered on the left and on the right.
     * @param top The top edge, in pixels.
     */
    private void reflect(int marginX, int top)
    {
        final int width = nebula.getWidth();
        final int height = nebula.getHeight();
        final int drift = Math.floorMod((int) Math.floor(time * DRIFTS[0]), width);
        for (int left = drift - width; left < Game.WIDTH + marginX; left += width)
        {
            commands.add(nebula.getTexture(), 0, 0, width, height)
                    .pivot((float) (width / 2.0), (float) (height / 2.0))
                    .position((float) (left + width / 2.0), (float) (top + height / 2.0))
                    .scale(1.0F, -1.0F)
                    .layer(0);
        }
    }
}
