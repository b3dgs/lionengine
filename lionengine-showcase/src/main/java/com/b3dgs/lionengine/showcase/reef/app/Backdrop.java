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
package com.b3dgs.lionengine.showcase.reef.app;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * The animated underwater background of every scene: the deep water and its reef, light beams swaying from the
 * surface, and bubbles rising; in the menu, a puffer chased by jellies along the bottom.
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so it
 * keeps moving while a game is paused, and it changes nothing of the game. The beams are drawn above the maze, faint,
 * so the light plays over everything; the bubbles under the maze walls.
 * </p>
 */
final class Backdrop
{
    /** Horizontal positions of the beams. */
    private static final int[] RAYS =
    {
        60, 190, 330, 470, 600
    };
    /** Cells across the background that sways. */
    private static final int COLUMNS = 16;
    /** Cells down the background that sways. */
    private static final int ROWS = 18;
    /** Rows of cells of the sea bed at the bottom of the background, which stays still. */
    private static final int BED = 2;
    /** Reach of the sway at the top of the sea, in pixels. */
    private static final double SWELL = 5.0;
    /** Speed of the sway, in radians per second. */
    private static final double SWELL_SPEED = 1.1;
    /** Phase of the sway from one row to the next, in radians. */
    private static final double SWELL_ROW = 0.55;
    /** Phase of the sway from one column to the next, in radians. */
    private static final double SWELL_COLUMN = 0.35;
    /** Tint of the beams. */
    private static final int RAY_TINT = 0xFFC8F0FF;
    /** Mean opacity of the beams. */
    private static final double RAY_ALPHA = 0.11;
    /** Opacity change of the beams. */
    private static final double RAY_PULSE = 0.05;
    /** Mean angle of the beams, in degrees. */
    private static final double RAY_ANGLE = 14.0;
    /** Sway of the beams, in degrees. */
    private static final double RAY_SWAY = 5.0;
    /** Horizontal scale of the beams. */
    private static final float RAY_WIDTH = 1.6F;
    /** Number of bubbles. */
    private static final int BUBBLES = 18;
    /** Height over which the bubbles rise, in pixels, more than the frame so they enter and leave out of sight. */
    private static final int BUBBLE_TRAVEL = 400;
    /** Horizontal spread of the bubbles, a prime number of pixels. */
    private static final int SPREAD = 97;
    /** Vertical spread of the bubbles, a prime number of pixels. */
    private static final int OFFSET = 53;
    /** Slowest bubble, in pixels per second. */
    private static final int SLOWEST = 13;
    /** Speed spread of the bubbles, a prime number of pixels per second. */
    private static final int SPEEDS = 37;
    /** Wobble of the bubbles, in pixels. */
    private static final double WOBBLE = 3.0;
    /** Top of the parade of the menu. */
    private static final int PARADE_Y = 316;
    /** Speed of the parade, in pixels per second. */
    private static final double PARADE_SPEED = 70.0;
    /** Distance covered by the parade before it starts again, in pixels. */
    private static final int PARADE_LOOP = 900;
    /** Gap between two actors of the parade, in pixels. */
    private static final int PARADE_GAP = 22;
    /** Jellies of the parade. */
    private static final int PARADE_JELLIES = 4;
    /** Frames per second of the animations. */
    private static final double FRAMES = 8.0;
    /** Frames of an animation. */
    private static final int FRAME_COUNT = 4;
    /** Row of the jelly sheet with the eyes. */
    private static final int EYES = 2;
    /** Frame of the eyes looking left. */
    private static final int LOOK_LEFT = 3;

    /** The images. */
    private final Assets assets;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The background, a grid which shows a picture that sways. */
    private final Mesh sea = Mesh.grid(COLUMNS, ROWS, Game.WIDTH, Game.HEIGHT);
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
     * Sways the picture of the background as weeds in the current: each vertex shows a point a little aside, more
     * toward the surface, none on the sea bed. The vertices stay in place, so that the background covers the frame.
     */
    private void swell()
    {
        for (int row = 0; row <= ROWS; row++)
        {
            final double reach = SWELL * Math.max(0, ROWS - BED - row) / (ROWS - BED);
            final double y = (double) Game.HEIGHT * row / ROWS;
            for (int column = 0; column <= COLUMNS; column++)
            {
                final double phase = time * SWELL_SPEED + row * SWELL_ROW + column * SWELL_COLUMN;
                final double x = (double) Game.WIDTH * column / COLUMNS + Math.sin(phase) * reach;
                sea.setPicture(row * (COLUMNS + 1) + column, x, y);
            }
        }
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
     * Draws the water, the bubbles and the beams.
     */
    void render()
    {
        final Image background = assets.getBackground();
        swell();
        background.draw(commands).mesh(sea, WrapMode.CLAMP).layer(Layers.BACKGROUND);
        final SpriteSheet bubbles = assets.getBubbles();
        for (int i = 0; i < BUBBLES; i++)
        {
            final double speed = (double) SLOWEST + i * SPEEDS % OFFSET;
            final double rise = (time * speed + i * OFFSET) % BUBBLE_TRAVEL;
            final double x = i * SPREAD % Game.WIDTH + Math.sin(time * 2.0 + i) * WOBBLE;
            bubbles.draw(commands, i % 2)
                   .position((float) x, (float) ((double) Game.HEIGHT + bubbles.getCellHeight() - rise))
                   .layer(Layers.BUBBLES);
        }
        final Image ray = assets.getRay();
        for (int i = 0; i < RAYS.length; i++)
        {
            final double angle = RAY_ANGLE + Math.sin(time * 0.3 + i) * RAY_SWAY;
            final double alpha = RAY_ALPHA + Math.sin(time * 0.7 + i * 1.3) * RAY_PULSE;
            ray.draw(commands)
                .position((float) RAYS[i], 0.0F)
                .pivot((float) (ray.getWidth() / 2.0), 0.0F)
                .scale(RAY_WIDTH, 1.0F)
                .rotation((float) angle)
                .tint(RAY_TINT)
                .alpha((float) alpha)
                .layer(Layers.BEAMS);
        }
    }

    /**
     * Draws the parade of the menu: a puffer swimming left, chased by jellies.
     */
    void renderParade()
    {
        final double head = Game.WIDTH - time * PARADE_SPEED % PARADE_LOOP;
        drawCell(assets.getPuffs(), getFrame(0), head, -1.0F, CommandBuffer.NO_TINT);
        final SpriteSheet jellies = assets.getJellies();
        for (int i = 0; i < PARADE_JELLIES; i++)
        {
            final double x = head + (i + 2) * PARADE_GAP;
            drawCell(jellies, getFrame(i), x, 1.0F, Palette.JELLIES[i]);
            drawCell(jellies, EYES * FRAME_COUNT + LOOK_LEFT, x, 1.0F, CommandBuffer.NO_TINT);
        }
    }

    /**
     * Draws a cell of a sheet on the parade line.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The left edge, in pixels.
     * @param mirror {@code -1} to mirror horizontally, {@code 1} otherwise.
     * @param tint The tint.
     */
    private void drawCell(SpriteSheet sheet, int cell, double x, float mirror, int tint)
    {
        final double half = sheet.getCellWidth() / 2.0;
        sheet.draw(commands, cell)
             .position((float) (x + half), (float) (PARADE_Y + half))
             .pivot((float) half, (float) half)
             .scale(mirror, 1.0F)
             .tint(tint)
             .layer(Layers.EATERS);
    }
}
