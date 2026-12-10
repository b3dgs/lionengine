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
package com.b3dgs.lionengine.platform.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PointerCaptureContract;

/**
 * Binds {@link PointerCaptureContract} to {@link AwtPointerCapture} over a fake screen, and tests how it holds the
 * pointer (REQ-PLATFORM-004, ADR-0306).
 */
final class AwtPointerCaptureTest extends PointerCaptureContract
{
    /** Tolerance of the motion, in device pixels. */
    private static final double EPSILON = 1.0e-9;

    /**
     * A screen with a canvas of 400 by 200 at {@code (100, 50)}, the pointer in its middle.
     */
    private static final class FakeScreen extends AwtPointerScreen
    {
        /** Moves made, as {@code x,y}. */
        private final List<String> moves = new ArrayList<>();
        /** Pointer position. */
        private final Point pointer = new Point(300, 150);
        /** Scale. */
        private double scale = 1.0;
        /** {@code true} if the window has the focus. */
        private boolean focused = true;

        /**
         * Creates the screen.
         */
        FakeScreen()
        {
            super(new Canvas());
        }

        @Override
        Point getPointer()
        {
            return new Point(pointer);
        }

        @Override
        Rectangle getArea()
        {
            return focused ? new Rectangle(100, 50, 400, 200) : null;
        }

        @Override
        double getScale()
        {
            return scale;
        }

        @Override
        synchronized void movePointer(int x, int y)
        {
            moves.add(x + "," + y);
            pointer.setLocation(x, y);
        }
    }

    /** The fake screen of the capture under test. */
    private final FakeScreen screen = new FakeScreen();

    @Override
    protected PointerCapture createCapture()
    {
        return new AwtPointerCapture(screen, new AwtCursor(new Canvas(), task ->
        {
            // Not run: the cursor needs a display
        }));
    }

    @Override
    protected void move(PointerCapture capture, double x, double y)
    {
        screen.pointer.translate((int) x, (int) y);
    }

    /**
     * The pointer leaving the middle half of the canvas is brought back to its middle, the move back not counted; the
     * motion is scaled to device pixels.
     */
    @Test
    void testHeld()
    {
        final PointerCapture capture = createCapture();
        screen.scale = 2.0;
        capture.setCaptured(true);

        screen.pointer.translate(150, 0);
        assertEquals(300.0, capture.takeMotionX(), EPSILON);
        assertEquals(List.of("300,150"), screen.moves);

        screen.pointer.translate(-10, 5);
        assertEquals(-20.0, capture.takeMotionX(), EPSILON);
        assertEquals(10.0, capture.takeMotionY(), EPSILON);
        assertEquals(1, screen.moves.size());
    }

    /**
     * Without the focus the pointer is left free and gives no motion; the motion starts again with the focus.
     */
    @Test
    void testUnfocused()
    {
        final PointerCapture capture = createCapture();
        capture.setCaptured(true);
        screen.focused = false;

        screen.pointer.translate(500, 0);
        assertEquals(0.0, capture.takeMotionX(), EPSILON);
        assertTrue(screen.moves.isEmpty());

        screen.focused = true;
        assertEquals(0.0, capture.takeMotionX(), EPSILON);
        screen.pointer.translate(3, 0);
        assertEquals(3.0, capture.takeMotionX(), EPSILON);
    }

    /**
     * The canvas shows the blank cursor while captured, and the cursor asked for once released.
     */
    @Test
    void testCursor()
    {
        final List<Runnable> tasks = new ArrayList<>();
        final AwtCursor cursor = new AwtCursor(new Canvas(), tasks::add);
        final AwtPointerCapture capture = new AwtPointerCapture(screen, cursor);

        capture.setCaptured(true);
        assertEquals(1, tasks.size());
        cursor.setVisible(false);
        assertEquals(1, tasks.size());
        capture.setCaptured(false);
        assertEquals(1, tasks.size());
        cursor.setVisible(true);
        assertEquals(2, tasks.size());
        capture.setCaptured(true);
        capture.setCaptured(false);

        assertEquals(4, tasks.size());
        assertTrue(cursor.isVisible());
        assertFalse(capture.isCaptured());
    }
}
