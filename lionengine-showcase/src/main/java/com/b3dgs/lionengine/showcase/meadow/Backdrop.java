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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The sunny background of every scene, in parallax: the sky, far mountains, drifting clouds, green hills and the edge
 * of a forest, each layer scrolling slower the farther it is; in the menu, the fox running from a hedgehog along the
 * bottom.
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so the
 * clouds keep drifting while a game is paused, and it changes nothing of the game. Each scrolling layer is an image the
 * width of the frame, drawn twice side by side.
 * </p>
 */
final class Backdrop
{
    /** Layer of the sky. */
    private static final int SKY_LAYER = 0;
    /** Layer of the clouds and the mountains. */
    private static final int FAR_LAYER = 1;
    /** Layer of the hills and the trees. */
    private static final int NEAR_LAYER = 2;
    /** Top of the mountains, of the hills and of the trees, in pixels. */
    private static final int[] TOPS =
    {
        0, 150, 200, 250
    };
    /** Part of the scroll of the camera followed by the mountains, the hills and the trees. */
    private static final double[] PARALLAX =
    {
        0.0, 0.1, 0.25, 0.5
    };
    /** Horizontal places of the clouds, in pixels, over a loop of {@value #CLOUD_LOOP}. */
    private static final int[] CLOUD_X =
    {
        20, 190, 330, 470, 610, 760
    };
    /** Heights of the clouds, in pixels. */
    private static final int[] CLOUD_Y =
    {
        40, 90, 25, 70, 50, 105
    };
    /** Width of the loop of the clouds, in pixels. */
    private static final int CLOUD_LOOP = 840;
    /** Drift of the clouds, in pixels per second. */
    private static final double CLOUD_DRIFT = 7.0;
    /** Part of the scroll of the camera followed by the clouds. */
    private static final double CLOUD_PARALLAX = 0.05;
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
    }

    /**
     * Advances the animation.
     *
     * @param seconds The time since the last frame, in seconds.
     */
    void advance(double seconds)
    {
        time += seconds;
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
        final Image sky = assets.getLayer(0);
        commands.add(sky.getTexture(), 0, 0, sky.getWidth(), sky.getHeight()).layer(SKY_LAYER);
        for (int i = 1; i < TOPS.length; i++)
        {
            final Image layer = assets.getLayer(i);
            final int offset = (int) Math.floor(scroll * PARALLAX[i]) % layer.getWidth();
            for (int copy = 0; copy < 2; copy++)
            {
                final int x = copy * layer.getWidth() - offset;
                commands.add(layer.getTexture(), 0, 0, layer.getWidth(), layer.getHeight())
                        .position((float) x, (float) TOPS[i])
                        .layer(i == 1 ? FAR_LAYER : NEAR_LAYER);
            }
        }
        final SpriteSheet clouds = assets.getClouds();
        final double shift = time * CLOUD_DRIFT + scroll * CLOUD_PARALLAX;
        for (int i = 0; i < CLOUD_X.length; i++)
        {
            final int x = Math.floorMod((int) (CLOUD_X[i] - shift), CLOUD_LOOP) - clouds.getCellWidth();
            final int cell = i % clouds.getCellCount();
            commands.add(clouds.getImage().getTexture(),
                         clouds.getCellX(cell),
                         clouds.getCellY(cell),
                         clouds.getCellWidth(),
                         clouds.getCellHeight())
                    .position((float) x, (float) CLOUD_Y[i])
                    .layer(FAR_LAYER);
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
