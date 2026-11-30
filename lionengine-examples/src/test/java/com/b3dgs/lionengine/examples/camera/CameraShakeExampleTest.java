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
 * Runs {@link CameraShakeExample}: an explosion shake, a weaker shake ignored, a tap picked without the shake
 * (REQ-DOC-001, REQ-CAM-006, REQ-CAM-007).
 */
final class CameraShakeExampleTest
{
    /** Tolerance of the positions, in meters, and of the pixels. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    CameraShakeExampleTest()
    {
        super();
    }

    /**
     * The shake ends on step 30; the weaker shake on step 10 left the decayed explosion amplitude, {@code 0.5 * 2 / 3};
     * the hero moved on the screen, by at most 8 pixels; the tap picked the camera center in every frame; the camera
     * did not move and the hero is back on its pixel {@code (192, 176)}.
     */
    @Test
    void testRun()
    {
        final CameraShakeExample.Result result = CameraShakeExample.run();

        assertEquals(30, result.steps());
        assertEquals(0.5 * 2.0 / 3.0, result.weakAmplitude(), TOLERANCE);
        assertTrue(result.heroMove() > 1.0 && result.heroMove() <= 8.0, () -> "Hero move: " + result.heroMove());
        assertEquals(0.0, result.tapJitter(), TOLERANCE);
        assertEquals(10.0, result.cameraX());
        assertEquals(5.0, result.cameraY());
        assertEquals(192.0, result.heroScreenX(), TOLERANCE);
        assertEquals(176.0, result.heroScreenY(), TOLERANCE);
    }
}
