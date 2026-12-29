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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link TileHeights} and of the cell under a point of a raised ground (REQ-MAP-030, ADR-0617).
 */
final class TileHeightsTest
{
    /**
     * Creates the test.
     */
    TileHeightsTest()
    {
        super();
    }

    /**
     * The heights of the cells in steps and in pixels, a copy of the values given.
     */
    @Test
    void testValues()
    {
        final int[] steps =
        {
            0, 1, 2, 3, 0, 4
        };
        final TileHeights heights = new TileHeights(3, 2, 8, steps);
        steps[0] = 9;
        assertAll(() -> assertEquals(3, heights.getWidth()),
                  () -> assertEquals(2, heights.getHeight()),
                  () -> assertEquals(8, heights.getStep()),
                  () -> assertEquals(0, heights.getSteps(0, 0)),
                  () -> assertEquals(2, heights.getSteps(2, 0)),
                  () -> assertEquals(3, heights.getSteps(0, 1)),
                  () -> assertEquals(32, heights.getPixels(2, 1)),
                  () -> assertEquals(32, heights.getMaxPixels()),
                  () -> assertEquals("TileHeights[3x2, step=8, max=32]", heights.toString()));
    }

    /**
     * Equal by size, step and heights.
     */
    @Test
    void testEquals()
    {
        final TileHeights heights = new TileHeights(2, 1, 4, new int[] {0, 2});
        final TileHeights same = new TileHeights(2, 1, 4, new int[] {0, 2});
        assertAll(() -> assertEquals(heights, heights),
                  () -> assertEquals(same, heights),
                  () -> assertEquals(same.hashCode(), heights.hashCode()),
                  () -> assertNotEquals(heights, new TileHeights(1, 2, 4, new int[] {0, 2})),
                  () -> assertNotEquals(heights, new TileHeights(2, 1, 8, new int[] {0, 1})),
                  () -> assertNotEquals(heights, new TileHeights(2, 1, 4, new int[] {0, 1})),
                  () -> assertNotEquals(heights, new Object()));
    }

    /**
     * Invalid values are refused.
     *
     * @param width The width.
     * @param height The height.
     * @param step The step.
     * @param value The height of the last cell of two.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1, 4, 0", "2, 0, 4, 0", "2, 1, 0, 0", "3, 1, 4, 0", "2, 1, 4, -1", "2, 1, 4, 536870912",
        "65536, 65536, 1, 0"
    })
    void testRefused(int width, int height, int step, int value)
    {
        final int[] steps =
        {
            0, value
        };
        assertThrows(IllegalArgumentException.class, () -> new TileHeights(width, height, step, steps));
    }

    /**
     * No height outside the map, no steps refused.
     */
    @Test
    void testOutside()
    {
        final TileHeights heights = new TileHeights(2, 1, 4, new int[2]);
        assertThrows(IllegalArgumentException.class, () -> new TileHeights(1, 1, 1, null));
        assertThrows(IndexOutOfBoundsException.class, () -> heights.getSteps(2, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> heights.getPixels(0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> heights.getPixels(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> heights.getSteps(0, 1));
    }

    /**
     * The cell under a point is the nearest raised one that holds it.
     */
    @Test
    void testPicking()
    {
        final TileLayout layout = new IsometricLayout(2, 2, 16, 8);
        final TileHeights heights = new TileHeights(2, 2, 4, new int[] {0, 2, 0, 0});
        // The center of the nearest cell, (1, 0), then the same raised by 8 pixels: where the farthest cell is.
        final double px = layout.getCellLeft(1, 0) + 8.0;
        final double py = layout.getCellBottom(1, 0) + 4.0;
        assertAll(() -> assertEquals(1, layout.getCellAt(px, py, null)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(px, py, heights)),
                  () -> assertEquals(2, layout.getCellAt(px, py + 8.0)),
                  () -> assertEquals(1, layout.getCellAt(px, py + 8.0, heights)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(Double.NaN, py, heights)));

        final TileHeights other = new TileHeights(2, 1, 4, new int[2]);
        assertThrows(IllegalArgumentException.class, () -> layout.getCellAt(px, py, other));
    }
}
