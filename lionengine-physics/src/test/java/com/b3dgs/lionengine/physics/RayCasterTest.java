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

package com.b3dgs.lionengine.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link RayCaster}: the nearest shape of a query, the same whatever the length of the pieces and equal to
 * testing every shape, refusals and allocation (REQ-PHYS-002, ADR-0210).
 */
final class RayCasterTest
{
    /** Allocation tolerance, in bytes, over every measured cast. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Random rays per reference test. */
    private static final int RAYS = 2000;

    /**
     * Returns the tile of a column and a row, one meter wide.
     *
     * @param column The column.
     * @param row The row.
     * @return The tile box.
     */
    private static Box tile(int column, int row)
    {
        return new Box(column + 0.5, row + 0.5, 1.0, 1.0);
    }

    /**
     * Returns random tiles of a grid of 20 by 20, one in five filled.
     *
     * @param random The random source.
     * @return The tiles.
     */
    private static Box[] grid(RandomSource random)
    {
        final Box[] tiles = new Box[400];
        int count = 0;
        for (int row = 0; row < 20; row++)
        {
            for (int column = 0; column < 20; column++)
            {
                if (random.nextInt(5) == 0)
                {
                    tiles[count] = tile(column, row);
                    count++;
                }
            }
        }
        final Box[] filled = new Box[count];
        System.arraycopy(tiles, 0, filled, 0, count);
        return filled;
    }

    /**
     * The default caster has pieces of one meter; a length that is not positive and finite is refused.
     */
    @Test
    void testPieceLength()
    {
        assertEquals(RayCaster.DEFAULT_PIECE_LENGTH, new RayCaster().getPieceLength());
        assertEquals(0.25, new RayCaster(0.25).getPieceLength());
        assertThrows(IllegalArgumentException.class, () -> new RayCaster(0.0));
        assertThrows(IllegalArgumentException.class, () -> new RayCaster(-1.0));
        assertThrows(IllegalArgumentException.class, () -> new RayCaster(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new RayCaster(Double.POSITIVE_INFINITY));
    }

    /**
     * A ray down a floor meets the top of the tile under it, a ray along a row meets the first wall, and the shape
     * met is copied.
     */
    @Test
    void testNearest()
    {
        final ShapeQuery query = new BoxListQuery(tile(0, 0), tile(1, 0), tile(2, 0), tile(3, 0), tile(6, 1),
                                                  tile(4, 1));
        final RayCaster caster = new RayCaster();
        final RayHit hit = new RayHit();
        final Box shape = new Box();

        assertTrue(caster.cast(query, 2.5, 5.0, 0.0, -10.0, hit, shape));
        assertEquals(0.4, hit.getFraction());
        assertEquals(1.0, hit.getY());
        assertEquals(1.0, hit.getNormalY());
        assertEquals(2.5, shape.getX());
        assertEquals(0.5, shape.getY());

        assertTrue(caster.cast(query, 0.5, 1.5, 9.0, 0.0, hit, shape));
        assertEquals(4.0, hit.getX());
        assertEquals(-1.0, hit.getNormalX());
        assertEquals(4.5, shape.getX());
    }

    /**
     * A ray that meets nothing leaves the hit and the shape unchanged; a ray along the seam of two tiles touches both
     * and meets neither.
     */
    @Test
    void testMissed()
    {
        final ShapeQuery query = new BoxListQuery(tile(1, 0), tile(2, 0));
        final RayCaster caster = new RayCaster();
        final RayHit hit = new RayHit();
        hit.set(0.5, 7.0, 7.0, 0.0, 0.0);
        final Box shape = new Box(7.0, 7.0, 1.0, 1.0);

        assertFalse(caster.cast(query, 5.0, 5.0, 3.0, 1.0, hit, shape));
        assertFalse(caster.cast(query, 2.0, 5.0, 0.0, -10.0, hit, shape));
        assertFalse(caster.cast(query, 1.5, 5.0, 0.0, -3.0, hit, shape));
        assertEquals(0.5, hit.getFraction());
        assertEquals(7.0, hit.getX());
        assertEquals(7.0, shape.getX());
    }

    /**
     * An origin inside a shape meets it at zero; on a tie, the first shape of the query order is met.
     */
    @Test
    void testInsideAndTie()
    {
        final Box first = new Box(0.5, 0.5, 1.0, 1.0);
        final Box second = new Box(0.5, 0.5, 1.0, 2.0);
        final RayCaster caster = new RayCaster();
        final RayHit hit = new RayHit();
        final Box shape = new Box();

        assertTrue(caster.cast(new BoxListQuery(first, second), 0.5, 0.5, 3.0, 3.0, hit, shape));
        assertEquals(0.0, hit.getFraction());
        assertEquals(1.0, shape.getHeight());
        assertTrue(caster.cast(new BoxListQuery(second, first), -2.0, 0.5, 3.0, 0.0, hit, shape));
        assertEquals(2.0, shape.getHeight());
    }

    /**
     * Random rays over a random grid meet the same nearest contact as testing every tile, whatever the length of the
     * pieces.
     *
     * @param pieceLength The length of a piece.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.25, 1.0, 7.0
    })
    void testReference(double pieceLength)
    {
        final RandomSource random = new RandomSource(4L);
        final Box[] tiles = grid(random);
        final ShapeQuery query = new BoxListQuery(tiles);
        final RayCaster caster = new RayCaster(pieceLength);
        final RayHit hit = new RayHit();
        final RayHit expected = new RayHit();
        final RayHit probe = new RayHit();
        final Box shape = new Box();
        for (int i = 0; i < RAYS; i++)
        {
            final double x = random.nextDouble() * 24.0 - 2.0;
            final double y = random.nextInt(2) == 0 ? random.nextInt(20) : random.nextDouble() * 20.0;
            final double dx = random.nextInt(3) == 0 ? 0.0 : random.nextDouble() * 30.0 - 15.0;
            final double dy = random.nextDouble() * 30.0 - 15.0;
            boolean met = false;
            for (final Box tile : tiles)
            {
                if (Ray.box(x, y, dx, dy, tile, probe) && (!met || probe.getFraction() < expected.getFraction()))
                {
                    expected.set(probe);
                    met = true;
                }
            }

            assertEquals(met, caster.cast(query, x, y, dx, dy, hit, shape));
            if (met)
            {
                assertEquals(expected.getFraction(), hit.getFraction());
                assertTrue(Ray.box(x, y, dx, dy, shape, probe));
                assertEquals(hit.getFraction(), probe.getFraction());
                assertEquals(hit.getNormalX(), probe.getNormalX());
                assertEquals(hit.getNormalY(), probe.getNormalY());
            }
        }
    }

    /**
     * A query finding more shapes than the buffer holds grows it and is repeated; a ray longer than the pieces allow
     * has longer pieces and still meets its shape.
     */
    @Test
    void testGrowthAndLongRay()
    {
        final Box[] tiles = new Box[50];
        for (int i = 0; i < tiles.length; i++)
        {
            tiles[i] = new Box(0.0, 0.0, 1.0 + i, 1.0 + i);
        }
        final RayCaster caster = new RayCaster();
        final RayHit hit = new RayHit();
        final Box shape = new Box();

        assertTrue(caster.cast(new BoxListQuery(tiles), -100.0, 0.0, 200.0, 0.0, hit, shape));
        assertEquals(50.0, shape.getWidth());
        assertTrue(caster.cast(new BoxListQuery(tile(999_998, 0)), 0.0, 0.5, 1_000_000.0, 0.0, hit, shape));
        assertEquals(999_998.0, hit.getX());
    }

    /**
     * Values that are not finite and {@code null} arguments are refused.
     */
    @Test
    void testRefused()
    {
        final RayCaster caster = new RayCaster();
        final ShapeQuery query = new BoxListQuery();
        final RayHit hit = new RayHit();
        final Box shape = new Box();

        assertThrows(IllegalArgumentException.class, () -> caster.cast(null, 0.0, 0.0, 1.0, 0.0, hit, shape));
        assertThrows(IllegalArgumentException.class, () -> caster.cast(query, 0.0, 0.0, 1.0, 0.0, null, shape));
        assertThrows(IllegalArgumentException.class, () -> caster.cast(query, 0.0, 0.0, 1.0, 0.0, hit, null));
        assertThrows(IllegalArgumentException.class, () -> caster.cast(query, Double.NaN, 0.0, 1.0, 0.0, hit, shape));
        assertThrows(IllegalArgumentException.class, () -> caster.cast(query, 0.0, 0.0, 1.0, Double.NEGATIVE_INFINITY, hit, shape));
    }

    /**
     * Repeated casts over a grid allocate nothing once the buffer fits, measured in steady state by
     * {@link AllocationMeasure}.
     */
    @Test
    void testAllocation()
    {
        final RandomSource random = new RandomSource(5L);
        final ShapeQuery query = new BoxListQuery(grid(random));
        final RayCaster caster = new RayCaster();
        final RayHit hit = new RayHit();
        final Box shape = new Box();
        final int[] met = new int[1];
        caster.cast(query, -1.0, -1.0, 22.0, 22.0, hit, shape);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                if (caster.cast(query, -1.0, i % 20 + 0.5, 22.0, 0.0, hit, shape))
                {
                    met[0]++;
                }
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(met[0] > 0);
    }
}
