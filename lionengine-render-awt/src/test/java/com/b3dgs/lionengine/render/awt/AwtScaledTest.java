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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.AffineTransform;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests of {@link AwtScaled}: the scaled entries drawn by its loop have the pixels and the colors Java2D gave them,
 * which drew them before, and a pixel center exactly on a texel boundary or on an edge follows the rule of the loop
 * (ADR-0253, REQ-DEPTH-005).
 *
 * <p>
 * Each comparison draws the same commands on two frames, one of them with the scaled entries left to Java2D
 * ({@link AwtFrame#setEntryLoop(boolean)}). A pixel is left out of a comparison when its center is on a texel
 * boundary or an edge of an entry within {@value #TIE} pixel: Java2D steps through the texels in fixed point and
 * gives such a center to either side.
 * </p>
 */
final class AwtScaledTest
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
    /** Scaled entries of each random frame. */
    private static final int RANDOM_ENTRIES = 3;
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
     * Tells whether a value is a whole number within the tie distance, once scaled to pixels.
     *
     * @param value The texel coordinate.
     * @param scale The scale of the entry on the axis.
     * @return {@code true} if it is.
     */
    private static boolean isTie(double value, double scale)
    {
        return Math.abs(value - Math.rint(value)) * Math.abs(scale) < TIE;
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame drawing the scaled entries by the loop. */
    private final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Frame drawing the scaled entries by Java2D. */
    private final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Transform of an entry, as the frame computes it. */
    private final AffineTransform transform = new AffineTransform();
    /** Pixels whose center is on a texel boundary or an edge of an entry of the commands. */
    private final boolean[] ties = new boolean[WIDTH * HEIGHT];

    /**
     * Creates the test with its second frame leaving the scaled entries to Java2D.
     */
    AwtScaledTest()
    {
        java2d.setEntryLoop(false);
    }

    /**
     * Creates a texture of the frame size, opaque: the background of a frame, drawn unscaled by Java2D on both frames.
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
            transform.scale(command.getScaleX(), command.getScaleY());
            transform.translate(-command.getPivotX(), -command.getPivotY());
            final double determinant = transform.getScaleX() * transform.getScaleY();
            final double inverseX = transform.getScaleY() / determinant;
            final double inverseY = transform.getScaleX() / determinant;
            for (int i = 0; i < WIDTH * HEIGHT; i++)
            {
                final double u = inverseX * (i % WIDTH + 0.5 - transform.getTranslateX());
                final double v = inverseY * (i / WIDTH + 0.5 - transform.getTranslateY());
                ties[i] = ties[i] || isTie(u, command.getScaleX()) || isTie(v, command.getScaleY());
            }
        }
    }

    /**
     * Draws the commands on both frames and checks that every pixel whose center is not on a texel boundary has the
     * same color on both.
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
     * Adds a random scaled entry to the commands: scaled up or down, maybe mirrored or flipped or scaled on one axis
     * only, at a fractional position, around a fractional pivot, its source rectangle maybe across the edges of its
     * texture, maybe in a viewport, with a tint and an opacity or without.
     *
     * @param random The random source.
     * @param texture The texture.
     */
    private void addRandom(SplittableRandom random, int texture)
    {
        if (random.nextInt(3) == 0)
        {
            final int x = random.nextInt(WIDTH / 2);
            final int y = random.nextInt(HEIGHT / 2);
            commands.setViewport(new Viewport(x, y, 1 + random.nextInt(WIDTH - x), 1 + random.nextInt(HEIGHT - y)));
        }
        else
        {
            commands.resetViewport();
        }
        final int sourceWidth = 1 + random.nextInt(TEXTURE_WIDTH);
        final int sourceHeight = 1 + random.nextInt(TEXTURE_HEIGHT);
        float scaleX = (0.2F + random.nextFloat() * 4.0F) * (random.nextInt(3) == 0 ? -1.0F : 1.0F);
        final float scaleY = (0.2F + random.nextFloat() * 4.0F) * (random.nextInt(3) == 0 ? -1.0F : 1.0F);
        if (random.nextInt(8) == 0)
        {
            scaleX = Math.signum(scaleX);
        }
        commands.add(texture,
                     random.nextInt(TEXTURE_WIDTH + 4) - 2,
                     random.nextInt(TEXTURE_HEIGHT + 4) - 2,
                     sourceWidth,
                     sourceHeight)
                .position(random.nextFloat() * (WIDTH + 16) - 8.0F, random.nextFloat() * (HEIGHT + 16) - 8.0F)
                .pivot(random.nextFloat() * sourceWidth, random.nextFloat() * sourceHeight)
                .scale(scaleX, scaleY)
                .tint(random.nextInt(5) < 2 ? CommandBuffer.NO_TINT : random.nextInt())
                .alpha(random.nextBoolean() ? 1.0F : random.nextFloat());
    }

    /**
     * Random scaled entries over a background have, on every pixel whose center is not on a texel boundary, the color
     * Java2D gives them: the same pixels covered, the same texels shown, the same tint and the same blending.
     */
    @Test
    void testRandomEntriesAsJava2d()
    {
        final SplittableRandom random = new SplittableRandom(20261208L);
        final int background = background();
        final int texture = texture(random);
        long compared = 0L;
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
        }

        assertTrue(compared > RANDOM_FRAMES * (long) WIDTH * HEIGHT * 99 / 100, "Compared: " + compared);
    }

    /**
     * Every alpha of a texel, with each opacity and each tint of the sweep, is laid over the frame as Java2D lays it.
     */
    @Test
    void testColorsAsJava2d()
    {
        final SplittableRandom random = new SplittableRandom(7L);
        final int background = background();
        final int[] argb = new int[TEXTURE_WIDTH * TEXTURE_WIDTH];
        Arrays.setAll(argb, i -> i << 24 | random.nextInt(1 << 24));
        final int texture = textures.create(TEXTURE_WIDTH, TEXTURE_WIDTH, argb);
        for (final float opacity : OPACITIES)
        {
            for (final int tint : TINTS)
            {
                commands.clear();
                commands.add(background, 0, 0, WIDTH, HEIGHT);
                commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_WIDTH)
                        .position(3.0F, 1.0F)
                        .scale(5.0F, 3.0F)
                        .tint(tint)
                        .alpha(opacity);

                final int compared = compare("opacity " + opacity + ", tint " + Integer.toHexString(tint));

                assertEquals(WIDTH * HEIGHT, compared);
            }
        }
    }

    /**
     * A pixel center exactly on the boundary of two texels shows the texel that starts there, and a center exactly on
     * an edge of the entry is covered on the edge where its source rectangle starts: the left and top edges, or the
     * right and bottom edges of a mirrored and flipped entry. The first entry, of two by two texels scaled by
     * {@code 2} from the center of the pixel {@code (0, 0)}, covers the columns and the rows {@code 0} to {@code 3};
     * the second, mirrored and flipped from the center of the pixel {@code (14, 4)}, the columns {@code 11} to
     * {@code 14} and the rows {@code 1} to {@code 4}.
     */
    @Test
    void testCenterOnABoundary()
    {
        final int texture = textures.create(2, 2, new int[]
        {
            0xFF0000AA, 0xFF0000BB, 0xFF0000CC, 0xFF0000DD
        });
        commands.clear();
        commands.add(texture, 0, 0, 2, 2).position(0.5F, 0.5F).scale(2.0F, 2.0F);
        commands.add(texture, 0, 0, 2, 2).position(14.5F, 4.5F).scale(-2.0F, -2.0F);

        looped.draw(commands, textures);

        final int[] loop = pixels(looped);
        final int[][] expected =
        {
            {
                0xAA, 0xAA, 0xBB, 0xBB, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
            },
            {
                0xAA, 0xAA, 0xBB, 0xBB, 0, 0, 0, 0, 0, 0, 0, 0xDD, 0xDD, 0xCC, 0xCC, 0
            },
            {
                0xCC, 0xCC, 0xDD, 0xDD, 0, 0, 0, 0, 0, 0, 0, 0xDD, 0xDD, 0xCC, 0xCC, 0
            },
            {
                0xCC, 0xCC, 0xDD, 0xDD, 0, 0, 0, 0, 0, 0, 0, 0xBB, 0xBB, 0xAA, 0xAA, 0
            },
            {
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xBB, 0xBB, 0xAA, 0xAA, 0
            },
            {
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
            }
        };
        for (int y = 0; y < expected.length; y++)
        {
            for (int x = 0; x < expected[y].length; x++)
            {
                final int column = x;
                final int row = y;
                assertEquals(expected[y][x], loop[y * WIDTH + x] & RGB, () -> "Pixel " + column + ", " + row);
            }
        }
    }

    /**
     * Nothing is drawn by an entry at no opacity, by its alpha or by the alpha of its tint, with a scale of zero, or
     * whose source rectangle is outside its texture; an opaque entry too small for a pixel center draws nothing
     * either, and the same entry over a pixel center draws that pixel.
     */
    @Test
    void testNothingDrawn()
    {
        final int background = background();
        final int texture = texture(new SplittableRandom(3L));
        final int opaque = textures.create(1, 1, new int[]
        {
            0xFFFF0000
        });
        commands.clear();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        looped.draw(commands, textures);
        final int[] expected = pixels(looped).clone();
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).scale(2.0F, 2.0F).alpha(0.0F);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).scale(2.0F, 2.0F).tint(0x00FFFFFF);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).scale(0.0F, 2.0F);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).scale(2.0F, -0.0F);
        commands.add(texture, TEXTURE_WIDTH, 0, 4, 4).scale(2.0F, 2.0F);
        commands.add(opaque, 0, 0, 1, 1).position(10.6F, 10.6F).scale(0.3F, 0.3F);

        looped.draw(commands, textures);

        final int[] loop = pixels(looped);
        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i] & RGB, loop[i] & RGB);
        }

        commands.add(opaque, 0, 0, 1, 1).position(10.4F, 10.4F).scale(0.3F, 0.3F);

        looped.draw(commands, textures);

        final int covered = 10 * WIDTH + 10;
        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(i == covered ? 0xFF0000 : expected[i] & RGB, pixels(looped)[i] & RGB);
        }
    }

    /**
     * A viewport that reaches beyond the frame, up to the largest size a viewport takes, cuts the entries as Java2D
     * cuts them: the sum of its origin and its size is not computed as an {@code int}.
     */
    @Test
    void testViewportBeyondTheFrame()
    {
        final int background = background();
        final int texture = texture(new SplittableRandom(19L));
        commands.clear();
        commands.resetViewport();
        commands.add(background, 0, 0, WIDTH, HEIGHT);
        looped.draw(commands, textures);
        final int[] empty = pixels(looped).clone();
        commands.setViewport(new Viewport(10, 4, Integer.MAX_VALUE - 10, Integer.MAX_VALUE - 4));
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(-3.25F, 2.5F).scale(2.6F, 1.7F);
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(60.5F, 40.25F).scale(-3.3F, 0.6F);
        commands.setViewport(new Viewport(WIDTH - 20, HEIGHT - 10, WIDTH, HEIGHT));
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(4.75F, -6.5F).scale(1.4F, 1.9F);

        final int compared = compare("viewports beyond the frame");

        assertTrue(compared > WIDTH * HEIGHT * 4 / 5, "Compared: " + compared);
        final int[] loop = pixels(looped);
        int drawn = 0;
        for (int i = 0; i < loop.length; i++)
        {
            if ((loop[i] & RGB) != (empty[i] & RGB))
            {
                drawn++;
            }
        }
        assertTrue(drawn > 500, "Drawn: " + drawn);
        commands.resetViewport();
    }

    /**
     * The loop takes the entries in the normal blend mode with a finite scale on each axis, a scale of {@code 1}
     * included (ADR-0300), rotated or not (ADR-0302); the others are not drawn on the frame by it.
     */
    @Test
    void testApplies()
    {
        commands.clear();
        commands.add(1, 0, 0, 1, 1);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 1.0F);
        commands.add(1, 0, 0, 1, 1).scale(1.0F, 0.5F);
        commands.add(1, 0, 0, 1, 1).scale(-1.0F, 1.0F);
        commands.add(1, 0, 0, 1, 1).scale(1.0F, -1.0F);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 2.0F).rotation(0.5F);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 2.0F).rotation(-0.0F);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 2.0F).blend(BlendMode.ADDITIVE);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, 2.0F).blend(BlendMode.MULTIPLY);
        commands.add(1, 0, 0, 1, 1).scale(Float.NaN, 2.0F);
        commands.add(1, 0, 0, 1, 1).scale(2.0F, Float.POSITIVE_INFINITY);
        commands.add(1, 0, 0, 1, 1).scale(0.0F, 0.0F).tint(0x80102030).alpha(0.5F);
        final boolean[] expected =
        {
            true, true, true, true, true, true, true, false, false, false, false, true
        };

        for (int rank = 0; rank < expected.length; rank++)
        {
            commands.read(rank, command);
            final int entry = rank;
            assertEquals(Boolean.valueOf(expected[rank]),
                         Boolean.valueOf(AwtScaled.applies(command)),
                         () -> "Entry " + entry);
        }
    }

    /**
     * A scaled entry naming a raster that does not apply is drawn as the same entry without raster.
     */
    @Test
    void testRasterThatDoesNotApply()
    {
        final int texture = texture(new SplittableRandom(5L));
        commands.clear();
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT).position(4.0F, 2.0F).scale(3.0F, 2.0F);
        looped.draw(commands, textures);
        final int[] expected = pixels(looped).clone();
        commands.clear();
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT)
                .position(4.0F, 2.0F)
                .scale(3.0F, 2.0F)
                .raster(texture, texture);

        final int compared = compare("dead raster");

        assertEquals(WIDTH * HEIGHT, compared);
        final int[] loop = pixels(looped);
        for (int i = 0; i < expected.length; i++)
        {
            assertEquals(expected[i] & RGB, loop[i] & RGB);
        }
    }

    /**
     * The normals of a scaled entry are drawn with its transform, by the loop as by Java2D: the frame lit through
     * them is the same.
     */
    @Test
    void testNormalsOfAScaledEntry()
    {
        final SplittableRandom random = new SplittableRandom(11L);
        final int texture = texture(random);
        final int normalMap = texture(random);
        commands.clear();
        commands.add(texture, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT)
                .position(8.0F, 4.0F)
                .scale(4.0F, 4.0F)
                .normalMap(normalMap);
        commands.lighting(0, 0x404040);
        commands.light(40.0F, 30.0F, 48.0F, 0xFFE0C0, 1.5F).lightHeight(6.0F);

        final int compared = compare("normals");

        assertEquals(WIDTH * HEIGHT, compared);
        assertFalse(Arrays.stream(pixels(looped)).allMatch(pixel -> (pixel & RGB) == 0));
    }

    /**
     * The texel column and the texel row of an entry that is not rotated are the ones the sampler gives pixel by
     * pixel.
     */
    @Test
    void testColumnsAndRowsAsLocated()
    {
        final SplittableRandom random = new SplittableRandom(13L);
        final int texture = texture(random);
        final AwtSampler sampler = new AwtSampler();
        int inside = 0;
        for (int entry = 0; entry < 200; entry++)
        {
            commands.clear();
            addRandom(random, texture);
            commands.read(0, command);
            transform.setToTranslation(command.getViewportX() + (double) command.getX(),
                                       command.getViewportY() + (double) command.getY());
            transform.rotate(-Math.toRadians(command.getRotation()));
            transform.scale(command.getScaleX(), command.getScaleY());
            transform.translate(-command.getPivotX(), -command.getPivotY());
            if (sampler.prepare(command, transform, TEXTURE_WIDTH, TEXTURE_HEIGHT, WIDTH, HEIGHT))
            {
                for (int y = sampler.getStartY(); y < sampler.getEndY(); y++)
                {
                    for (int x = sampler.getStartX(); x < sampler.getEndX(); x++)
                    {
                        final boolean located = sampler.locate(x, y);
                        assertEquals(Boolean.valueOf(located),
                                     Boolean.valueOf(sampler.column(x) >= 0 && sampler.row(y) >= 0));
                        if (located)
                        {
                            assertEquals(sampler.getTexelX(), sampler.column(x));
                            assertEquals(sampler.getTexelY(), sampler.row(y));
                            inside++;
                        }
                    }
                }
            }
        }

        assertTrue(inside > 5_000, "Pixels inside: " + inside);
    }

    /**
     * The products of the loop are those of Java2D: a product over 255 rounded to the nearest whole number, for one
     * channel and for the red and blue channels together.
     */
    @Test
    void testProducts()
    {
        for (int first = 0; first < 256; first++)
        {
            for (int second = 0; second < 256; second++)
            {
                final int expected = (int) Math.round(first * second / 255.0);
                assertEquals(expected, AwtScaled.multiply(first, second));
                assertEquals(expected << 16 | AwtScaled.multiply(255 - first, second),
                             AwtScaled.multiplyPair(first << 16 | 255 - first, second));
            }
        }
    }

    /**
     * A texel is laid over a pixel channel by channel by the formula of Java2D, and not at all when its alpha times
     * the opacity of the entry rounds to nothing.
     */
    @Test
    void testOver()
    {
        final SplittableRandom random = new SplittableRandom(17L);
        for (int i = 0; i < 200_000; i++)
        {
            final int target = random.nextInt(1 << 24);
            final int source = random.nextInt(1 << 24);
            final int alpha = 1 + random.nextInt(255);
            final int extra = random.nextInt(4) == 0 ? 255 : 1 + random.nextInt(255);
            final int covered = AwtScaled.multiply(extra, alpha);
            int expected = 0;
            for (int shift = 0; shift <= 16; shift += 8)
            {
                final int color = AwtScaled.multiply(alpha, source >> shift & 0xFF);
                final int kept = AwtScaled.multiply(255 - covered, target >> shift & 0xFF);
                expected |= (covered == 0 ? target >> shift & 0xFF : AwtScaled.multiply(extra, color) + kept) << shift;
            }

            assertEquals(expected, AwtScaled.over(target, source, alpha, extra) & RGB);
        }
        assertEquals(0x123456, AwtScaled.over(0x123456, 0xFFFFFF, 1, 1));
        assertEquals(0xABCDEF, AwtScaled.over(0x123456, 0xABCDEF, 255, 255));
    }
}
