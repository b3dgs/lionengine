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
 * Puts the letters of a Devanagari syllable in the order that the features of the fonts expect: the main consonant is
 * found, then each other letter takes its place around it.
 */
final class HindiOrder
{
    /** Sign that removes the vowel of a consonant. */
    private static final int VIRAMA = 0x094D;
    /** Classes of the two joining characters. */
    private static final int JOINERS = HindiLetters.JOINER | HindiLetters.NON_JOINER;
    /** Classes of the characters that stay with the one before them. */
    private static final int FOLLOWING = JOINERS | HindiLetters.NUKTA | HindiLetters.VIRAMA;

    /** The font. */
    private final ShapeFont font;
    /** The forms of the consonants. */
    private final HindiForms forms;
    /** {@code true} for a font made for the first order of the letters. */
    private final boolean old;
    /** The glyphs. */
    private ShapeBuffer buffer;

    /**
     * Creates an order.
     *
     * @param font The font.
     * @param table The substitutions, {@code null} for a font without rules.
     * @param old {@code true} for a font made for the first order of the letters.
     */
    HindiOrder(ShapeFont font, ShapeTable table, boolean old)
    {
        super();

        this.font = font;
        this.old = old;
        forms = new HindiForms(table, !old);
    }

    /**
     * Gives the consonants the place that the font has a form for.
     *
     * @param target The glyphs.
     */
    void update(ShapeBuffer target)
    {
        buffer = target;
        final int virama = font.getFont().getGlyph((char) VIRAMA);
        if (virama != CharacterMap.MISSING)
        {
            for (int i = 0; i < buffer.getLength(); i++)
            {
                if (buffer.get(i, ShapeBuffer.PLACE) == HindiLetters.MAIN)
                {
                    final int place = forms.getPlace(buffer.get(i, ShapeBuffer.GLYPH), virama);
                    buffer.set(i, ShapeBuffer.PLACE, place);
                }
            }
        }
    }

    /**
     * Tells whether a glyph is of a class.
     *
     * @param index The glyph.
     * @param classes The classes.
     * @return {@code true} if it is of one of them.
     */
    private boolean is(int index, int classes)
    {
        return (buffer.get(index, ShapeBuffer.CATEGORY) & classes) != 0;
    }

    /**
     * Returns the place of a glyph.
     *
     * @param index The glyph.
     * @return The place.
     */
    private int getPlace(int index)
    {
        return buffer.get(index, ShapeBuffer.PLACE);
    }

    /**
     * Changes the place of a glyph.
     *
     * @param index The glyph.
     * @param place The place.
     */
    private void setPlace(int index, int place)
    {
        buffer.set(index, ShapeBuffer.PLACE, place);
    }

    /**
     * Puts the letters of a syllable in order.
     *
     * @param target The glyphs.
     * @param start The first glyph.
     * @param end The glyph after the last one.
     */
    void arrange(ShapeBuffer target, int start, int end)
    {
        buffer = target;
        int limit = start;
        if (start + 2 < end
            && !is(start + 2, JOINERS)
            && forms.isOver(buffer.get(start, ShapeBuffer.GLYPH), buffer.get(start + 1, ShapeBuffer.GLYPH)))
        {
            limit = start + 2;
        }
        int main = findMain(start, end, limit);
        final boolean over = limit > start && main != start;
        for (int i = start; i < main; i++)
        {
            setPlace(i, Math.min(HindiLetters.BEFORE_MAIN, getPlace(i)));
        }
        if (main < end)
        {
            setPlace(main, HindiLetters.MAIN);
        }
        if (over)
        {
            setPlace(start, HindiLetters.FIRST_RA);
        }
        if (old)
        {
            moveVirama(main, end);
        }
        followLetters(start, end);
        followConsonants(main, end);
        buffer.sort(start, end, ShapeBuffer.PLACE);
        main = turnVowels(start, end);
        buffer.merge(main, end);
        setFeatures(start, main, end);
    }

    /**
     * Finds the main consonant: the last one that has no form under or after another one.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     * @param limit The first glyph that may be the main one.
     * @return The main consonant, the end if there is none.
     */
    private int findMain(int start, int end, int limit)
    {
        int main = limit > start ? start : end;
        boolean under = false;
        boolean found = false;
        for (int i = end - 1; i >= limit && !found; i--)
        {
            if (HindiLetters.isMain(buffer.get(i, ShapeBuffer.CATEGORY)))
            {
                final int place = getPlace(i);
                main = i;
                found = place != HindiLetters.UNDER && (place != HindiLetters.AFTER || under);
                under |= place == HindiLetters.UNDER;
            }
            else
            {
                found = i > start && is(i, HindiLetters.JOINER) && is(i - 1, HindiLetters.VIRAMA);
            }
        }
        return main;
    }

    /**
     * Moves the first sign that removes a vowel after the main consonant to the end of the consonants, for the fonts
     * made for this order.
     *
     * @param main The main consonant.
     * @param end The glyph after the last one.
     */
    private void moveVirama(int main, int end)
    {
        int virama = main + 1;
        while (virama < end && !is(virama, HindiLetters.VIRAMA))
        {
            virama++;
        }
        int last = end - 1;
        while (last > virama && !HindiLetters.isMain(buffer.get(last, ShapeBuffer.CATEGORY)))
        {
            last--;
        }
        if (last > virama)
        {
            buffer.move(virama, last);
        }
    }

    /**
     * Gives the characters that stay with the one before them the same place.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     */
    private void followLetters(int start, int end)
    {
        int place = 0;
        for (int i = start; i < end; i++)
        {
            if (is(i, FOLLOWING))
            {
                setPlace(i, place);
                if (is(i, HindiLetters.VIRAMA) && place == HindiLetters.BEFORE)
                {
                    leaveVowel(start, i);
                }
            }
            else if (getPlace(i) != HindiLetters.SIGN)
            {
                place = getPlace(i);
            }
        }
    }

    /**
     * Gives a sign that removes a vowel the place of the last glyph that is not the sign of a vowel before the
     * consonants.
     *
     * @param start The first glyph.
     * @param index The sign.
     */
    private void leaveVowel(int start, int index)
    {
        int i = index;
        while (i > start && getPlace(i - 1) == HindiLetters.BEFORE)
        {
            i--;
        }
        if (i > start)
        {
            setPlace(index, getPlace(i - 1));
        }
    }

    /**
     * Gives the characters between two consonants after the main one the place of the second one.
     *
     * @param main The main consonant.
     * @param end The glyph after the last one.
     */
    private void followConsonants(int main, int end)
    {
        int last = main;
        for (int i = main + 1; i < end; i++)
        {
            if (HindiLetters.isMain(buffer.get(i, ShapeBuffer.CATEGORY)))
            {
                followConsonant(last + 1, i);
                last = i;
            }
            else if (is(i, HindiLetters.VOWEL_SIGN))
            {
                last = i;
            }
        }
    }

    /**
     * Gives the characters before a consonant its place.
     *
     * @param first The first character.
     * @param consonant The consonant.
     */
    private void followConsonant(int first, int consonant)
    {
        for (int i = first; i < consonant; i++)
        {
            if (getPlace(i) < HindiLetters.SIGN)
            {
                setPlace(i, getPlace(consonant));
            }
        }
    }

    /**
     * Turns the signs of the vowels before the consonants, the last one typed being the first one drawn.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     * @return The main consonant, the end if there is none.
     */
    private int turnVowels(int start, int end)
    {
        int main = start;
        int first = end;
        int last = end;
        while (main < end && getPlace(main) != HindiLetters.MAIN)
        {
            if (getPlace(main) == HindiLetters.BEFORE)
            {
                first = Math.min(first, main);
                last = main;
            }
            main++;
        }
        int from = first;
        for (int i = first; i <= last && last < end; i++)
        {
            if (i == last || is(i + 1, HindiLetters.VOWEL_SIGN))
            {
                for (int j = from; j <= i; j++)
                {
                    buffer.move(j, first + j - from);
                }
                from = i + 1;
            }
        }
        return main;
    }

    /**
     * Gives the glyphs the features of their place.
     *
     * @param start The first glyph.
     * @param main The main consonant.
     * @param end The glyph after the last one.
     */
    private void setFeatures(int start, int main, int end)
    {
        for (int i = start; i < end; i++)
        {
            int mask = ScriptShaper.ALL;
            if (getPlace(i) == HindiLetters.FIRST_RA)
            {
                mask |= HindiShaper.OVER;
            }
            if (i < main)
            {
                mask |= old ? HindiShaper.HALF : HindiShaper.HALF | HindiShaper.UNDER;
            }
            else if (i > main)
            {
                mask |= HindiShaper.UNDER | HindiShaper.AFTER;
            }
            buffer.set(i, ShapeBuffer.MASK, mask);
        }
        if (old)
        {
            setUnder(start, main);
        }
        for (int i = start + 1; i < end; i++)
        {
            if (is(i, HindiLetters.NON_JOINER))
            {
                keepWhole(start, i);
            }
        }
    }

    /**
     * Puts the {@code ra} before the main consonant under the one before it, in a font made for the first order of the
     * letters.
     *
     * @param start The first glyph.
     * @param main The main consonant.
     */
    private void setUnder(int start, int main)
    {
        for (int i = start; i + 1 < main; i++)
        {
            final boolean joiner = i + 2 < main && is(i + 2, HindiLetters.JOINER);
            if (is(i, HindiLetters.RA) && is(i + 1, HindiLetters.VIRAMA) && !joiner)
            {
                buffer.set(i, ShapeBuffer.MASK, buffer.get(i, ShapeBuffer.MASK) | HindiShaper.UNDER);
                buffer.set(i + 1, ShapeBuffer.MASK, buffer.get(i + 1, ShapeBuffer.MASK) | HindiShaper.UNDER);
            }
        }
    }

    /**
     * Removes the half form of the consonant before a character that forbids to join.
     *
     * @param start The first glyph.
     * @param index The character.
     */
    private void keepWhole(int start, int index)
    {
        int i = index;
        boolean consonant = false;
        while (i > start && !consonant)
        {
            i--;
            buffer.set(i, ShapeBuffer.MASK, buffer.get(i, ShapeBuffer.MASK) & ~HindiShaper.HALF);
            consonant = HindiLetters.isMain(buffer.get(i, ShapeBuffer.CATEGORY));
        }
    }
}
