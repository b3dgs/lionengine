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
package com.b3dgs.lionengine.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.PluralCategory;
import com.b3dgs.lionengine.PluralRule;
import com.b3dgs.lionengine.StringTable;

/**
 * Test {@link StringTableLoader}: a strings file read by its key through the resources (REQ-L10N-001, REQ-DEF-001,
 * ADR-0163, ADR-0200).
 */
final class StringTableLoaderTest
{
    /** Key of the valid file. */
    private static final ResourceKey KEY = new ResourceKey("strings/fr.json");
    /** Key of a file of a language without built-in rule. */
    private static final ResourceKey OTHER = new ResourceKey("strings/xx.json");
    /** Key of a refused file. */
    private static final ResourceKey REFUSED = new ResourceKey("strings/refused.json");
    /** Valid file. */
    private static final String FILE = """
        {
          "format": "lionengine.strings",
          "version": 1,
          "language": "fr",
          "strings": {
            "lives": {"one": "{n} vie", "other": "{n} vies"}
          }
        }""";

    /** Provider of the files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** Resources of the files. */
    private final Resources resources = new Resources(provider);

    /**
     * Creates the test with its files.
     */
    StringTableLoaderTest()
    {
        super();

        provider.put(KEY, FILE.getBytes(StandardCharsets.UTF_8));
        provider.put(OTHER, FILE.replace("\"fr\"", "\"xx\"").getBytes(StandardCharsets.UTF_8));
        provider.put(REFUSED, FILE.replace("\"other\"", "\"othr\"").getBytes(StandardCharsets.UTF_8));
    }

    /**
     * A valid file gives its table and its stream is closed.
     */
    @Test
    void testLoad()
    {
        final StringTable table = new StringTableLoader(resources).load(KEY);

        assertEquals("fr", table.getLanguage());
        assertEquals("0 vie", table.appendPlural(new StringBuilder(), "lives", 0).toString());
        assertEquals("2 vies", table.appendPlural(new StringBuilder(), "lives", 2).toString());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file of a language without built-in rule is loaded with the rule given by the game.
     */
    @Test
    void testLoadWithRule()
    {
        final PluralRule rule = count -> PluralCategory.OTHER;
        final StringTable table = new StringTableLoader(resources).load(OTHER, rule);

        assertSame(rule, table.getPluralRule());
        assertEquals("1 vies", table.appendPlural(new StringBuilder(), "lives", 1).toString());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A refused file is a definition error naming the key of the file, with its position.
     */
    @Test
    void testRefused()
    {
        final StringTableLoader loader = new StringTableLoader(resources);

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(REFUSED));

        assertEquals("Missing value (strings/refused.json:6:14, $.strings.lives, other)", exception.getMessage());
        assertThrows(DefinitionException.class, () -> loader.load(OTHER));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file larger than the document limit of the reader is a definition error naming the key of the file.
     */
    @Test
    void testLimit()
    {
        final StringTableLoader loader = new StringTableLoader(resources, new JsonReader(64, 8, 64));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(KEY));

        assertTrue(exception.getMessage().contains(KEY.path()), exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A missing file is a resource error; {@code null} arguments are refused.
     */
    @Test
    void testErrors()
    {
        final StringTableLoader loader = new StringTableLoader(resources);
        final ResourceKey missing = new ResourceKey("strings/missing.json");
        final PluralRule rule = count -> PluralCategory.OTHER;

        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> loader.load(missing)).getReason());
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, rule));
        assertThrows(IllegalArgumentException.class, () -> loader.load(KEY, null));
        assertThrows(IllegalArgumentException.class, () -> new StringTableLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new StringTableLoader(resources, null));
    }
}
