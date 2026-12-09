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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests of the entries at their own size drawn by {@link AwtScaled} instead of Java2D: in each blend mode, they have
 * on every pixel the color Java2D gives them, placed on the whole pixel nearest to their position (ADR-0300,
 * REQ-PERF-001, REQ-RT-006).
 *
 * <p>
 * Each comparison draws the same commands on two frames, one of them with the upright entries left to Java2D
 * ({@link AwtFrame#setUprightLoop(boolean)}), and compares every pixel: an entry at its own size has no pixel center
 * on a texel boundary, so there is no tie to leave out.
 * </p>
 */
final class AwtUnscaledTest
{
    /** Logical frame width. */
    private static final int WIDTH = 96;
    /** Logical frame height. */
    private static final int HEIGHT = 64;
    /** Texture width. */
    private static final int TEXTURE_WIDTH = 16;
    /** Texture height. */
    private static final int TEXTURE_HEIGHT = 12;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Frames of random entries compared. */
    private static final int RANDOM_FRAMES = 3000;
    /** Entries of each random frame. */
    private static final int RANDOM_ENTRIES = 4;
    /** Blend modes. */
    private static final BlendMode[] MODES = BlendMode.values();
    /** Opacities of the color sweep. */
    private static final float[] OPACITIES =
    {
        1.0F, 0.5F, 0.9F, 0.25F, 0.999F, 0.002F, 0.7F
    };
    /** Tints of the color sweep. */
    private static final int[] TINTS =
    {
        CommandBuffer.NO_TINT, 0xFFC08040, 0x80FFFFFF, 0x40336699, 0xFF0001FE
    };

    /**
     * Returns the pixels of the image of a frame.
     *
     * @param frame The frame.
     * @return The pixels, row-major, their highest byte not defined.
     */
    private static int[] pixels(AwtFrame frame)
    {
        return ((DataBufferInt) frame.getImage().getRaster().getDataBuffer()).getData();
    }

    /**
     * Returns a random position on an axis: a whole number, a half or another fraction, maybe negative.
     *
     * @param random The random source.
     * @param size The size of the frame on the axis.
     * @return The position.
     */
    private static float position(SplittableRandom random, int size)
    {
        final int whole = random.nextInt(size + TEXTURE_WIDTH) - TEXTURE_WIDTH / 2;
        final int kind = random.nextInt(4);
        final float fraction;
        if (kind == 0)
        {
            fraction = 0.0F;
        }
        else if (kind == 1)
        {
            fraction = 0.5F;
        }
        else
        {
            fraction = random.nextFloat();
        }
        return whole + fraction;
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame drawing the upright entries by the loop. */
    private final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT));
    /** Frame drawing the upright entries by Java2D. */
    private final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT));
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test with its second frame leaving the upright entries to Java2D.
     */
    AwtUnscaledTest()
    {
        java2d.setUprightLoop(false);
    }

    /**
     * Creates a texture of the frame size, opaque: the background of a frame.
     *
     * @return The texture handle.
     */
    private int background()
    {
        final int[] argb = new int[WIDTH * HEIGHT];
        Arrays.setAll(argb, i -> 0xFF000000 | (i * 7 & 0xFF) << 16 | (i / WIDTH * 4 & 0xFF) << 8 | (i * 13 & 0xFF));
        return textures.create(WIDTH, HEIGHT, argb);
    }

    /**
     * Creates a texture of random texels: half of them opaque, a quarter transparent and a quarter translucent.
     *
     * @param random The random source.
     * @return The texture handle.
     */
    private int texture(SplittableRandom random)
    {
        final int[] argb = new int[TEXTURE_WIDTH * TEXTURE_HEIGHT];
        for (int i = 0; i < argb.length; i++)
        {
            final int kind = random.nextInt(4);
            final int alpha;
            if (kind < 2)
            {
                alpha = 0xFF;
            }
            else
            {
                alpha = kind == 2 ? 0 : random.nextInt(256);
            }
            argb[i] = alpha << 24 | random.nextInt(1 << 24);
        }
        return textures.create(TEXTURE_WIDTH, TEXTURE_HEIGHT, argb);
    }

    /**
     * Draws the commands on both frames and checks that every pixel has the same color on both.
     *
     * @param label The label of the frame in a failure.
     * @return The number of pixels that differ from the frame drawn without the entries after the first one.
     */
    private int compare(String label)
    {
        looped.draw(commands, textures);
        java2d.draw(commands, textures);
        final int[] loop = pixels(looped);
        final int[] reference = pixels(java2d);
        for (int i = 0; i < loop.length; i++)
        {
            final int pixel = i;
            assertEquals(reference[i] & RGB,
                         loop[i] & RGB,
                         () -> label + ", pixel " + pixel % WIDTH + ", " + pixel / WIDTH);
        }
        return loop.length;
    }

    /**
     * Counts the pixels of the frame drawn by the loop that differ from a background.
     *
     * @param background The pixels of the background.
     * @return The number of pixels changed.
     */
    private int changed(int[] background)
    {
        final int[] loop = pixels(looped);
        int count = 0;
        for (int i = 0; i < loop.length; i++)
        {
            if ((loop[i] & RGB) != (background[i] & RGB))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Adds a random entry at its own size to the commands: at a whole, half or other fractional position, maybe
     * negative, around a whole or fractional pivot, its source rectangle maybe across the edges of its texture, maybe
     * in a viewport that may reach beyond the frame, in a random blend mode, with a tint and an opacity or without.
     *
     * @param random The random source.
     * @param texture The texture.
     */
    private void addRandom(SplittableRandom random, int texture)
    {
        final int viewport = random.nextInt(4);
        if (viewport == 0)
        {
            final int x = random.nextInt(WIDTH / 2);
            final int y = random.nextInt(HEIGHT / 2);
            commands.setViewport(new Viewport(x, y, 1 + random.nextInt(WIDTH - x), 1 + random.nextInt(HEIGHT - y)));
        }
        else if (viewport == 1)
        {
            commands.setViewport(new Viewport(random.nextInt(WIDTH), random.nextInt(HEIGHT), WIDTH * 2, HEIGHT * 2));
        }
        else
        {
            commands.resetViewport();
        }
        final int sourceWidth = 4 + random.nextInt(TEXTURE_WIDTH);
        final int sourceHeight = 4 + random.nextInt(TEXTURE_HEIGHT);
        final boolean wholePivot = random.nextBoolean();
        commands.add(texture,
                     random.nextInt(TEXTURE_WIDTH) - 3,
                     random.nextInt(TEXTURE_HEIGHT) - 3,
                     sourceWidth,
                     sourceHeight)
                .position(position(random, WIDTH), position(random, HEIGHT))
                .pivot(wholePivot ? random.nextInt(sourceWidth) : random.nextFloat() * sourceWidth,
                       wholePivot ? random.nextInt(sourceHeight) : random.nextFloat() * sourceHeight)
                .tint(random.nextInt(5) < 2 ? CommandBuffer.NO_TINT : random.nextInt())
                .alpha(random.nextBoolean() ? 1.0F : random.nextFloat())
                .blend(MODES[random.nextInt(MODES.length)]);
    }

    /**
     * Random entries at their own size over a background have, on every pixel, the color Java2D gives them: the same
     * pixels covered, the same texels shown, the same tint and the same blending, in each blend mode.
     */
    @Test
    void testRandomEntriesAsJava2d()
    {
        final SplittableRandom random = new SplittableRandom(20261209L);
        final int background = background();
        final int texture = texture(random);
        commands.clear();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        looped.draw(commands, textures);
        final int[] empty = pixels(looped).clone();
        long drawn = 0L;
        for (int frame = 0; frame < RANDOM_FRAMES; frame++)
        {
            commands.clear();
            commands.resetViewport();
            commands.add(background, 0, 0, WIDTH, HEIGHT);
            for (int i = 0; i < RANDOM_ENTRIES; i++)
            {
                addRandom(random, texture);
            }
            compare("frame " + frame);
            drawn += changed(empty);
        }

        assertTrue(drawn > RANDOM_FRAMES * 50L, "Pixels drawn: " + drawn);
    }

    /**
     * Every alpha of a texel, with each opacity and each tint of the sweep, is laid over the frame as Java2D lays it,
     * in each blend mode.
     */
    @Test
    void testColorsAsJava2d()
    {
        final SplittableRandom random = new SplittableRandom(7L);
        final int background = background();
        final int[] argb = new int[TEXTURE_WIDTH * TEXTURE_WIDTH];
        Arrays.setAll(argb, i -> i << 24 | random.nextInt(1 << 24));
        final int texture = textures.create(TEXTURE_WIDTH, TEXTURE_WIDTH, argb);
        for (final BlendMode mode : MODES)
        {
            for (final float opacity : OPACITIES)
            {
                for (final int tint : TINTS)
                {
                    commands.clear();
                    commands.add(background, 0, 0, WIDTH, HEIGHT);
                    commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_WIDTH)
                            .position(3.0F, 1.0F)
                            .tint(tint)
                            .alpha(opacity)
                            .blend(mode);

                    compare(mode + ", opacity " + opacity + ", tint " + Integer.toHexString(tint));
                }
            }
        }
    }

    /**
     * An entry whose position on the frame is exactly half a pixel from two whole pixels is placed on the next one,
     * as Java2D places it, for positive and negative positions, from a half position or from a half pivot.
     */
    @Test
    void testHalfPositions()
    {
        final int texture = textures.create(1, 1, new int[]
        {
            0xFF0000AA
        });
        final float[][] cases =
        {
            {
                2.5F, 3.0F, 0.0F, 3
            },
            {
                -0.5F, 3.0F, 0.0F, 0
            },
            {
                -1.5F, 3.0F, -2.0F, 1
            },
            {
                10.0F, 3.0F, 0.5F, 10
            },
            {
                10.0F, 3.0F, 1.5F, 9
            },
            {
                7.25F, 3.0F, 0.75F, 7
            }
        };
        for (final float[] entry : cases)
        {
            commands.clear();
            commands.add(texture, 0, 0, 1, 1).position(entry[0], entry[1]).pivot(entry[2], 0.0F);
            for (final BlendMode mode : MODES)
            {
                commands.clear();
                commands.add(texture, 0, 0, 1, 1).position(entry[0], entry[1]).pivot(entry[2], 0.0F).blend(mode);

                compare("position " + entry[0] + ", pivot " + entry[2] + ", " + mode);

                final int[] loop = pixels(looped);
                for (int x = 0; x < WIDTH; x++)
                {
                    final int column = x;
                    final int expected = x == (int) entry[3] && mode != BlendMode.MULTIPLY ? 0xAA : 0;
                    assertEquals(expected, loop[3 * WIDTH + x] & RGB, () -> "Column " + column + ", " + mode);
                }
            }
        }
    }

    /**
     * Nothing is drawn by an entry at no opacity, by its alpha or by the alpha of its tint, or whose source rectangle
     * is outside its texture, in any blend mode.
     */
    @Test
    void testNothingDrawn()
    {
        final int background = background();
        final int texture = texture(new SplittableRandom(3L));
        commands.clear();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        looped.draw(commands, textures);
        final int[] empty = pixels(looped).clone();
        for (final BlendMode mode : MODES)
        {
            commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(4.0F, 4.0F).alpha(0.0F).blend(mode);
            commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).tint(0x00FFFFFF).blend(mode);
            commands.add(texture, TEXTURE_WIDTH, 0, 4, 4).blend(mode);
            commands.add(texture, -4, 0, 4, 4).position(20.0F, 20.0F).blend(mode);
        }

        compare("nothing drawn");

        assertEquals(0, changed(empty));
    }

    /**
     * The loop takes the entries that are not rotated, at their own size, in every blend mode: drawn on the frame in
     * the normal mode, copied for the blending in the others; a rotated entry, and a scaled one of another blend mode,
     * are left to Java2D.
     */
    @Test
    void testEntriesTaken()
    {
        commands.clear();
        commands.add(1, 0, 0, 1, 1);
        commands.add(1, 0, 0, 1, 1).blend(BlendMode.ADDITIVE);
        commands.add(1, 0, 0, 1, 1).blend(BlendMode.MULTIPLY);
        commands.add(1, 0, 0, 1, 1).rotation(-0.0F).blend(BlendMode.ADDITIVE);
        commands.add(1, 0, 0, 1, 1).rotation(0.5F);
        commands.add(1, 0, 0, 1, 1).rotation(90.0F).blend(BlendMode.ADDITIVE);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 1.0F).blend(BlendMode.ADDITIVE);
        commands.add(1, 0, 0, 1, 1).scale(1.0F, -1.0F).blend(BlendMode.MULTIPLY);
        final boolean[] applies =
        {
            true, false, false, false, false, false, false, false
        };
        final boolean[] copies =
        {
            false, true, true, true, false, false, false, false
        };

        for (int rank = 0; rank < applies.length; rank++)
        {
            commands.read(rank, command);
            final int entry = rank;
            assertEquals(Boolean.valueOf(applies[rank]),
                         Boolean.valueOf(AwtScaled.applies(command)),
                         () -> "Entry " + entry);
            assertEquals(Boolean.valueOf(copies[rank]),
                         Boolean.valueOf(AwtScaled.copies(command)),
                         () -> "Entry " + entry);
        }
    }

    /**
     * An entry of another blend mode naming a raster that does not apply is copied as the same entry without raster.
     */
    @Test
    void testRasterThatDoesNotApply()
    {
        final int background = background();
        final int texture = texture(new SplittableRandom(5L));
        commands.clear();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(4.5F, 2.0F).blend(BlendMode.ADDITIVE);
        looped.draw(commands, textures);
        final int[] expected = pixels(looped).clone();
        commands.clear();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT)
                .position(4.5F, 2.0F)
                .blend(BlendMode.ADDITIVE)
                .raster(texture, texture);

        compare("dead raster");

        final int[] loop = pixels(looped);
        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i] & RGB, loop[i] & RGB);
        }
    }

    /**
     * The premultiplication of a texel is the one of Java2D: each channel times the alpha over 255, rounded to the
     * nearest whole number, an opaque texel kept.
     */
    @Test
    void testPremultiply()
    {
        final SplittableRandom random = new SplittableRandom(23L);
        for (int alpha = 1; alpha < 256; alpha++)
        {
            for (int i = 0; i < 200; i++)
            {
                final int colors = random.nextInt(1 << 24);
                int expected = 0;
                for (int shift = 0; shift <= 16; shift += 8)
                {
                    expected |= (int) Math.round((colors >> shift & 0xFF) * alpha / 255.0) << shift;
                }

                assertEquals(expected, AwtScaled.premultiply(colors, alpha));
            }
        }
    }
}
