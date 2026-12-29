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
 * Shapes the Hebrew script: the points are on their letter.
 */
final class HebrewShaper extends ScriptShaper
{
    /** Class of the point patah. */
    private static final int PATAH = 20;
    /** Class of the point qamats. */
    private static final int QAMATS = 21;
    /** Class of the point sheva. */
    private static final int SHEVA = 22;
    /** Class of the point hiriq. */
    private static final int HIRIQ = 23;
    /** Class of the point meteg. */
    private static final int METEG = 25;
    /** Class of the marks under a letter. */
    private static final int BELOW = 220;

    /** The order of the marks. */
    private final CharacterOrder order;

    /**
     * Creates a shaper.
     *
     * @param font The font.
     */
    HebrewShaper(ShapeFont font)
    {
        super(font, true, "hebr");

        order = new CharacterOrder(font, new int[0], new int[0], false);
        getPlan().add(ALL, true, true, "ccmp", "locl", "rlig", "calt", "clig", "liga", "rclt");
        getPlan().end();
    }

    @Override
    void prepare(ShapeBuffer buffer)
    {
        order.apply(buffer, HebrewShaper::orderMarks);
        getFont().setGlyphs(buffer);
    }

    @Override
    CharacterOrder getOrder()
    {
        return order;
    }

    /**
     * Puts the point meteg between the two points of a letter with a small one after the vowel.
     *
     * @param buffer The characters.
     * @param first The first mark.
     * @param end The character after the last one.
     */
    private static void orderMarks(ShapeBuffer buffer, int first, int end)
    {
        boolean found = false;
        for (int i = first + 2; i < end && !found; i++)
        {
            final int vowel = buffer.get(i - 2, ShapeBuffer.CATEGORY);
            final int small = buffer.get(i - 1, ShapeBuffer.CATEGORY);
            final int last = buffer.get(i, ShapeBuffer.CATEGORY);
            final boolean smalls = small == SHEVA || small == HIRIQ;
            final boolean lasts = last == METEG || last == BELOW;
            found = (vowel == PATAH || vowel == QAMATS) && smalls && lasts;
            if (found)
            {
                buffer.merge(i - 1, i + 1);
                buffer.move(i, i - 1);
            }
        }
    }
}
