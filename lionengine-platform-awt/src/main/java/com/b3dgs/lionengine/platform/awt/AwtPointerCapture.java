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

import java.awt.Point;
import java.awt.Rectangle;

import com.b3dgs.lionengine.platform.PointerCapture;

/**
 * The capture of the pointer to the canvas of the AWT window (REQ-PLATFORM-004, ADR-0306).
 *
 * <p>
 * AWT can neither hide the pointer from the system nor report its motion beyond the window, so the capture reads the
 * position of the pointer on the screen each time the game takes its motion, and brings the pointer back to the middle
 * of the canvas with {@code java.awt.Robot} once it leaves the middle half of the canvas, through a
 * {@link AwtPointerScreen}: the motion is the difference between two positions read, the move back excluded, in AWT
 * units times the scale of the canvas, so device pixels. The pointer is held only while the window has the focus and
 * the game takes the motion, once per step; it cannot escape the window between two steps unless it crosses a quarter
 * of the canvas in one, and is then brought back at the next one. Captured, the canvas shows the blank cursor of the
 * {@link AwtCursor}. Without a screen to read (a headless system) or a robot (a system refusing it), the capture keeps
 * its value and gives no motion, or does not hold the pointer. Thread-safe.
 * </p>
 */
final class AwtPointerCapture implements PointerCapture
{
    /** Divisor of the canvas size giving the margin of the middle zone the pointer is kept in. */
    private static final int MARGIN_DIVISOR = 4;

    /**
     * Tells whether a position is in the middle half of an area, borders included.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param area The area.
     * @return {@code true} if inside the middle half.
     */
    private static boolean isInMiddle(int x, int y, Rectangle area)
    {
        final int marginX = area.width / MARGIN_DIVISOR;
        final int marginY = area.height / MARGIN_DIVISOR;
        final boolean insideX = x >= area.x + marginX && x <= area.x + area.width - marginX;
        final boolean insideY = y >= area.y + marginY && y <= area.y + area.height - marginY;
        return insideX && insideY;
    }

    /** The screen the pointer is read from and moved on. */
    private final AwtPointerScreen screen;
    /** The cursor of the canvas, blank while captured. */
    private final AwtCursor cursor;
    /** Captured flag. */
    private boolean captured;
    /** {@code true} once a position is known since the capture. */
    private boolean started;
    /** Last horizontal position on the screen, in AWT units. */
    private int lastX;
    /** Last vertical position on the screen, in AWT units. */
    private int lastY;
    /** Horizontal motion not taken, in device pixels. */
    private double motionX;
    /** Vertical motion not taken, in device pixels. */
    private double motionY;

    /**
     * Creates a released capture.
     *
     * @param screen The screen the pointer is read from and moved on.
     * @param cursor The cursor of the canvas.
     */
    AwtPointerCapture(AwtPointerScreen screen, AwtCursor cursor)
    {
        this.screen = screen;
        this.cursor = cursor;
    }

    /**
     * Reads the position of the pointer, accumulates its motion since the last one and brings it back to the middle of
     * the canvas once it left the middle half; nothing when released, and the motion starts again when the window
     * has not the focus.
     */
    private void poll()
    {
        final Rectangle area = captured ? screen.getArea() : null;
        final Point pointer = area != null ? screen.getPointer() : null;
        if (pointer == null)
        {
            started = false;
        }
        else
        {
            hold(pointer, area);
        }
    }

    /**
     * Accumulates the motion of the pointer since the last position and brings it back to the middle of the canvas
     * once it left the middle half.
     *
     * @param pointer The position of the pointer on the screen.
     * @param area The content of the canvas on the screen.
     */
    private void hold(Point pointer, Rectangle area)
    {
        if (started)
        {
            final double scale = screen.getScale();
            motionX += (pointer.x - lastX) * scale;
            motionY += (pointer.y - lastY) * scale;
        }
        started = true;
        lastX = pointer.x;
        lastY = pointer.y;
        if (!isInMiddle(pointer.x, pointer.y, area))
        {
            lastX = area.x + area.width / 2;
            lastY = area.y + area.height / 2;
            screen.movePointer(lastX, lastY);
        }
    }

    @Override
    public synchronized void setCaptured(boolean captured)
    {
        if (captured != this.captured)
        {
            this.captured = captured;
            started = false;
            motionX = 0.0;
            motionY = 0.0;
            cursor.setCaptured(captured);
            poll();
        }
    }

    @Override
    public synchronized boolean isCaptured()
    {
        return captured;
    }

    @Override
    public synchronized double takeMotionX()
    {
        poll();
        final double motion = motionX;
        motionX = 0.0;
        return motion;
    }

    @Override
    public synchronized double takeMotionY()
    {
        poll();
        final double motion = motionY;
        motionY = 0.0;
        return motion;
    }
}
