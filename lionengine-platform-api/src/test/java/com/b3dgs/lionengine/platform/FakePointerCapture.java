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

import java.util.ArrayList;
import java.util.List;

/**
 * Fake {@link PointerCapture} for the tests of a game (ADR-0306): it keeps the value, records every request in order,
 * and accumulates the motion given by {@link #move(double, double)} while captured.
 *
 * @since 11.0.0
 */
public final class FakePointerCapture implements PointerCapture
{
    /** Values given, in order. */
    private final List<Boolean> requests = new ArrayList<>();
    /** Captured flag. */
    private boolean captured;
    /** Horizontal motion not taken, in device pixels. */
    private double motionX;
    /** Vertical motion not taken, in device pixels. */
    private double motionY;

    /**
     * Creates a released capture with no request recorded.
     */
    public FakePointerCapture()
    {
        super();
    }

    /**
     * Moves the mouse, as the window system would report it: accumulated while captured, ignored when released.
     *
     * @param x The horizontal motion in device pixels, positive to the right.
     * @param y The vertical motion in device pixels, positive down.
     */
    public void move(double x, double y)
    {
        if (captured)
        {
            motionX += x;
            motionY += y;
        }
    }

    /**
     * Returns the values given to {@link #setCaptured(boolean)}, in order, those that changed nothing included.
     *
     * @return A copy of the values given, empty until the first request.
     */
    public List<Boolean> getRequests()
    {
        return new ArrayList<>(requests);
    }

    @Override
    public void setCaptured(boolean captured)
    {
        requests.add(Boolean.valueOf(captured));
        if (!captured)
        {
            motionX = 0.0;
            motionY = 0.0;
        }
        this.captured = captured;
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
