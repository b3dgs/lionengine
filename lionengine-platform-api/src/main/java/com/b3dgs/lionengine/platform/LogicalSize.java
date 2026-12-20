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
 * Size of the logical frame: the frame the game draws in, in logical pixels, scaled to the output surface with the
 * scaling policy of the display request (ADR-0451, REQ-DISPLAY-012).
 *
 * <p>
 * Given at the creation of the platform, and switched between two scenes with
 * {@link Platform#setLogicalSize(LogicalSize)}, which answers with the size it applied. Immutable and thread-safe.
 * </p>
 *
 * @param width The width in logical pixels (positive).
 * @param height The height in logical pixels (positive).
 * @since 11.0.0
 */
public record LogicalSize(int width, int height)
{
    /**
     * Creates a logical size.
     *
     * @param width The width in logical pixels (positive).
     * @param height The height in logical pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     */
    public LogicalSize
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Invalid logical size: " + width + 'x' + height);
        }
    }
}
