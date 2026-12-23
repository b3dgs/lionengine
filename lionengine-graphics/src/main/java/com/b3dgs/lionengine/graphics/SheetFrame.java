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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Checks;

/**
 * Frame of a frame sheet: a rectangle anywhere in the image of the sheet, and where it lies inside the frame size of
 * the sheet, all in pixels of the image (ADR-0228 decision 4, ADR-0237, REQ-ATLAS-003).
 *
 * <p>
 * A trimmed frame keeps only the part of the full frame that has pixels: {@code (offsetX, offsetY)} is the top-left
 * corner of the rectangle in the full frame, whose size is the frame size of the sheet ({@link SheetFrames}). An
 * untrimmed frame has the frame size and an offset of {@code 0}. A frame whose width or height is {@code 0} has no
 * pixel, a fully transparent frame trimmed to nothing: the drawers add no entry while it is shown.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param x The left edge of the rectangle in the image, in pixels (zero or positive).
 * @param y The top edge of the rectangle in the image, in pixels (zero or positive).
 * @param width The width of the rectangle, in pixels (zero or positive).
 * @param height The height of the rectangle, in pixels (zero or positive).
 * @param offsetX The left edge of the rectangle in the full frame, in pixels (zero or positive).
 * @param offsetY The top edge of the rectangle in the full frame, in pixels (zero or positive).
 * @since 11.0.0
 */
public record SheetFrame(int x, int y, int width, int height, int offsetX, int offsetY)
{
    /**
     * Creates a frame.
     *
     * @param x The left edge of the rectangle in the image, in pixels (zero or positive).
     * @param y The top edge of the rectangle in the image, in pixels (zero or positive).
     * @param width The width of the rectangle, in pixels (zero or positive).
     * @param height The height of the rectangle, in pixels (zero or positive).
     * @param offsetX The left edge of the rectangle in the full frame, in pixels (zero or positive).
     * @param offsetY The top edge of the rectangle in the full frame, in pixels (zero or positive).
     * @throws IllegalArgumentException If a value is negative.
     */
    public SheetFrame
    {
        Checks.notNegative(x, "Frame x");
        Checks.notNegative(y, "Frame y");
        Checks.notNegative(width, "Frame width");
        Checks.notNegative(height, "Frame height");
        Checks.notNegative(offsetX, "Frame offset x");
        Checks.notNegative(offsetY, "Frame offset y");
    }

    /**
     * Creates an untrimmed frame: a rectangle of the frame size, at the origin of the full frame.
     *
     * @param x The left edge of the rectangle in the image, in pixels (zero or positive).
     * @param y The top edge of the rectangle in the image, in pixels (zero or positive).
     * @param width The width of the rectangle, the frame width of the sheet (zero or positive).
     * @param height The height of the rectangle, the frame height of the sheet (zero or positive).
     * @throws IllegalArgumentException If a value is negative.
     */
    public SheetFrame(int x, int y, int width, int height)
    {
        this(x, y, width, height, 0, 0);
    }
}
