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
package com.b3dgs.lionengine.showcase.launcher.app;

import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.Platform;

/**
 * How many pixels the launcher draws for each one of its layout, which stays {@value Game#WIDTH} by
 * {@value Game#HEIGHT}: as many as the surface holds, so that the thumbnails and the mark are drawn with the pixels
 * of the screen and not enlarged after it (ADR-0634).
 */
final class FrameScale
{
    /** Largest scale: the thumbnails are then almost as large as the pictures they come from. */
    static final int MAX = 6;

    /** The platform. */
    private final Platform platform;

    /**
     * Creates the scale, {@code 1} until it follows the surface.
     *
     * @param platform The platform.
     */
    FrameScale(Platform platform)
    {
        this.platform = platform;
    }

    /**
     * Follows the size of the surface. Called at each step, on the runtime thread.
     */
    void update()
    {
        final int fitting = Math.min(platform.getSurfaceWidth() / Game.WIDTH,
                                     platform.getSurfaceHeight() / Game.HEIGHT);
        final int scale = Math.clamp(fitting, 1, MAX);
        if (scale != get())
        {
            platform.setLogicalSize(new LogicalSize(Game.WIDTH * scale, Game.HEIGHT * scale));
        }
    }

    /**
     * Returns the scale.
     *
     * @return The pixels of the frame for each pixel of the layout.
     */
    int get()
    {
        return platform.getLogicalWidth() / Game.WIDTH;
    }

    /**
     * Returns the scale of an image made for the pixels of the frame.
     *
     * @return The pixels of the layout for each pixel of the frame.
     */
    float getReduction()
    {
        return (float) (1.0 / get());
    }
}
