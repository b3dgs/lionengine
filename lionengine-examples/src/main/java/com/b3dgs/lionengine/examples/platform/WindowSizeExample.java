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
package com.b3dgs.lionengine.examples.platform;

import java.util.Collections;

import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Opens a window larger than the logical frame, then resizes it from a settings menu and reads what the platform
 * applied (REQ-DISPLAY-011, REQ-DISPLAY-008, ADR-0102).
 *
 * <p>
 * The logical frame never changes: a window three times its size shows it scaled by three with {@code INTEGER}
 * scaling. The window size is the size of the content in device pixels, without the title bar; {@code null} keeps
 * the logical frame size. A size larger than the screen is reduced to the largest window the screen can show, and the
 * effective result says so, with the reason. A full-window or full-screen request keeps the window size, used again
 * when the game goes back to a window.
 * </p>
 *
 * @since 11.0.0
 */
public final class WindowSizeExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 180;
    /** Scale of the initial window. */
    public static final int SCALE = 3;

    /**
     * Private constructor.
     */
    private WindowSizeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the initial request of the game: a window three times the logical frame, scaled by an integer factor.
     *
     * @return The request, given to the platform at its creation.
     */
    public static DisplayRequest initialRequest()
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  new WindowSize(WIDTH * SCALE, HEIGHT * SCALE),
                                  ScalingPolicy.INTEGER,
                                  Collections.emptyList());
    }

    /**
     * Resizes the window, keeping the other settings of the current request, and observes the outcome.
     *
     * @param platform The started platform.
     * @param size The new size of the window content in device pixels.
     * @param listener The listener told of the effective result once the request is applied.
     * @return The accepted request.
     */
    public static DisplayRequest resize(Platform platform, WindowSize size, DisplayListener listener)
    {
        platform.addDisplayListener(listener);
        final DisplayRequest current = platform.getEffectiveResult().requested();
        return platform.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                                 current.displayMode(),
                                                 size,
                                                 current.scalingPolicy(),
                                                 current.filters()));
    }
}
