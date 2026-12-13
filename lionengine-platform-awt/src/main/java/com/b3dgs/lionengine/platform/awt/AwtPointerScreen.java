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

import java.awt.AWTException;
import java.awt.Canvas;
import java.awt.Component;
import java.awt.GraphicsConfiguration;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;

/**
 * The screen of the canvas for the {@link AwtPointerCapture} (ADR-0306): where the pointer is, where the canvas is
 * while its window has the focus, and a {@code java.awt.Robot} that moves the pointer, created the first time it is
 * needed. A headless system has no pointer to read; a system refusing the robot (a missing permission, a window system
 * that forbids moving the pointer) leaves the pointer where it is. Thread-safe.
 */
class AwtPointerScreen
{
    /** The canvas. */
    private final Canvas canvas;
    /** The robot, {@code null} until first needed. */
    private Robot robot;
    /** {@code true} once the robot could not be created. */
    private boolean refused;

    /**
     * Creates the screen of a canvas.
     *
     * @param canvas The canvas.
     */
    AwtPointerScreen(Canvas canvas)
    {
        this.canvas = canvas;
    }

    /**
     * Returns the position of the pointer on the screen.
     *
     * @return The position in AWT units, {@code null} without a pointer to read.
     */
    // The refusal is the answer of a platform without pointer, given as null: nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    Point getPointer()
    {
        try
        {
            final PointerInfo info = MouseInfo.getPointerInfo();
            return info == null ? null : info.getLocation();
        }
        catch (final UnsupportedOperationException exception)
        {
            // No pointer to read on this platform
            return null;
        }
    }

    /**
     * Returns the content of the canvas on the screen while its window has the focus.
     *
     * @return The area in AWT units, {@code null} when the canvas is not shown or its window has not the focus.
     */
    Rectangle getArea()
    {
        Component parent = canvas.getParent();
        while (parent != null && !(parent instanceof Window))
        {
            parent = parent.getParent();
        }
        if (!canvas.isShowing() || !(parent instanceof final Window window) || !window.isFocused())
        {
            return null;
        }
        return new Rectangle(canvas.getLocationOnScreen(), canvas.getSize());
    }

    /**
     * Returns the scale from AWT units to device pixels of the canvas.
     *
     * @return The horizontal scale of its graphics configuration, {@code 1} when it is not displayed.
     */
    double getScale()
    {
        final GraphicsConfiguration config = canvas.getGraphicsConfiguration();
        return config == null ? 1.0 : config.getDefaultTransform().getScaleX();
    }

    /**
     * Moves the pointer on the screen; nothing where the robot is refused.
     *
     * @param x The horizontal position in AWT units.
     * @param y The vertical position in AWT units.
     */
    // The refusal of the robot is remembered and the pointer left where it is: nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    synchronized void movePointer(int x, int y)
    {
        if (robot == null && !refused)
        {
            try
            {
                robot = new Robot();
            }
            catch (final AWTException | SecurityException | UnsupportedOperationException exception)
            {
                // Robot refused: remembered so that it is not created again
                refused = true;
            }
        }
        if (robot != null)
        {
            robot.mouseMove(x, y);
        }
    }
}
