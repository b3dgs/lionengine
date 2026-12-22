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

import java.util.List;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;

/**
 * What the primary monitor offers to the {@link DisplayState} of the LWJGL platform (ADR-0043, ADR-0060, ADR-0061,
 * ADR-0124, ADR-0127, ADR-0459, REQ-DISPLAY-001, REQ-DISPLAY-003).
 *
 * <p>
 * Every screen mode is supported. The display modes are the video modes GLFW lists for the primary monitor, in its
 * order, or the desktop mode if it lists none; the desktop mode is the video mode of the monitor when the platform is
 * created, kept outside {@code FULL_SCREEN} ({@link DisplayModePolicy#DESKTOP}).
 * </p>
 */
final class LwjglDisplay
{
    /**
     * Reads the video modes and the work area of the primary monitor with GLFW, initialized for the reading only, then
     * creates the display state and applies the initial request.
     *
     * @param glfw The GLFW functions.
     * @param area The work area of the primary monitor, written.
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial request.
     * @return The display state, whose display mode is the desktop mode.
     */
    static DisplayState create(Glfw glfw, int[] area, int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final DisplayMode desktop;
        final List<DisplayMode> modes;
        glfw.init();
        try
        {
            desktop = glfw.getVideoMode();
            modes = glfw.getVideoModes();
            glfw.getMonitorArea(area);
        }
        finally
        {
            glfw.terminate();
        }
        final DisplayState state = new DisplayState(logicalWidth, logicalHeight, DisplayModePolicy.DESKTOP, desktop);
        state.setDisplayModes(modes.isEmpty() ? List.of(desktop) : modes);
        state.apply(request);
        return state;
    }

    /**
     * Private constructor.
     */
    private LwjglDisplay()
    {
        throw new UnsupportedOperationException();
    }
}
