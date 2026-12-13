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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link TileLayer}: its cells by column and row from the bottom-left, copied at the creation; each invalid
 * argument refused; its equality by content (ADR-0380).
 */
final class TileLayerTest
{
    /** The key of a tileset. */
    private static final ResourceKey TILESET = new ResourceKey("levels/tiles.json");

    /**
     * Creates a layer of 2 by 1 cells.
     *
     * @param name The name.
     * @param tiles The tiles.
     * @return The layer.
     */
    private static TileLayer layer(String name, int... tiles)
    {
        return new TileLayer(name, TILESET, 2, 1, tiles, null);
    }

    /**
     * Returns the invalid arguments.
     *
     * @return The cases: name, tileset, width, height, tiles, orientations.
     */
    static Stream<Arguments> invalid()
    {
        final int[] two = new int[2];
        return Stream.of(Arguments.of(null, TILESET, 2, 1, two, null),
                         Arguments.of("", TILESET, 2, 1, two, null),
                         Arguments.of("a", null, 2, 1, two, null),
                         Arguments.of("a", TILESET, 0, 1, new int[0], null),
                         Arguments.of("a", TILESET, 1, 0, new int[0], null),
                         Arguments.of("a", TILESET, 65_536, 65_536, two, null),
                         Arguments.of("a", TILESET, 2, 1, null, null),
                         Arguments.of("a", TILESET, 2, 1, new int[3], null),
                         Arguments.of("a", TILESET, 2, 1, two, new int[1]),
                         Arguments.of("a", TILESET, 2, 1, new int[]
                         {
                             0, -2
                         }, null),
                         Arguments.of("a", TILESET, 2, 1, new int[]
                         {
                             0, TileMap.MAX_TILES
                         }, null),
                         Arguments.of("a", TILESET, 2, 1, two, new int[]
                         {
                             0, TileOrientation.COUNT
                         }),
                         Arguments.of("a", TILESET, 2, 1, two, new int[]
                         {
                             -1, 0
                         }),
                         Arguments.of("a", TILESET, 2, 1, new int[]
                         {
                             TileMap.EMPTY, 0
                         }, new int[]
                         {
                             TileOrientation.FLIP_VERTICAL, 0
                         }));
    }

    /**
     * Each invalid argument is refused.
     *
     * @param name The name.
     * @param tileset The tileset.
     * @param width The width.
     * @param height The height.
     * @param tiles The tiles.
     * @param orientations The orientations.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String name, ResourceKey tileset, int width, int height, int[] tiles, int[] orientations)
    {
        assertThrows(IllegalArgumentException.class,
                     () -> new TileLayer(name, tileset, width, height, tiles, orientations));
    }

    /**
     * The cells are read by column and row from the bottom-left, copied at the creation, with their orientation.
     */
    @Test
    void testCells()
    {
        final int[] tiles =
        {
            0, TileMap.EMPTY, TileMap.MAX_TILES - 1, 3, 4, 5
        };
        final int[] orientations =
        {
            TileOrientation.NONE,
            TileOrientation.NONE,
            TileOrientation.ROTATE_270,
            TileOrientation.FLIP_VERTICAL,
            TileOrientation.FLIP_DIAGONAL,
            TileOrientation.ROTATE_180
        };
        final TileLayer layer = new TileLayer("ground", TILESET, 3, 2, tiles, orientations);
        tiles[0] = 9;
        orientations[2] = TileOrientation.NONE;

        assertEquals("ground", layer.name());
        assertEquals(TILESET, layer.tileset());
        assertEquals(3, layer.width());
        assertEquals(2, layer.height());
        assertEquals(0, layer.getTile(0, 0));
        assertEquals(TileMap.EMPTY, layer.getTile(1, 0));
        assertEquals(TileOrientation.NONE, layer.getOrientation(1, 0));
        assertEquals(TileMap.MAX_TILES - 1, layer.getTile(2, 0));
        assertEquals(TileOrientation.ROTATE_270, layer.getOrientation(2, 0));
        assertEquals(3, layer.getTile(0, 1));
        assertEquals(TileOrientation.FLIP_VERTICAL, layer.getOrientation(0, 1));
        assertEquals(TileOrientation.ROTATE_180, layer.getOrientation(2, 1));
        assertEquals("0 . 268435455dh", layer.getRow(0));
        assertEquals("3v 4d 5hv", layer.getRow(1));
    }

    /**
     * A cell outside the layer is refused.
     */
    @Test
    void testOutside()
    {
        final TileLayer layer = layer("a", 0, 1);

        assertThrows(IndexOutOfBoundsException.class, () -> layer.getTile(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getTile(2, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getOrientation(0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getOrientation(0, 1));
    }

    /**
     * Two layers are equal when their name, tileset, size and cells are.
     */
    @Test
    void testEquals()
    {
        final TileLayer layer = layer("a", 0, 1);

        assertEquals(layer, layer);
        assertEquals(layer, layer("a", 0, 1));
        assertEquals(layer.hashCode(), layer("a", 0, 1).hashCode());
        assertNotEquals(layer, layer("b", 0, 1));
        assertNotEquals(layer, layer("a", 0, 2));
        assertNotEquals(layer, new TileLayer("a", new ResourceKey("t.json"), 2, 1, new int[2], null));
        assertNotEquals(layer, new TileLayer("a", TILESET, 1, 2, new int[]
        {
            0, 1
        }, null));
        assertNotEquals(layer, new Object());
        assertTrue(layer.toString().contains("name=a"), layer.toString());
    }
}
