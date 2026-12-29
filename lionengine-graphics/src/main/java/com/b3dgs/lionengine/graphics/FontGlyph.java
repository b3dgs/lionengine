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
 * One glyph of a proportional font built in code by a {@link BitmapFontBuilder}: its rectangle in the image of the
 * font, its offset from the pen and its advance, in pixels at scale {@code 1} (REQ-TEXT-004, ADR-0606).
 *
 * @param x The left edge of the rectangle in the image (zero or positive).
 * @param y The top edge of the rectangle in the image (zero or positive).
 * @param width The width of the rectangle (zero or positive; {@code 0} for a glyph that draws nothing).
 * @param height The height of the rectangle (zero or positive; {@code 0} for a glyph that draws nothing).
 * @param offsetX The horizontal offset of the rectangle from the pen (any).
 * @param offsetY The vertical offset of the rectangle from the top of the line, Y down (any).
 * @param advance The advance of the pen (zero or positive).
 * @since 11.0.0
 */
public record FontGlyph(int x, int y, int width, int height, int offsetX, int offsetY, int advance)
{
    /**
     * Creates a glyph.
     *
     * @param x The left edge of the rectangle in the image (zero or positive).
     * @param y The top edge of the rectangle in the image (zero or positive).
     * @param width The width of the rectangle (zero or positive; {@code 0} for a glyph that draws nothing).
     * @param height The height of the rectangle (zero or positive; {@code 0} for a glyph that draws nothing).
     * @param offsetX The horizontal offset of the rectangle from the pen (any).
     * @param offsetY The vertical offset of the rectangle from the top of the line, Y down (any).
     * @param advance The advance of the pen (zero or positive).
     * @throws IllegalArgumentException If a value that must be zero or positive is negative.
     */
    public FontGlyph
    {
        Checks.notNegative(x, "Left edge");
        Checks.notNegative(y, "Top edge");
        Checks.notNegative(width, "Width");
        Checks.notNegative(height, "Height");
        Checks.notNegative(advance, "Advance");
    }
}
