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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link GameStrings} and {@link Language}: the fallback chain, the change of language, the texts of the
 * choices, and the language kept in the settings (ADR-0204).
 */
final class GameStringsTest
{
    /** Format of the settings document of the test. */
    private static final String FORMAT = "showcase.test.settings";
    /** Key of the settings document of the test. */
    private static final ResourceKey SETTINGS = new ResourceKey("test/settings.json");
    /** Key of a text of the game. */
    private static final String GAME = "game";
    /** Key of a text of the game, in English only. */
    private static final String ENGLISH_ONLY = "english";
    /** Key of a text shared by the games. */
    private static final String SHARED = "shared";
    /** Key of a plural text of the game. */
    private static final String LIVES = "lives";
    /** English. */
    private static final String EN = "en";
    /** French. */
    private static final String FR = "fr";

    /**
     * Returns a strings file.
     *
     * @param language The language tag.
     * @param strings The members of {@code strings}, as JSON.
     * @return The file.
     */
    private static String file(String language, String strings)
    {
        return "{\"format\": \"lionengine.strings\", \"version\": 1, \"language\": \"" + language + "\", \"strings\": {"
               + strings + "}}";
    }

    /**
     * Creates the files of a game whose English is complete, whose French is partial, and whose other languages are
     * empty.
     *
     * @return The files, by path.
     */
    private static Map<String, String> files()
    {
        final Map<String, String> files = new HashMap<>();
        for (final Language language : Language.EVERY_GAME)
        {
            final String tag = language.getTag();
            files.put(GameStrings.gameKey(language).path(), file(tag, ""));
            files.put(GameStrings.commonKey(language).path(), file(tag, ""));
        }
        files.put(GameStrings.gameKey(Language.ENGLISH).path(),
                  file(EN,
                       "\"game\": \"PLAY\", \"english\": \"ONLY\", \"shared\": \"MINE\", \"language.german\": \"GER\","
                            + " \"lives\": {\"one\": \"{n} LIFE\", \"other\": \"{n} LIVES\"}, \"hello\": \"HI {0}\""));
        files.put(GameStrings.commonKey(Language.ENGLISH).path(), file(EN, "\"shared\": \"COMMON\", \"common\": \"ALL\""));
        files.put(GameStrings.gameKey(Language.FRENCH).path(),
                  file(FR, "\"game\": \"JOUER\", \"lives\": {\"one\": \"{n} VIE\", \"other\": \"{n} VIES\"}"));
        files.put(GameStrings.commonKey(Language.FRENCH).path(), file(FR, "\"common\": \"TOUS\""));
        return files;
    }

    /**
     * Creates the texts of the game of {@link #files()}.
     *
     * @return The texts, in English.
     */
    private static GameStrings create()
    {
        final GameStrings strings = new GameStrings(new Resources(new MapProvider(files())));
        strings.setLanguage(Language.ENGLISH);
        return strings;
    }

    /**
     * A tag gives its language, by its language part and in any case; another tag gives English.
     */
    @Test
    void testFromTag()
    {
        assertEquals(Language.FRENCH, Language.fromTag(FR));
        assertEquals(Language.PORTUGUESE, Language.fromTag("pt-BR"));
        assertEquals(Language.GERMAN, Language.fromTag("de_AT"));
        assertEquals(Language.ITALIAN, Language.fromTag("IT"));
        assertEquals(Language.SPANISH, Language.fromTag("es"));
        assertEquals(Language.ENGLISH, Language.fromTag("ja"));
        assertEquals(Language.ENGLISH, Language.fromTag("french"));
        assertEquals(Language.ENGLISH, Language.fromTag(""));
        assertEquals(Language.ENGLISH, Language.fromTag(null));
        assertEquals(Language.fromTag(Locale.getDefault().getLanguage()), Language.fromSystem());
    }

    /**
     * Each language has its tag and its own name, in capitals.
     */
    @Test
    void testLabels()
    {
        assertEquals("pt", Language.PORTUGUESE.getTag());
        assertEquals("FRANÇAIS", Language.FRENCH.getLabel());
        assertEquals("ESPAÑOL", Language.SPANISH.getLabel());
        assertEquals("PORTUGUÊS", Language.PORTUGUESE.getLabel());
        for (final Language language : Language.EVERY_GAME)
        {
            for (final char character : language.getLabel().toCharArray())
            {
                assertTrue(GameText.CHARACTERS.indexOf(character) >= 0, language.getLabel());
            }
        }
    }

    /**
     * A game offers the languages it gives, and English in place of another one of the system or of the settings.
     */
    @Test
    void testOffered()
    {
        final Locale before = Locale.getDefault();
        try
        {
            Locale.setDefault(Locale.of(Language.HINDI.getTag()));
            assertEquals(Language.HINDI, Language.fromSystem());
            final GameStrings strings = new GameStrings(new Resources(new MapProvider(files())));
            assertEquals(Language.ENGLISH, strings.getLanguage());
            assertEquals(Language.EVERY_GAME, strings.getLanguages());
            assertFalse(Language.ITALIAN.isShaped());
            assertTrue(Language.HINDI.isShaped());
        }
        finally
        {
            Locale.setDefault(before);
        }
    }

    /**
     * A text is read from the game file of the language, then from the common file of the language, then from the
     * English files, the game before the common one.
     */
    @Test
    void testFallback()
    {
        final GameStrings strings = create();
        assertEquals("PLAY", strings.get(GAME));
        assertEquals("MINE", strings.get(SHARED));
        assertEquals("ALL", strings.get("common"));

        strings.setLanguage(Language.FRENCH);
        assertEquals(Language.FRENCH, strings.getLanguage());
        assertEquals("JOUER", strings.get(GAME));
        assertEquals("TOUS", strings.get("common"));
        assertEquals("ONLY", strings.get(ENGLISH_ONLY));
        assertEquals("MINE", strings.get(SHARED));
        assertEquals(FR, strings.getTable().getLanguage());

        strings.setLanguage(Language.ITALIAN);
        assertEquals("PLAY", strings.get(GAME));
        assertEquals("ALL", strings.get("common"));
        assertThrows(IllegalArgumentException.class, () -> strings.get("absent"));
    }

    /**
     * The texts with arguments and the plural texts follow the language and its plural rule.
     */
    @Test
    void testAppend()
    {
        final GameStrings strings = create();
        assertEquals("HI BOB", strings.append(new StringBuilder(), "hello", "BOB").toString());
        assertEquals("1 LIFE", strings.appendPlural(new StringBuilder(), LIVES, 1).toString());
        assertEquals("0 LIVES", strings.appendPlural(new StringBuilder(), LIVES, 0).toString());

        strings.setLanguage(Language.FRENCH);
        assertEquals("0 VIE", strings.appendPlural(new StringBuilder(), LIVES, 0).toString());
        assertEquals("2 VIES", strings.appendPlural(new StringBuilder(), LIVES, 2).toString());
    }

    /**
     * The text of a choice is read from the name of its type and its name, in small letters.
     */
    @Test
    void testChoice()
    {
        final GameStrings strings = create();
        assertEquals("GER", strings.getChoice(Language.GERMAN));
        assertEquals("GER", strings.getChoice(Language.GERMAN));
        assertThrows(IllegalArgumentException.class, () -> strings.getChoice(Language.ENGLISH));
    }

    /**
     * A cycle goes through the languages in order, wrapping around, and counts each change.
     */
    @Test
    void testCycle()
    {
        final GameStrings strings = create();
        final int revision = strings.getRevision();
        strings.cycle(-1);
        assertEquals(Language.ITALIAN, strings.getLanguage());
        strings.cycle(1);
        assertEquals(Language.ENGLISH, strings.getLanguage());
        strings.cycle(1);
        assertEquals(Language.FRENCH, strings.getLanguage());
        assertEquals(revision + 3, strings.getRevision());
    }

    /**
     * The language is written by its name and read back; a missing member keeps the language, a name of no language
     * keeps it with a warning.
     */
    @Test
    void testSettings()
    {
        final GameStrings strings = create();
        strings.setLanguage(Language.GERMAN);
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name("format").value(FORMAT).name("version").value(1);
        strings.write(writer);
        writer.endObject();
        final byte[] data = writer.toBytes();
        assertTrue(new String(data, StandardCharsets.UTF_8).contains("\"language\": \"GERMAN\""));

        final GameStrings read = create();
        read.read(SettingsReader.parse(SETTINGS, data, FORMAT, 1, new Log()));
        assertEquals(Language.GERMAN, read.getLanguage());

        final byte[] empty = "{\"format\": \"showcase.test.settings\", \"version\": 1}".getBytes(StandardCharsets.UTF_8);
        read.read(SettingsReader.parse(SETTINGS, empty, FORMAT, 1, new Log()));
        assertEquals(Language.GERMAN, read.getLanguage());

        final String klingon = "{\"format\": \"showcase.test.settings\", \"version\": 1, \"language\": \"KLINGON\"}";
        final byte[] other = klingon.getBytes(StandardCharsets.UTF_8);
        read.read(SettingsReader.parse(SETTINGS, other, FORMAT, 1, new Log()));
        assertEquals(Language.GERMAN, read.getLanguage());
    }

    /**
     * A missing strings file stops the game at its start.
     */
    @Test
    void testMissingFile()
    {
        final Resources resources = new Resources(new MapProvider(new HashMap<>()));
        assertThrows(ResourceException.class, () -> new GameStrings(resources));
    }

    /**
     * Serves files held in memory, by their path.
     */
    private static final class MapProvider implements ResourceProvider
    {
        /** The files, by path. */
        private final Map<String, String> files;

        /**
         * Creates the provider.
         *
         * @param files The files, by path.
         */
        MapProvider(Map<String, String> files)
        {
            this.files = files;
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return files.containsKey(key.path());
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return new ByteArrayInputStream(files.get(key.path()).getBytes(StandardCharsets.UTF_8));
        }
    }
}
