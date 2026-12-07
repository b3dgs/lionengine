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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link RasterResources} and the default raster methods of {@link TextureStore} (ADR-0245, REQ-RASTER-001).
 */
final class RasterResourcesTest
{
    /** Width of the index maps. */
    private static final int WIDTH = 3;
    /** Height of the index maps. */
    private static final int HEIGHT = 2;
    /** Number of colors. */
    private static final int COLORS = 4;

    /**
     * A texture store that holds no raster resource keeps the default methods, which refuse and name it.
     */
    @Test
    void testDefaults()
    {
        final TextureStore store = new PlainStore();
        final byte[] slots = new byte[WIDTH * HEIGHT];
        final int[] rgb = new int[COLORS];

        final UnsupportedOperationException indexMap = assertThrows(UnsupportedOperationException.class,
                                                                    () -> store.createIndexMap(0,
                                                                                               0,
                                                                                               WIDTH,
                                                                                               HEIGHT,
                                                                                               COLORS,
                                                                                               slots));
        assertTrue(indexMap.getMessage().endsWith(store.toString()), indexMap.getMessage());
        assertThrows(UnsupportedOperationException.class, () -> store.createLinePalette(COLORS, 1, rgb));
        assertThrows(UnsupportedOperationException.class, () -> store.update(1));
        assertEquals(1, store.create(1, 1, rgb));
    }

    /**
     * An index map with edges that are not negative, positive sizes, 1 to 255 colors and at least one slot per texel,
     * none above its number of colors, is accepted; so is a longer array, whose other values are not read.
     */
    @Test
    void testIndexMapAccepted()
    {
        final byte[] slots =
        {
            0, 1, 2, 3, 4, 0, (byte) 0xFF
        };

        assertDoesNotThrow(() -> RasterResources.checkIndexMap(0, 0, WIDTH, HEIGHT, COLORS, slots));
        assertDoesNotThrow(() -> RasterResources.checkIndexMap(7, 9, 1, 1, 1, new byte[1]));
        assertDoesNotThrow(() -> RasterResources.checkIndexMap(0, 0, 1, 1, RasterResources.MAX_COLORS, new byte[]
        {
            (byte) 0xFF
        }));
    }

    /**
     * An index map with a negative edge, a size that is not positive, no slots, too few slots, a number of colors
     * outside 1 to 255 or a slot above its number of colors is refused, the slot named by its place.
     */
    @Test
    void testIndexMapRefused()
    {
        final byte[] slots =
        {
            0, 1, 2, 3, 4, 0, (byte) 0xFF
        };
        final byte[] above =
        {
            0, 1, 2, 3, 4, 5
        };

        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(-1, 0, WIDTH, HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, -1, WIDTH, HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, 0, HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, WIDTH, 0, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, WIDTH, HEIGHT, COLORS, null));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, WIDTH, HEIGHT + 1, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, WIDTH, HEIGHT, 0, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkIndexMap(0, 0, WIDTH, HEIGHT, RasterResources.MAX_COLORS + 1, slots));
        final IllegalArgumentException slot = assertThrows(IllegalArgumentException.class,
                                                           () -> RasterResources.checkIndexMap(0,
                                                                                               0,
                                                                                               WIDTH,
                                                                                               HEIGHT,
                                                                                               COLORS,
                                                                                               above));
        assertEquals("Slot 5 above 4 colors at 5", slot.getMessage());
    }

    /**
     * A line palette needs 1 to 255 colors, a positive number of lines and at least one value per color and line.
     */
    @Test
    void testLinePalette()
    {
        final int[] rgb = new int[COLORS * HEIGHT + 1];

        assertDoesNotThrow(() -> RasterResources.checkLinePalette(COLORS, HEIGHT, rgb));
        assertDoesNotThrow(() -> RasterResources.checkLinePalette(1, 1, rgb));
        assertDoesNotThrow(() -> RasterResources.checkLinePalette(RasterResources.MAX_COLORS,
                                                                  1,
                                                                  new int[RasterResources.MAX_COLORS]));
        assertThrows(IllegalArgumentException.class, () -> RasterResources.checkLinePalette(0, HEIGHT, rgb));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkLinePalette(RasterResources.MAX_COLORS + 1, 1, rgb));
        assertThrows(IllegalArgumentException.class, () -> RasterResources.checkLinePalette(COLORS, 0, rgb));
        assertThrows(IllegalArgumentException.class, () -> RasterResources.checkLinePalette(COLORS, HEIGHT, null));
        assertThrows(IllegalArgumentException.class, () -> RasterResources.checkLinePalette(COLORS, HEIGHT + 1, rgb));
        assertThrows(IllegalArgumentException.class,
                     () -> RasterResources.checkLinePalette(RasterResources.MAX_COLORS, Integer.MAX_VALUE, rgb));
    }

    /**
     * Texture store without raster resources, as the fake of a test.
     */
    private static final class PlainStore implements TextureStore
    {
        /**
         * Creates the store.
         */
        PlainStore()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            return 1;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }
}
