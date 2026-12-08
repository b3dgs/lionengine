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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of {@link AwtRaster} beyond the raster contract: the rounding of its fast path, the same pixels from its fast
 * and general paths, the order with the entries Java2D draws, the normal map of an entry with a raster, and no
 * allocation in steady state (ADR-0245, REQ-RASTER-001, REQ-RASTER-005, REQ-PERF-001).
 */
final class AwtRasterTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Side of the image, in texels. */
    private static final int SIZE = 8;
    /** Colors per line of the palette. */
    private static final int COLORS = 4;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Frames per measured round. */
    private static final int FRAMES = 20;
    /** Frames drawn before the measure, so that the JIT has compiled the drawing. */
    private static final int WARM_UP = 3000;
    /** Entries of the mixed frame. */
    private static final int MIXED_ENTRIES = 40;
    /** Bytes tolerated for the measure itself. */
    private static final long ALLOCATION_TOLERANCE = 4096L;
    /** Channel values of the rounding check. */
    private static final int[] CHANNELS =
    {
        0, 1, 2, 17, 64, 127, 128, 129, 200, 254, 255
    };

    /**
     * Creates the pixels of the image: a gradient, one texel in five transparent and one in five translucent.
     *
     * @param opaque {@code true} for opaque texels only.
     * @return The pixels.
     */
    private static int[] image(boolean opaque)
    {
        final int[] argb = new int[SIZE * SIZE];
        for (int i = 0; i < argb.length; i++)
        {
            final int alpha;
            if (opaque || i % 5 > 1)
            {
                alpha = 0xFF;
            }
            else
            {
                alpha = i % 5 * 0x80;
            }
            argb[i] = alpha << 24 | (i * 3 + 20) << 16 | (255 - i * 2) << 8 | (i * 7 & 0xFF);
        }
        return argb;
    }

    /**
     * Creates the slots of the image.
     *
     * @param rows The number of rows with slots; the slots of the rows after them are {@code 0}.
     * @return The slots of the whole image.
     */
    private static byte[] slots(int rows)
    {
        final byte[] slots = new byte[SIZE * SIZE];
        for (int i = 0; i < rows * SIZE; i++)
        {
            slots[i] = (byte) (i % (COLORS + 1));
        }
        return slots;
    }

    /**
     * Creates the colors of the palette.
     *
     * @return The colors, different on every line.
     */
    private static int[] colors()
    {
        final int[] rgb = new int[HEIGHT * COLORS];
        for (int i = 0; i < rgb.length; i++)
        {
            rgb[i] = (i / COLORS * 5) << 16 | (i % COLORS * 80 + 15) << 8 | (255 - i / COLORS * 4);
        }
        return rgb;
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame. */
    private final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT));
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);

    /**
     * Draws the commands.
     *
     * @return The colors of the frame, {@code 0xRRGGBB}.
     */
    private int[] draw()
    {
        frame.draw(commands, textures);
        final int[] pixels = frame.getImage().getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] &= RGB;
        }
        return pixels;
    }

    /**
     * Adds a background of four colors stretched over the frame, drawn by Java2D.
     */
    private void background()
    {
        final int texture = textures.create(2, 2, new int[]
        {
            0xFF406080, 0xFFC02010, 0xFF10D030, 0xFFF0F0F0
        });
        commands.add(texture, 0, 0, 2, 2).scale(WIDTH / 2.0F, HEIGHT / 2.0F);
    }

    /**
     * Adds the entries of the path checks: texel for pixel, mirrored, flipped, clipped by the frame, and two entries of
     * a part of the texture that reaches its last row, which an index map without that row does not cover.
     *
     * @param texture The texture.
     * @param indexMap The index map.
     * @param linePalette The line palette.
     */
    private void entries(int texture, int indexMap, int linePalette)
    {
        commands.add(texture, 0, 0, SIZE, SIZE).position(3.0F, 5.0F).layer(1).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, SIZE, SIZE)
                .position(30.0F, 7.0F)
                .scale(-1.0F, 1.0F)
                .layer(1)
                .raster(indexMap, linePalette);
        commands.add(texture, 0, 0, SIZE, SIZE)
                .position(40.0F, 30.0F)
                .scale(1.0F, -1.0F)
                .layer(1)
                .raster(indexMap, linePalette);
        commands.add(texture, 0, 0, SIZE, SIZE).position(-3.0F, 44.0F).layer(1).raster(indexMap, linePalette);
        commands.add(texture, 2, 1, 5, 7).position(50.0F, 2.0F).layer(1).raster(indexMap, linePalette);
        commands.add(texture, 2, 1, 5, 7)
                .position(WIDTH + 2.0F, 20.0F)
                .scale(-1.0F, 1.0F)
                .layer(1)
                .raster(indexMap, linePalette);
    }

    /**
     * The fast path lays a translucent color over a pixel by the formula rounded half up, for every opacity.
     */
    @Test
    void testOver()
    {
        for (int alpha = 0; alpha <= 255; alpha++)
        {
            for (final int source : CHANNELS)
            {
                for (final int target : CHANNELS)
                {
                    final int expected = (int) Math.floor((source * alpha + target * (255 - alpha)) / 255.0 + 0.5);
                    final int pixel = AwtRaster.over(target << 16 | target << 8 | target,
                                                     source << 16 | source << 8 | source,
                                                     alpha);
                    assertEquals(expected << 16 | expected << 8 | expected,
                                 pixel,
                                 "Alpha " + alpha + " of " + source + " over " + target);
                }
            }
        }
        assertEquals(0x102030, AwtRaster.over(0xFF102030, 0xFFFFFFFF, 0));
        assertEquals(0x405060, AwtRaster.over(0xFF102030, 0xFF405060, 255));
    }

    /**
     * An entry drawn texel for pixel shows the same pixels through the fast path, with an index map over its whole
     * source rectangle, and through the general path, with an index map that leaves out a row of slots {@code 0}:
     * opaque, translucent and transparent texels, mirrored, flipped and clipped.
     */
    @Test
    void testPathsAgree()
    {
        final int texture = textures.create(SIZE, SIZE, image(false));
        final int whole = textures.createIndexMap(0, 0, SIZE, SIZE, COLORS, slots(SIZE - 1));
        final int partial = textures.createIndexMap(0, 0, SIZE, SIZE - 1, COLORS, slots(SIZE - 1));
        final int linePalette = textures.createLinePalette(COLORS, HEIGHT, colors());
        background();
        entries(texture, whole, linePalette);
        final int[] fast = draw();

        commands.clear();
        background();
        entries(texture, partial, linePalette);
        final int[] general = draw();

        commands.clear();
        background();
        entries(texture, CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER);
        final int[] plain = draw();

        assertArrayEquals(fast, general);
        assertFalse(Arrays.equals(fast, plain));
        assertEquals(colors()[5 * COLORS + 1], fast[5 * WIDTH + 3 + 2]);
    }

    /**
     * The entries with a raster and the entries Java2D draws share the frame in their order: each covers the ones
     * before it.
     */
    @Test
    void testOrderWithJava2d()
    {
        final int[] red = new int[SIZE * SIZE];
        Arrays.fill(red, 0xFFFF0000);
        final byte[] slots = new byte[SIZE * SIZE];
        Arrays.fill(slots, (byte) 1);
        final int[] greens = new int[HEIGHT];
        Arrays.setAll(greens, line -> 0x00FF00 | line);
        final int plain = textures.create(SIZE, SIZE, red);
        final int texture = textures.create(SIZE, SIZE, image(true));
        final int indexMap = textures.createIndexMap(0, 0, SIZE, SIZE, 1, slots);
        final int linePalette = textures.createLinePalette(1, HEIGHT, greens);
        commands.add(plain, 0, 0, SIZE, SIZE).position(10.0F, 10.0F);
        commands.add(texture, 0, 0, SIZE, SIZE).position(14.0F, 14.0F).layer(1).raster(indexMap, linePalette);
        commands.add(plain, 0, 0, SIZE, SIZE).position(18.0F, 18.0F).layer(2);
        commands.add(texture, 0, 0, SIZE, SIZE).position(22.0F, 22.0F).layer(3).raster(indexMap, linePalette);

        final int[] pixels = draw();

        assertEquals(0xFF0000, pixels[12 * WIDTH + 12]);
        assertEquals(0x00FF00 | 16, pixels[16 * WIDTH + 16]);
        assertEquals(0x00FF00 | 17, pixels[17 * WIDTH + 19]);
        assertEquals(0xFF0000, pixels[20 * WIDTH + 20]);
        assertEquals(0x00FF00 | 23, pixels[23 * WIDTH + 23]);
        assertEquals(0x00FF00 | 25, pixels[25 * WIDTH + 25]);
        assertEquals(0, pixels[0]);
        assertEquals(4, frame.getDrawn());
    }

    /**
     * The normal map of an entry is drawn with its raster as without: under a light, an entry whose raster holds the
     * colors of its texels gives the frame it gives without raster.
     */
    @Test
    void testNormalMapKept()
    {
        final int[] image = image(true);
        final int[] normals = new int[SIZE * SIZE];
        Arrays.setAll(normals, i -> i % 2 == 0 ? 0xFF8080FF : 0xFFFF8080);
        final byte[] slots = new byte[SIZE * SIZE];
        final int[] art = new int[SIZE * SIZE];
        for (int i = 0; i < slots.length; i++)
        {
            slots[i] = (byte) (i + 1);
            art[i] = image[i] & RGB;
        }
        final int texture = textures.create(SIZE, SIZE, image);
        final int normalMap = textures.create(SIZE, SIZE, normals);
        final int indexMap = textures.createIndexMap(0, 0, SIZE, SIZE, SIZE * SIZE, slots);
        final int linePalette = textures.createLinePalette(SIZE * SIZE, 1, art);
        commands.add(texture, 0, 0, SIZE, SIZE).position(20.0F, 12.0F).normalMap(normalMap);
        commands.lighting(0, 0x404040);
        commands.light(30.0F, 14.0F, 24.0F, 0xFFFFFF, 1.0F);
        final int[] plain = draw();

        commands.clear();
        commands.add(texture, 0, 0, SIZE, SIZE)
                .position(20.0F, 12.0F)
                .normalMap(normalMap)
                .raster(indexMap, linePalette);
        commands.lighting(0, 0x404040);
        commands.light(30.0F, 14.0F, 24.0F, 0xFFFFFF, 1.0F);
        final int[] rastered = draw();

        commands.clear();
        commands.add(texture, 0, 0, SIZE, SIZE).position(20.0F, 12.0F).raster(indexMap, linePalette);
        commands.lighting(0, 0x404040);
        commands.light(30.0F, 14.0F, 24.0F, 0xFFFFFF, 1.0F);
        final int[] flat = draw();

        assertArrayEquals(plain, rastered);
        assertFalse(Arrays.equals(flat, rastered), "Not lit by the normals");
    }

    /**
     * Frames of entries with a raster allocate nothing in steady state, while their palette is rewritten and updated:
     * the fast path, and the general path with a tint, an opacity, each blend mode, a scale and a rotation. No entry
     * is drawn by Java2D here: its own allocations are measured by {@code AwtFrameAllocationTest}.
     */
    @Test
    void testAllocatesNothing()
    {
        final int texture = textures.create(SIZE, SIZE, image(false));
        final int indexMap = textures.createIndexMap(0, 0, SIZE, SIZE, COLORS, slots(SIZE));
        final int[] colors = colors();
        final int linePalette = textures.createLinePalette(COLORS, HEIGHT, colors);
        entries(texture, indexMap, linePalette);
        final BlendMode[] modes = BlendMode.values();
        for (int i = 0; i < modes.length; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(10.0F + i * 12, 20.0F)
                    .scale(1.5F, 2.0F)
                    .rotation(i * 25.0F)
                    .tint(0xC0FF8040)
                    .alpha(0.75F)
                    .blend(modes[i])
                    .layer(2)
                    .raster(indexMap, linePalette);
        }
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                colors[i] ^= RGB;
                textures.update(linePalette);
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * A frame that mixes entries drawn by Java2D, entries drawn by their raster and entries whose raster does not
     * apply allocates nothing in steady state either: the raster leaves the Java2D drawing of the other entries as it
     * was.
     */
    @Test
    void testMixedFrameAllocatesNothing()
    {
        final int texture = textures.create(SIZE, SIZE, image(false));
        final int indexMap = textures.createIndexMap(0, 0, SIZE, SIZE, COLORS, slots(SIZE));
        final int linePalette = textures.createLinePalette(COLORS, HEIGHT, colors());
        for (int i = 0; i < MIXED_ENTRIES; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE).position(i % 7 * SIZE, i % 5 * SIZE);
            if (i % 3 == 0)
            {
                commands.raster(indexMap, linePalette);
            }
            else if (i % 5 == 0)
            {
                commands.raster(indexMap, texture);
            }
            if (i % 9 == 0)
            {
                commands.tint(0xC0FF8040);
            }
        }
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /** Side of the texture of the placement check, in texels: each texel has its own slot. */
    private static final int PLACED = 12;
    /** Cases of the placement check. */
    private static final int PLACEMENTS = 600;
    /** Fractions of a position of the placement check, a half among them. */
    private static final float[] FRACTIONS =
    {
        0.0F, 0.25F, 0.5F, 0.75F
    };
    /** Pivots of the placement check. */
    private static final float[] PIVOTS =
    {
        0.0F, 1.5F, 3.0F, 0.5F
    };

    /** State of the fixed sequence of the placement check. */
    private long sequence = 20261207L;

    /**
     * Returns the next value of the fixed sequence of the placement check, the same at every run.
     *
     * @param bound The number of values.
     * @return The value, in {@code [0, bound)}.
     */
    private int next(int bound)
    {
        sequence = sequence * 6364136223846793005L + 1442695040888963407L;
        return (int) ((sequence >>> 33) % bound);
    }

    /**
     * Creates the art raster of a rectangle of the placement texture: each texel of the rectangle in its own slot, and
     * a palette of one line holding the colors of the texels, so that an entry drawn with it shows what it shows
     * without raster.
     *
     * @param pixels The pixels of the texture.
     * @param x The left edge of the rectangle.
     * @param y The top edge of the rectangle.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @return The index-map handle, then the line-palette handle.
     */
    private int[] art(int[] pixels, int x, int y, int width, int height)
    {
        final byte[] slots = new byte[width * height];
        final int[] rgb = new int[pixels.length];
        for (int i = 0; i < slots.length; i++)
        {
            slots[i] = (byte) ((y + i / width) * PLACED + x + i % width + 1);
        }
        for (int i = 0; i < rgb.length; i++)
        {
            rgb[i] = pixels[i] & RGB;
        }
        return new int[]
        {
            textures.createIndexMap(x, y, width, height, pixels.length, slots),
            textures.createLinePalette(pixels.length, 1, rgb)
        };
    }

    /**
     * An entry that is not rotated nor scaled shows the same pixels with a raster as Java2D draws without one, at any
     * position, a half pixel included, mirrored or flipped, with a pivot, for any part of its texture, inside a
     * viewport and across the edges of the frame: by the fast path, when its index map covers its source rectangle,
     * and by the general path otherwise. Checked on {@value #PLACEMENTS} placements of a fixed sequence.
     */
    @Test
    void testPlacementMatchesJava2d()
    {
        final int[] pixels = new int[PLACED * PLACED];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = (i % 7 == 3 ? 0 : 0xFF000000) | (i + 1) * 0x010203;
        }
        final int texture = textures.create(PLACED, PLACED, pixels);
        final int[] whole = art(pixels, 0, 0, PLACED, PLACED);
        final int[] part = art(pixels, 2, 1, 8, 9);
        for (int i = 0; i < PLACEMENTS; i++)
        {
            final int[] raster = next(2) == 0 ? whole : part;
            final Viewport viewport = i % 3 == 0 ? new Viewport(5, 4, 40, 30) : null;
            final int sourceX = next(14) - 2;
            final int sourceY = next(14) - 2;
            final int sourceWidth = 1 + next(8);
            final int sourceHeight = 1 + next(8);
            final float x = next(70) - 6 + FRACTIONS[next(FRACTIONS.length)];
            final float y = next(54) - 6 + FRACTIONS[next(FRACTIONS.length)];
            final float scaleX = next(2) == 0 ? 1.0F : -1.0F;
            final float scaleY = next(2) == 0 ? 1.0F : -1.0F;
            final float pivotX = PIVOTS[next(PIVOTS.length)];
            final float pivotY = PIVOTS[next(PIVOTS.length)];
            final int[][] frames = new int[2][];
            for (int pass = 0; pass < frames.length; pass++)
            {
                commands.clear();
                background();
                if (viewport != null)
                {
                    commands.setViewport(viewport);
                }
                commands.add(texture, sourceX, sourceY, sourceWidth, sourceHeight)
                        .position(x, y)
                        .scale(scaleX, scaleY)
                        .pivot(pivotX, pivotY)
                        .layer(1)
                        .raster(pass * raster[0], pass * raster[1]);
                frames[pass] = draw();
            }
            final int index = i;
            assertArrayEquals(frames[0],
                              frames[1],
                              () -> "Placement " + index
                                    + ": source "
                                    + sourceX
                                    + ','
                                    + sourceY
                                    + ' '
                                    + sourceWidth
                                    + 'x'
                                    + sourceHeight
                                    + " at "
                                    + x
                                    + ','
                                    + y
                                    + " scale "
                                    + scaleX
                                    + ','
                                    + scaleY
                                    + " pivot "
                                    + pivotX
                                    + ','
                                    + pivotY);
        }
    }

    /**
     * A viewport whose far edges pass the largest number draws its entries with a raster as without.
     */
    @Test
    void testHugeViewport()
    {
        final int[] pixels = new int[PLACED * PLACED];
        Arrays.setAll(pixels, i -> 0xFF000000 | (i + 1) * 0x010203);
        final int texture = textures.create(PLACED, PLACED, pixels);
        final int[] whole = art(pixels, 0, 0, PLACED, PLACED);
        commands.setViewport(new Viewport(2, 1, Integer.MAX_VALUE, Integer.MAX_VALUE));
        commands.add(texture, 0, 0, PLACED, PLACED).position(3.0F, 4.0F);
        final int[] plain = draw();

        commands.clear();
        commands.setViewport(new Viewport(2, 1, Integer.MAX_VALUE, Integer.MAX_VALUE));
        commands.add(texture, 0, 0, PLACED, PLACED).position(3.0F, 4.0F).raster(whole[0], whole[1]);
        final int[] rastered = draw();

        assertArrayEquals(plain, rastered);
        assertEquals(pixels[0] & RGB, rastered[5 * WIDTH + 5]);
    }

    /**
     * The general path rounds a half up where the formula gives one exactly: a tint whose product with the color is a
     * whole number, laid at three quarters over the frame.
     */
    @Test
    void testTintedHalfRoundsUp()
    {
        final int texture = textures.create(1, 1, new int[]
        {
            0xFF123456
        });
        final int indexMap = textures.createIndexMap(0, 0, 1, 1, 1, new byte[]
        {
            1
        });
        final int[] rgb = new int[HEIGHT];
        Arrays.fill(rgb, 0x666666);
        final int linePalette = textures.createLinePalette(1, HEIGHT, rgb);
        final int under = textures.create(1, 1, new int[]
        {
            0xFF404040
        });
        commands.add(under, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        commands.add(texture, 0, 0, 1, 1)
                .position(5.0F, 5.0F)
                .layer(1)
                .tint(0xFF9B9B9B)
                .alpha(0.75F)
                .raster(indexMap, linePalette);

        final int[] pixels = draw();

        assertEquals(0x3F3F3F, pixels[5 * WIDTH + 5]);
        assertEquals(0x404040, pixels[5 * WIDTH + 6]);
    }

    /**
     * Until the renderer draws them (ADR-0258), an entry given a line table and a line-scroll stage draw nothing: a
     * frame with them, the entry over a normal-mapped one under a light, shows the pixels of the frame without them.
     */
    @Test
    void testLineEntryAndLineScrollNotDrawnYet()
    {
        final int texture = textures.create(SIZE, SIZE, image(true));
        final LineTable table = new LineTable(HEIGHT);
        table.set(3, 5, 7 * LineTable.ONE, LineTable.ONE / 2);
        background();
        commands.add(texture, 0, 0, SIZE, SIZE).position(10.0F, 10.0F).normalMap(texture);
        commands.lighting(0, 0x808080);
        commands.light(12.0F, 12.0F, 20.0F, 0xFFFFFF, 1.0F);
        final int[] without = draw();

        commands.add(texture, 0, 0, SIZE, SIZE).position(9.0F, 9.0F).lines(table, 40, WrapMode.REPEAT);
        commands.add(texture, 0, 0, SIZE, SIZE).position(30.0F, 20.0F).layer(1).lines(table, 20, WrapMode.CLAMP);
        commands.lineScroll(0, table);
        commands.lineScroll(1, table);

        assertArrayEquals(without, draw());
    }
}
