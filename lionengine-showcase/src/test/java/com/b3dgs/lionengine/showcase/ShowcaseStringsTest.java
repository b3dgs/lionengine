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
    /** The folders with the languages written with {@link ScriptFonts}. */
    private static final List<String> SCRIPTS = List.of("common", "nebula");
    /** The counts tried on a plural entry, enough to reach every form of the languages of the showcase. */
    private static final long[] COUNTS =
    {
        0L, 1L, 2L, 3L, 5L, 11L, 21L, 101L, 1_000_000L
    };
    /** The arguments of the placeholders, empty: what a game shows in their place is not checked here. */
    private static final CharSequence[] ARGUMENTS =
    {
        "", "", "", "", "", "", "", "", "", ""
    };

    /**
     * Reads the strings files of a folder, without fallback.
     *
     * @param folder The folder, under the showcase package.
     * @param languages The languages to read.
     * @return The tables, in the order of the languages.
     */
    private static List<StringTable> read(String folder, List<Language> languages)
    {
        final ClassLoader classes = ShowcaseStringsTest.class.getClassLoader();
        final StringTableLoader loader = new StringTableLoader(new Resources(new ClassPathProvider(classes,
                                                                                                    ROOT + folder)));
        final String prefix = "common".equals(folder) ? GameStrings.COMMON : "";
        final List<StringTable> tables = new ArrayList<>();
        for (final Language language : languages)
        {
            tables.add(loader.load(new ResourceKey(GameStrings.FOLDER
                                                   + prefix
                                                   + language.getTag()
                                                   + GameStrings.EXTENSION)));
        }
        return tables;
    }

    /**
     * Returns the texts of an entry as shown, its placeholders replaced: the text, or the forms of a plural entry for
     * the counts tried.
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
                texts.add(table.appendPlural(new StringBuilder(), key, count, ARGUMENTS).toString());
            }
        }
        else
        {
            texts.add(table.append(new StringBuilder(), key, ARGUMENTS).toString());
        }
        return texts;
    }

    /**
     * Every language of a game has the keys of English, no other key, of the same kind and with the same arguments.
     *
     * @param folder The folder of the files.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "common", "rally", "reef", "meadow", "nebula", "hollow", "bog", "coast", "fell", "ridge", "launcher", "demos"
    })
    void testComplete(String folder)
    {
        final List<Language> languages = SCRIPTS.contains(folder) ? List.of(Language.values()) : Language.EVERY_GAME;
        final List<StringTable> tables = read(folder, languages);
        final StringTable english = tables.get(0);
        for (final Language language : languages)
        {
            final StringTable table = tables.get(languages.indexOf(language));
            final String where = folder + " " + language.getTag();
            assertEquals(language.getTag(), table.getLanguage(), where);
            assertEquals(List.of(), table.findProblems(english), where);
            assertEquals(List.of(), english.findProblems(table), where);
        }
    }

    /**
     * Every text is in capitals and written with the characters of the fonts.
     *
     * @param folder The folder of the files.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "common", "rally", "reef", "meadow", "nebula", "hollow", "bog", "coast", "fell", "ridge", "launcher", "demos"
    })
    void testCharacters(String folder)
    {
        for (final StringTable table : read(folder, Language.EVERY_GAME))
        {
            for (final String key : table.getKeys())
            {
                for (final String text : texts(table, key))
                {
                    for (final char character : text.toCharArray())
                    {
                        assertTrue(GameText.CHARACTERS.indexOf(character) >= 0,
                                   folder + " " + table.getLanguage() + " " + key + ": " + text);
                    }
                }
            }
        }
    }
}
