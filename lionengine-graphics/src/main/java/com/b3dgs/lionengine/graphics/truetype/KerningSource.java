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
 * The distance a font adds between two glyphs.
 */
interface KerningSource
{
    /**
     * Tells whether a glyph may be the first of a pair that has kerning.
     *
     * @param first The glyph.
     * @return {@code false} if every pair it starts has none.
     */
    boolean isFirst(int first);

    /**
     * Returns the kerning of a pair of glyphs.
     *
     * @param first The first glyph.
     * @param second The second glyph.
     * @return The distance added, in units of the font, {@code 0} for none.
     */
    int getKerning(int first, int second);
}
