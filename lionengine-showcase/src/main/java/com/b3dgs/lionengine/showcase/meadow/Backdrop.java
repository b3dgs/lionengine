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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The sunny background of every scene, in parallax: the sky, far mountains, drifting clouds, green hills and the edge
 * of a forest, each layer scrolling slower the farther it is; in the menu, the fox running from a hedgehog along the
 * bottom.
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so the
 * clouds keep drifting while a game is paused, and it changes nothing of the game. Each layer is a
 * {@link ParallaxLayer} of an image the width of the frame, repeated side by side (ADR-0135).
 * </p>
 */
final class Backdrop
{
    /** Render layer of the sky. */
    private static final int SKY_LAYER = 0;
    /** Render layer of the mountains and the clouds. */
    private static final int FAR_LAYER = 1;
    /** Render layer of the hills and the trees. */
    private static final int NEAR_LAYER = 2;
    /** Render layer of each image, from the farthest: sky, mountains, clouds, hills, trees. */
    private static final int[] RENDER_LAYERS =
    {
        SKY_LAYER, FAR_LAYER, FAR_LAYER, NEAR_LAYER, NEAR_LAYER
    };
    /** Top of each image, in pixels. */
    private static final double[] TOPS =
    {
        0.0, 150.0, 20.0, 200.0, 250.0
    };
    /** Part of the scroll of the camera followed by each image. */
    private static final double[] PARALLAX =
    {
        0.0, 0.1, 0.05, 0.25, 0.5
    };
    /** Drift of the clouds, in pixels per second, to the left. */
    private static final double CLOUD_DRIFT = -7.0;
    /** Index of the clouds. */
    private static final int CLOUDS = 2;
    /** Frames per second of the animations. */
    private static final double FRAMES = 10.0;
    /** Frames of an animation. */
    private static final int FRAME_COUNT = 4;
    /** Bottom of the parade of the menu, in pixels. */
    private static final int PARADE_Y = 318;
    /** Speed of the parade, in pixels per second. */
    private static final double PARADE_SPEED = 90.0;
    /** Distance covered by the parade before it starts again, in pixels. */
    private static final int PARADE_LOOP = 1000;
    /** Distance of the hedgehog behind the fox, in pixels. */
    private static final int PARADE_GAP = 70;
    /** Layer of the parade. */
    private static final int PARADE_LAYER = 8;

    /** The images. */
    private final Assets assets;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The layers, from the farthest. */
    private final ParallaxLayer[] layers = new ParallaxLayer[RENDER_LAYERS.length];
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
        this.assets = assets;
        this.commands = commands;
        for (int i = 0; i < layers.length; i++)
        {
            layers[i] = new ParallaxLayer(assets.getLayer(i));
            layers[i].setFactor(PARALLAX[i], 0.0);
            layers[i].setOffset(0.0, TOPS[i]);
            layers[i].setLayer(RENDER_LAYERS[i]);
        }
        layers[0].setRepeat(false, false);
        layers[CLOUDS].setDrift(CLOUD_DRIFT, 0.0);
    }

    /**
     * Advances the animation.
     *
     * @param seconds The time since the last frame, in seconds.
     */
    void advance(double seconds)
    {
        time += seconds;
        layers[CLOUDS].advance(seconds);
    }

    /**
     * Returns the time of the animation.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Returns the frame of a looping animation of four frames.
     *
     * @param offset An offset, so that animations of several objects differ.
     * @return The frame, in {@code [0, 4)}.
     */
    int getFrame(int offset)
    {
        return (int) (time * FRAMES + offset) % FRAME_COUNT;
    }

    /**
     * Draws the background.
     *
     * @param scroll The left edge of the view, in pixels from the start of the level.
     */
    void render(double scroll)
    {
        for (final ParallaxLayer layer : layers)
        {
            layer.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        }
    }

    /**
     * Draws the parade of the menu: the fox running right, a hedgehog after it.
     */
    void renderParade()
    {
        final double head = time * PARADE_SPEED % PARADE_LOOP - Assets.CELL;
        drawCell(assets.getFox(), FRAME_COUNT + getFrame(0), head, 1.0F);
        drawCell(assets.getMonsters(), getFrame(1), head - PARADE_GAP, -1.0F);
    }

    /**
     * Draws a cell of a sheet on the parade line.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The left edge, in pixels.
     * @param mirror {@code -1} to mirror horizontally, {@code 1} otherwise.
     */
    private void drawCell(SpriteSheet sheet, int cell, double x, float mirror)
    {
        final int size = sheet.getCellWidth();
        final double half = size / 2.0;
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(cell), sheet.getCellY(cell), size, size)
                .position((float) (x + half), (float) (PARADE_Y - half))
                .pivot((float) half, (float) half)
                .scale(mirror, 1.0F)
                .layer(PARADE_LAYER);
    }
}
