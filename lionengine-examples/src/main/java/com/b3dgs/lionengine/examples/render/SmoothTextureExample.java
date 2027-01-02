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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;

/**
 * A detailed drawing under a zoom that is not a whole number, its texture sharp on the left and smooth on the right: at
 * a zoom of 0.75, the sharp one loses a part of its fine lines, and the smooth one keeps them all, softer
 * (ADR-0643, REQ-SPRITE-025).
 *
 * <p>
 * The sampling is chosen once, at the creation of the texture; the commands are the same for both. A texture is sharp
 * unless it asks otherwise, which suits pixel art. The drawing is a dial, rings and spokes on a transparent ground, of
 * {@link #SIZE} by {@link #SIZE} pixels: a power of two, so that the devices of OpenGL ES 2.0 and WebGL 1 reduce it
 * too. The images of files are made smooth by {@code ImageCache.setSmooth(true)} before they are loaded. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class SmoothTextureExample
{
    /** Width and height of the drawing, in pixels. */
    public static final int SIZE = 128;
    /** Distance between the left edges of the two pictures, in pixels of the zoomed view. */
    public static final int SPACING = 140;

    /** Pixels between two rings. */
    private static final int RING = 8;
    /** Number of spokes. */
    private static final int SPOKES = 24;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Color of the rings. */
    private static final int RING_COLOR = OPAQUE | 0xF0C050;
    /** Color of the spokes. */
    private static final int SPOKE_COLOR = OPAQUE | 0x50B0F0;
    /** Half a pixel. */
    private static final double HALF = 0.5;

    /**
     * Draws the dial.
     *
     * @return The pixels.
     */
    private static int[] createDial()
    {
        final int[] pixels = new int[SIZE * SIZE];
        final double center = SIZE * HALF;
        for (int i = 0; i < pixels.length; i++)
        {
            final double x = i % SIZE + HALF - center;
            final int row = i / SIZE;
            final double y = row + HALF - center;
            final double radius = Math.sqrt(x * x + y * y);
            final double turn = Math.atan2(y, x) / (2.0 * Math.PI) * SPOKES;
            final double spoke = Math.abs(turn - Math.rint(turn)) * 2.0 * Math.PI * radius / SPOKES;
            if (radius < center && radius % RING < 1.0)
            {
                pixels[i] = RING_COLOR;
            }
            else if (radius < center && spoke < HALF)
            {
                pixels[i] = SPOKE_COLOR;
            }
        }
        return pixels;
    }

    /** Texture that takes the nearest texel. */
    private final int sharp;
    /** Texture that mixes its texels. */
    private final int smooth;

    /**
     * Creates the two textures of the drawing.
     *
     * @param textures The texture store of the render backend.
     */
    public SmoothTextureExample(TextureStore textures)
    {
        final int[] pixels = createDial();
        sharp = textures.create(SIZE, SIZE, pixels);
        smooth = textures.create(SIZE, SIZE, pixels, TextureSampling.SMOOTH);
    }

    /**
     * Draws both pictures in the whole frame.
     *
     * @param commands The command buffer of the frame.
     * @param zoom The zoom of the view (positive).
     */
    public void render(CommandBuffer commands, float zoom)
    {
        commands.setViewport(new Viewport(0, 0, commands.getLogicalWidth(), commands.getLogicalHeight(), zoom));
        commands.add(sharp, 0, 0, SIZE, SIZE);
        commands.add(smooth, 0, 0, SIZE, SIZE).position(SPACING, 0.0F);
        commands.resetViewport();
    }

    /**
     * Returns the sharp texture.
     *
     * @return The texture handle.
     */
    public int getSharp()
    {
        return sharp;
    }

    /**
     * Returns the smooth texture.
     *
     * @return The texture handle.
     */
    public int getSmooth()
    {
        return smooth;
    }
}
