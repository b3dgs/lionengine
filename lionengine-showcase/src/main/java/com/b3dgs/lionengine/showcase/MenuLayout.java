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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.BitmapFont;

/**
 * Where a menu puts its rows: the scale of the text and the column of the widgets (ADR-0225). Each game keeps the lines
 * its menu had before {@code ui}.
 *
 * @param scale The scale of the text of the rows, a whole factor.
 * @param firstY The top of the text of the first row, in pixels.
 * @param row The height of a row, in pixels.
 * @param labelX The left edge of the labels, in pixels.
 * @param valueX The right edge of the values, in pixels.
 * @since 11.0.0
 */
public record MenuLayout(int scale, int firstY, int row, int labelX, int valueX)
{
    /**
     * Returns the top of the first row: the screen centers the text in its row, so the row is placed above the line.
     *
     * @param font The font of the menu.
     * @return The top of the first row, in pixels.
     */
    public int getTop(BitmapFont font)
    {
        return firstY - MenuUi.textOffset(font, scale, row);
    }
}
