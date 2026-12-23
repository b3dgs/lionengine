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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link Radians} and {@link Rotations}: conversions with the bits of the JDK, and a cosine and a sine kept
 * until the angle changes (REQ-DET-003, ADR-0476).
 */
final class RadiansTest
{
    /** Random angles. */
    private static final int ANGLES = 10_000;

    /**
     * The conversions give the bits of {@link Math} of the JDK.
     */
    @Test
    void testConversions()
    {
        final RandomSource random = new RandomSource(1L);
        for (int i = 0; i < ANGLES; i++)
        {
            final double value = random.nextDouble() * 1440.0 - 720.0;

            assertEquals(Math.toRadians(value), Radians.fromDegrees(value));
            assertEquals(Math.toDegrees(value), Radians.toDegrees(value));
        }
    }

    /**
     * Each body has the cosine and the sine of its own angle, computed again for another one, a body first turned at
     * zero and arrays allocated again included.
     */
    @Test
    void testRotations()
    {
        final Rotations rotations = new Rotations(2);
        rotations.turn(0, 0.0);
        rotations.turn(1, 1.0);
        assertRotation(rotations, 0, 0.0);
        assertRotation(rotations, 1, 1.0);

        rotations.turn(1, -2.5);
        rotations.turn(1, -2.5);
        assertRotation(rotations, 1, -2.5);

        rotations.allocate(3);
        rotations.turn(2, 1.0);
        rotations.turn(0, 0.0);
        assertRotation(rotations, 2, 1.0);
        assertRotation(rotations, 0, 0.0);
    }

    /**
     * Checks the cosine and the sine of a body.
     *
     * @param rotations The rotations.
     * @param body The body.
     * @param radians Its angle, in radians.
     */
    private static void assertRotation(Rotations rotations, int body, double radians)
    {
        final double degrees = Radians.toDegrees(radians);
        assertEquals(Angles.cos(degrees), rotations.cos[body]);
        assertEquals(Angles.sin(degrees), rotations.sin[body]);
    }
}
