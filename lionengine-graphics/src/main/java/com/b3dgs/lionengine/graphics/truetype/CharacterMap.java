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
 * The glyph of each character of a font: the {@code cmap} table, in its two forms of Unicode fonts, {@code 4} and
 * {@code 12}.
 */
final class CharacterMap
{
    /** Glyph of a character the font does not have. */
    static final int MISSING = 0;

    /** Offset of the first record. */
    private static final int RECORDS = 4;
    /** Bytes of a record. */
    private static final int RECORD = 8;
    /** Offset of the position of the map in a record. */
    private static final int RECORD_OFFSET = 4;
    /** Platform of the Unicode maps. */
    private static final int PLATFORM_UNICODE = 0;
    /** Platform of the Windows maps. */
    private static final int PLATFORM_WINDOWS = 3;
    /** Encoding of the Windows maps of the Basic Multilingual Plane. */
    private static final int WINDOWS_BASIC = 1;
    /** Encoding of the Windows maps of the whole of Unicode. */
    private static final int WINDOWS_FULL = 10;
    /** Form of the maps by segments. */
    private static final int FORMAT_SEGMENTS = 4;
    /** Form of the maps by groups. */
    private static final int FORMAT_GROUPS = 12;
    /** Offset of twice the number of segments. */
    private static final int SEGMENTS = 6;
    /** Offset of the last characters of the segments. */
    private static final int SEGMENT_ENDS = 14;
    /** Offset of the number of groups. */
    private static final int GROUPS = 12;
    /** Offset of the first group. */
    private static final int GROUP_FIRST = 16;
    /** Bytes of a group. */
    private static final int GROUP = 12;
    /** Offset of the last character of a group. */
    private static final int GROUP_END = 4;
    /** Offset of the first glyph of a group. */
    private static final int GROUP_GLYPH = 8;
    /** Mask of a glyph. */
    private static final int GLYPH_MASK = 0xFFFF;

    /**
     * Tells whether a map is one of Unicode characters.
     *
     * @param platform The platform.
     * @param encoding The encoding.
     * @return {@code true} for a map of Unicode characters.
     */
    private static boolean isUnicode(int platform, int encoding)
    {
        final boolean windows = encoding == WINDOWS_BASIC || encoding == WINDOWS_FULL;
        return platform == PLATFORM_UNICODE || platform == PLATFORM_WINDOWS && windows;
    }

    /** The map. */
    private final FontData map;
    /** The form of the map. */
    private final int format;

    /**
     * Chooses the map of a font: the one of form {@code 12} if any, which holds every character, else the one of form
     * {@code 4}.
     *
     * @param table The {@code cmap} table.
     */
    CharacterMap(FontData table)
    {
        super();

        FontData chosen = null;
        int best = 0;
        final int count = table.getUnsigned(2);
        for (int i = 0; i < count; i++)
        {
            final int entry = RECORDS + i * RECORD;
            if (isUnicode(table.getUnsigned(entry), table.getUnsigned(entry + 2)))
            {
                final FontData candidate = table.getRest(table.getSize(entry + RECORD_OFFSET));
                final int form = candidate.getUnsigned(0);
                if (form > best && (form == FORMAT_SEGMENTS || form == FORMAT_GROUPS))
                {
                    chosen = candidate;
                    best = form;
                }
            }
        }
        if (chosen == null)
        {
            throw table.error("No map of Unicode characters");
        }
        map = chosen;
        format = best;
    }

    /**
     * Returns the glyph of a character.
     *
     * @param character The code of the character.
     * @return The glyph, {@link #MISSING} if the font does not have it.
     */
    int getGlyph(int character)
    {
        return format == FORMAT_GROUPS ? findInGroups(character) : findInSegments(character);
    }

    /**
     * Finds a character in a map by segments.
     *
     * @param character The code of the character.
     * @return The glyph.
     */
    private int findInSegments(int character)
    {
        final int size = map.getUnsigned(SEGMENTS);
        int low = 0;
        int high = size / 2;
        while (low < high)
        {
            final int middle = (low + high) / 2;
            if (map.getUnsigned(SEGMENT_ENDS + middle * 2) < character)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        int glyph = MISSING;
        if (low < size / 2)
        {
            final int start = SEGMENT_ENDS + size + 2 + low * 2;
            if (map.getUnsigned(start) <= character)
            {
                glyph = readSegment(start, size, character);
            }
        }
        return glyph;
    }

    /**
     * Reads the glyph of a character in its segment.
     *
     * @param start The offset of the first character of the segment.
     * @param size The bytes of one list of values of the segments.
     * @param character The code of the character.
     * @return The glyph.
     */
    private int readSegment(int start, int size, int character)
    {
        final int delta = map.getUnsigned(start + size);
        final int position = start + size * 2;
        final int range = map.getUnsigned(position);
        int glyph;
        if (range == 0)
        {
            glyph = character + delta & GLYPH_MASK;
        }
        else
        {
            glyph = map.getUnsigned(position + range + (character - map.getUnsigned(start)) * 2);
            if (glyph != MISSING)
            {
                glyph = glyph + delta & GLYPH_MASK;
            }
        }
        return glyph;
    }

    /**
     * Finds a character in a map by groups.
     *
     * @param character The code of the character.
     * @return The glyph.
     */
    private int findInGroups(int character)
    {
        int low = 0;
        int high = map.getSize(GROUPS);
        while (low < high)
        {
            final int middle = low + (high - low) / 2;
            if (map.getSize(GROUP_FIRST + middle * GROUP + GROUP_END) < character)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        int glyph = MISSING;
        if (low < map.getSize(GROUPS))
        {
            final int group = GROUP_FIRST + low * GROUP;
            final int first = map.getSize(group);
            if (first <= character)
            {
                glyph = map.getSize(group + GROUP_GLYPH) + character - first;
            }
        }
        return glyph;
    }
}
