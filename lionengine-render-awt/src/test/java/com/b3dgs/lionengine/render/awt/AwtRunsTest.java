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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests of the runs of equal texels {@link AwtScaled} lays at once in a tinted or faded entry: at its own size, scaled,
 * mirrored, rotated or cut by a viewport, each pixel has the color Java2D gives it, whatever the length of the run
 * and its place in the row (ADR-0253, ADR-0300, ADR-0302, REQ-PERF-001).
 *
 * <p>
 * Each comparison draws the same commands on two frames, one of them with the entries left to Java2D
 * ({@link AwtFrame#setEntryLoop(boolean)}). The scales and the places are chosen so that no pixel center is on a texel
 * boundary.
 * </p>
 */
final class AwtRunsTest
{
    /** Logical frame width. */
    private static final int WIDTH = 240;
    /** Logical frame height. */
    private static final int HEIGHT = 60;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Lengths of the runs, around the shortest one laid at once and around the texels laid between two looks. */
    private static final int[] LENGTHS =
    {
        1, 2, 3, 4, 5, 8, 17, 63, 64, 65
    };
    /** Alphas of the texels. */
    private static final int[] ALPHAS =
    {
        0, 1, 2, 90, 149, 254, 255
    };
    /** Opacities of the entries. */
    private static final float[] OPACITIES =
    {
        1.0F, 0.5F, 0.25F, 0.002F
    };
    /** Tints of the entries. */
    private static final int[] TINTS =
    {
        CommandBuffer.NO_TINT, 0xFFC08040, 0xB4C8D2DC, 0x40336699
    };

    /**
     * Returns the colors of a frame.
     *
     * @param frame The frame.
     * @return The colors, row-major.
     */
    private static int[] colors(AwtFrame frame)
    {
        final int[] pixels = ((DataBufferInt) frame.getImage().getRaster().getDataBuffer()).getData();
        return Arrays.stream(pixels).map(pixel -> pixel & RGB).toArray();
    }

    /** Random source. */
    private final SplittableRandom random = new SplittableRandom(20261225L);
    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame drawing the entries by the loop. */
    private final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Frame drawing the entries by Java2D. */
    private final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);

    /**
     * Creates the test with its second frame leaving the entries to Java2D.
     */
    AwtRunsTest()
    {
        super();

        java2d.setEntryLoop(false);
    }

    /**
     * Returns a random texel, of one of the alphas of the test.
     *
     * @return The texel.
     */
    private int texel()
    {
        return ALPHAS[random.nextInt(ALPHAS.length)] << 24 | random.nextInt(1 << 24);
    }

    /**
     * Creates a texture of runs of the lengths of the test in a random order, that go on from a row to the next.
     *
     * @param width The width of the texture.
     * @param height The height of the texture.
     * @return The texture handle.
     */
    private int runs(int width, int height)
    {
        final int[] argb = new int[width * height];
        int start = 0;
        while (start < argb.length)
        {
            final int end = Math.min(argb.length, start + LENGTHS[random.nextInt(LENGTHS.length)]);
            Arrays.fill(argb, start, end, texel());
            start = end;
        }
        return textures.create(width, height, argb);
    }

    /**
     * Creates a texture of random texels, each row of one color.
     *
     * @param width The width of the texture.
     * @param height The height of the texture.
     * @return The texture handle.
     */
    private int rows(int width, int height)
    {
        final int[] argb = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            Arrays.fill(argb, y * width, (y + 1) * width, texel());
        }
        return textures.create(width, height, argb);
    }

    /**
     * Draws an entry over a background with each tint and each opacity, in the whole frame then in a viewport that cuts
     * its rows on both sides, and checks that it changes the frame and that every pixel is the one of Java2D.
     *
     * @param texture The texture, drawn whole.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param scaleX The horizontal scale.
     * @param scaleY The vertical scale.
     * @param rotation The rotation, in degrees.
     */
    private void compare(int texture, float x, float y, float scaleX, float scaleY, float rotation)
    {
        final int[] argb = new int[WIDTH * HEIGHT];
        Arrays.setAll(argb, i -> 0xFF000000 | random.nextInt(1 << 24));
        final int background = textures.create(WIDTH, HEIGHT, argb);
        for (int i = 0; i < 2 * TINTS.length * OPACITIES.length; i++)
        {
            final int tint = TINTS[i / 2 % TINTS.length];
            final float opacity = OPACITIES[i / 2 / TINTS.length];
            commands.clear();
            commands.resetViewport();
            commands.add(background, 0, 0, WIDTH, HEIGHT);
            if (i % 2 == 1)
            {
                commands.setViewport(new Viewport(7, 3, WIDTH - 20, HEIGHT - 9));
            }
            commands.add(texture, 0, 0, textures.getWidth(texture), textures.getHeight(texture))
                    .position(x, y)
                    .scale(scaleX, scaleY)
                    .rotation(rotation)
                    .tint(tint)
                    .alpha(opacity);

            looped.draw(commands, textures);
            java2d.draw(commands, textures);

            final int[] drawn = colors(looped);
            final String label = "Tint " + Integer.toHexString(tint) + ", opacity " + opacity + ", viewport " + i % 2;
            assertArrayEquals(colors(java2d), drawn, label);
            assertFalse(opacity > 0.1F && Arrays.equals(textures.getPixels(background), drawn), label);
        }
    }

    /**
     * Runs of every length, at their own size: from the first column, cut by the left edge and by the right one.
     */
    @Test
    void testOwnSize()
    {
        final int texture = runs(WIDTH, HEIGHT);

        compare(texture, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F);
        compare(texture, -10.0F, 2.0F, 1.0F, 1.0F, 0.0F);
        compare(texture, 33.0F, -5.0F, 1.0F, 1.0F, 0.0F);
        compare(rows(WIDTH, HEIGHT), 0.0F, 0.0F, 1.0F, 1.0F, 0.0F);
    }

    /**
     * A picture one texel wide or one texel high stretched over the frame, and a single texel over all of it.
     */
    @Test
    void testStretched()
    {
        compare(rows(1, HEIGHT), 0.0F, 0.0F, WIDTH, 1.0F, 0.0F);
        compare(rows(1, 7), 5.0F, 1.0F, 201.0F, 7.0F, 0.0F);
        compare(runs(WIDTH, 1), 0.0F, 0.0F, 1.0F, HEIGHT, 0.0F);
        compare(textures.create(1, 1, new int[]
        {
            0x90FFFFFF
        }), 0.0F, 0.0F, WIDTH, HEIGHT, 0.0F);
    }

    /**
     * Runs scaled up, whose shortest ones come from a single texel, scaled down and mirrored.
     */
    @Test
    void testScaled()
    {
        final int texture = runs(80, 20);

        compare(texture, 0.0F, 0.0F, 3.0F, 3.0F, 0.0F);
        compare(texture, -20.0F, 0.0F, 5.0F, 3.0F, 0.0F);
        compare(texture, 240.0F, 60.0F, -2.0F, -3.0F, 0.0F);
        compare(runs(WIDTH, HEIGHT), 0.3F, 0.2F, 0.7F, 0.6F, 0.0F);
    }

    /**
     * Runs of a rotated entry, whose rows cross the rows of the texture, and a rotated entry of one color.
     */
    @Test
    void testRotated()
    {
        compare(runs(WIDTH, 40), 3.3F, 35.7F, 1.0F, 1.0F, 7.0F);
        compare(runs(60, 20), 20.3F, 10.7F, 3.0F, 2.0F, -11.0F);
        compare(textures.create(1, 1, new int[]
        {
            0x90FFFFFF
        }), 20.3F, 30.7F, 150.0F, 20.0F, 5.0F);
    }
}
