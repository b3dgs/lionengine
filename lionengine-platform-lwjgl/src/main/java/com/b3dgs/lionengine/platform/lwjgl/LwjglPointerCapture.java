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

import com.b3dgs.lionengine.platform.PointerCapture;

/**
 * The capture of the pointer to the GLFW window (REQ-PLATFORM-004, ADR-0306).
 *
 * <p>
 * GLFW windows are used on the thread that runs the loop only, so the value given by another thread, or before the
 * window exists, is kept and applied by {@link #apply(Glfw, long, boolean)}, which the window calls on the loop thread
 * when it opens and at each frame boundary: captured, the input mode {@code GLFW_CURSOR} of the window becomes
 * {@code GLFW_CURSOR_DISABLED}, which hides the cursor, holds it in the window while it has the focus and reports
 * virtual positions without bounds; released, the mode the {@link LwjglCursor} asks for. The motion is the difference
 * between two cursor positions given to {@link #move(double, double)} while captured, in device pixels; the first
 * position after a change of mode only starts it, so that the jump of the cursor GLFW makes then is not counted.
 * Thread-safe.
 * </p>
 */
final class LwjglPointerCapture implements PointerCapture
{
    /** Captured flag. */
    private boolean captured;
    /** {@code true} if the value differs from the one applied to the window. */
    private boolean changed;
    /** {@code true} once a position is known since the last change of mode. */
    private boolean started;
    /** Last horizontal position, in device pixels. */
    private double lastX;
    /** Last vertical position, in device pixels. */
    private double lastY;
    /** Horizontal motion not taken, in device pixels. */
    private double motionX;
    /** Vertical motion not taken, in device pixels. */
    private double motionY;

    /**
     * Creates a released capture.
     */
    LwjglPointerCapture()
    {
        super();
    }

    /**
     * Applies the value if it changed since the last call; called on the thread that runs the loop.
     *
     * @param glfw The GLFW binding.
     * @param window The window.
     * @param visible {@code true} if the system cursor is to be shown once released.
     * @return {@code true} while captured: the cursor mode is then the one of the capture.
     */
    synchronized boolean apply(Glfw glfw, long window, boolean visible)
    {
        if (changed)
        {
            changed = false;
            started = false;
            if (captured)
            {
                glfw.setCursorCaptured(window);
            }
            else
            {
                glfw.setCursorVisible(window, visible);
            }
        }
        return captured;
    }

    /**
     * Gives a cursor position reported by GLFW: its difference with the previous one is accumulated while captured.
     *
     * @param x The horizontal position in device pixels.
     * @param y The vertical position in device pixels.
     */
    synchronized void move(double x, double y)
    {
        if (captured && started)
        {
            motionX += x - lastX;
            motionY += y - lastY;
        }
        started = true;
        lastX = x;
        lastY = y;
    }

    @Override
    public synchronized void setCaptured(boolean captured)
    {
        if (captured != this.captured)
        {
            this.captured = captured;
            changed = !changed;
            motionX = 0.0;
            motionY = 0.0;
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
        final double motion = motionX;
        motionX = 0.0;
        return motion;
    }

    @Override
    public synchronized double takeMotionY()
    {
        final double motion = motionY;
        motionY = 0.0;
        return motion;
    }
}
