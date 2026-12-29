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

import java.awt.geom.AffineTransform;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests of the rotated entries, and of the scaled entries of the additive and multiplied blend modes, drawn by
 * {@link AwtScaled} instead of Java2D: on every pixel whose center is not on a tie, they have the color Java2D gives
 * them (ADR-0302, REQ-PERF-001, REQ-RT-006).
 *
 * <p>
 * Each comparison draws the same commands on two frames, one of them with the entries left to Java2D
 * ({@link AwtFrame#setEntryLoop(boolean)}). A pixel is a tie, left out of the comparison, when its center lies within
 * {@value #TIE} pixel of a texel boundary or an edge of an entry, measured across that line: the loop follows the
 * pixel-center rule of {@link AwtSampler}, and Java2D steps through the source in fixed point and gives such a center
 * to either side (ADR-0253 decision 4, ADR-0302).
 * </p>
 */
final class AwtRotatedTest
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
    /** Distance of a pixel center to a texel boundary under which the pixel is not compared, in pixels. */
    private static final double TIE = 1.0e-6;
    /** Frames of random entries compared. */
    private static final int RANDOM_FRAMES = 3000;
    /** Entries of each random frame. */
    private static final int RANDOM_ENTRIES = 3;
    /** Blend modes. */
    private static final BlendMode[] MODES = BlendMode.values();
    /** Rotations of the quadrants and of a few usual angles, in degrees. */
    private static final float[] ANGLES =
    {
        90.0F, 180.0F, 270.0F, -90.0F, 45.0F, 30.0F, -135.0F, 360.0F
    };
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
     * Tells whether a source coordinate is within the tie distance of a whole number, measured across the line.
     *
     * @param value The source coordinate.
     * @param gradient The length of the gradient of the coordinate over the frame, in texels per pixel.
     * @return {@code true} if it is.
     */
    private static boolean isTie(double value, double gradient)
    {
        return Math.abs(value - Math.rint(value)) < TIE * gradient;
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame drawing the entries by the loop. */
    private final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Frame drawing the entries by Java2D. */
    private final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Transform of an entry, as the frame computes it. */
    private final AffineTransform transform = new AffineTransform();
    /** Matrix of the transform of an entry. */
    private final double[] matrix = new double[6];
    /** Inverse of the transform of an entry: from the frame {@code x} and {@code y} to the source {@code x}, then to
     * the source {@code y}. */
    private final double[] inverse = new double[4];
    /** Pixels whose center is on a texel boundary or an edge of an entry of the commands. */
    private final boolean[] ties = new boolean[WIDTH * HEIGHT];

    /**
     * Creates the test with its second frame leaving the entries to Java2D.
     */
    AwtRotatedTest()
    {
        java2d.setEntryLoop(false);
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
     * Marks the pixels whose center is on a texel boundary or an edge of the entries of the commands, mapped as the
     * frame maps them.
     */
    private void markTies()
    {
        Arrays.fill(ties, false);
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            transform.setToTranslation(command.getViewportX() + (double) command.getX(),
                                       command.getViewportY() + (double) command.getY());
            transform.rotate(-Math.toRadians(command.getRotation()));
            transform.scale(command.getScaleX(), command.getScaleY());
            transform.translate(-command.getPivotX(), -command.getPivotY());
            invert();
            for (int i = 0; i < WIDTH * HEIGHT; i++)
            {
                ties[i] = ties[i] || isTie(i % WIDTH, i / WIDTH);
            }
        }
    }

    /**
     * Computes the inverse of the transform of the entry read, as the frame computes the transform.
     */
    private void invert()
    {
        transform.getMatrix(matrix);
        final double determinant = matrix[0] * matrix[3] - matrix[2] * matrix[1];
        inverse[0] = matrix[3] / determinant;
        inverse[1] = -matrix[2] / determinant;
        inverse[2] = -matrix[1] / determinant;
        inverse[3] = matrix[0] / determinant;
    }

    /**
     * Tells whether the center of a pixel is within the tie distance of a texel boundary or an edge of the entry
     * whose transform was inverted last.
     *
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return {@code true} if it is.
     */
    private boolean isTie(int i, int j)
    {
        final double x = i + 0.5 - matrix[4];
        final double y = j + 0.5 - matrix[5];
        final double u = inverse[0] * x + inverse[1] * y;
        final double v = inverse[2] * x + inverse[3] * y;
        return isTie(u, Math.hypot(inverse[0], inverse[1])) || isTie(v, Math.hypot(inverse[2], inverse[3]));
    }

    /**
     * Draws the commands on both frames and checks that every pixel whose center is not a tie has the same color on
     * both.
     *
     * @param label The label of the frame in a failure.
     * @return The number of pixels compared.
     */
    private int compare(String label)
    {
        looped.draw(commands, textures);
        java2d.draw(commands, textures);
        markTies();
        final int[] loop = pixels(looped);
        final int[] reference = pixels(java2d);
        int compared = 0;
        for (int i = 0; i < loop.length; i++)
        {
            if (!ties[i])
            {
                final int pixel = i;
                assertEquals(reference[i] & RGB,
                             loop[i] & RGB,
                             () -> label + ", pixel " + pixel % WIDTH + ", " + pixel / WIDTH);
                compared++;
            }
        }
        return compared;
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
     * Returns a random rotation: any angle, or one of the quadrants and usual angles.
     *
     * @param random The random source.
     * @return The rotation in degrees.
     */
    private static float rotation(SplittableRandom random)
    {
        if (random.nextInt(4) == 0)
        {
            return ANGLES[random.nextInt(ANGLES.length)];
        }
        return random.nextFloat() * 720.0F - 360.0F;
    }

    /**
     * Returns a random scale on an axis: {@code 1}, maybe mirrored, or enlarged or reduced, maybe mirrored.
     *
     * @param random The random source.
     * @return The scale.
     */
    private static float scale(SplittableRandom random)
    {
        final float sign = random.nextInt(4) == 0 ? -1.0F : 1.0F;
        if (random.nextInt(3) == 0)
        {
            return sign;
        }
        return sign * (0.2F + random.nextFloat() * 3.0F);
    }

    /**
     * Adds a random rotated entry to the commands: at its own size or scaled, maybe mirrored, at a whole, half or
     * other fractional position, around a whole or fractional pivot, its source rectangle maybe across the edges of
     * its texture, maybe in a viewport that may reach beyond the frame, in a random blend mode, with a tint and an
     * opacity or without.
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
        final int sourceWidth = 1 + random.nextInt(TEXTURE_WIDTH);
        final int sourceHeight = 1 + random.nextInt(TEXTURE_HEIGHT);
        final boolean whole = random.nextBoolean();
        commands.add(texture,
                     random.nextInt(TEXTURE_WIDTH + 4) - 2,
                     random.nextInt(TEXTURE_HEIGHT + 4) - 2,
                     sourceWidth,
                     sourceHeight)
                .position(whole ? random.nextInt(WIDTH) : random.nextFloat() * (WIDTH + 16) - 8.0F,
                          whole ? random.nextInt(HEIGHT) : random.nextFloat() * (HEIGHT + 16) - 8.0F)
                .pivot(whole ? random.nextInt(sourceWidth) : random.nextFloat() * sourceWidth,
                       whole ? random.nextInt(sourceHeight) : random.nextFloat() * sourceHeight)
                .scale(scale(random), scale(random))
                .rotation(rotation(random))
                .tint(random.nextInt(5) < 2 ? CommandBuffer.NO_TINT : random.nextInt())
                .alpha(random.nextBoolean() ? 1.0F : random.nextFloat())
                .blend(MODES[random.nextInt(MODES.length)]);
    }

    /**
     * Random rotated entries over a background have, on every pixel whose center is not a tie, the color Java2D gives
     * them: the same pixels covered, the same texels shown, the same tint and the same blending, in each blend mode.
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
        long compared = 0L;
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
            compared += compare("frame " + frame);
            drawn += changed(empty);
        }

        assertTrue(compared > RANDOM_FRAMES * (long) WIDTH * HEIGHT * 99 / 100, "Compared: " + compared);
        assertTrue(drawn > RANDOM_FRAMES * 30L, "Pixels drawn: " + drawn);
    }

    /**
     * Scaled entries that are not rotated, in the additive and the multiplied blend modes, have on every pixel whose
     * center is not a tie the color Java2D gives them.
     */
    @Test
    void testScaledBlendedAsJava2d()
    {
        final SplittableRandom random = new SplittableRandom(20261210L);
        final int background = background();
        final int texture = texture(random);
        long compared = 0L;
        for (int frame = 0; frame < RANDOM_FRAMES / 3; frame++)
        {
            commands.clear();
            commands.resetViewport();
            commands.add(background, 0, 0, WIDTH, HEIGHT);
            for (int i = 0; i < RANDOM_ENTRIES; i++)
            {
                addRandom(random, texture);
                commands.rotation(0.0F).blend(random.nextBoolean() ? BlendMode.ADDITIVE : BlendMode.MULTIPLY);
            }
            compared += compare("frame " + frame);
        }

        assertTrue(compared > RANDOM_FRAMES / 3 * (long) WIDTH * HEIGHT * 99 / 100, "Compared: " + compared);
    }

    /**
     * Every alpha of a texel, with each opacity and each tint of the sweep, is laid over the frame by a rotated entry
     * as Java2D lays it, in each blend mode.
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
                            .position(40.3F, 2.7F)
                            .scale(3.0F, 2.5F)
                            .rotation(-27.0F)
                            .tint(tint)
                            .alpha(opacity)
                            .blend(mode);

                    final int compared = compare(mode + ", opacity " + opacity + ", tint "
                                                 + Integer.toHexString(tint));

                    assertTrue(compared > WIDTH * HEIGHT * 99 / 100, "Compared: " + compared);
                }
            }
        }
    }

    /**
     * Entries turned by a quarter, a half and three quarters at whole positions around whole pivots have no tie: every
     * pixel is the one of Java2D, in each blend mode.
     */
    @Test
    void testQuadrants()
    {
        final int background = background();
        final int texture = texture(new SplittableRandom(13L));
        for (final BlendMode mode : MODES)
        {
            for (int quadrant = 1; quadrant < 4; quadrant++)
            {
                commands.clear();
                commands.add(background, 0, 0, WIDTH, HEIGHT);
                commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT)
                        .position(40.0F, 30.0F)
                        .pivot(5.0F, 3.0F)
                        .scale(2.0F, 1.0F)
                        .rotation(quadrant * 90.0F)
                        .blend(mode);

                assertEquals(WIDTH * HEIGHT, compare(mode + ", quadrant " + quadrant));
            }
        }
    }

    /**
     * Slanted lines of {@link Shapes}, entries of one white texel scaled and rotated, have on every pixel whose center
     * is not a tie the color Java2D gives them.
     */
    @Test
    void testSlantedLines()
    {
        final int background = background();
        final SplittableRandom random = new SplittableRandom(17L);
        try (Shapes shapes = new Shapes(textures))
        {
            for (int frame = 0; frame < 100; frame++)
            {
                commands.clear();
                commands.add(background, 0, 0, WIDTH, HEIGHT);
                shapes.color(0xFF000000 | random.nextInt(1 << 24) | random.nextInt(2) << 31)
                      .width(0.5F + random.nextFloat() * 4.0F);
                for (int i = 0; i < 4; i++)
                {
                    shapes.line(commands,
                                random.nextFloat() * WIDTH,
                                random.nextFloat() * HEIGHT,
                                random.nextFloat() * WIDTH,
                                random.nextFloat() * HEIGHT);
                }

                final int compared = compare("lines " + frame);

                assertTrue(compared > WIDTH * HEIGHT * 99 / 100, "Compared: " + compared);
            }
        }
    }

    /**
     * The span of each row of a rotated entry holds the pixels whose center {@link AwtSampler#locate(int, int)} maps
     * inside, and only them, each with the texel it locates when its center is not a tie: the texels of a row are
     * stepped in fixed point.
     */
    @Test
    void testSpansAsLocated()
    {
        final SplittableRandom random = new SplittableRandom(29L);
        final AwtSampler sampler = new AwtSampler();
        final int[] indices = new int[WIDTH];
        long covered = 0L;
        for (int entry = 0; entry < 2000; entry++)
        {
            commands.clear();
            addRandom(random, 1);
            commands.read(0, command);
            transform.setToTranslation(command.getViewportX() + (double) command.getX(),
                                       command.getViewportY() + (double) command.getY());
            transform.rotate(-Math.toRadians(command.getRotation()));
            transform.scale(command.getScaleX(), command.getScaleY());
            transform.translate(-command.getPivotX(), -command.getPivotY());
            invert();
            if (sampler.prepare(command, transform, TEXTURE_WIDTH, TEXTURE_HEIGHT, WIDTH, HEIGHT))
            {
                covered += checkRows(sampler, indices, entry);
            }
        }

        assertTrue(covered > 20_000L, "Covered: " + covered);
    }

    /**
     * Checks the spans and the texels of the rows of an entry prepared against {@link AwtSampler#locate(int, int)}.
     *
     * @param sampler The sampler, prepared.
     * @param indices The texel indices of a row.
     * @param entry The number of the entry, for the failures.
     * @return The number of pixels covered.
     */
    private int checkRows(AwtSampler sampler, int[] indices, int entry)
    {
        int covered = 0;
        for (int j = sampler.getStartY(); j < sampler.getEndY(); j++)
        {
            final boolean spanned = sampler.span(j);
            final int start = sampler.getSpanStart();
            final int end = sampler.getSpanEnd();
            if (spanned)
            {
                sampler.texels(j, indices, TEXTURE_WIDTH);
            }
            for (int i = sampler.getStartX(); i < sampler.getEndX(); i++)
            {
                final boolean inside = sampler.locate(i, j);
                final String where = "Entry " + entry + ", pixel " + i + ", " + j;
                assertEquals(Boolean.valueOf(inside), Boolean.valueOf(spanned && i >= start && i < end), where);
                if (inside && !isTie(i, j))
                {
                    assertEquals(sampler.getTexelY() * TEXTURE_WIDTH + sampler.getTexelX(), indices[i - start], where);
                }
                if (inside)
                {
                    covered++;
                }
            }
        }
        return covered;
    }

    /**
     * Nothing is drawn by a rotated entry at no opacity, or whose source rectangle is outside its texture, or outside
     * the frame, in any blend mode.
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
            commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(4.0F, 4.0F).rotation(30.0F).alpha(0.0F)
                    .blend(mode);
            commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).rotation(10.0F).tint(0x00FFFFFF).blend(mode);
            commands.add(texture, TEXTURE_WIDTH, 0, 4, 4).position(20.0F, 20.0F).rotation(45.0F).blend(mode);
            commands.add(texture, 0, 0, 4, 4).position(-20.0F, 20.0F).rotation(45.0F).blend(mode);
            commands.add(texture, 0, 0, 4, 4).position(20.0F, 20.0F).scale(0.0F, 2.0F).rotation(45.0F).blend(mode);
        }

        compare("nothing drawn");

        assertEquals(0, changed(empty));
    }
}
