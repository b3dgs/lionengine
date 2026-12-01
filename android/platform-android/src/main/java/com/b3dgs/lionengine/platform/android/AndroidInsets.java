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

import com.b3dgs.lionengine.platform.ScreenMode;

/**
 * Insets of the window of the platform, in device pixels, and the place they leave to the surface (ADR-0144,
 * REQ-DISPLAY-001, REQ-DISPLAY-011).
 *
 * <p>
 * The window is laid out edge to edge; the surface is kept inside margins: in {@link ScreenMode#WINDOWED}, the system
 * bars (as shown) and the display cutout; in {@link ScreenMode#FULL_WINDOW} and {@link ScreenMode#FULL_SCREEN}, the
 * system bars being hidden, the display cutout only, so that no part of the frame is under a camera. The window size of
 * the windowed screen mode is the space of the window less the margins of {@code WINDOWED}, whatever the current screen
 * mode. The sides are indexed left, top, right, bottom. Immutable; plain Java, tested on the JVM.
 * </p>
 */
final class AndroidInsets
{
    /** Index of the left side. */
    static final int LEFT = 0;
    /** Index of the top side. */
    static final int TOP = 1;
    /** Index of the right side. */
    static final int RIGHT = 2;
    /** Index of the bottom side. */
    static final int BOTTOM = 3;
    /** Number of sides. */
    static final int SIDES = 4;
    /** No inset. */
    static final AndroidInsets NONE = new AndroidInsets(new int[SIDES], new int[SIDES]);

    /** Insets of the system bars as shown, by side. */
    private final int[] bars;
    /** Safe insets of the display cutout, by side. */
    private final int[] cutout;

    /**
     * Creates the insets.
     *
     * @param bars The insets of the system bars as shown, by side (copied).
     * @param cutout The safe insets of the display cutout, by side, zero without cutout (copied).
     * @throws IllegalArgumentException If an array does not have four sides or an inset is negative.
     */
    AndroidInsets(int[] bars, int[] cutout)
    {
        if (bars.length != SIDES || cutout.length != SIDES)
        {
            throw new IllegalArgumentException("Insets need four sides");
        }
        for (int side = 0; side < SIDES; side++)
        {
            if (bars[side] < 0 || cutout[side] < 0)
            {
                throw new IllegalArgumentException("Negative inset on side " + side);
            }
        }
        this.bars = bars.clone();
        this.cutout = cutout.clone();
    }

    /**
     * Returns the margin of the surface on a side.
     *
     * @param mode The screen mode in effect.
     * @param side The side, {@link #LEFT} to {@link #BOTTOM}.
     * @return The margin in device pixels: the larger of the bar and the cutout in {@code WINDOWED}, the cutout
     *         otherwise.
     */
    int getMargin(ScreenMode mode, int side)
    {
        if (mode == ScreenMode.WINDOWED)
        {
            return Math.max(bars[side], cutout[side]);
        }
        return cutout[side];
    }

    /**
     * Returns the width of the window of the windowed screen mode.
     *
     * @param width The width of the space of the window, in device pixels.
     * @return The width less the left and right margins of {@code WINDOWED}, at least {@code 1}.
     */
    int getWindowWidth(int width)
    {
        final int margins = getMargin(ScreenMode.WINDOWED, LEFT) + getMargin(ScreenMode.WINDOWED, RIGHT);
        return Math.max(1, width - margins);
    }

    /**
     * Returns the height of the window of the windowed screen mode.
     *
     * @param height The height of the space of the window, in device pixels.
     * @return The height less the top and bottom margins of {@code WINDOWED}, at least {@code 1}.
     */
    int getWindowHeight(int height)
    {
        final int margins = getMargin(ScreenMode.WINDOWED, TOP) + getMargin(ScreenMode.WINDOWED, BOTTOM);
        return Math.max(1, height - margins);
    }
}
