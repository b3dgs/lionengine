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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Display modes a platform offers, and the search of the one nearest to a request (ADR-0006, ADR-0061,
 * REQ-DISPLAY-003), for {@link DisplayState}. Runtime thread only.
 */
final class DisplayModes
{
    /**
     * Tells whether a display mode matches a requested one (ADR-0061): same width and height, and same refresh rate
     * and bit depth where the requested value is known; an unknown requested value matches any value.
     *
     * @param requested The requested display mode (never {@code null}).
     * @param mode The display mode (never {@code null}).
     * @return {@code true} if the display mode satisfies the request.
     */
    static boolean matches(DisplayMode requested, DisplayMode mode)
    {
        final boolean size = requested.width() == mode.width() && requested.height() == mode.height();
        final boolean rate = !requested.isRefreshRateKnown() || requested.refreshRate() == mode.refreshRate();
        final boolean depth = !requested.isBitDepthKnown() || requested.bitDepth() == mode.bitDepth();
        return size && rate && depth;
    }

    /**
     * Formats a display mode for a reason: {@code "800x600 60Hz 32bits"}, an unknown value written {@code 0}.
     *
     * @param mode The display mode (never {@code null}).
     * @return The text.
     */
    static String format(DisplayMode mode)
    {
        return mode.width() + "x" + mode.height() + ' ' + mode.refreshRate() + "Hz " + mode.bitDepth() + "bits";
    }

    /**
     * Distance between two values.
     *
     * @param value The value of a candidate.
     * @param target The target value.
     * @return The absolute difference.
     */
    private static long distance(int value, int target)
    {
        return Math.abs((long) value - target);
    }

    /**
     * Tells whether a display mode is strictly nearer to a request than another one: by size, then refresh rate, then
     * bit depth (ADR-0061).
     *
     * @param mode The candidate.
     * @param best The best mode so far.
     * @param requested The requested display mode.
     * @param rate The target refresh rate.
     * @param depth The target bit depth.
     * @return {@code true} if the candidate is strictly nearer.
     */
    private static boolean isNearer(DisplayMode mode, DisplayMode best, DisplayMode requested, int rate, int depth)
    {
        final long size = distance(mode.width(), requested.width()) + distance(mode.height(), requested.height());
        final long bestSize = distance(best.width(), requested.width()) + distance(best.height(), requested.height());
        final long rateDistance = distance(mode.refreshRate(), rate);
        final long bestRate = distance(best.refreshRate(), rate);
        final int order;
        if (size != bestSize)
        {
            order = Long.compare(size, bestSize);
        }
        else if (rateDistance != bestRate)
        {
            order = Long.compare(rateDistance, bestRate);
        }
        else
        {
            order = Long.compare(distance(mode.bitDepth(), depth), distance(best.bitDepth(), depth));
        }
        return order < 0;
    }

    /** Offered display modes, unmodifiable and without duplicates, empty until set. */
    private List<DisplayMode> offered = List.of();

    /**
     * Creates an empty list of display modes.
     */
    DisplayModes()
    {
        super();
    }

    /**
     * Sets the offered display modes: copied in the given order, duplicates removed, the first occurrence kept.
     *
     * @param modes The display modes (never {@code null}, not empty, no {@code null} element).
     * @throws IllegalArgumentException If {@code modes} is {@code null}, empty or holds {@code null}.
     */
    void set(List<DisplayMode> modes)
    {
        if (modes == null || modes.isEmpty())
        {
            throw new IllegalArgumentException("At least one display mode must be offered");
        }
        for (final DisplayMode mode : modes)
        {
            if (mode == null)
            {
                throw new IllegalArgumentException("Display mode must not be null");
            }
        }
        offered = Collections.unmodifiableList(new ArrayList<>(new LinkedHashSet<>(modes)));
    }

    /**
     * Returns the offered display modes.
     *
     * @return The display modes, unmodifiable, in the order set, empty until set.
     */
    List<DisplayMode> get()
    {
        return offered;
    }

    /**
     * Selects the offered display mode nearest to a requested one (ADR-0006, ADR-0061): the nearest size (smallest
     * sum of the width and height differences), then the nearest refresh rate, then the nearest bit depth, then the
     * first in the order offered; an offered mode equal to the request is thus selected. An unknown requested refresh
     * rate or bit depth is compared to the current mode's, so the monitor keeps it when it can.
     *
     * @param requested The requested display mode, {@code null} to keep the current one.
     * @param current The current display mode (never {@code null}).
     * @return The selected display mode: {@code current} if {@code requested} is {@code null} or no mode is offered.
     */
    DisplayMode select(DisplayMode requested, DisplayMode current)
    {
        if (requested == null || offered.isEmpty())
        {
            return current;
        }
        final int rate = requested.isRefreshRateKnown() ? requested.refreshRate() : current.refreshRate();
        final int depth = requested.isBitDepthKnown() ? requested.bitDepth() : current.bitDepth();
        DisplayMode selected = offered.get(0);
        for (final DisplayMode mode : offered)
        {
            if (isNearer(mode, selected, requested, rate, depth))
            {
                selected = mode;
            }
        }
        return selected;
    }
}
