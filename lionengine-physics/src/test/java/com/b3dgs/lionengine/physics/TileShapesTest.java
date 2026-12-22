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

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TileShapes}: the kinds of tiles an implementation does not have answer no shape (ADR-0463).
 */
final class TileShapesTest
{
    /**
     * A provider of solid shapes only, a lambda, finds them and nothing else.
     */
    @Test
    void testDefaults()
    {
        final TileShapes tiles = (area, results) -> 1;
        final Box area = new Box(0.0, 0.0, 1.0, 1.0);

        assertEquals(1, tiles.query(area, new Box[0]));
        assertEquals(0, tiles.queryPlatforms(area, new Box[0]));
        assertEquals(0, tiles.querySlopes(area, new Slope[0]));
        assertEquals(0, tiles.querySides(area, new SidedBox[0]));
    }
}
