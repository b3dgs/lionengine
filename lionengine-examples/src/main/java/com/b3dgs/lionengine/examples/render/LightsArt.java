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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Draws the pixels of {@link LightsExample}: a brick wall and a ball, each with its colors and its normal map, written
 * in code so that the example needs no file (REQ-DOC-001, REQ-SPRITE-017).
 *
 * <p>
 * A normal map is an ordinary image: tangent-space normals as most 2D normal-map tools write them, red to the right,
 * green up (so toward the top of the image), blue toward the viewer, each channel {@code (n + 1) / 2 * 255}. A flat
 * surface is {@code 0x8080FF}. A game draws or loads such an image like any other; the engine imposes no file name.
 * </p>
 *
 * @since 11.0.0
 */
final class LightsArt
{
    /** Side of the wall image in pixels: two bricks wide, four bricks high. */
    static final int WALL_SIDE = 32;
    /** Side of the ball image in pixels. */
    static final int BALL_SIDE = 16;

    /** Width of a brick in pixels. */
    private static final int BRICK_WIDTH = 16;
    /** Half the width of a brick: the shift of every other row. */
    private static final int HALF_BRICK = BRICK_WIDTH / 2;
    /** Height of a brick in pixels. */
    private static final int BRICK_HEIGHT = 8;
    /** Width of the bevel of a brick in pixels. */
    private static final int BEVEL = 2;
    /** Slope of the bevel: the sine of its angle. */
    private static final double SLOPE = 0.7;
    /** Color of the mortar. */
    private static final int MORTAR = 0xFF303030;
    /** Color of the bricks, before its variation. */
    private static final int BRICK = 0xFF8A8F98;
    /** Modulo of the variation of the bricks. */
    private static final int VARIATION = 12;
    /** Color of the ball, before its shade. */
    private static final int BALL = 0xFFD0A040;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Scale from {@code [-1, 1]} to {@code [0, 255]}. */
    private static final double HALF_CHANNEL = 127.5;
    /** Largest value of a channel. */
    private static final int CHANNEL_MAX = 255;
    /** Step of the gray of the bricks between two variations. */
    private static final int GRAY_STEP = 0x010101;
    /** Half a pixel, to the center of a pixel. */
    private static final double HALF_PIXEL = 0.5;
    /** Half of the ball side, its radius in pixels. */
    private static final double RADIUS = BALL_SIDE / 2.0;

    /**
     * Creates the colors of the wall: bricks of slightly different grays set in mortar, every other row shifted by half
     * a brick.
     *
     * @return The wall, {@link #WALL_SIDE} by {@link #WALL_SIDE}.
     */
    static PixelBuffer wallColors()
    {
        final PixelBuffer pixels = new PixelBuffer(WALL_SIDE, WALL_SIDE);
        for (int y = 0; y < WALL_SIDE; y++)
        {
            for (int x = 0; x < WALL_SIDE; x++)
            {
                final int inside = brickX(x, y);
                final int shade = (x * 7 + y * 13) % VARIATION;
                pixels.setPixel(x, y, inside == 0 || y % BRICK_HEIGHT == 0 ? MORTAR : BRICK + shade * GRAY_STEP);
            }
        }
        return pixels;
    }

    /**
     * Creates the normal map of the wall: flat in the mortar and in the middle of a brick, a bevel of
     * {@value #BEVEL} pixels around each brick tilting its normal away from the middle.
     *
     * @return The normal map, {@link #WALL_SIDE} by {@link #WALL_SIDE}.
     */
    static PixelBuffer wallNormals()
    {
        final PixelBuffer pixels = new PixelBuffer(WALL_SIDE, WALL_SIDE);
        for (int y = 0; y < WALL_SIDE; y++)
        {
            for (int x = 0; x < WALL_SIDE; x++)
            {
                final int inside = brickX(x, y);
                final int row = y % BRICK_HEIGHT;
                double nx = 0.0;
                double ny = 0.0;
                if (inside != 0 && row != 0)
                {
                    nx = bevel(inside - 1, BRICK_WIDTH - 1);
                    ny = -bevel(row - 1, BRICK_HEIGHT - 1);
                }
                pixels.setPixel(x, y, encode(nx, ny));
            }
        }
        return pixels;
    }

    /**
     * Creates the colors of the ball: a disc whose shade follows its height, transparent outside.
     *
     * @return The ball, {@link #BALL_SIDE} by {@link #BALL_SIDE}.
     */
    static PixelBuffer ballColors()
    {
        final PixelBuffer pixels = new PixelBuffer(BALL_SIDE, BALL_SIDE);
        for (int y = 0; y < BALL_SIDE; y++)
        {
            for (int x = 0; x < BALL_SIDE; x++)
            {
                final double nx = ballX(x);
                final double ny = ballY(y);
                final double squared = nx * nx + ny * ny;
                final int color = squared < 1.0 ? shade(BALL, Math.sqrt(1.0 - squared)) : 0;
                pixels.setPixel(x, y, color);
            }
        }
        return pixels;
    }

    /**
     * Creates the normal map of the ball: a sphere, flat outside its disc.
     *
     * @return The normal map, {@link #BALL_SIDE} by {@link #BALL_SIDE}.
     */
    static PixelBuffer ballNormals()
    {
        final PixelBuffer pixels = new PixelBuffer(BALL_SIDE, BALL_SIDE);
        for (int y = 0; y < BALL_SIDE; y++)
        {
            for (int x = 0; x < BALL_SIDE; x++)
            {
                final double nx = ballX(x);
                final double ny = ballY(y);
                final boolean inside = nx * nx + ny * ny < 1.0;
                pixels.setPixel(x, y, inside ? encode(nx, ny) : encode(0.0, 0.0));
            }
        }
        return pixels;
    }

    /**
     * Encodes a normal as the pixel of a normal map: the third component is the one making the vector of length one.
     *
     * @param nx The component to the right, in {@code [-1, 1]}.
     * @param ny The component up, in {@code [-1, 1]}.
     * @return The pixel, {@code 0xAARRGGBB}, opaque.
     */
    static int encode(double nx, double ny)
    {
        final double nz = Math.sqrt(Math.max(0.0, 1.0 - nx * nx - ny * ny));
        return OPAQUE | channel(nx) << RED_SHIFT | channel(ny) << GREEN_SHIFT | channel(nz);
    }

    /**
     * Returns the position inside the brick of a column, in pixels from its left edge, the rows alternately shifted by
     * half a brick.
     *
     * @param x The column of the wall image.
     * @param y The row of the wall image.
     * @return The position, {@code 0} on the mortar of the joint.
     */
    private static int brickX(int x, int y)
    {
        final int shift = y / BRICK_HEIGHT % 2 * HALF_BRICK;
        return (x + shift) % BRICK_WIDTH;
    }

    /**
     * Returns the horizontal part of the normal of a bevel: negative at the near edge, positive at the far one, zero in
     * the middle.
     *
     * @param offset The position inside the brick, from {@code 0}.
     * @param last The last position inside the brick.
     * @return The component of the normal, from {@code -SLOPE} to {@code SLOPE}.
     */
    private static double bevel(int offset, int last)
    {
        double slope = 0.0;
        if (offset < BEVEL)
        {
            slope = -SLOPE;
        }
        else if (offset > last - BEVEL)
        {
            slope = SLOPE;
        }
        return slope;
    }

    /**
     * Returns a column of the ball in units of its radius from its center.
     *
     * @param x The column.
     * @return The offset, in {@code [-1, 1[}.
     */
    private static double ballX(int x)
    {
        return (x + HALF_PIXEL - RADIUS) / RADIUS;
    }

    /**
     * Returns a row of the ball in units of its radius from its center, up being positive.
     *
     * @param y The row.
     * @return The offset, in {@code ]-1, 1]}.
     */
    private static double ballY(int y)
    {
        return -(y + HALF_PIXEL - RADIUS) / RADIUS;
    }

    /**
     * Darkens a color.
     *
     * @param color The color, {@code 0xAARRGGBB}.
     * @param factor The factor, in {@code [0, 1]}.
     * @return The color, with the same alpha.
     */
    private static int shade(int color, double factor)
    {
        final int red = (int) ((color >> RED_SHIFT & CHANNEL_MAX) * factor);
        final int green = (int) ((color >> GREEN_SHIFT & CHANNEL_MAX) * factor);
        final int blue = (int) ((color & CHANNEL_MAX) * factor);
        return OPAQUE | red << RED_SHIFT | green << GREEN_SHIFT | blue;
    }

    /**
     * Encodes a component of a normal as a channel.
     *
     * @param component The component, in {@code [-1, 1]}.
     * @return The channel, in {@code [0, 255]}.
     */
    private static int channel(double component)
    {
        return (int) Math.round((component + 1.0) * HALF_CHANNEL);
    }

    /**
     * Private constructor.
     */
    private LightsArt()
    {
        throw new UnsupportedOperationException();
    }
}
