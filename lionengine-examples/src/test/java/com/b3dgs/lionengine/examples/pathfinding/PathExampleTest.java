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
package com.b3dgs.lionengine.examples.pathfinding;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.pathfinding.GridDistances;

/**
 * Tests of {@link PathExample}: the distances of the maze, through its tunnel (REQ-PATH-001, REQ-DOC-001).
 */
final class PathExampleTest
{
    /** Distance of a wall. */
    private static final int X = GridDistances.UNREACHABLE;

    /**
     * Creates the test.
     */
    PathExampleTest()
    {
        super();
    }

    /**
     * The target is 0; the far end of the middle row is one step from its first cell through the tunnel (3, then 4).
     */
    @Test
    void testRun()
    {
        assertArrayEquals(new int[]
        {
            X, 0, 1, 2, 3, 4, X,
            X, 1, X, X, X, 5, X,
            3, 2, 3, 4, 5, 5, 4,
            X, 3, X, X, X, 6, X,
            X, 4, 5, 6, 7, 7, X
        }, PathExample.run());
    }
}
