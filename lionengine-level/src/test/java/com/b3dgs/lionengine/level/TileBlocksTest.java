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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileBlock;

/**
 * Tests of {@link TileBlocks} (REQ-MAP-025, ADR-0434).
 */
final class TileBlocksTest
{
    /**
     * Creates the test.
     */
    TileBlocksTest()
    {
        super();
    }

    /**
     * The blocks keep their order and refuse a {@code null} block, a name given twice and a {@code null} tileset.
     */
    @Test
    void testBlocks()
    {
        final ResourceKey key = new ResourceKey("tiles/learnt.json");
        final TileBlocks blocks = new TileBlocks(key);
        final TileBlock first = new TileBlock("first", 1, 1, new int[]
        {
            0
        }, null);
        final TileBlock second = new TileBlock("second", 1, 1, new int[]
        {
            1
        }, null);
        blocks.add(first);
        blocks.add(second);

        assertSame(key, blocks.getTileset());
        assertEquals(2, blocks.size());
        assertSame(first, blocks.get(0));
        assertSame(second, blocks.find("second"));
        assertNull(blocks.find("third"));
        assertThrows(IllegalArgumentException.class, () -> blocks.add(first));
        assertThrows(IllegalArgumentException.class, () -> blocks.add(null));
        assertThrows(IllegalArgumentException.class, () -> new TileBlocks(null));
        assertThrows(IndexOutOfBoundsException.class, () -> blocks.get(2));
        assertEquals(2, blocks.size());
    }
}
