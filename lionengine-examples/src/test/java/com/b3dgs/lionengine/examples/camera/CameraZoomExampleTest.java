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
 * Runs {@link CameraZoomExample}: a zoom animated towards an anchor, then back on the center (REQ-DOC-001,
 * REQ-CAM-002).
 */
final class CameraZoomExampleTest
{
    /** Tolerance of the positions, in meters, and of the pixels. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    CameraZoomExampleTest()
    {
        super();
    }

    /**
     * The zoom in ends on step 30 with the center at {@code (11, 3.25)} and the hero on its pixel {@code (192, 176)},
     * which it kept in every frame; the zoom out ends on step 15 at zoom 1.
     */
    @Test
    void testRun()
    {
        final CameraZoomExample.Result result = CameraZoomExample.run();

        assertEquals(30, result.steps());
        assertEquals(11.0, result.zoomedX(), TOLERANCE);
        assertEquals(3.25, result.zoomedY(), TOLERANCE);
        assertEquals(192.0, result.heroScreenX(), TOLERANCE);
        assertEquals(176.0, result.heroScreenY(), TOLERANCE);
        assertTrue(result.drift() < TOLERANCE, () -> "Drift: " + result.drift());
        assertEquals(15, result.outSteps());
        assertEquals(1.0, result.finalZoom());
    }
}
