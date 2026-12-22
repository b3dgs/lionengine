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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;

/**
 * Tests of the size checks of {@link TileCells}, in code and at the place of a file (ADR-0462).
 */
final class TileCellsTest
{
    /**
     * Creates the test.
     */
    TileCellsTest()
    {
        super();
    }

    /**
     * A map has at most {@link TileMap#MAX_CELLS} cells.
     */
    @Test
    void testMapSize()
    {
        assertDoesNotThrow(() -> TileCells.checkMapSize(8192, 8192));
        assertThrows(IllegalArgumentException.class, () -> TileCells.checkMapSize(8193, 8192));
        assertThrows(IllegalArgumentException.class, () -> TileCells.checkMapSize(Integer.MAX_VALUE, 2));
        assertThrows(IllegalArgumentException.class, () -> TileCells.checkMapSize(0, 1));
    }

    /**
     * The maps of the stacked tiles of a layer have at most {@link TileMap#MAX_CELLS} cells together, the error located
     * at the size in the file.
     */
    @Test
    void testStackedMaps()
    {
        final Configuration layer = new Configuration(new JsonReader().read("{\"w\": 8192}", "a.ldtk").asObject());
        assertDoesNotThrow(() -> TileCells.checkMapSize(layer, "w", 8192, 4096, 2));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> TileCells.checkMapSize(layer, "w", 8192, 4096, 3));

        assertTrue(exception.getMessage().startsWith("Too many cells: 8192x4096 in 3 maps"), exception.getMessage());
        assertEquals("$.w", exception.getPath());
    }
}
