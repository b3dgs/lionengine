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

import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.VerticalSync;

/**
 * What the default monitor offers to the {@link DisplayState} of the AWT platform (ADR-0022, ADR-0043, ADR-0060,
 * ADR-0061, ADR-0459, REQ-DISPLAY-001, REQ-DISPLAY-003).
 *
 * <p>
 * {@code WINDOWED} and {@code FULL_WINDOW} are supported, and {@code FULL_SCREEN} when the default monitor supports
 * exclusive full screen; the display modes are those of the default monitor, changed only in {@code FULL_SCREEN}, the
 * mode of the monitor when the platform is created being kept in the other screen modes
 * ({@link DisplayModePolicy#DESKTOP}).
 * </p>
 *
 * <p>
 * On macOS, AWT gives the current mode in points, half the device pixels of a Retina display, and sets every mode at a
 * scale of {@code 1}, the desktop mode too: it cannot give a Retina display its desktop mode back. Such a display then
 * offers its desktop mode only, in device pixels, and is never changed (ADR-0572).
 * </p>
 */
final class AwtDisplay
{
    /**
     * Creates the display state of the default monitor and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial request.
     * @return The display state.
     */
    static DisplayState create(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        final DisplayMode desktop = read(device);
        final List<DisplayMode> modes = getModes(device.getDisplayModes(), desktop, getPointScale(device));
        final Set<ScreenMode> screenModes = EnumSet.of(ScreenMode.WINDOWED, ScreenMode.FULL_WINDOW);
        if (device.isFullScreenSupported())
        {
            screenModes.add(ScreenMode.FULL_SCREEN);
        }
        final DisplayState state = new DisplayState(logicalWidth, logicalHeight, DisplayModePolicy.DESKTOP, desktop);
        state.setSupported(screenModes);
        state.setFixedVerticalSync(VerticalSync.OFF);
        state.setDisplayModes(modes);
        state.apply(request);
        return state;
    }

    /**
     * Returns the display modes offered: those of the monitor, or the desktop mode only when the monitor lists none or
     * is a Retina display of macOS.
     *
     * @param listed The display modes of the monitor.
     * @param desktop The desktop mode, in device pixels.
     * @param pointScale The device pixels per point of the current mode.
     * @return The display modes, never empty.
     */
    static List<DisplayMode> getModes(java.awt.DisplayMode[] listed, DisplayMode desktop, double pointScale)
    {
        final List<DisplayMode> modes = new ArrayList<>();
        if (pointScale <= 1.0)
        {
            for (final java.awt.DisplayMode mode : listed)
            {
                modes.add(convert(mode));
            }
        }
        if (modes.isEmpty())
        {
            modes.add(desktop);
        }
        return modes;
    }

    /**
     * Returns the display mode in effect on a monitor.
     *
     * @param device The monitor.
     * @return The display mode, in device pixels.
     */
    static DisplayMode read(GraphicsDevice device)
    {
        return scale(convert(device.getDisplayMode()), getPointScale(device));
    }

    /**
     * Tells whether the display mode of a monitor can be changed, and its desktop mode set back.
     *
     * @param device The monitor.
     * @return {@code true} if it can.
     */
    static boolean isChangeable(GraphicsDevice device)
    {
        return device.isDisplayChangeSupported() && getPointScale(device) <= 1.0;
    }

    /**
     * Returns the device pixels per unit of the current display mode of a monitor.
     *
     * @param device The monitor.
     * @return The scale of the monitor on macOS, {@code 1} on a system that gives its modes in device pixels.
     */
    private static double getPointScale(GraphicsDevice device)
    {
        return getPointScale(System.getProperty("os.name", ""),
                             device.getDefaultConfiguration().getDefaultTransform().getScaleX());
    }

    /**
     * Returns the device pixels per unit of the current display mode.
     *
     * @param osName The name of the operating system, as the system property {@code os.name} gives it.
     * @param scale The scale from AWT units to device pixels.
     * @return The scale on macOS, {@code 1} elsewhere.
     */
    static double getPointScale(String osName, double scale)
    {
        return osName.startsWith("Mac") ? scale : 1.0;
    }

    /**
     * Multiplies the size of a display mode.
     *
     * @param mode The display mode.
     * @param scale The scale.
     * @return The display mode of that size.
     */
    static DisplayMode scale(DisplayMode mode, double scale)
    {
        return new DisplayMode((int) Math.round(mode.width() * scale),
                               (int) Math.round(mode.height() * scale),
                               mode.refreshRate(),
                               mode.bitDepth());
    }

    /**
     * Converts an AWT display mode: sizes as they are, an unknown refresh rate ({@code 0}) and a multiple bit
     * depth ({@code -1}) become {@link DisplayMode#UNKNOWN} (ADR-0022).
     *
     * @param mode The AWT display mode.
     * @return The display mode.
     */
    static DisplayMode convert(java.awt.DisplayMode mode)
    {
        return new DisplayMode(mode.getWidth(),
                               mode.getHeight(),
                               Math.max(DisplayMode.UNKNOWN, mode.getRefreshRate()),
                               Math.max(DisplayMode.UNKNOWN, mode.getBitDepth()));
    }

    /**
     * Private constructor.
     */
    private AwtDisplay()
    {
        throw new UnsupportedOperationException();
    }
}
