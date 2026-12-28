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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test the polygons of {@link Shapes}: the pixels covered against the pixel-center rule, each drawn once, the border
 * inside, two polygons that share an edge, the refusals, no allocation (REQ-SPRITE-015).
 */
final class ShapesPolygonTest
{
    /** Side of the frame. */
    private static final int SIDE = 64;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Distance under which a pixel center is on an edge, for the rounding of the reference. */
    private static final double TIE = 1.0e-9;
    /** A triangle, a concave arrow, a star whose heart is a hole, a shape with horizontal and vertical edges. */
    private static final float[][] POLYGONS =
    {
        {
            3.2F, 4.1F, 50.7F, 20.3F, 12.9F, 60.4F
        },
        {
            5.1F, 5.2F, 60.3F, 30.1F, 4.9F, 55.3F, 20.2F, 30.4F
        },
        {
            32.0F, 3.1F, 49.2F, 57.3F, 3.4F, 23.8F, 60.6F, 23.8F, 14.8F, 57.3F
        },
        {
            4.0F, 4.0F, 40.0F, 4.0F, 40.0F, 20.5F, 20.25F, 20.5F, 20.25F, 44.0F, 4.0F, 44.0F
        }
    };

    /** Texture store of the shapes. */
    private final TextureStore textures = new OnePixelStore();
    /** Shapes tested. */
    private final Shapes shapes = new Shapes(textures);
    /** Commands written. */
    private final CommandBuffer commands = new CommandBuffer(SIDE, SIDE, 16);

    /**
     * Tells whether a pixel center is inside a polygon by the even-odd rule.
     */
    private static boolean isInside(float[] points, int i, int j)
    {
        final double x = i + 0.5;
        final double y = j + 0.5;
        boolean inside = false;
        for (int a = 0; a < points.length; a += 2)
        {
            final int b = (a + 2) % points.length;
            if (points[a + 1] <= y != points[b + 1] <= y)
            {
                final double slope = ((double) points[b] - points[a]) / ((double) points[b + 1] - points[a + 1]);
                inside ^= points[a] + (y - points[a + 1]) * slope <= x;
            }
        }
        return inside;
    }

    /**
     * Returns the distance of a pixel center to the nearest edge of a polygon.
     */
    private static double distance(float[] points, int i, int j)
    {
        double nearest = Double.POSITIVE_INFINITY;
        for (int a = 0; a < points.length; a += 2)
        {
            final int b = (a + 2) % points.length;
            final double dx = (double) points[b] - points[a];
            final double dy = (double) points[b + 1] - points[a + 1];
            final double x = i + 0.5 - points[a];
            final double y = j + 0.5 - points[a + 1];
            final double t = Math.clamp((x * dx + y * dy) / (dx * dx + dy * dy), 0.0, 1.0);
            nearest = Math.min(nearest, Math.hypot(x - t * dx, y - t * dy));
        }
        return nearest;
    }

    /**
     * Counts the entries that cover each pixel, each entry being an unrotated run of one row.
     */
    private int[] rasterize()
    {
        final int[] grid = new int[SIDE * SIDE];
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            assertEquals(0.0F, command.getRotation());
            assertEquals(1.0F, command.getScaleY());
            assertEquals(shapes.getColor(), command.getTint());
            for (int i = 0; i < command.getScaleX(); i++)
            {
                grid[(int) command.getY() * SIDE + (int) command.getX() + i]++;
            }
        }
        return grid;
    }

    /**
     * Closes the shapes.
     */
    @AfterEach
    void close()
    {
        shapes.close();
    }

    /**
     * A filled polygon covers the centers inside it, once each, in both directions.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3
    })
    void testFill(int index)
    {
        final float[] points = POLYGONS[index];
        shapes.color(0x80FF8040).fillPolygon(commands, points);

        final int[] grid = rasterize();
        for (int p = 0; p < grid.length; p++)
        {
            assertEquals(isInside(points, p % SIDE, p / SIDE) ? 1 : 0, grid[p], "Pixel " + p % SIDE + ' ' + p / SIDE);
        }

        final float[] reversed = new float[points.length];
        for (int i = 0; i < points.length; i += 2)
        {
            reversed[i] = points[points.length - 2 - i];
            reversed[i + 1] = points[points.length - 1 - i];
        }
        commands.clear();
        shapes.fillPolygon(commands, reversed);
        assertArrayEquals(grid, rasterize());
    }

    /**
     * An outline covers the centers inside the polygon and closer to an edge than the line width, once each.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3
    })
    void testOutline(int index)
    {
        final float[] points = POLYGONS[index];
        for (final float width : new float[]
        {
            1.0F, 2.7F, 40.0F
        })
        {
            commands.clear();
            shapes.width(width).polygon(commands, points);

            final int[] grid = rasterize();
            for (int p = 0; p < grid.length; p++)
            {
                final double distance = distance(points, p % SIDE, p / SIDE);
                if (Math.abs(distance - width) > TIE)
                {
                    final boolean covered = isInside(points, p % SIDE, p / SIDE) && distance < width;
                    assertEquals(covered ? 1 : 0, grid[p], "Pixel " + p % SIDE + ' ' + p / SIDE);
                }
            }
        }
    }

    /**
     * The outline and the fill of a rectangle given as a polygon are those of the rectangle.
     */
    @Test
    void testRectangle()
    {
        final float[] points =
        {
            3.25F, 5.5F, 41.75F, 5.5F, 41.75F, 30.5F, 3.25F, 30.5F
        };
        shapes.width(2.0F).polygon(commands, points);
        final int[] outline = rasterize();
        commands.clear();
        shapes.fillPolygon(commands, points);
        final int[] fill = rasterize();

        for (int p = 0; p < outline.length; p++)
        {
            final int i = p % SIDE;
            final int j = p / SIDE;
            final double[] rectangle =
            {
                3.25, 5.5, 38.5, 25.0, 2.0
            };
            assertEquals(ShapeReference.inOutline(i, j, rectangle) ? 1 : 0, outline[p], "Pixel " + i + ' ' + j);
            assertEquals(ShapeReference.inRectangle(i, j, 3.25, 5.5, 38.5, 25.0) ? 1 : 0, fill[p]);
        }
    }

    /**
     * Two polygons that share an edge cover each pixel along it once.
     */
    @Test
    void testSharedEdge()
    {
        shapes.fillPolygon(commands, 2.0F, 2.0F, 61.0F, 2.0F, 7.3F, 58.9F);
        shapes.fillPolygon(commands, 61.0F, 2.0F, 61.0F, 58.9F, 7.3F, 58.9F);

        assertTrue(Arrays.stream(rasterize()).allMatch(count -> count <= 1));
        assertEquals(1, rasterize()[30 * SIDE + 34]);
        assertEquals(1, rasterize()[30 * SIDE + 35]);
    }

    /**
     * Fewer than three points and flat polygons cover nothing; the style applies to every entry.
     */
    @Test
    void testEmptyAndStyle()
    {
        shapes.fillPolygon(commands);
        shapes.polygon(commands, 1.0F, 1.0F, 20.0F, 20.0F);
        shapes.fillPolygon(commands, 1.0F, 1.0F, 20.0F, 1.0F, 40.0F, 1.0F);
        assertEquals(0, commands.size());

        shapes.layer(3).blend(BlendMode.MULTIPLY).fillPolygon(commands, POLYGONS[0]);
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            assertEquals(3, command.getLayer());
            assertEquals(BlendMode.MULTIPLY, command.getBlend());
        }
    }

    /**
     * Points that are not set, not finite or without their pair are refused before anything is added.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> shapes.fillPolygon(commands, (float[]) null));
        assertThrows(IllegalArgumentException.class, () -> shapes.polygon(commands, 1.0F, 2.0F, 3.0F));
        assertThrows(IllegalArgumentException.class,
                     () -> shapes.polygon(commands, 0.0F, 0.0F, 9.0F, 0.0F, 9.0F, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> shapes.fillPolygon(null, POLYGONS[0]));
        assertEquals(0, commands.size());
        shapes.close();
        assertThrows(IllegalStateException.class, () -> shapes.fillPolygon(commands, POLYGONS[0]));
    }

    /**
     * Once the buffer and the rows have their size, nothing allocates.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(this::frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > 0);
    }

    /**
     * Draws every polygon in many frames.
     */
    private void frames()
    {
        for (int i = 0; i < 200; i++)
        {
            commands.clear();
            for (final float[] points : POLYGONS)
            {
                shapes.fillPolygon(commands, points);
                shapes.polygon(commands, points);
            }
        }
    }

    /**
     * Texture store of the white pixel.
     */
    private static final class OnePixelStore implements TextureStore
    {
        @Override
        public int create(int width, int height, int[] argb)
        {
            return 1;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to free.
        }
    }
}
