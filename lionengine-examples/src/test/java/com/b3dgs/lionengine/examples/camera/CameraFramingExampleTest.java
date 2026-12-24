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
 * Runs {@link CameraFramingExample}: two fighters kept in view by the framing of the camera (REQ-DOC-001,
 * REQ-CAM-011).
 */
final class CameraFramingExampleTest
{
    /** Tolerance of the zoom once settled. */
    private static final double TOLERANCE = 1.0E-3;
    /** Tolerance of the pixels once settled. */
    private static final double PIXEL_TOLERANCE = 0.1;

    /**
     * Creates the test.
     */
    CameraFramingExampleTest()
    {
        super();
    }

    /**
     * The zoom goes from 1 to {@code 10 / 13} and back; apart, each fighter is one meter, {@code 640 / 13} pixels, from
     * its side of the frame; both stay in the frame during the whole run.
     */
    @Test
    void testRun()
    {
        final CameraFramingExample.Result result = CameraFramingExample.run();

        assertEquals(1.0, result.closeZoom());
        assertEquals(128.0, result.closePixels(), PIXEL_TOLERANCE);
        assertEquals(10.0 / 13.0, result.apartZoom(), TOLERANCE);
        assertEquals(640.0 / 13.0, result.apartLeft(), PIXEL_TOLERANCE);
        assertEquals(640.0 - 640.0 / 13.0, result.apartRight(), PIXEL_TOLERANCE);
        assertTrue(result.lowestInset() > 0.0, () -> "Inset: " + result.lowestInset());
        assertEquals(1.0, result.finalZoom(), TOLERANCE);
    }
}
