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
package com.b3dgs.lionengine.platform.android;

import com.b3dgs.lionengine.platform.SafeArea;

/**
 * Insets of the system gestures inside the surface of the platform (ADR-0020, ADR-0144): the insets
 * the window gives, less what lies between the edges of the window and those of the surface.
 *
 * <p>
 * The main thread measures them with {@link #measure(int[], int[])} at each change of the insets or of the layout; the
 * runtime thread applies the last measure at the frame boundary with {@link #apply()}, so that the four insets a game
 * reads belong together and stay the same during an iteration of the loop. The sides are indexed as those of
 * {@link AndroidInsets}. Plain Java, tested on the JVM.
 * </p>
 */
final class AndroidSafeArea implements SafeArea
{
    /** Insets last measured, by side; replaced, never modified; written on the main thread. */
    private volatile int[] measured = new int[AndroidInsets.SIDES];
    /** Insets applied, by side; never modified; runtime thread. */
    private int[] applied = measured;

    /**
     * Creates the area, without inset until measured.
     */
    AndroidSafeArea()
    {
        super();
    }

    /**
     * Measures the insets, applied at the next frame boundary. Main thread.
     *
     * @param gestures The insets of the system gestures in the window, by side, in device pixels.
     * @param outside The distance from each edge of the window to the same edge of the surface, by side, in device
     *            pixels.
     */
    void measure(int[] gestures, int[] outside)
    {
        final int[] inside = new int[AndroidInsets.SIDES];
        for (int side = 0; side < AndroidInsets.SIDES; side++)
        {
            inside[side] = Math.max(0, gestures[side] - outside[side]);
        }
        measured = inside;
    }

    /**
     * Applies the insets last measured, at the frame boundary. Runtime thread.
     */
    void apply()
    {
        applied = measured;
    }

    @Override
    public int getLeft()
    {
        return applied[AndroidInsets.LEFT];
    }

    @Override
    public int getTop()
    {
        return applied[AndroidInsets.TOP];
    }

    @Override
    public int getRight()
    {
        return applied[AndroidInsets.RIGHT];
    }

    @Override
    public int getBottom()
    {
        return applied[AndroidInsets.BOTTOM];
    }
}
