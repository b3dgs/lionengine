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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.examples.pathfinding.GridPathExample;
import com.b3dgs.lionengine.pathfinding.GridMoves;

/**
 * Tests of {@link SteeringExample}: the walker at rest at the end of the A* path of {@link GridPathExample}, and the
 * hunter catching the runner that evades it (REQ-STD-019, REQ-DOC-001, ADR-0240).
 */
final class SteeringExampleTest
{
    /** Tolerance of the end of the path, in meters, and of the speed at rest, in meters per second. */
    private static final double REST = 0.01;
    /** The step at which the walker first comes within reach of the last point. */
    private static final int REACHED_STEP = 359;
    /** The step at which the hunter catches the runner. */
    private static final int CAUGHT_STEP = 218;
    /** Cells of the path with eight moves. */
    private static final int CELLS = 12;

    /**
     * The points of the path are the centers of its cells, in meters.
     */
    @Test
    void testPoints()
    {
        final double[] points = SteeringExample.toPoints(GridPathExample.run(GridMoves.EIGHT));

        assertEquals(CELLS * 2, points.length);
        assertEquals(0.5, points[0]);
        assertEquals(0.5, points[1]);
        assertEquals(GridPathExample.GOAL_X + 0.5, points[points.length - 2]);
        assertEquals(GridPathExample.GOAL_Y + 0.5, points[points.length - 1]);
    }

    /**
     * The walker reaches the end of the path, then comes to rest on its last point; the hunter catches the runner,
     * which fled before.
     */
    @Test
    void testRun()
    {
        final SteeringExample.Result result = SteeringExample.run(GridPathExample.run(GridMoves.EIGHT));

        assertEquals(GridPathExample.GOAL_X + 0.5, result.walkerX(), REST);
        assertEquals(GridPathExample.GOAL_Y + 0.5, result.walkerY(), REST);
        assertTrue(result.walkerSpeed() < REST, "Speed " + result.walkerSpeed());
        assertEquals(REACHED_STEP, result.reachedStep());
        assertEquals(CAUGHT_STEP, result.caughtStep());
        assertTrue(result.runnerFlight() > 0.0, "Flight " + result.runnerFlight());
    }
}
