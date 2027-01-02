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
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Smooth textures enlarged, drawn into and reduced, side by side in one picture that a program can check: the same on
 * every renderer (ADR-0643, REQ-SPRITE-025).
 *
 * @since 11.0.0
 */
public final class SmoothPanel
{
    /** Width of the panel in pixels. */
    public static final int WIDTH = 96;
    /** Height of the panel in pixels. */
    public static final int HEIGHT = 30;

    /** Factor of the enlarged pictures, of two texels. */
    private static final int FACTOR = 16;
    /** Height of an enlarged picture. */
    private static final int ROW = 8;
    /** Distance between the top sides of two enlarged pictures. */
    private static final int STEP = 10;
    /** Side of the reduced picture whose sides are powers of two. */
    private static final int SIDE = 64;
    /** Left side of this picture. */
    private static final int LEFT = 40;
    /** Its scale. */
    private static final float QUARTER = 0.25F;
    /** Width of the reduced picture whose sides are not powers of two. */
    private static final int ODD_WIDTH = 60;
    /** Height of this picture. */
    private static final int ODD_HEIGHT = 40;
    /** Left side of this picture. */
    private static final int ODD_LEFT = 62;
    /** Its scale. */
    private static final float HALF = 0.5F;
    /** Largest difference of a channel for the same color. */
    private static final int TOLERANCE = 8;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Color without its alpha. */
    private static final int RGB = 0xFFFFFF;
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Opaque white. */
    private static final int WHITE = BLACK | RGB;
    /** Mean of both. */
    private static final int GREY = BLACK | 0x808080;
    /** Opaque red. */
    private static final int RED = BLACK | 0xFF0000;
    /** Opaque blue. */
    private static final int BLUE = BLACK | 0x0000FF;
    /** Mean of both. */
    private static final int PURPLE = BLACK | 0x800080;

    /**
     * Returns the pixels of vertical lines of one pixel, black and white.
     *
     * @param width The width.
     * @param height The height.
     * @return The pixels.
     */
    private static int[] createLines(int width, int height)
    {
        final int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % width % 2 == 0 ? BLACK : WHITE;
        }
        return pixels;
    }

    /**
     * Checks the panel in a frame.
     *
     * @param frame The pixels of the frame.
     * @param width The width of the frame.
     * @param x The left side of the panel.
     * @param y The top side of the panel.
     * @return What is not as expected, empty when all is.
     */
    public static String check(int[] frame, int width, int x, int y)
    {
        final StringBuilder errors = new StringBuilder();
        final int origin = y * width + x;
        for (int i = 0; i < 2; i++)
        {
            final String name = i == 0 ? "enlarged" : "drawn into";
            final int middle = origin + (i * STEP + ROW / 2) * width + FACTOR;
            check(errors, name + " left", RED, frame[middle - FACTOR + 1]);
            check(errors, name + " middle", PURPLE, frame[middle]);
            check(errors, name + " right", BLUE, frame[middle + FACTOR - 2]);
        }
        for (int i = 2; i < FACTOR - 2; i++)
        {
            check(errors, "reduced", GREY, frame[origin + ROW * width + LEFT + i]);
            check(errors, "reduced, any size", GREY, frame[origin + ROW * width + ODD_LEFT + i]);
        }
        return errors.toString();
    }

    /**
     * Notes a color that is not as expected.
     *
     * @param errors What is not as expected, completed.
     * @param name What is checked.
     * @param expected The color expected.
     * @param value The color found.
     */
    private static void check(StringBuilder errors, String name, int expected, int value)
    {
        boolean valid = true;
        for (int shift = 0; shift < Integer.SIZE; shift += Byte.SIZE)
        {
            valid &= Math.abs((expected >> shift & CHANNEL) - (value >> shift & CHANNEL)) <= TOLERANCE;
        }
        if (!valid)
        {
            errors.append(name).append(": ").append(Integer.toHexString(value)).append("; ");
        }
    }

    /** Backend. */
    private final RenderBackend backend;
    /** Textures. */
    private final TextureStore textures;
    /** Page whose two texels in the middle are the picture. */
    private final int page;
    /** Texture drawn into. */
    private final int target;
    /** Lines whose sides are powers of two. */
    private final int lines;
    /** Lines whose sides are not. */
    private final int oddLines;
    /** Commands drawn into the texture. */
    private final CommandBuffer drawing = new CommandBuffer(2, 1, 1);

    /**
     * Creates the textures.
     *
     * @param backend The backend.
     */
    public SmoothPanel(RenderBackend backend)
    {
        this.backend = backend;
        textures = backend.getTextureStore();
        final int[] colors =
        {
            WHITE, RED, BLUE, WHITE
        };
        page = textures.create(colors.length, 1, colors, TextureSampling.SMOOTH);
        target = textures.createTarget(2, 1, TextureSampling.SMOOTH);
        lines = textures.create(SIDE, SIDE, createLines(SIDE, SIDE), TextureSampling.SMOOTH);
        oddLines = textures.create(ODD_WIDTH,
                                   ODD_HEIGHT,
                                   createLines(ODD_WIDTH, ODD_HEIGHT),
                                   TextureSampling.SMOOTH);
    }

    /**
     * Draws the panel.
     *
     * @param commands The commands of the frame.
     * @param x The left side.
     * @param y The top side.
     */
    public void render(CommandBuffer commands, int x, int y)
    {
        if (!backend.isDrawn(target))
        {
            drawing.clear();
            drawing.add(page, 1, 0, 2, 1);
            backend.draw(target, drawing);
        }
        final int targetY = y + STEP;
        final int linesX = x + LEFT;
        final int oddX = x + ODD_LEFT;
        commands.add(page, 1, 0, 2, 1).position((float) x, (float) y).scale(FACTOR, ROW);
        commands.add(target, 0, 0, 2, 1).position((float) x, (float) targetY).scale(FACTOR, ROW);
        commands.add(lines, 0, 0, SIDE, SIDE).position((float) linesX, (float) y).scale(QUARTER, QUARTER);
        commands.add(oddLines, 0, 0, ODD_WIDTH, ODD_HEIGHT).position((float) oddX, (float) y).scale(HALF, HALF);
    }

    /**
     * Releases the textures.
     */
    public void close()
    {
        textures.release(page);
        textures.release(target);
        textures.release(lines);
        textures.release(oddLines);
    }
}
