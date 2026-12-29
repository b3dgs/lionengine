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
 * Puts the glyphs of a Devanagari syllable in the order they are drawn, once the font joined those it joins: the sign
 * of a vowel before the consonants comes closer to the main one, and the {@code ra} goes over the end.
 */
final class HindiFinalOrder
{
    /** Sign that removes the vowel of a consonant. */
    private static final int VIRAMA = 0x094D;
    /** Classes of the two joining characters. */
    private static final int JOINERS = HindiLetters.JOINER | HindiLetters.NON_JOINER;

    /** The font. */
    private final ShapeFont font;
    /** The glyphs. */
    private ShapeBuffer buffer;

    /**
     * Creates an order.
     *
     * @param font The font.
     */
    HindiFinalOrder(ShapeFont font)
    {
        super();

        this.font = font;
    }

    /**
     * Tells whether a glyph is of a class. A ligature is of none, whatever its first character.
     *
     * @param index The glyph.
     * @param classes The classes.
     * @return {@code true} if it is of one of them.
     */
    private boolean is(int index, int classes)
    {
        return (buffer.get(index, ShapeBuffer.CATEGORY) & classes) != 0 && !buffer.has(index, ShapeBuffer.LIGATED);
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
     * Puts the glyphs of a syllable in order.
     *
     * @param target The glyphs.
     * @param start The first glyph.
     * @param end The glyph after the last one.
     */
    void arrange(ShapeBuffer target, int start, int end)
    {
        buffer = target;
        findViramas(start, end);
        int main = findMain(start, end);
        if (start + 1 < end && start < main)
        {
            main = moveVowels(start, main, end);
        }
        if (start + 1 < end && getPlace(start) == HindiLetters.FIRST_RA && isJoined(start))
        {
            final int place = findOver(start, main, end);
            buffer.merge(start, place + 1);
            buffer.move(start, place);
        }
    }

    /**
     * Gives back its class to the sign that removes a vowel, when the font took it apart from the consonant it had
     * joined.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     */
    private void findViramas(int start, int end)
    {
        final int virama = font.getFont().getGlyph((char) VIRAMA);
        for (int i = start; i < end; i++)
        {
            if (virama != CharacterMap.MISSING
                && buffer.get(i, ShapeBuffer.GLYPH) == virama
                && buffer.has(i, ShapeBuffer.LIGATED)
                && buffer.has(i, ShapeBuffer.MULTIPLIED))
            {
                buffer.set(i, ShapeBuffer.CATEGORY, HindiLetters.VIRAMA);
                buffer.set(i, ShapeBuffer.CHANGES, ShapeBuffer.SUBSTITUTED);
            }
        }
    }

    /**
     * Finds the main consonant.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     * @return The main consonant, the end if there is none.
     */
    private int findMain(int start, int end)
    {
        int main = start;
        while (main < end && getPlace(main) < HindiLetters.MAIN)
        {
            main++;
        }
        if (main > start)
        {
            final boolean after = main < end && getPlace(main) > HindiLetters.MAIN;
            final boolean joiner = main == end && is(main - 1, HindiLetters.JOINER);
            main -= after || joiner ? 1 : 0;
        }
        return main == end ? end : skipSigns(start, main);
    }

    /**
     * Goes back over the signs under a consonant.
     *
     * @param start The first glyph.
     * @param index The glyph.
     * @return The consonant.
     */
    private int skipSigns(int start, int index)
    {
        int i = index;
        while (i > start && is(i, HindiLetters.NUKTA | HindiLetters.VIRAMA))
        {
            i--;
        }
        return i;
    }

    /**
     * Finds the place of the signs of the vowels before the consonants: after the last sign that removes a vowel.
     *
     * @param start The first glyph.
     * @param from The last place looked at.
     * @return The place, the start for none.
     */
    private int findVowelPlace(int start, int from)
    {
        int place = from;
        boolean search = true;
        while (search)
        {
            while (place > start && !is(place, HindiLetters.VOWEL_SIGN | HindiLetters.VIRAMA))
            {
                place--;
            }
            final boolean virama = is(place, HindiLetters.VIRAMA) && getPlace(place) != HindiLetters.BEFORE;
            search = virama && place > start && isJoinerAfter(place);
            if (search)
            {
                place--;
            }
            else if (!virama)
            {
                place = start;
            }
        }
        return place;
    }

    /**
     * Tells whether the character that makes join follows a glyph.
     *
     * @param index The glyph.
     * @return {@code true} if it does.
     */
    private boolean isJoinerAfter(int index)
    {
        return index + 1 < buffer.getLength()
               && buffer.get(index + 1, ShapeBuffer.SYLLABLE) == buffer.get(index, ShapeBuffer.SYLLABLE)
               && is(index + 1, HindiLetters.JOINER);
    }

    /**
     * Moves the signs of the vowels before the consonants closer to the main one.
     *
     * @param start The first glyph.
     * @param first The main consonant.
     * @param end The glyph after the last one.
     * @return The main consonant.
     */
    private int moveVowels(int start, int first, int end)
    {
        int main = first;
        int place = findVowelPlace(start, Math.max(start, main == end ? main - 2 : main - 1));
        if (start < place && getPlace(place) != HindiLetters.BEFORE)
        {
            for (int i = place; i > start; i--)
            {
                if (getPlace(i - 1) == HindiLetters.BEFORE)
                {
                    main -= i - 1 < main && main <= place ? 1 : 0;
                    buffer.move(i - 1, place);
                    buffer.merge(place, Math.min(end, main + 1));
                    place--;
                }
            }
        }
        else
        {
            mergeVowels(start, main, end);
        }
        return main;
    }

    /**
     * Keeps the signs of the vowels before the consonants with the main one.
     *
     * @param start The first glyph.
     * @param main The main consonant.
     * @param end The glyph after the last one.
     */
    private void mergeVowels(int start, int main, int end)
    {
        int vowel = start;
        while (vowel < main && getPlace(vowel) != HindiLetters.BEFORE)
        {
            vowel++;
        }
        buffer.merge(vowel, Math.min(end, main + 1));
    }

    /**
     * Tells whether a glyph is a ligature that was not taken apart.
     *
     * @param index The glyph.
     * @return {@code true} if it is.
     */
    private boolean isJoined(int index)
    {
        return buffer.has(index, ShapeBuffer.LIGATED) && !buffer.has(index, ShapeBuffer.MULTIPLIED);
    }

    /**
     * Finds the place of the {@code ra} that goes over the syllable: after the first sign that removes a vowel, else at
     * the end, before the signs on the whole syllable.
     *
     * @param start The first glyph.
     * @param main The main consonant.
     * @param end The glyph after the last one.
     * @return The place.
     */
    private int findOver(int start, int main, int end)
    {
        int place = start + 1;
        while (place < main && !is(place, HindiLetters.VIRAMA))
        {
            place++;
        }
        if (place < main)
        {
            if (place + 1 < main && is(place + 1, JOINERS))
            {
                place++;
            }
        }
        else
        {
            place = end - 1;
            while (place > start && getPlace(place) == HindiLetters.SIGN)
            {
                place--;
            }
            if (is(place, HindiLetters.VIRAMA) && hasVowel(main + 1, place))
            {
                place--;
            }
        }
        return place;
    }

    /**
     * Tells whether there is the sign of a vowel among glyphs.
     *
     * @param start The first glyph.
     * @param end The glyph after the last one.
     * @return {@code true} if there is.
     */
    private boolean hasVowel(int start, int end)
    {
        boolean found = false;
        for (int i = start; i < end; i++)
        {
            found |= buffer.get(i, ShapeBuffer.CATEGORY) == HindiLetters.VOWEL_SIGN;
        }
        return found;
    }
}
