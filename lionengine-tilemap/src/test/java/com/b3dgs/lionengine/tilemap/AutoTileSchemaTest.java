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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests {@link AutoTileSchema}: the declared bounds are those the loader checks (REQ-EDIT-002, ADR-0331).
 */
final class AutoTileSchemaTest
{
    /**
     * The masks are bytes, the tiles and the version start at their minimum.
     */
    @Test
    void testBounds()
    {
        assertEquals(Integer.valueOf(0), AutoTileSchema.NEIGHBORS.getMin());
        assertEquals(Integer.valueOf(AutoTileRules.ALL), AutoTileSchema.NEIGHBORS.getMax());
        assertEquals(Integer.valueOf(0), AutoTileSchema.CARE.getMin());
        assertEquals(Integer.valueOf(AutoTileRules.ALL), AutoTileSchema.CARE.getMax());
        assertEquals(Integer.valueOf(0), AutoTileSchema.TILE.getMin());
        assertEquals(Integer.valueOf(0), AutoTileSchema.FIRST.getMin());
        assertEquals(AutoTileSchema.FIRST, AutoTileSchema.LAST.getNotBelow());
        assertEquals(Integer.valueOf(1), AutoTileSchema.SCHEMA.get(1).getMin());
        assertEquals(Integer.valueOf(AutoTileRulesLoader.VERSION), AutoTileSchema.SCHEMA.get(1).getMax());
    }

    /**
     * The rules are required, the members of version 2 are optional.
     */
    @Test
    void testRequired()
    {
        assertTrue(AutoTileSchema.RULES.isRequired());
        assertTrue(AutoTileSchema.NAME.isRequired());
        assertTrue(AutoTileSchema.TILES.isRequired());
        assertFalse(AutoTileSchema.TERRAINS.isRequired());
        assertFalse(AutoTileSchema.VARIANT_LIST.isRequired());
        assertFalse(AutoTileSchema.TERRAIN.isRequired());
        assertFalse(AutoTileSchema.LAST.isRequired());
    }
}
