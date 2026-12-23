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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link Shapes}: the pixels each shape covers, decided on the CPU against the pixel-center rule, written as
 * entries of whole pixels that never overlap; the rotated entry of a diagonal line; the style; the texture; the refused
 * arguments; no allocation (REQ-SPRITE-015, ADR-0197).
 */
final class ShapesTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Side of the grid the entries are rasterized into. */
    private static final int GRID = 128;
    /** Position of the pixel {@code (0, 0)} in the grid, on each axis: room for negative coordinates. */
    private static final int ORIGIN = 32;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Tells whether a pixel is covered by a filled rectangle.
     *
     * @param i The column.
     * @param j The row.
     * @param rectangle The rectangle: x, y, width, height.
     * @return {@code true} if covered.
     */
    private static boolean inRectangle(int i, int j, double[] rectangle)
    {
        return ShapeReference.inRectangle(i, j, rectangle[0], rectangle[1], rectangle[2], rectangle[3]);
    }

    /**
     * Rasterizes the entries of a buffer into a grid: each must be unrotated, of whole pixels, and of the texture of
     * the shapes; each pixel counts the entries covering it.
     *
     * @param commands The commands.
     * @param shapes The shapes that wrote them.
     * @return The count of each pixel, row-major, {@link #ORIGIN} pixels from the top-left of the grid.
     */
    private static int[] rasterize(CommandBuffer commands, Shapes shapes)
    {
        final int[] grid = new int[GRID * GRID];
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            assertEquals(shapes.getTexture(), command.getTexture());
            assertEquals(0.0F, command.getRotation());
            assertEquals(0.0F, command.getPivotX());
            assertEquals(0.0F, command.getPivotY());
            final int x = whole(command.getX());
            commands.readEntry(entry, command);
            final int y = whole(command.getY());
            commands.readEntry(entry, command);
            final int width = whole(command.getScaleX());
            commands.readEntry(entry, command);
            final int height = whole(command.getScaleY());
            assertTrue(width > 0 && height > 0);
            for (int j = y; j < y + height; j++)
            {
                for (int i = x; i < x + width; i++)
                {
                    grid[(j + ORIGIN) * GRID + i + ORIGIN]++;
                }
            }
        }
        return grid;
    }

    /**
     * Returns a value that must be a whole number.
     *
     * @param value The value.
     * @return The whole number.
     */
    private static int whole(float value)
    {
        assertEquals(Math.rint(value), value, 0.0, () -> "Not whole: " + value);
        return (int) value;
    }

    /**
     * Returns the expected grid of a coverage rule.
     *
     * @param rule The rule.
     * @return {@code 1} for each pixel covered, {@code 0} elsewhere.
     */
    private static int[] expected(Coverage rule)
    {
        final int[] grid = new int[GRID * GRID];
        for (int j = -ORIGIN; j < GRID - ORIGIN; j++)
        {
            for (int i = -ORIGIN; i < GRID - ORIGIN; i++)
            {
                grid[(j + ORIGIN) * GRID + i + ORIGIN] = rule.covers(i, j) ? 1 : 0;
            }
        }
        return grid;
    }

    /**
     * Counts the pixels covered.
     *
     * @param grid The grid.
     * @return The number of non-zero pixels.
     */
    private static int count(int[] grid)
    {
        int count = 0;
        for (final int value : grid)
        {
            count += value == 0 ? 0 : 1;
        }
        return count;
    }

    /**
     * Filled rectangles cover the pixels whose center is inside, one entry each: whole, fractional, negative, empty.
     */
    @Test
    void testFillRectangle()
    {
        final double[][] cases =
        {
            {
                2.0, 3.0, 5.0, 4.0
            },
            {
                -3.25, 10.6, 7.5, 2.4
            },
            {
                4.4, 4.4, 0.2, 0.2
            },
            {
                10.0, 10.0, 0.0, 6.0
            },
            {
                10.0, 10.0, -4.0, 6.0
            }
        };
        final int[] areas =
        {
            20, 14, 1, 0, 0
        };
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            for (int c = 0; c < cases.length; c++)
            {
                final double[] rectangle = cases[c];
                commands.clear();
                shapes.fillRectangle(commands,
                                     (float) rectangle[0],
                                     (float) rectangle[1],
                                     (float) rectangle[2],
                                     (float) rectangle[3]);
                final int[] grid = rasterize(commands, shapes);
                assertArrayEquals(expected((i, j) -> inRectangle(i, j, rectangle)), grid, "Case " + c);
                assertEquals(areas[c], count(grid), "Case " + c);
                assertEquals(areas[c] > 0 ? 1 : 0, commands.size());
            }
        }
    }

    /**
     * A rectangle outline covers the border inside the rectangle, of the line width, in four bands that do not overlap;
     * a rectangle no wider than two widths is filled.
     */
    @Test
    void testRectangle()
    {
        final double[][] cases =
        {
            {
                2.0, 3.0, 10.0, 8.0, 1.0
            },
            {
                -3.25, 10.6, 17.5, 12.4, 2.5
            },
            {
                0.0, 0.0, 4.0, 9.0, 2.0
            },
            {
                0.0, 0.0, 3.0, 3.0, 1.0
            }
        };
        final int[] entries =
        {
            4, 4, 1, 4
        };
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            for (int c = 0; c < cases.length; c++)
            {
                final double[] values = cases[c];
                final double width = values[4];
                commands.clear();
                shapes.width((float) width)
                      .rectangle(commands, (float) values[0], (float) values[1], (float) values[2], (float) values[3]);
                final int[] grid = rasterize(commands, shapes);
                assertArrayEquals(expected((i, j) -> ShapeReference.inOutline(i, j, values)),
                                  grid,
                                  "Case " + c);
                assertEquals(entries[c], commands.size(), "Case " + c);
            }
            commands.clear();
            shapes.width(1.0F).rectangle(commands, 0.0F, 0.0F, 10.0F, 8.0F);
            assertEquals(32, count(rasterize(commands, shapes)));
        }
    }

    /**
     * Filled circles cover the pixel centers closer to the center than the radius, one entry per row, for centers on a
     * corner, on a pixel center and anywhere, and nothing for a radius not positive.
     */
    @Test
    void testFillCircle()
    {
        final double[][] cases =
        {
            {
                10.0, 10.0, 5.0
            },
            {
                10.5, 10.5, 5.0
            },
            {
                -2.3, 17.8, 9.7
            },
            {
                30.0, 30.0, 0.4
            },
            {
                30.0, 30.0, 0.0
            }
        };
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            for (int c = 0; c < cases.length; c++)
            {
                final double[] circle = cases[c];
                commands.clear();
                shapes.fillCircle(commands, (float) circle[0], (float) circle[1], (float) circle[2]);
                final int[] grid = rasterize(commands, shapes);
                assertArrayEquals(expected((i, j) -> ShapeReference.inCircle(i, j, circle[0], circle[1], circle[2])),
                                  grid,
                                  "Case " + c);
            }
            commands.clear();
            shapes.fillCircle(commands, 10.0F, 10.0F, 5.0F);
            assertEquals(10, commands.size());
            assertEquals(80, count(rasterize(commands, shapes)));
        }
    }

    /**
     * A circle outline covers the pixels of the circle outside the circle of the radius minus the line width, one or
     * two entries per row, never overlapping; a width reaching the center fills the circle.
     */
    @Test
    void testCircle()
    {
        final double[][] cases =
        {
            {
                10.0, 10.0, 5.0, 1.0
            },
            {
                10.5, 10.5, 8.0, 2.0
            },
            {
                -2.3, 17.8, 9.7, 1.5
            },
            {
                30.0, 30.0, 4.0, 6.0
            }
        };
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            for (int c = 0; c < cases.length; c++)
            {
                final double[] circle = cases[c];
                commands.clear();
                shapes.width((float) circle[3])
                      .circle(commands, (float) circle[0], (float) circle[1], (float) circle[2]);
                final int[] grid = rasterize(commands, shapes);
                assertArrayEquals(expected((i, j) -> ShapeReference.inRing(i, j, circle)),
                                  grid,
                                  "Case " + c);
            }
        }
    }

    /**
     * A horizontal or vertical line is the rectangle of the line width centered on the segment, in either direction;
     * a line of no length adds nothing.
     */
    @Test
    void testAxisLines()
    {
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            shapes.line(commands, 0.0F, 5.5F, 10.0F, 5.5F);
            assertArrayEquals(expected((i, j) -> inRectangle(i, j, new double[]
            {
                0.0, 5.0, 10.0, 1.0
            })), rasterize(commands, shapes));

            commands.clear();
            shapes.width(3.0F).line(commands, 12.0F, 20.0F, 2.0F, 20.0F);
            assertArrayEquals(expected((i, j) -> inRectangle(i, j, new double[]
            {
                2.0, 18.5, 10.0, 3.0
            })), rasterize(commands, shapes));

            commands.clear();
            shapes.width(2.0F).line(commands, 7.0F, 30.0F, 7.0F, -4.0F);
            assertArrayEquals(expected((i, j) -> inRectangle(i, j, new double[]
            {
                6.0, -4.0, 2.0, 34.0
            })), rasterize(commands, shapes));
            assertEquals(1, commands.size());

            commands.clear();
            shapes.line(commands, 3.0F, 3.0F, 3.0F, 3.0F);
            shapes.line(commands, -0.0F, 2.0F, 0.0F, 9.0F);
            assertEquals(1, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(-1.0F, command.getX());
        }
    }

    /**
     * Any other line is one entry of the white pixel, scaled to its length and width, pivoted at the middle of its
     * first end, placed at its first point and rotated counter-clockwise on screen toward its second point.
     */
    @Test
    void testDiagonalLine()
    {
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            shapes.width(2.0F).line(commands, 4.0F, 20.0F, 7.0F, 16.0F);
            shapes.line(commands, 4.0F, 20.0F, 1.0F, 24.0F);

            assertEquals(2, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(shapes.getTexture(), command.getTexture());
            assertEquals(1, command.getSourceWidth());
            assertEquals(1, command.getSourceHeight());
            assertEquals(4.0F, command.getX());
            assertEquals(20.0F, command.getY());
            assertEquals(0.0F, command.getPivotX());
            assertEquals(0.5F, command.getPivotY());
            assertEquals(5.0F, command.getScaleX());
            assertEquals(2.0F, command.getScaleY());
            assertEquals((float) Math.toDegrees(Math.atan2(4.0, 3.0)), command.getRotation());
            commands.readEntry(1, command);
            assertEquals((float) Math.toDegrees(Math.atan2(-4.0, -3.0)), command.getRotation());
            assertEquals(5.0F, command.getScaleX());
        }
    }

    /**
     * The style applies to every entry of the shapes drawn after it is set, and the entries follow the viewport of the
     * buffer; the defaults are opaque white, a width of 1, the layer 0 and the normal mode.
     */
    @Test
    void testStyle()
    {
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            assertEquals(Shapes.WHITE, shapes.getColor());
            assertEquals(1.0F, shapes.getWidth());
            assertEquals(0, shapes.getLayer());
            assertSame(BlendMode.NORMAL, shapes.getBlend());

            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            shapes.fillRectangle(commands, 0.0F, 0.0F, 2.0F, 2.0F);
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(Shapes.WHITE, command.getTint());
            assertEquals(0, command.getLayer());
            assertSame(BlendMode.NORMAL, command.getBlend());

            commands.setViewport(new Viewport(10, 20, 30, 40));
            assertSame(shapes, shapes.color(0x80FF0000).width(2.0F).layer(4).blend(BlendMode.ADDITIVE));
            shapes.circle(commands, 8.0F, 8.0F, 6.0F);
            shapes.line(commands, 0.0F, 0.0F, 3.0F, 5.0F);
            shapes.rectangle(commands, 0.0F, 0.0F, 9.0F, 9.0F);
            for (int entry = 1; entry < commands.size(); entry++)
            {
                commands.readEntry(entry, command);
                assertEquals(0x80FF0000, command.getTint());
                assertEquals(4, command.getLayer());
                assertSame(BlendMode.ADDITIVE, command.getBlend());
                assertEquals(10, command.getViewportX());
                assertEquals(20, command.getViewportY());
            }
            assertEquals(0x80FF0000, shapes.getColor());
            assertEquals(2.0F, shapes.getWidth());
            assertEquals(4, shapes.getLayer());
            assertSame(BlendMode.ADDITIVE, shapes.getBlend());
        }
    }

    /**
     * A filled rectangle returns the commands, which set the other fields of its entry, the color and the entries before
     * it kept; an empty one adds no entry and returns them too.
     */
    @Test
    void testFillRectangleChained()
    {
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            shapes.color(0xFF102030).fillRectangle(commands, 0.0F, 0.0F, 2.0F, 2.0F);

            assertSame(commands, shapes.fillRectangle(commands, 4.0F, 0.0F, 2.0F, 2.0F).alpha(0.25F));
            assertEquals(2, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(1.0F, command.getAlpha());
            commands.readEntry(1, command);
            assertEquals(0.25F, command.getAlpha());
            assertEquals(0xFF102030, command.getTint());

            assertSame(commands, shapes.fillRectangle(commands, 4.0F, 0.0F, 0.0F, 2.0F));
            assertEquals(2, commands.size());
        }
    }

    /**
     * The texture is one opaque white pixel, created once and released once by the close, after which drawing is
     * refused.
     */
    @Test
    void testTexture()
    {
        final FakeTextures textures = new FakeTextures();
        final Shapes shapes = new Shapes(textures);
        assertEquals(List.of(shapes.getTexture()), textures.created);
        assertArrayEquals(new int[]
        {
            Shapes.WHITE
        }, textures.pixels);

        shapes.close();
        shapes.close();

        assertEquals(List.of(shapes.getTexture()), textures.released);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, () -> shapes.line(commands, 0.0F, 0.0F, 1.0F, 1.0F));
        assertThrows(IllegalStateException.class, () -> shapes.fillRectangle(commands, 0.0F, 0.0F, 1.0F, 1.0F));
        assertThrows(IllegalStateException.class, () -> shapes.rectangle(commands, 0.0F, 0.0F, 1.0F, 1.0F));
        assertThrows(IllegalStateException.class, () -> shapes.fillCircle(commands, 0.0F, 0.0F, 1.0F));
        assertThrows(IllegalStateException.class, () -> shapes.circle(commands, 0.0F, 0.0F, 1.0F));
        assertEquals(0, commands.size());
    }

    /**
     * Refused arguments change nothing.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new Shapes(null));
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            assertThrows(IllegalArgumentException.class, () -> shapes.width(0.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.width(-1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.width(Float.NaN));
            assertThrows(IllegalArgumentException.class, () -> shapes.width(Float.POSITIVE_INFINITY));
            assertThrows(IllegalArgumentException.class, () -> shapes.blend(null));
            assertEquals(1.0F, shapes.getWidth());
            assertSame(BlendMode.NORMAL, shapes.getBlend());

            assertThrows(IllegalArgumentException.class, () -> shapes.line(null, 0.0F, 0.0F, 1.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.fillRectangle(null, 0.0F, 0.0F, 1.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.rectangle(null, 0.0F, 0.0F, 1.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.fillCircle(null, 0.0F, 0.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.circle(null, 0.0F, 0.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.line(commands, Float.NaN, 0.0F, 1.0F, 1.0F));
            assertThrows(IllegalArgumentException.class,
                         () -> shapes.fillRectangle(commands, 0.0F, 0.0F, Float.POSITIVE_INFINITY, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.rectangle(commands, 0.0F, Float.NaN, 1.0F, 1.0F));
            assertThrows(IllegalArgumentException.class, () -> shapes.fillCircle(commands, 0.0F, 0.0F, Float.NaN));
            assertThrows(IllegalArgumentException.class,
                         () -> shapes.circle(commands, Float.NEGATIVE_INFINITY, 0.0F, 1.0F));
            assertEquals(0, commands.size());
        }
    }

    /**
     * Drawing every shape, frame after frame, allocates nothing once the buffer fits a frame (ADR-0019), measured in
     * steady state by {@link AllocationMeasure}.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        try (Shapes shapes = new Shapes(new FakeTextures()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final long[] checksum = new long[1];
            frames(shapes, commands);

            final long allocated = AllocationMeasure.steadyState(() -> checksum[0] = frames(shapes, commands),
                                                                 ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertTrue(checksum[0] > 0L);
        }
    }

    /**
     * Draws many frames of every shape.
     *
     * @param shapes The shapes.
     * @param commands The commands.
     * @return The number of entries written.
     */
    private static long frames(Shapes shapes, CommandBuffer commands)
    {
        long checksum = 0L;
        for (int frame = 0; frame < 200; frame++)
        {
            commands.clear();
            final float offset = frame % 7 * 0.25F;
            shapes.color(0xFF00FF00).width(1.5F);
            shapes.line(commands, offset, 2.0F, 40.0F, 30.0F + offset);
            shapes.line(commands, 0.0F, 3.0F + offset, 40.0F, 3.0F + offset);
            shapes.fillRectangle(commands, offset, 10.0F, 20.0F, 12.0F).alpha(0.5F);
            shapes.rectangle(commands, 30.0F + offset, 10.0F, 20.0F, 12.0F);
            shapes.fillCircle(commands, 60.0F + offset, 40.0F, 12.0F);
            shapes.circle(commands, 100.0F, 40.0F + offset, 15.0F);
            checksum += commands.size();
        }
        return checksum;
    }

    /**
     * Coverage rule of a test.
     */
    @FunctionalInterface
    private interface Coverage
    {
        /**
         * Tells whether a pixel is covered.
         *
         * @param i The column.
         * @param j The row.
         * @return {@code true} if covered.
         */
        boolean covers(int i, int j);
    }

    /**
     * Texture store recording what is created and released.
     */
    private static final class FakeTextures implements TextureStore
    {
        /** Handles created. */
        private final List<Integer> created = new ArrayList<>();
        /** Handles released. */
        private final List<Integer> released = new ArrayList<>();
        /** Pixels of the last texture created. */
        private int[] pixels;

        @Override
        public int create(int width, int height, int[] argb)
        {
            assertEquals(1, width);
            assertEquals(1, height);
            pixels = argb.clone();
            created.add(Integer.valueOf(created.size() + 1));
            return created.size();
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            released.add(Integer.valueOf(texture));
        }
    }
}
