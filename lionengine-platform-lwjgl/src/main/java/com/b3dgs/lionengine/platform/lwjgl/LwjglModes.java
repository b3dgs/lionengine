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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.platform.DisplayMode;

/**
 * Video modes of a Retina display of macOS, between GLFW and device pixels (ADR-0043, ADR-0572).
 *
 * <p>
 * GLFW gives every mode in points. The desktop mode of a Retina display has {@code 2} device pixels per point, but
 * macOS sets any other mode GLFW asks for at {@code 1}: the size of such a mode is in device pixels already. So the
 * desktop mode is multiplied by the scale, and it replaces the listed modes of its size in points, which GLFW would not
 * set: it takes them for the desktop mode.
 * </p>
 */
final class LwjglModes
{
    /**
     * Multiplies the size of a video mode.
     *
     * @param mode The video mode.
     * @param scale The scale.
     * @return The video mode of that size.
     */
    static DisplayMode scale(DisplayMode mode, double scale)
    {
        return new DisplayMode((int) Math.round(mode.width() * scale),
                               (int) Math.round(mode.height() * scale),
                               mode.refreshRate(),
                               mode.bitDepth());
    }

    /**
     * Tells whether two video modes have the same size.
     *
     * @param mode The first mode.
     * @param other The second mode.
     * @return {@code true} if they have.
     */
    static boolean isSameSize(DisplayMode mode, DisplayMode other)
    {
        return mode.width() == other.width() && mode.height() == other.height();
    }

    /**
     * Converts the modes GLFW lists to device pixels.
     *
     * @param modes The modes in points.
     * @param desktop The desktop mode in points.
     * @param scale The device pixels per point of the desktop mode.
     * @return The modes in device pixels, in the same order.
     */
    static List<DisplayMode> toPixels(List<DisplayMode> modes, DisplayMode desktop, double scale)
    {
        final List<DisplayMode> converted = new ArrayList<>(modes.size());
        for (final DisplayMode mode : modes)
        {
            converted.add(isSameSize(mode, desktop) ? scale(mode, scale) : mode);
        }
        return converted;
    }

    /**
     * Private constructor.
     */
    private LwjglModes()
    {
        throw new UnsupportedOperationException();
    }
}
