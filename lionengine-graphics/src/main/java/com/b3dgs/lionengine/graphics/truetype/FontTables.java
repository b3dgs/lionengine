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

import java.util.HashMap;
import java.util.Map;

/**
 * The tables of a font file, by tag. Refuses what is not a font of TrueType outlines.
 */
final class FontTables
{
    /** First bytes of a TrueType font. */
    private static final int VERSION_TRUETYPE = 0x0001_0000;
    /** First bytes of a TrueType font of the first Macintosh fonts, {@code true}. */
    private static final int VERSION_TRUE = 0x7472_7565;
    /** First bytes of a font of PostScript outlines, {@code OTTO}. */
    private static final int VERSION_OTTO = 0x4F54_544F;
    /** First bytes of a collection of fonts, {@code ttcf}. */
    private static final int VERSION_COLLECTION = 0x7474_6366;
    /** Offset of the number of tables. */
    private static final int COUNT = 4;
    /** Offset of the first record. */
    private static final int RECORDS = 12;
    /** Bytes of a record. */
    private static final int RECORD = 16;
    /** Offset of the position of the table in a record. */
    private static final int RECORD_OFFSET = 8;
    /** Offset of the size of the table in a record. */
    private static final int RECORD_SIZE = 12;
    /** Characters of a tag. */
    private static final int TAG = 4;

    /**
     * Reads a tag.
     *
     * @param data The data.
     * @param offset The offset of the tag.
     * @return The tag.
     */
    static String readTag(FontData data, int offset)
    {
        final char[] tag = new char[TAG];
        for (int i = 0; i < TAG; i++)
        {
            tag[i] = (char) data.getByte(offset + i);
        }
        return new String(tag);
    }

    /**
     * Checks the kind of the file.
     *
     * @param file The file.
     */
    private static void checkVersion(FontData file)
    {
        final int version = file.getInt(0);
        if (version == VERSION_OTTO)
        {
            throw file.error("Font of PostScript outlines (.otf): only TrueType outlines (.ttf) are read");
        }
        if (version == VERSION_COLLECTION)
        {
            throw file.error("Collection of fonts (.ttc): only a file of one font (.ttf) is read");
        }
        if (version != VERSION_TRUETYPE && version != VERSION_TRUE)
        {
            throw file.error("Not a TrueType font");
        }
    }

    /** The file. */
    private final FontData file;
    /** The tables, by tag. */
    private final Map<String, FontData> tables = new HashMap<>();

    /**
     * Reads the list of the tables.
     *
     * @param file The file.
     */
    FontTables(FontData file)
    {
        super();

        this.file = file;
        checkVersion(file);
        final int count = file.getUnsigned(COUNT);
        for (int i = 0; i < count; i++)
        {
            final int entry = RECORDS + i * RECORD;
            final String tag = readTag(file, entry);
            final int offset = file.getSize(entry + RECORD_OFFSET);
            tables.put(tag, file.getTable(tag, offset, file.getSize(entry + RECORD_SIZE)));
        }
    }

    /**
     * Returns a table the font may not have.
     *
     * @param tag The tag.
     * @return The table, {@code null} if the font has none.
     */
    FontData find(String tag)
    {
        return tables.get(tag);
    }

    /**
     * Returns a table the font must have.
     *
     * @param tag The tag.
     * @return The table.
     */
    FontData get(String tag)
    {
        final FontData table = tables.get(tag);
        if (table == null)
        {
            throw file.error("Missing table: " + tag);
        }
        return table;
    }
}
