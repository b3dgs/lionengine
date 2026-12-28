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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Checks;

/**
 * The area a repeated image covers, relative to the frame: the frame and a margin around it, for a view that is turned
 * (ADR-0557). Package-private; mutable, so that a rendering allocates nothing.
 */
final class CoveredArea
{
    /** Name of the argument in the message of a check. */
    private static final String MARGIN_NAME = "Render margin";

    /** Left edge, in pixels, zero or negative. */
    int left;
    /** Top edge, in pixels, zero or negative. */
    int top;
    /** Column after the last one, in pixels. */
    int right;
    /** Line after the last one, in pixels. */
    int bottom;

    /**
     * Creates an empty area.
     */
    CoveredArea()
    {
        super();
    }

    /**
     * Sets the area.
     *
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param marginX The pixels covered on the left and on the right of the frame.
     * @param marginY The pixels covered over and under the frame.
     * @throws IllegalArgumentException If a margin is negative; the area is unchanged.
     */
    void set(int width, int height, int marginX, int marginY)
    {
        Checks.notNegative(marginX, MARGIN_NAME);
        Checks.notNegative(marginY, MARGIN_NAME);
        left = -marginX;
        top = -marginY;
        right = width + marginX;
        bottom = height + marginY;
    }
}
