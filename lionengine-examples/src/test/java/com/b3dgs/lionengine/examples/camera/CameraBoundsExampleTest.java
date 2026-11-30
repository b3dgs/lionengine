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
package com.b3dgs.lionengine.examples.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link CameraBoundsExample}: a camera inside the bounds of a level, following a hero with a dead zone and a
 * look-ahead offset, then shaken on the edge (REQ-DOC-001, REQ-CAM-010).
 */
final class CameraBoundsExampleTest
{
    /** Tolerance of the edges, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    CameraBoundsExampleTest()
    {
        super();
    }

    /**
     * The snap lands on the bottom-left corner of the level, {@code (10, 7.5)}; the camera stays still 41 steps, while
     * the point 3 m ahead of the hero runs inside the dead zone ({@code 4 + 8 * 41 / 60 + 3 <= 12.5}); it ends on the
     * right edge, centered on {@code 54}, the frames never beyond {@code 64}; the shake shows beyond it, the position
     * staying on {@code 54}.
     */
    @Test
    void testRun()
    {
        final CameraBoundsExample.Result result = CameraBoundsExample.run();

        assertEquals(10.0, result.startX());
        assertEquals(7.5, result.startY());
        assertEquals(41, result.stillSteps());
        assertEquals(54.0, result.endX());
        assertEquals(CameraBoundsExample.LEVEL_WIDTH, result.rightEdge(), TOLERANCE);
        assertTrue(result.shakenRightEdge() > CameraBoundsExample.LEVEL_WIDTH,
                   () -> "Shaken right edge: " + result.shakenRightEdge());
        assertEquals(54.0, result.shakenX());
    }
}
