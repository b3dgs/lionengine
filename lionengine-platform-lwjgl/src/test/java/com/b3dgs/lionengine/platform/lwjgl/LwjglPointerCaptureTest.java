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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PointerCaptureContract;

/**
 * Binds {@link PointerCaptureContract} to {@link LwjglPointerCapture}, and tests what it applies to GLFW
 * (REQ-PLATFORM-004, ADR-0306).
 */
final class LwjglPointerCaptureTest extends PointerCaptureContract
{
    /** Window handle of the tests. */
    private static final long WINDOW = 7L;

    /** Horizontal position of the cursor, in device pixels. */
    private double x;
    /** Vertical position of the cursor, in device pixels. */
    private double y;

    @Override
    protected PointerCapture createCapture()
    {
        final LwjglPointerCapture capture = new LwjglPointerCapture();
        capture.move(x, y);
        return capture;
    }

    @Override
    protected void move(PointerCapture capture, double motionX, double motionY)
    {
        x += motionX;
        y += motionY;
        ((LwjglPointerCapture) capture).move(x, y);
    }

    /**
     * Nothing is applied until captured; a change is applied once; a change undone before the next frame applies
     * nothing; released, the cursor takes the visibility given.
     */
    @Test
    void testApply()
    {
        final LwjglPointerCapture capture = new LwjglPointerCapture();
        final FakeGlfw glfw = new FakeGlfw();

        assertFalse(capture.apply(glfw, WINDOW, true));
        assertEquals(0, glfw.getCursorCalls());

        capture.setCaptured(true);
        capture.setCaptured(false);
        assertFalse(capture.apply(glfw, WINDOW, true));
        assertFalse(glfw.isCursorCaptured());

        capture.setCaptured(true);
        assertTrue(capture.apply(glfw, WINDOW, true));
        assertTrue(glfw.isCursorCaptured());

        capture.setCaptured(false);
        assertFalse(capture.apply(glfw, WINDOW, false));
        assertFalse(glfw.isCursorCaptured());
        assertFalse(glfw.isCursorVisible());
        assertEquals(1, glfw.getCursorCalls());
    }

    /**
     * The first position after a change of mode only starts the motion: the jump GLFW makes then is not counted.
     */
    @Test
    void testJumpAfterApply()
    {
        final LwjglPointerCapture capture = new LwjglPointerCapture();
        capture.setCaptured(true);
        capture.move(10.0, 10.0);
        capture.apply(new FakeGlfw(), WINDOW, true);

        capture.move(500.0, 300.0);
        capture.move(502.0, 299.0);

        assertEquals(2.0, capture.takeMotionX(), 1.0e-9);
        assertEquals(-1.0, capture.takeMotionY(), 1.0e-9);
    }
}
