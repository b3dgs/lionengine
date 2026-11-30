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

/**
 * Size of the content of a {@link ScreenMode#WINDOWED} window: its surface, without the decorations (ADR-0102,
 * REQ-DISPLAY-011).
 *
 * <p>
 * Sizes are device pixels of the default monitor, as for {@link DisplayMode}. The logical frame never changes with it:
 * the frame is scaled to the surface with the scaling policy of the request. Immutable and thread-safe.
 * </p>
 *
 * @param width The width in device pixels (positive).
 * @param height The height in device pixels (positive).
 * @since 11.0.0
 */
public record WindowSize(int width, int height)
{
    /**
     * Creates a window size.
     *
     * @param width The width in device pixels (positive).
     * @param height The height in device pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     */
    public WindowSize
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Invalid window size: " + width + 'x' + height);
        }
    }
}
