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

import java.util.BitSet;

/**
 * The {@code GSUB} or {@code GPOS} table of a font for one script: the lookups of each feature of the script, in its
 * default language.
 */
final class ShapeTable
{
    /** Offset of the list of the scripts. */
    private static final int SCRIPTS = 4;
    /** Offset of the list of the features. */
    private static final int FEATURES = 6;
    /** Offset of the list of the lookups. */
    private static final int LOOKUPS = 8;
    /** Bytes of a record, a tag then an offset. */
    private static final int RECORD = 6;
    /** Offset of the position in a record. */
    private static final int RECORD_OFFSET = 4;
    /** Offset of the number of features of a language. */
    private static final int LANGUAGE_FEATURES = 4;
    /** Scripts of a font that names none. */
    private static final String[] DEFAULTS =
    {
        "DFLT", "dflt", "latn"
    };

    /** The table. */
    private final FontData table;
    /** The lookups. */
    private final ShapeLookup[] lookupList;
    /** The offset of the language, {@code 0} if the font does not have the script. */
    private final int language;
    /** The script found. */
    private final String script;

    /**
     * Reads a table.
     *
     * @param table The table.
     * @param kinds The kinds of the table.
     * @param tags The tags of the script, the preferred one first.
     */
    ShapeTable(FontData table, ShapeKinds kinds, String... tags)
    {
        super();

        this.table = table;
        final int list = table.getUnsigned(LOOKUPS);
        lookupList = new ShapeLookup[table.getUnsigned(list)];
        for (int i = 0; i < lookupList.length; i++)
        {
            lookupList[i] = new ShapeLookup(table, list + table.getUnsigned(list + 2 + i * 2), kinds);
        }
        final String known = findScript(tags);
        script = known.isEmpty() ? findScript(DEFAULTS) : known;
        language = script.isEmpty() ? 0 : getLanguage(find(table.getUnsigned(SCRIPTS), script));
    }

    /**
     * Returns the first script the font has.
     *
     * @param tags The tags, the preferred one first.
     * @return The tag, empty if the font has none.
     */
    private String findScript(String... tags)
    {
        String found = "";
        for (int i = 0; i < tags.length && found.isEmpty(); i++)
        {
            if (find(table.getUnsigned(SCRIPTS), tags[i]) != 0)
            {
                found = tags[i];
            }
        }
        return found;
    }

    /**
     * Finds an item of a list by its tag.
     *
     * @param list The offset of the list.
     * @param tag The tag.
     * @return The offset of the item, {@code 0} if not in the list.
     */
    private int find(int list, String tag)
    {
        final int count = table.getUnsigned(list);
        int found = 0;
        for (int i = 0; i < count && found == 0; i++)
        {
            final int item = list + 2 + i * RECORD;
            if (tag.equals(FontTables.readTag(table, item)))
            {
                found = list + table.getUnsigned(item + RECORD_OFFSET);
            }
        }
        return found;
    }

    /**
     * Returns the default language of a script, else its first one.
     *
     * @param offset The offset of the script.
     * @return The offset of the language, {@code 0} if the script has none.
     */
    private int getLanguage(int offset)
    {
        final int place = table.getUnsigned(offset);
        return place == 0 ? 0 : offset + place;
    }

    /**
     * Returns the script used.
     *
     * @return Its tag, empty if the font has none.
     */
    String getScript()
    {
        return script;
    }

    /**
     * Returns the table.
     *
     * @return The table.
     */
    FontData getData()
    {
        return table;
    }

    /**
     * Returns the number of lookups.
     *
     * @return The number of lookups.
     */
    int getCount()
    {
        return lookupList.length;
    }

    /**
     * Returns a lookup.
     *
     * @param index The lookup.
     * @return The lookup.
     */
    ShapeLookup getLookup(int index)
    {
        if (index >= lookupList.length)
        {
            throw table.error("Unknown lookup: " + index);
        }
        return lookupList[index];
    }

    /**
     * Returns the lookups of a feature of the script.
     *
     * @param feature The tag of the feature.
     * @return The lookups, empty if the script does not have the feature.
     */
    BitSet getLookups(String feature)
    {
        final BitSet found = new BitSet();
        if (language != 0)
        {
            final int features = table.getUnsigned(FEATURES);
            final int count = table.getUnsigned(language + LANGUAGE_FEATURES);
            for (int i = 0; i < count; i++)
            {
                final int index = table.getUnsigned(language + LANGUAGE_FEATURES + 2 + i * 2);
                final int item = features + 2 + index * RECORD;
                if (feature.equals(FontTables.readTag(table, item)))
                {
                    addLookups(features + table.getUnsigned(item + RECORD_OFFSET), found);
                }
            }
        }
        return found;
    }

    /**
     * Adds the lookups of a feature.
     *
     * @param feature The offset of the feature.
     * @param found The lookups, completed.
     */
    private void addLookups(int feature, BitSet found)
    {
        final int count = table.getUnsigned(feature + 2);
        for (int i = 0; i < count; i++)
        {
            found.set(table.getUnsigned(feature + 2 + 2 + i * 2));
        }
    }
}
