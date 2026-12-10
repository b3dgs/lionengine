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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Contract of {@link PointerCapture}, bound by each implementation (ADR-0306): the value as given, and the motion
 * accumulated only while captured, forgotten once taken or released.
 *
 * @since 11.0.0
 */
public abstract class PointerCaptureContract
{
    /** Tolerance of the motion, in device pixels. */
    private static final double EPSILON = 1.0e-9;

    /**
     * Creates the capture under test, not set by the game.
     *
     * @return The capture.
     */
    protected abstract PointerCapture createCapture();

    /**
     * Moves the mouse of the capture under test, as the window system would report it.
     *
     * @param capture The capture created by {@link #createCapture()}.
     * @param x The horizontal motion in device pixels.
     * @param y The vertical motion in device pixels.
     */
    protected abstract void move(PointerCapture capture, double x, double y);

    /**
     * The pointer is free until the game captures it, and the value is read back as given.
     */
    @Test
    void testCaptured()
    {
        final PointerCapture capture = createCapture();
        assertFalse(capture.isCaptured());

        capture.setCaptured(true);
        assertTrue(capture.isCaptured());
        capture.setCaptured(true);
        assertTrue(capture.isCaptured());
        capture.setCaptured(false);
        assertFalse(capture.isCaptured());
    }

    /**
     * A released pointer gives no motion.
     */
    @Test
    void testReleasedNoMotion()
    {
        final PointerCapture capture = createCapture();

        move(capture, 4.0, 3.0);

        assertEquals(0.0, capture.takeMotionX(), EPSILON);
        assertEquals(0.0, capture.takeMotionY(), EPSILON);
    }

    /**
     * The motion of a captured pointer is accumulated, then forgotten once taken.
     */
    @Test
    void testMotion()
    {
        final PointerCapture capture = createCapture();
        capture.setCaptured(true);

        move(capture, 4.0, -3.0);
        move(capture, 2.0, 1.0);

        assertEquals(6.0, capture.takeMotionX(), EPSILON);
        assertEquals(-2.0, capture.takeMotionY(), EPSILON);
        assertEquals(0.0, capture.takeMotionX(), EPSILON);
        assertEquals(0.0, capture.takeMotionY(), EPSILON);
    }

    /**
     * Releasing forgets the motion not taken.
     */
    @Test
    void testReleaseForgets()
    {
        final PointerCapture capture = createCapture();
        capture.setCaptured(true);
        move(capture, 5.0, 5.0);

        capture.setCaptured(false);
        capture.setCaptured(true);

        assertEquals(0.0, capture.takeMotionX(), EPSILON);
        assertEquals(0.0, capture.takeMotionY(), EPSILON);
    }
}
