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
package com.b3dgs.lionengine.platform.ios;

import com.b3dgs.lionengine.platform.SafeArea;

/**
 * Insets of the safe area of the view inside the surface: the rounded corners, the camera housing and the home
 * indicator (REQ-PLATFORM-007, ADR-0543). Plain Java, main thread.
 */
final class IosSafeArea implements SafeArea
{
    /** Left inset in device pixels. */
    private int left;
    /** Top inset in device pixels. */
    private int top;
    /** Right inset in device pixels. */
    private int right;
    /** Bottom inset in device pixels. */
    private int bottom;

    /**
     * Creates the area, without inset until measured.
     */
    IosSafeArea()
    {
        super();
    }

    /**
     * Sets the insets, rounded up to whole pixels.
     *
     * @param scale The number of device pixels per point.
     * @param leftPoints The left inset in points.
     * @param topPoints The top inset in points.
     * @param rightPoints The right inset in points.
     * @param bottomPoints The bottom inset in points.
     */
    void measure(double scale, double leftPoints, double topPoints, double rightPoints, double bottomPoints)
    {
        left = (int) Math.ceil(leftPoints * scale);
        top = (int) Math.ceil(topPoints * scale);
        right = (int) Math.ceil(rightPoints * scale);
        bottom = (int) Math.ceil(bottomPoints * scale);
    }

    @Override
    public int getLeft()
    {
        return left;
    }

    @Override
    public int getTop()
    {
        return top;
    }

    @Override
    public int getRight()
    {
        return right;
    }

    @Override
    public int getBottom()
    {
        return bottom;
    }
}
