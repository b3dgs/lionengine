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
package com.b3dgs.lionengine.verification.web;

import java.util.Arrays;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.PixelSource;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A large texture, uploaded by bands of rows and whose pixels are dropped then: a few of its rows are drawn one under
 * the other, each of its own color (ADR-0641, REQ-SPRITE-024).
 */
final class LargeTexture implements PixelSource
{
    /** Side of the texture, in pixels. */
    private static final int SIDE = 1024;
    /** Rows drawn: both sides of each limit between two bands, the first and the last rows. */
    private static final int[] ROWS =
    {
        0, 255, 256, 511, 512, 767, 768, 1023
    };
    /** Width drawn, in pixels. */
    private static final int WIDTH = 4;
    /** Color of the first row. */
    private static final int COLOR = 0xFF402000;

    /** The textures. */
    private final TextureStore textures;
    /** The texture. */
    private final int texture;
    /** Times the pixels were dropped. */
    private int dropped;

    /**
     * Creates the texture.
     *
     * @param textures The textures.
     */
    LargeTexture(TextureStore textures)
    {
        super();

        this.textures = textures;
        texture = textures.createFrom(SIDE, SIDE, this);
    }

    /**
     * Draws the rows.
     *
     * @param commands The commands of the frame.
     * @param x The left side.
     * @param y The top side.
     */
    void render(CommandBuffer commands, int x, int y)
    {
        for (int i = 0; i < ROWS.length; i++)
        {
            commands.add(texture, 0, ROWS[i], WIDTH, 1).position((float) x, (float) (y + i));
        }
    }

    /**
     * Checks the rows in a frame.
     *
     * @param frame The pixels of the frame.
     * @param width The width of the frame.
     * @param x The left side.
     * @param y The top side.
     * @return The differences, empty without any.
     */
    String check(int[] frame, int width, int x, int y)
    {
        final StringBuilder errors = new StringBuilder();
        if (dropped != 1)
        {
            errors.append("dropped ").append(dropped).append(" times ");
        }
        for (int i = 0; i < ROWS.length; i++)
        {
            final int color = frame[(y + i) * width + x];
            if (color != COLOR + ROWS[i])
            {
                errors.append("row ").append(ROWS[i]).append(": ").append(Integer.toHexString(color)).append(' ');
            }
        }
        return errors.toString();
    }

    /**
     * Releases the texture.
     */
    void close()
    {
        textures.release(texture);
    }

    @Override
    public int[] getPixels()
    {
        final int[] pixels = new int[SIDE * SIDE];
        for (int row = 0; row < SIDE; row++)
        {
            Arrays.fill(pixels, row * SIDE, (row + 1) * SIDE, COLOR + row);
        }
        return pixels;
    }

    @Override
    public void dropPixels()
    {
        dropped++;
    }
}
