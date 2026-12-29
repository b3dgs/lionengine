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
 * Cuts a Devanagari text into syllables: consonants joined by the sign that removes the vowel, then the sign of the
 * vowel, then the signs on the whole.
 */
final class HindiSyllables
{
    /** Classes of the two joining characters. */
    private static final int JOINERS = HindiLetters.JOINER | HindiLetters.NON_JOINER;
    /** Classes of a consonant. */
    private static final int CONSONANTS = HindiLetters.CONSONANT | HindiLetters.RA;

    /** The characters. */
    private ShapeBuffer buffer;

    /**
     * Creates a cutter.
     */
    HindiSyllables()
    {
        super();
    }

    /**
     * Gives each character its syllable: a number, odd for a syllable whose characters are put in order.
     *
     * @param target The characters, with their classes.
     */
    void cut(ShapeBuffer target)
    {
        buffer = target;
        int number = 1;
        int start = 0;
        while (start < buffer.getLength())
        {
            final int end = getEnd(start);
            final boolean symbol = is(start, HindiLetters.SYMBOL);
            final boolean ordered = end > start && !symbol;
            final int stop = Math.max(end, start + 1);
            for (int i = start; i < stop; i++)
            {
                buffer.set(i, ShapeBuffer.SYLLABLE, number * 2 + (ordered ? 1 : 0));
            }
            number++;
            start = stop;
        }
    }

    /**
     * Returns the end of the syllable that starts at a character.
     *
     * @param start The character.
     * @return The character after the last one, the start itself if there is no syllable.
     */
    private int getEnd(int start)
    {
        final int ra = is(start, HindiLetters.RA) && is(start + 1, HindiLetters.VIRAMA) ? start + 2 : start;
        final int end;
        if (is(ra, HindiLetters.VOWEL))
        {
            final int letter = skipNukta(ra + 1);
            final int joined = is(letter, HindiLetters.JOINER) ? letter + 1 : letter;
            end = Math.max(joined, getTailEnd(letter));
        }
        else if (is(start, CONSONANTS))
        {
            final int lone = ra == start ? start : getTailEnd(skipNukta(ra));
            end = Math.max(lone, getTailEnd(skipConsonant(start)));
        }
        else if (is(start, HindiLetters.DIGIT))
        {
            end = getTailEnd(skipNukta(start + 1));
        }
        else if (is(start, HindiLetters.SYMBOL))
        {
            end = skipSigns(skip(start + 1, HindiLetters.NUKTA));
        }
        else
        {
            end = getTailEnd(skipNukta(start));
        }
        return end;
    }

    /**
     * Tells whether a character is of a class.
     *
     * @param index The character, which may be after the last one.
     * @param classes The classes.
     * @return {@code true} if it is of one of them.
     */
    private boolean is(int index, int classes)
    {
        return index < buffer.getLength() && (buffer.get(index, ShapeBuffer.CATEGORY) & classes) != 0;
    }

    /**
     * Goes over a character of a class, if there is one.
     *
     * @param index The character.
     * @param classes The classes.
     * @return The next character, or the same one.
     */
    private int skip(int index, int classes)
    {
        return is(index, classes) ? index + 1 : index;
    }

    /**
     * Goes over the dots under a consonant.
     *
     * @param index The character after the consonant.
     * @return The next character.
     */
    private int skipNukta(int index)
    {
        return skip(skip(index, HindiLetters.NUKTA), HindiLetters.NUKTA);
    }

    /**
     * Goes over a consonant.
     *
     * @param index The consonant.
     * @return The next character.
     */
    private int skipConsonant(int index)
    {
        return skipNukta(skip(index + 1, HindiLetters.JOINER));
    }

    /**
     * Returns the place of the virama that may follow a character, a joiner being allowed before it.
     *
     * @param index The character.
     * @return The place of the virama, or the character itself if a joiner without virama is there.
     */
    private int findVirama(int index)
    {
        return is(index, JOINERS) && is(index + 1, HindiLetters.VIRAMA) ? index + 1 : index;
    }

    /**
     * Returns the end of what may follow the first consonant.
     *
     * @param start The character after the first consonant.
     * @return The character after the last one.
     */
    private int getTailEnd(int start)
    {
        int index = start;
        int end = -1;
        while (end < 0)
        {
            final int virama = findVirama(index);
            if (is(virama, HindiLetters.VIRAMA))
            {
                final int joined = skip(virama + 1, HindiLetters.JOINER);
                final int next = joined > virama + 1 ? skip(joined, HindiLetters.NUKTA) : joined;
                if (is(next, CONSONANTS))
                {
                    index = skipConsonant(next);
                }
                else if (virama == index && is(virama + 1, HindiLetters.NON_JOINER))
                {
                    end = Math.max(virama + 2, skipSigns(virama + 1));
                    end = Math.max(end, skipSigns(virama + 2));
                }
                else
                {
                    end = skipSigns(next);
                }
            }
            else
            {
                end = skipSigns(skipVowels(index));
            }
        }
        return end;
    }

    /**
     * Goes over the signs of the vowels.
     *
     * @param start The first character.
     * @return The next character.
     */
    private int skipVowels(int start)
    {
        int end = start;
        int index = skipJoiners(start);
        while (is(index, HindiLetters.VOWEL_SIGN))
        {
            end = skip(skip(index + 1, HindiLetters.NUKTA), HindiLetters.VIRAMA);
            index = skipJoiners(end);
        }
        return end;
    }

    /**
     * Goes over the joining characters.
     *
     * @param start The first character.
     * @return The next character.
     */
    private int skipJoiners(int start)
    {
        int index = start;
        while (is(index, JOINERS))
        {
            index++;
        }
        return index;
    }

    /**
     * Goes over the signs on the whole syllable.
     *
     * @param start The first character.
     * @return The next character.
     */
    private int skipSigns(int start)
    {
        int end = start;
        final int sign = skip(start, JOINERS);
        if (is(sign, HindiLetters.SYLLABLE_SIGN))
        {
            end = skip(skip(sign + 1, HindiLetters.SYLLABLE_SIGN), HindiLetters.NON_JOINER);
        }
        while (is(end, HindiLetters.CHANT))
        {
            end++;
        }
        return end;
    }
}
