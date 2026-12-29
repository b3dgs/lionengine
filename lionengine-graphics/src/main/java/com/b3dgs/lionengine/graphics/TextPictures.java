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

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * Small pictures drawn among the letters of a text in place of characters: emoji, the icons of the buttons
 * (REQ-TEXT-008, ADR-0608).
 *
 * <p>
 * Each cell of a sheet has the characters it is drawn for: one character or several, such as an emoji made of a face
 * and a skin tone, or a character of the private use area (U+E000 to U+F8FF) for an icon of the game. Where several fit
 * a text, the longest one is drawn. The character U+FE0F, which asks for a picture, is of no effect in both. A skin
 * tone (U+1F3FB to U+1F3FF) without a picture of its own is left out after a picture.
 * </p>
 *
 * <p>
 * A picture is as wide as its cell, at the scale of the text, centered in the height of the line. It has its own
 * colors: only the opacity of the tint of the text applies. Give the pictures to a font with
 * {@link BitmapFont#withPictures(TextPictures)}. The sheet stays owned by its group.
 * </p>
 *
 * @since 11.0.0
 */
public final class TextPictures
{
    /** First character a picture may start with: below, a text needs no test. */
    static final char FIRST = 0x00A0;

    /** Character that asks for a picture. */
    private static final char SELECTOR = 0xFE0F;
    /** Name of the characters in the errors. */
    private static final String CHARACTERS_NAME = "Characters";
    /** First skin tone. */
    private static final int TONE_FIRST = 0x1F3FB;
    /** Last skin tone. */
    private static final int TONE_LAST = 0x1F3FF;

    /**
     * Checks the characters of a picture.
     *
     * @param characters The characters.
     * @return The characters, without those of no effect.
     */
    private static String check(String characters)
    {
        Checks.notNull(characters, CHARACTERS_NAME);
        final StringBuilder builder = new StringBuilder(characters.length());
        for (int i = 0; i < characters.length(); i++)
        {
            if (characters.charAt(i) != SELECTOR)
            {
                builder.append(characters.charAt(i));
            }
        }
        final String name = builder.toString();
        if (name.isEmpty() || name.charAt(0) < FIRST)
        {
            throw new IllegalArgumentException("Picture without character, or for one below U+00A0: " + characters);
        }
        return name;
    }

    /** The sheet. */
    private final SpriteSheet sheet;
    /** The characters of the pictures, by first character, the longest first. */
    private final String[] names;
    /** The cell of each picture. */
    private final int[] cells;
    /** The index after the characters of the last picture found. */
    private int end;

    /**
     * Creates pictures.
     *
     * @param sheet The sheet (never {@code null}).
     * @param characters The characters of each cell, in cell order (never {@code null}, not empty, at most one per
     *            cell).
     * @throws IllegalArgumentException If an argument is invalid, two pictures have the same characters, or a picture
     *             has none or starts with a character below U+00A0.
     * @since 11.0.0
     */
    public TextPictures(SpriteSheet sheet, List<String> characters)
    {
        super();

        Checks.notNull(sheet, "Sheet");
        Checks.notNull(characters, CHARACTERS_NAME);
        final int count = characters.size();
        if (count == 0 || count > sheet.getCellCount())
        {
            throw new IllegalArgumentException("Pictures must be 1 to " + sheet.getCellCount() + ", not " + count);
        }
        this.sheet = sheet;
        final String[] checked = characters.stream().map(TextPictures::check).toArray(String[]::new);
        names = checked.clone();
        final Comparator<String> order = Comparator.comparingInt((String name) -> name.charAt(0))
                                                   .thenComparingInt(name -> -name.length())
                                                   .thenComparing(Comparator.naturalOrder());
        Arrays.sort(names, order);
        for (int i = 1; i < count; i++)
        {
            if (names[i].equals(names[i - 1]))
            {
                throw new IllegalArgumentException("Characters of two pictures: " + names[i]);
            }
        }
        cells = new int[count];
        for (int i = 0; i < count; i++)
        {
            final int place = Arrays.binarySearch(names, checked[i], order);
            cells[place] = i;
        }
    }

    /**
     * Returns the sheet.
     *
     * @return The sheet of the pictures.
     * @since 11.0.0
     */
    public SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Tells whether a picture starts with a character.
     *
     * @param character The character.
     * @return {@code true} if one does.
     */
    boolean isStart(char character)
    {
        final int place = getPlace(character);
        return place < names.length && names[place].charAt(0) == character;
    }

    /**
     * Returns the place of the first picture whose first character is not before a character.
     *
     * @param character The character.
     * @return The place, the number of pictures for none.
     */
    private int getPlace(char character)
    {
        int low = 0;
        int high = names.length;
        while (low < high)
        {
            final int middle = (low + high) / 2;
            if (names[middle].charAt(0) < character)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        return low;
    }

    /**
     * Finds the picture of the characters of a text at an index. {@link #getEnd()} then tells where they end.
     *
     * @param text The text.
     * @param index The index.
     * @param limit The index the picture may not pass.
     * @return The cell, {@code -1} for none.
     */
    int find(CharSequence text, int index, int limit)
    {
        final char character = text.charAt(index);
        int cell = -1;
        for (int i = getPlace(character); i < names.length && cell < 0 && names[i].charAt(0) == character; i++)
        {
            if (isAt(text, index, limit, names[i]))
            {
                cell = cells[i];
            }
        }
        return cell;
    }

    /**
     * Compares the characters of a picture with those of a text.
     *
     * @param text The text.
     * @param index The index in the text.
     * @param limit The index the picture may not pass.
     * @param name The characters of the picture.
     * @return {@code true} if they are the same.
     */
    private boolean isAt(CharSequence text, int index, int limit, String name)
    {
        int next = index;
        int i = 0;
        while (i < name.length() && next < limit && text.charAt(next) == name.charAt(i))
        {
            i++;
            next = skipSelectors(text, next + 1, limit);
        }
        if (next + 1 < limit)
        {
            final int tone = Character.codePointAt(text, next);
            next = tone >= TONE_FIRST && tone <= TONE_LAST ? next + 2 : next;
        }
        end = next;
        return i == name.length();
    }

    /**
     * Goes over the characters of no effect.
     *
     * @param text The text.
     * @param index The first index.
     * @param limit The last index.
     * @return The index of the next character.
     */
    private static int skipSelectors(CharSequence text, int index, int limit)
    {
        int next = index;
        while (next < limit && text.charAt(next) == SELECTOR)
        {
            next++;
        }
        return next;
    }

    /**
     * Returns the index after the characters of the last picture found.
     *
     * @return The index.
     */
    int getEnd()
    {
        return end;
    }
}
