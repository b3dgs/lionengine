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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link StringTable#read(JsonValue)}: the strings file and each of its refusals, located in the file
 * (REQ-L10N-001, REQ-DEF-001, ADR-0032, ADR-0200).
 */
final class StringTableReadTest
{
    /** Source name of the files. */
    private static final String SOURCE = "strings/fr.json";
    /** Valid file. */
    private static final String FILE = """
        {
          "format": "lionengine.strings",
          "version": 1,
          "comment": "French texts.",
          "language": "fr",
          "strings": {
            "comment": "Menu, then head-up display.",
            "menu.start": "Commencer",
            "hud.coins": {"comment": "n coins", "one": "{n} piece", "many": "{n} de pieces", "other": "{n} pieces"}
          }
        }""";

    /**
     * Parses a file.
     *
     * @param text The file.
     * @return The root value.
     */
    private static JsonValue parse(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /**
     * Reads a file expected to be refused.
     *
     * @param text The file.
     * @return The message of the error.
     */
    private static String refused(String text)
    {
        final JsonValue root = parse(text);
        return assertThrows(DefinitionException.class, () -> StringTable.read(root)).getMessage();
    }

    /**
     * Creates the test.
     */
    StringTableReadTest()
    {
        super();
    }

    /**
     * A valid file gives its texts and plural forms in file order, comments skipped.
     */
    @Test
    void testRead()
    {
        final StringTable table = StringTable.read(parse(FILE));

        assertEquals("fr", table.getLanguage());
        assertSame(PluralRule.forLanguage("fr"), table.getPluralRule());
        assertEquals(List.of("menu.start", "hud.coins"), table.getKeys());
        assertEquals("Commencer", table.get("menu.start"));
        assertEquals("0 piece", table.appendPlural(new StringBuilder(), "hud.coins", 0).toString());
        assertEquals("2 pieces", table.appendPlural(new StringBuilder(), "hud.coins", 2).toString());
        assertEquals("1000000 de pieces", table.appendPlural(new StringBuilder(), "hud.coins", 1_000_000).toString());
    }

    /**
     * A file of a language without built-in rule is read with the rule given by the game.
     */
    @Test
    void testReadWithRule()
    {
        final PluralRule rule = count -> PluralCategory.OTHER;
        final StringTable table = StringTable.read(parse(FILE.replace("\"fr\"", "\"xx\"")), rule);

        assertEquals("xx", table.getLanguage());
        assertSame(rule, table.getPluralRule());
        assertEquals("1 pieces", table.appendPlural(new StringBuilder(), "hud.coins", 1).toString());
        final JsonValue root = parse(FILE);
        assertThrows(IllegalArgumentException.class, () -> StringTable.read(root, null));
        assertThrows(IllegalArgumentException.class, () -> StringTable.read(null));
    }

    /**
     * The header, the language and the members outside the entries are checked.
     */
    @Test
    void testHeaderRefused()
    {
        assertEquals("Unknown format lionengine.sheet, expected lionengine.strings (strings/fr.json:2:13, $.format, "
                     + "format)",
                     refused(FILE.replace("lionengine.strings", "lionengine.sheet")));
        assertEquals("No built-in plural rule for the language: xx (strings/fr.json:5:15, $.language, language)",
                     refused(FILE.replace("\"fr\"", "\"xx\"")));
        assertEquals("Invalid language tag: f r (strings/fr.json:5:15, $.language, language)",
                     refused(FILE.replace("\"fr\"", "\"f r\"")));
        assertEquals("Unknown field (strings/fr.json:3:27, $.versio, versio)",
                     refused(FILE.replace("\"version\": 1,", "\"version\": 1, \"versio\": 1,")));
    }

    /**
     * Each invalid entry is refused at its value.
     */
    @Test
    void testEntryRefused()
    {
        assertEquals("Key must not be empty (strings/fr.json:8:9, $.strings[''], )",
                     refused(FILE.replace("\"menu.start\"", "\"\"")));
        assertEquals("Expected a string or an object of plural forms (strings/fr.json:8:19, $.strings['menu.start'], "
                     + "menu.start)",
                     refused(FILE.replace("\"Commencer\"", "3")));
        assertEquals("Invalid placeholder at index 0 (expected {0} to {9} or {{) (strings/fr.json:8:19, "
                     + "$.strings['menu.start'], menu.start)",
                     refused(FILE.replace("Commencer", "{n}")));
        assertEquals("Missing value (strings/fr.json:9:18, $.strings['hud.coins'], other)",
                     refused(FILE.replace(", \"other\": \"{n} pieces\"", "")));
        assertEquals("Unknown field (strings/fr.json:9:68, $.strings['hud.coins'].mny, mny)",
                     refused(FILE.replace("\"many\"", "\"mny\"")));
        assertEquals("Unmatched } at index 3 (write }} for a brace) (strings/fr.json:9:48, $.strings['hud.coins'].one, "
                     + "one)",
                     refused(FILE.replace("{n} piece\"", "{n}} piece\"")));
    }
}
