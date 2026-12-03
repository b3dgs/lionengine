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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.platform.DisplayMode;

/**
 * Display modes of the default display of an Android device, as the platform lists them, and the values the window
 * asks the system for each of them (ADR-0061, ADR-0144, REQ-DISPLAY-003).
 *
 * <p>
 * The modes are those of {@code Display.getSupportedModes()} (API 23): each its size, turned to the orientation of
 * the display when the platform was created (a mode of a phone is portrait, its screen often landscape), so that the
 * mode in effect has the real size of the display; its refresh rate rounded to the nearest hertz; its bit depth unknown
 * ({@code 0}); in the order of the system, a mode equal to an earlier one after the rounding left out. Each listed mode
 * keeps the identifier the window asks the system for it ({@code preferredDisplayModeId}). Fixed while the platform
 * lives. Plain Java, tested on the JVM.
 * </p>
 */
final class AndroidModes
{
    /** Identifier of no mode: no preference of the window. */
    static final int NO_ID = 0;

    /**
     * Tells whether the sizes of the modes are turned to the orientation of the display: the display is landscape and
     * the mode portrait, or the reverse; a square mode is never turned.
     *
     * @param modeWidth The width of the mode in effect.
     * @param modeHeight The height of the mode in effect.
     * @param realWidth The real width of the display in its current orientation.
     * @param realHeight The real height of the display in its current orientation.
     * @return {@code true} if the width and the height of each mode are swapped.
     */
    static boolean isTurned(int modeWidth, int modeHeight, int realWidth, int realHeight)
    {
        final boolean landscapeMode = modeWidth > modeHeight;
        final boolean landscapeDisplay = realWidth > realHeight;
        return modeWidth != modeHeight && landscapeMode != landscapeDisplay;
    }

    /** The listed modes, unmodifiable. */
    private final List<DisplayMode> modes;
    /** Identifier of each listed mode. */
    private final int[] ids;
    /** Whether the width and the height of each mode are swapped. */
    private final boolean turned;

    /**
     * Creates the modes of a display.
     *
     * @param ids The identifiers of the modes of the system.
     * @param widths The widths of the modes, in device pixels, as the system gives them.
     * @param heights The heights of the modes, in device pixels, as the system gives them.
     * @param rates The refresh rates of the modes, in hertz.
     * @param turned {@code true} to swap the width and the height of each mode ({@link #isTurned(int, int, int, int)}).
     * @throws IllegalArgumentException If the arrays are empty or of different lengths.
     */
    AndroidModes(int[] ids, int[] widths, int[] heights, float[] rates, boolean turned)
    {
        final int count = ids.length;
        if (count == 0 || widths.length != count || heights.length != count || rates.length != count)
        {
            throw new IllegalArgumentException("Invalid display modes: " + count);
        }
        this.turned = turned;
        final List<DisplayMode> listed = new ArrayList<>(count);
        final int[] listedIds = new int[count];
        for (int i = 0; i < count; i++)
        {
            final DisplayMode mode = toMode(widths[i], heights[i], rates[i]);
            if (!listed.contains(mode))
            {
                listedIds[listed.size()] = ids[i];
                listed.add(mode);
            }
        }
        modes = Collections.unmodifiableList(listed);
        this.ids = listedIds;
    }

    /**
     * Returns the display mode of a mode of the system: its size turned as the listed modes, its refresh rate rounded
     * to the nearest hertz, its bit depth unknown.
     *
     * @param width The width of the mode, as the system gives it.
     * @param height The height of the mode, as the system gives it.
     * @param rate The refresh rate of the mode, in hertz.
     * @return The display mode.
     */
    DisplayMode toMode(int width, int height, float rate)
    {
        final int refreshRate = Math.round(rate);
        if (turned)
        {
            return new DisplayMode(height, width, refreshRate, DisplayMode.UNKNOWN);
        }
        return new DisplayMode(width, height, refreshRate, DisplayMode.UNKNOWN);
    }

    /**
     * Returns the listed modes.
     *
     * @return The modes, unmodifiable, never empty.
     */
    List<DisplayMode> getModes()
    {
        return modes;
    }

    /**
     * Returns the identifier the window asks the system for a listed mode.
     *
     * @param mode The mode.
     * @return The identifier, {@link #NO_ID} if the mode is not listed.
     */
    int getId(DisplayMode mode)
    {
        final int index = modes.indexOf(mode);
        return index < 0 ? NO_ID : ids[index];
    }
}
