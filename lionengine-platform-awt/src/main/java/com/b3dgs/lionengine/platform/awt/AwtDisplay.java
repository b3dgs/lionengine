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
        final DisplayMode desktop = convert(device.getDisplayMode());
        final List<DisplayMode> modes = new ArrayList<>();
        for (final java.awt.DisplayMode mode : device.getDisplayModes())
        {
            modes.add(convert(mode));
        }
        if (modes.isEmpty())
        {
            modes.add(desktop);
        }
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
     * Converts an AWT display mode: sizes in device pixels, an unknown refresh rate ({@code 0}) and a multiple bit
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
