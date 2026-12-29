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
 * Shapes the Arabic script, of Arabic, Persian, Urdu and other languages: each letter takes the form of its place in
 * the word, and the marks are on their letter.
 */
final class ArabicShaper extends ScriptShaper
{
    /** The letter alone. */
    private static final int ISOLATED = 2;
    /** The letter at the end of the joined ones. */
    private static final int FINAL = 4;
    /** The letter inside the joined ones. */
    private static final int MEDIAL = 8;
    /** The letter at the start of the joined ones. */
    private static final int INITIAL = 16;
    /** Class of the marks under a letter. */
    private static final int BELOW = 220;
    /** Class of the marks over a letter. */
    private static final int ABOVE = 230;
    /** Class of the marks under a letter put before the vowels. */
    private static final int BELOW_FIRST = 22;
    /** Class of the marks over a letter put before the vowels. */
    private static final int ABOVE_FIRST = 26;

    /** Letters with their mark: the letter with its mark, the letter, the mark. */
    private static final int[] MARKED =
    {
        0x0622, 0x0627, 0x0653, 0x0623, 0x0627, 0x0654, 0x0624, 0x0648, 0x0654, 0x0625, 0x0627, 0x0655, 0x0626, 0x064A,
        0x0654, 0x06C0, 0x06D5, 0x0654, 0x06C2, 0x06C1, 0x0654, 0x06D3, 0x06D2, 0x0654
    };
    /** Marks that are part of the letter, before its vowels. */
    private static final int[] LETTER_MARKS =
    {
        0x0654, 0x0655, 0x0658, 0x06DC, 0x06E3, 0x06E7, 0x06E8, 0x08CA, 0x08CB, 0x08CD, 0x08CE, 0x08CF, 0x08D3, 0x08F3
    };

    /** Feature of the forms the surroundings ask for. */
    private static final String AROUND = "rclt";

    /** The order of the marks. */
    private final CharacterOrder order;

    /**
     * Creates a shaper.
     *
     * @param font The font.
     */
    ArabicShaper(ShapeFont font)
    {
        super(font, true, "arab");

        order = new CharacterOrder(font, MARKED, MARKED, false);
        final ShapePlan plan = getPlan();
        plan.add(ALL, true, false, "ccmp", "locl");
        plan.end();
        plan.add(ISOLATED, true, false, "isol");
        plan.end();
        plan.add(FINAL, true, false, "fina");
        plan.end();
        plan.add(MEDIAL, true, false, "medi");
        plan.end();
        plan.add(INITIAL, true, false, "init");
        plan.end();
        plan.add(ALL, true, false, "rlig");
        plan.end();
        plan.add(ALL, true, false, "calt");
        if (!plan.has(AROUND))
        {
            plan.end();
        }
        plan.add(ALL, true, false, "liga", "clig", "mset");
        plan.add(ALL, true, true, AROUND);
        plan.end();
    }

    @Override
    void prepare(ShapeBuffer buffer)
    {
        order.apply(buffer, ArabicShaper::orderMarks);
        getFont().setGlyphs(buffer);
        joinLetters(buffer);
    }

    @Override
    CharacterOrder getOrder()
    {
        return order;
    }

    /**
     * Gives each letter the form of its place.
     *
     * @param buffer The characters.
     */
    private static void joinLetters(ShapeBuffer buffer)
    {
        int before = -1;
        boolean open = false;
        for (int i = 0; i < buffer.getLength(); i++)
        {
            final int joining = LetterClasses.getJoining(buffer.get(i, ShapeBuffer.CODE));
            if (joining != LetterClasses.OVER)
            {
                final boolean joins = open && joining != LetterClasses.ALONE;
                if (joins)
                {
                    final boolean started = (buffer.get(before, ShapeBuffer.MASK) & FINAL) != 0;
                    buffer.set(before, ShapeBuffer.MASK, ALL | (started ? MEDIAL : INITIAL));
                }
                buffer.set(i, ShapeBuffer.MASK, ALL | getForm(joining, joins));
                before = i;
                open = joining == LetterClasses.BOTH;
            }
        }
    }

    /**
     * Returns the form of a letter that nothing follows yet.
     *
     * @param joining How the letter joins its neighbours.
     * @param joins {@code true} if it joins the letter before.
     * @return The form, {@code 0} for a character without forms.
     */
    private static int getForm(int joining, boolean joins)
    {
        int form = joins ? FINAL : ISOLATED;
        if (joining == LetterClasses.ALONE)
        {
            form = 0;
        }
        return form;
    }

    /**
     * Tells whether a mark is part of its letter.
     *
     * @param code The mark.
     * @return {@code true} if it is.
     */
    private static boolean isLetterMark(int code)
    {
        boolean found = false;
        for (final int mark : LETTER_MARKS)
        {
            found |= mark == code;
        }
        return found;
    }

    /**
     * Puts the marks that are part of a letter before its vowels.
     *
     * @param buffer The characters.
     * @param first The first mark.
     * @param end The character after the last one.
     */
    private static void orderMarks(ShapeBuffer buffer, int first, int end)
    {
        final int moved = orderMarks(buffer, first, end, BELOW, BELOW_FIRST);
        orderMarks(buffer, first + moved, end, ABOVE, ABOVE_FIRST);
    }

    /**
     * Puts the marks of a class that are part of a letter before the others.
     *
     * @param buffer The characters.
     * @param start The place they take.
     * @param end The character after the last mark.
     * @param order The class.
     * @param newOrder The class they take.
     * @return The number of marks moved.
     */
    private static int orderMarks(ShapeBuffer buffer, int start, int end, int order, int newOrder)
    {
        int from = start;
        while (from < end && buffer.get(from, ShapeBuffer.CATEGORY) < order)
        {
            from++;
        }
        int count = 0;
        while (from + count < end
               && buffer.get(from + count, ShapeBuffer.CATEGORY) == order
               && isLetterMark(buffer.get(from + count, ShapeBuffer.CODE)))
        {
            count++;
        }
        if (count > 0)
        {
            buffer.merge(start, from + count);
            for (int i = 0; i < count; i++)
            {
                buffer.move(from + i, start + i);
                buffer.set(start + i, ShapeBuffer.CATEGORY, newOrder);
            }
        }
        return count;
    }
}
