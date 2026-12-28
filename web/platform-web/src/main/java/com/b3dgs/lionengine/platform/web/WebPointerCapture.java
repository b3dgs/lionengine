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
package com.b3dgs.lionengine.platform.web;

import com.b3dgs.lionengine.platform.PointerCapture;

/**
 * Pointer capture by the pointer lock of the browser (REQ-PLATFORM-004, ADR-0020, ADR-0545). The browser captures the
 * mouse after a press on the canvas, and gives it back when the player presses Escape: it is captured again at the next
 * press as long as the game asks for it. Plain Java, thread of the page.
 */
final class WebPointerCapture implements PointerCapture
{
    /** Whether the game captures the pointer. */
    private boolean captured;
    /** Whether the value changed since it was applied. */
    private boolean changed;
    /** Horizontal motion not taken, in device pixels. */
    private double motionX;
    /** Vertical motion not taken, in device pixels. */
    private double motionY;

    /**
     * Creates the capture, released.
     */
    WebPointerCapture()
    {
        super();
    }

    /**
     * Applies the value to the page if it changed.
     *
     * @param page The page.
     */
    void apply(Page page)
    {
        if (changed)
        {
            changed = false;
            page.setCaptured(captured);
        }
    }

    /**
     * Adds a motion, forgotten while released.
     *
     * @param x The horizontal motion in device pixels.
     * @param y The vertical motion in device pixels, positive down.
     */
    void move(double x, double y)
    {
        if (captured)
        {
            motionX += x;
            motionY += y;
        }
    }

    @Override
    public void setCaptured(boolean captured)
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
    public boolean isCaptured()
    {
        return captured;
    }

    @Override
    public double takeMotionX()
    {
        final double motion = motionX;
        motionX = 0.0;
        return motion;
    }

    @Override
    public double takeMotionY()
    {
        final double motion = motionY;
        motionY = 0.0;
        return motion;
    }
}
