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

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.VerticalSync;

/**
 * What the device offers to the {@link DisplayState} of the Android platform (ADR-0043, ADR-0060, ADR-0061, ADR-0102,
 * ADR-0114, ADR-0144, ADR-0459).
 *
 * <p>
 * Every screen mode is supported: {@link ScreenMode#WINDOWED} with the system bars shown, {@link ScreenMode#FULL_WINDOW}
 * and {@link ScreenMode#FULL_SCREEN} with the system bars hidden. The display modes are those of {@link AndroidModes},
 * which the window asks the system for in {@code FULL_SCREEN} only ({@link DisplayModePolicy#SYSTEM}). The window size
 * is the one the system gives to the windowed screen mode ({@link DisplayState#setFixedWindowSize(int, int)}), the size
 * of the display mode in effect until the platform measures it. The surface size is {@code 0} until the GL surface
 * reports it. Plain Java, tested on the JVM.
 * </p>
 */
final class AndroidDisplay
{
    /**
     * Creates the display state of the device and applies the initial request.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param modes The display modes of the device.
     * @param current The display mode in effect.
     * @param request The initial request.
     * @return The display state.
     */
    static DisplayState create(int logicalWidth,
                               int logicalHeight,
                               AndroidModes modes,
                               DisplayMode current,
                               DisplayRequest request)
    {
        final DisplayState state = new DisplayState(logicalWidth, logicalHeight, DisplayModePolicy.SYSTEM, current);
        state.resize(0, 0);
        state.setDisplayModes(modes.getModes());
        state.setFixedVerticalSync(VerticalSync.ON);
        state.setFixedWindowSize(current.width(), current.height());
        state.apply(request);
        return state;
    }

    /**
     * Private constructor.
     */
    private AndroidDisplay()
    {
        throw new UnsupportedOperationException();
    }
}
