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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link AutoTileRulesLoader}: the {@code lionengine.autotile} file, its format and version, the masks in
 * {@code [0, 255]}, the tiles inside the tileset, the unknown fields and the errors (REQ-MAP-006, REQ-DEF-001,
 * ADR-0032, ADR-0089).
 */
final class AutoTileRulesLoaderTest
{
    /** Key of the rules file. */
    private static final ResourceKey KEY = new ResourceKey("tiles/ground.autotile.json");
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 6;
    /** Header of a valid file. */
    private static final String HEADER = "{\"format\": \"lionengine.autotile\", \"version\": 1, ";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private AutoTileRulesLoader loader;

    /**
     * Creates the test.
     */
    AutoTileRulesLoaderTest()
    {
        super();
    }

    /**
     * Prepares the resources and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        loader = new AutoTileRulesLoader(new Resources(provider));
    }

    /**
     * Loads a rules text.
     *
     * @param json The text.
     * @return The rules.
     */
    private AutoTileRules load(String json)
    {
        provider.put(KEY, TiledJson.utf8(json));
        return loader.load(KEY, TILE_COUNT);
    }

    /**
     * Checks that a rules text is refused with a definition exception whose message starts with a text.
     *
     * @param json The text.
     * @param message The start of the message.
     */
    private void assertRefused(String json, String message)
    {
        provider.put(KEY, TiledJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(KEY, TILE_COUNT));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertTrue(exception.getMessage().contains(KEY.path()), exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The rules are read in the order of the file, a comment is allowed, and the stream is closed.
     */
    @Test
    void testRules()
    {
        final AutoTileRules rules = load(HEADER
                                         + "\"comment\": \"ground\", \"rules\": ["
                                         + "{\"neighbors\": 0, \"care\": 1, \"tile\": 1},"
                                         + "{\"neighbors\": 255, \"care\": 255, \"tile\": 5},"
                                         + "{\"neighbors\": 0, \"care\": 0, \"tile\": 0, \"comment\": \"default\"}]}");

        assertEquals(3, rules.size());
        assertEquals(0, rules.getNeighbors(0));
        assertEquals(1, rules.getCare(0));
        assertEquals(1, rules.getTile(0));
        assertEquals(255, rules.getNeighbors(1));
        assertEquals(255, rules.getCare(1));
        assertEquals(5, rules.getTile(1));
        assertEquals(0, rules.getTile(2));
        assertEquals(1, rules.match(AutoTileRules.SOUTH));
        assertEquals(5, rules.match(AutoTileRules.ALL));
        assertEquals(0, rules.match(AutoTileRules.NORTH));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * An empty array is a list without rules.
     */
    @Test
    void testEmpty()
    {
        assertEquals(0, load(HEADER + "\"rules\": []}").size());
    }

    /**
     * Another kind, an unsupported version and a missing header are refused.
     *
     * @param header The header fields.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"version\": 1|Missing",
        "\"format\": \"lionengine.autotile\"|Missing"
    })
    void testHeader(String header, String message)
    {
        assertRefused("{" + header + ", \"rules\": []}", message);
    }

    /**
     * Another kind, an unsupported version, a mask outside {@code [0, 255]} and a negative tile are refused by their
     * parameters, located at the member, with its path and parameter.
     *
     * @param json The text.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     * @param parameter The parameter of the error.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"format\": \"lionengine.sheet\", \"version\": 1, \"rules\": []}|Unknown value lionengine.sheet|$.format"
        + "|format",
        "{\"format\": \"lionengine.autotile\", \"version\": 3, \"rules\": []}|Above the maximum 2: 3|$.version"
        + "|version",
        "{\"format\": \"lionengine.autotile\", \"version\": 0, \"rules\": []}|Below the minimum 1: 0|$.version"
        + "|version",
        "RULE{\"neighbors\": 256, \"care\": 0, \"tile\": 0}|Above the maximum 255: 256|$.rules[1].neighbors"
        + "|neighbors",
        "RULE{\"neighbors\": -1, \"care\": 0, \"tile\": 0}|Below the minimum 0: -1|$.rules[1].neighbors|neighbors",
        "RULE{\"neighbors\": 0, \"care\": 256, \"tile\": 0}|Above the maximum 255: 256|$.rules[1].care|care",
        "RULE{\"neighbors\": 0, \"care\": -1, \"tile\": 0}|Below the minimum 0: -1|$.rules[1].care|care",
        "RULE{\"neighbors\": 0, \"care\": 0, \"tile\": -1}|Below the minimum 0: -1|$.rules[1].tile|tile"
    })
    void testEnforcedByParameters(String json, String message, String path, String parameter)
    {
        final String text;
        if (json.startsWith("RULE"))
        {
            text = HEADER + "\"rules\": [{\"neighbors\": 0, \"care\": 0, \"tile\": 0}, " + json.substring(4) + "]}";
        }
        else
        {
            text = json;
        }
        provider.put(KEY, TiledJson.utf8(text));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(KEY, TILE_COUNT));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath(), exception.getMessage());
        assertEquals(parameter, exception.getParameter(), exception.getMessage());
        assertEquals(1, exception.getLine());
        assertTrue(exception.getColumn() > 1, exception.getMessage());
        assertTrue(exception.getMessage().contains(KEY.path()), exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Tiles outside the tileset and values of the wrong type are refused.
     *
     * @param rule The rule.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"neighbors\": 0, \"care\": 0, \"tile\": 6}|Tile outside the tileset: 6 (tiles: 6)",
        "{\"neighbors\": 1.5, \"care\": 0, \"tile\": 0}|Expected",
        "{\"care\": 0, \"tile\": 0}|Missing",
        "{\"neighbors\": 0, \"tile\": 0}|Missing",
        "{\"neighbors\": 0, \"care\": 0}|Missing",
        "{\"neighbors\": 0, \"care\": 0, \"tile\": 0, \"mask\": 1}|Unknown",
        "3|Expected"
    })
    void testInvalidRule(String rule, String message)
    {
        assertRefused(HEADER + "\"rules\": [{\"neighbors\": 0, \"care\": 0, \"tile\": 0}, " + rule + "]}", message);
    }

    /**
     * Missing rules, rules that are not an array, an unknown root field and invalid JSON are refused.
     *
     * @param body The fields after the header.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"other\": 1}|Missing",
        "\"rules\": {}}|Expected",
        "\"rules\": [], \"other\": 1}|Unknown",
        "\"rules\": [}|"
    })
    void testInvalidFile(String body, String message)
    {
        assertRefused(HEADER + body, message == null ? "" : message);
    }

    /**
     * A missing file is the resource exception {@code MISSING} of its key.
     */
    @Test
    void testMissing()
    {
        final ResourceException exception = assertThrows(ResourceException.class, () -> loader.load(KEY, TILE_COUNT));

        assertEquals(KEY, exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
    }

    /**
     * A file over the document limit of the reader is refused.
     */
    @Test
    void testTooLarge()
    {
        final AutoTileRulesLoader small = new AutoTileRulesLoader(new Resources(provider), new JsonReader(16, 64, 64));
        provider.put(KEY, TiledJson.utf8(HEADER + "\"rules\": []}"));

        assertThrows(DefinitionException.class, () -> small.load(KEY, TILE_COUNT));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Null arguments and a tile count below one are refused.
     */
    @Test
    void testArguments()
    {
        final Resources resources = new Resources(provider);
        final JsonReader reader = new JsonReader();

        assertThrows(IllegalArgumentException.class, () -> new AutoTileRulesLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new AutoTileRulesLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> new AutoTileRulesLoader(null, reader));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, TILE_COUNT));
        assertThrows(IllegalArgumentException.class, () -> loader.load(KEY, 0));
        assertEquals(0, provider.getOpened());
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = AutoTileRulesLoader.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
