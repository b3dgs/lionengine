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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;

/**
 * Tests of the strings files of the showcase (ADR-0204): in each folder, every language has exactly the keys of
 * English, of the same kind and with the same placeholders, and every text is written with the characters of the
 * fonts.
 */
final class ShowcaseStringsTest
{
    /** Start of the folders of the showcase in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/showcase/";
    /** The counts tried on a plural entry, enough to reach every form of the languages of the showcase. */
    private static final long[] COUNTS =
    {
        0L, 1L, 2L, 3L, 5L, 11L, 21L, 101L, 1_000_000L
    };
    /** A placeholder. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([0-9n])\\}");

    /**
     * Reads the strings files of a folder, without fallback.
     *
     * @param folder The folder, under the showcase package.
     * @return The tables, by the ordinal of their language.
     */
    private static StringTable[] read(String folder)
    {
        final ClassLoader classes = ShowcaseStringsTest.class.getClassLoader();
        final StringTableLoader loader = new StringTableLoader(new Resources(new ClassPathProvider(classes,
                                                                                                    ROOT + folder)));
        final String prefix = "common".equals(folder) ? GameStrings.COMMON : "";
        final Language[] languages = Language.values();
        final StringTable[] tables = new StringTable[languages.length];
        for (final Language language : languages)
        {
            tables[language.ordinal()] = loader.load(new ResourceKey(GameStrings.FOLDER
                                                                     + prefix
                                                                     + language.getTag()
                                                                     + GameStrings.EXTENSION));
        }
        return tables;
    }

    /**
     * Returns the texts of an entry: the text, or the forms of a plural entry for the counts tried.
     *
     * @param table The table.
     * @param key The key.
     * @return The texts.
     */
    private static List<String> texts(StringTable table, String key)
    {
        final List<String> texts = new ArrayList<>();
        if (table.isPlural(key))
        {
            for (final long count : COUNTS)
            {
                texts.add(table.getPlural(key, count));
            }
        }
        else
        {
            texts.add(table.get(key));
        }
        return texts;
    }

    /**
     * Returns the placeholders of the texts of an entry.
     *
     * @param table The table.
     * @param key The key.
     * @return The placeholders, such as {@code 0} and {@code n}.
     */
    private static Set<String> placeholders(StringTable table, String key)
    {
        final Set<String> found = new TreeSet<>();
        for (final String text : texts(table, key))
        {
            final Matcher matcher = PLACEHOLDER.matcher(text);
            while (matcher.find())
            {
                found.add(matcher.group(1));
            }
        }
        return found;
    }

    /**
     * Every language has the keys of English, no other key, of the same kind and with the same arguments.
     *
     * @param folder The folder of the files.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "common", "rally", "reef", "meadow", "nebula", "hollow", "bog", "coast"
    })
    void testComplete(String folder)
    {
        final StringTable[] tables = read(folder);
        final StringTable english = tables[Language.ENGLISH.ordinal()];
        for (final Language language : Language.values())
        {
            final StringTable table = tables[language.ordinal()];
            final String where = folder + " " + language.getTag();
            assertEquals(language.getTag(), table.getLanguage(), where);
            assertEquals(List.of(), table.findMissing(english), where);
            assertEquals(List.of(), english.findMissing(table), where);
            for (final String key : english.getKeys())
            {
                assertEquals(placeholders(english, key), placeholders(table, key), where + " " + key);
            }
        }
    }

    /**
     * Every text, but its placeholders, is in capitals and written with the characters of the fonts.
     *
     * @param folder The folder of the files.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "common", "rally", "reef", "meadow", "nebula", "hollow", "bog", "coast"
    })
    void testCharacters(String folder)
    {
        for (final StringTable table : read(folder))
        {
            for (final String key : table.getKeys())
            {
                for (final String text : texts(table, key))
                {
                    for (final char character : PLACEHOLDER.matcher(text).replaceAll("").toCharArray())
                    {
                        assertTrue(GameText.CHARACTERS.indexOf(character) >= 0,
                                   folder + " " + table.getLanguage() + " " + key + ": " + text);
                    }
                }
            }
        }
    }
}
