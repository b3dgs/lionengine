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
package com.b3dgs.lionengine.graphics.truetype;

/**
 * Where the points of a glyph go when it is a part of another one: a matrix, then an offset.
 *
 * @param xx The part of the horizontal position kept in the horizontal one.
 * @param xy The part of the horizontal position added to the vertical one.
 * @param yx The part of the vertical position added to the horizontal one.
 * @param yy The part of the vertical position kept in the vertical one.
 * @param dx The horizontal offset, in units of the font.
 * @param dy The vertical offset, in units of the font.
 */
record GlyphPlace(double xx, double xy, double yx, double yy, double dx, double dy)
{
    /** The place of a glyph drawn by itself. */
    static final GlyphPlace SAME = new GlyphPlace(1.0, 0.0, 0.0, 1.0, 0.0, 0.0);

    /**
     * Returns the horizontal position of a point.
     *
     * @param x The horizontal position in the part.
     * @param y The vertical position in the part.
     * @return The position.
     */
    double getX(double x, double y)
    {
        return x * xx + y * yx + dx;
    }

    /**
     * Returns the vertical position of a point.
     *
     * @param x The horizontal position in the part.
     * @param y The vertical position in the part.
     * @return The position.
     */
    double getY(double x, double y)
    {
        return x * xy + y * yy + dy;
    }

    /**
     * Returns the place of the parts of a part.
     *
     * @param part The place of the part of the part.
     * @return The place of its points in the whole glyph.
     */
    GlyphPlace with(GlyphPlace part)
    {
        return new GlyphPlace(part.xx * xx + part.xy * yx,
                              part.xx * xy + part.xy * yy,
                              part.yx * xx + part.yy * yx,
                              part.yx * xy + part.yy * yy,
                              getX(part.dx, part.dy),
                              getY(part.dx, part.dy));
    }
}
