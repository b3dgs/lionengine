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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the version {@code 2} of the {@code lionengine.autotile} file read by {@link AutoTileRulesLoader}: the
 * terrains, their ranges and joins, the terrain of each rule, the variants, and every refusal (REQ-MAP-018,
 * REQ-DEF-001, ADR-0032, ADR-0318).
 */
final class AutoTileRulesLoaderTerrainTest
{
    /** Key of the rules file. */
    private static final ResourceKey KEY = new ResourceKey("tiles/marsh.autotile.json");
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 12;
    /** Header of a file of version 2. */
    private static final String HEADER = "{\"format\": \"lionengine.autotile\", \"version\": 2, ";
    /** Mud, tiles 0 to 3 and 8, joining water; water, tiles 4 to 7. */
    private static final String TERRAINS = "\"terrains\": ["
                                           + "{\"name\": \"mud\", \"tiles\": [{\"first\": 0, \"last\": 3},"
                                           + " {\"first\": 8}], \"joins\": [\"water\"], \"comment\": \"banks\"},"
                                           + "{\"name\": \"water\", \"tiles\": [{\"first\": 4, \"last\": 7}]}], ";
    /** A valid rule of mud. */
    private static final String MUD_RULE = "{\"terrain\": \"mud\", \"neighbors\": 0, \"care\": 0, \"tile\": 0}";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private AutoTileRulesLoader loader;

    /**
     * Creates the test.
     */
    AutoTileRulesLoaderTerrainTest()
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
     * The terrains, their ranges and joins, the variants and the rules of each terrain are read, in their order.
     */
    @Test
    void testTerrains()
    {
        final AutoTileRules rules = load(HEADER
                                         + TERRAINS
                                         + "\"variants\": [{\"tile\": 0, \"variants\": [1, 2]}], \"rules\": ["
                                         + "{\"terrain\": \"mud\", \"neighbors\": 255, \"care\": 255, \"tile\": 3},"
                                         + MUD_RULE
                                         + ", {\"terrain\": \"water\", \"neighbors\": 0, \"care\": 0, \"tile\": 4}]}");

        assertTrue(rules.hasTerrains());
        assertEquals(3, rules.size());
        for (int tile = 0; tile < 4; tile++)
        {
            assertEquals(0, rules.getTerrain(tile));
            assertEquals(1, rules.getTerrain(tile + 4));
        }
        assertEquals(0, rules.getTerrain(8));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(9));
        assertTrue(rules.joins(0, 1));
        assertFalse(rules.joins(1, 0));
        assertEquals(0, rules.getRuleTerrain(0));
        assertEquals(1, rules.getRuleTerrain(2));
        assertEquals(3, rules.match(0, AutoTileRules.ALL));
        assertEquals(0, rules.match(0, AutoTileRules.NORTH));
        assertEquals(4, rules.match(1, AutoTileRules.ALL));
        assertEquals(0, rules.getBaseTile(1));
        assertEquals(0, rules.getBaseTile(2));
        assertEquals(3, rules.getBaseTile(3));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file of version 2 without terrains holds rules without terrain, with or without variants.
     */
    @Test
    void testWithoutTerrains()
    {
        final AutoTileRules rules = load(HEADER
                                         + "\"variants\": [{\"tile\": 9, \"variants\": [10]}], \"rules\": "
                                         + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 9}]}");
        final AutoTileRules empty = load(HEADER + "\"terrains\": [], \"variants\": [], \"rules\": []}");

        assertFalse(rules.hasTerrains());
        assertEquals(9, rules.match(0));
        assertEquals(9, rules.getBaseTile(10));
        assertFalse(empty.hasTerrains());
        assertEquals(0, empty.size());
    }

    /**
     * The fields of version 2 are unknown fields in a file of version 1.
     *
     * @param field The field.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"terrains\": []", "\"variants\": []"
    })
    void testVersionOne(String field)
    {
        assertRefused("{\"format\": \"lionengine.autotile\", \"version\": 1, " + field + ", \"rules\": []}", "Unknown");
    }

    /**
     * Invalid terrains are refused.
     *
     * @param terrains The terrains.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"tiles\": [{\"first\": 0}]}|Missing",
        "{\"name\": \"\", \"tiles\": [{\"first\": 0}]}|Shorter than the minimum length 1: 0",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0}]}, {\"name\": \"a\", \"tiles\": [{\"first\": 1}]}"
        + "|Terrain name given twice: a",
        "{\"name\": \"a\"}|Missing",
        "{\"name\": \"a\", \"tiles\": {}}|Expected",
        "{\"name\": \"a\", \"tiles\": [{\"last\": 1}]}|Missing",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 12}]}|Tile outside the tileset: 12 (tiles: 12)",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 3, \"last\": 12}]}|Last tile outside [3, 12): 12",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0, \"other\": 1}]}|Unknown",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0, \"last\": 3}]}, {\"name\": \"b\", \"tiles\": [{\"first\": 3}]}"
        + "|Tile 3 already of terrain 0",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0}], \"joins\": [\"b\"]}|Unknown terrain: b",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0}], \"joins\": \"a\"}|Expected",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 0}], \"other\": 1}|Unknown",
        "3|Expected"
    })
    void testInvalidTerrains(String terrains, String message)
    {
        assertRefused(HEADER + "\"terrains\": [" + terrains + "], \"rules\": []}", message);
    }

    /**
     * More terrains than {@link AutoTileRules#MAX_TERRAINS} are refused.
     */
    @Test
    void testTooManyTerrains()
    {
        final StringBuilder terrains = new StringBuilder("\"terrains\": [");
        for (int i = 0; i <= AutoTileRules.MAX_TERRAINS; i++)
        {
            terrains.append(i > 0 ? ", " : "")
                    .append("{\"name\": \"t")
                    .append(i)
                    .append("\", \"tiles\": [{\"first\": 0}]}");
        }

        assertLocated(HEADER + terrains + "], \"rules\": []}", "More elements than 32: 33", "$.terrains", "terrains");
    }

    /**
     * An empty terrain name is refused by the minimum length of its parameter, at the name (ADR-0340).
     */
    @Test
    void testEmptyTerrainName()
    {
        assertLocated(HEADER + "\"terrains\": [{\"name\": \"\", \"tiles\": [{\"first\": 0}]}], \"rules\": []}",
                      "Shorter than the minimum length 1: 0",
                      "$.terrains[0].name",
                      "name");
    }

    /**
     * A terrain without ranges, a negative tile, a last tile before the first and a mask outside {@code [0, 255]} are
     * refused by their parameters, located at the member, with its path and parameter.
     *
     * @param terrains The terrains, or the rule after {@code RULE}.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     * @param parameter The parameter of the error.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"name\": \"a\", \"tiles\": []}|Fewer elements than 1: 0|$.terrains[0].tiles|tiles",
        "{\"name\": \"a\", \"tiles\": [{\"first\": -1}]}|Below the minimum 0: -1|$.terrains[0].tiles[0].first|first",
        "{\"name\": \"a\", \"tiles\": [{\"first\": 3, \"last\": 2}]}|Below the value of first 3: 2"
        + "|$.terrains[0].tiles[0].last|last"
    })
    void testEnforcedByParameters(String terrains, String message, String path, String parameter)
    {
        assertLocated(HEADER + "\"terrains\": [" + terrains + "], \"rules\": []}", message, path, parameter);
    }

    /**
     * A mask outside {@code [0, 255]} in a rule of a file with terrains is refused by its parameter.
     */
    @Test
    void testMaskOutside()
    {
        assertLocated(HEADER + TERRAINS + "\"rules\": [" + MUD_RULE + ", {\"terrain\": \"mud\", \"neighbors\": 256, "
                      + "\"care\": 0, \"tile\": 0}]}",
                      "Above the maximum 255: 256",
                      "$.rules[1].neighbors",
                      "neighbors");
    }

    /**
     * Checks that a rules text is refused with a message starting with a text, located at a path and a parameter.
     *
     * @param json The text.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     * @param parameter The parameter of the error.
     */
    private void assertLocated(String json, String message, String path, String parameter)
    {
        provider.put(KEY, TiledJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(KEY, TILE_COUNT));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath(), exception.getMessage());
        assertEquals(parameter, exception.getParameter(), exception.getMessage());
        assertEquals(1, exception.getLine());
        assertTrue(exception.getColumn() > 1, exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * With terrains, a rule without terrain, of an unknown terrain or giving a tile of another terrain is refused.
     *
     * @param rule The rule.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"neighbors\": 0, \"care\": 0, \"tile\": 0}|Missing",
        "{\"terrain\": \"sand\", \"neighbors\": 0, \"care\": 0, \"tile\": 0}|Unknown terrain: sand",
        "{\"terrain\": 1, \"neighbors\": 0, \"care\": 0, \"tile\": 0}|Expected",
        "{\"terrain\": \"mud\", \"neighbors\": 0, \"care\": 0, \"tile\": 4}|Tile 4 of the rule not of its terrain 0",
        "{\"terrain\": \"mud\", \"neighbors\": 0, \"care\": 0, \"tile\": 9}|Tile 9 of the rule not of its terrain 0",
        "{\"terrain\": \"mud\", \"neighbors\": 0, \"care\": 0, \"tile\": 12}|Tile outside the tileset: 12"
    })
    void testInvalidRule(String rule, String message)
    {
        assertRefused(HEADER + TERRAINS + "\"rules\": [" + MUD_RULE + ", " + rule + "]}", message);
    }

    /**
     * Invalid variants are refused.
     *
     * @param variants The variants.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "{\"tile\": 0, \"variants\": [12]}|Tile outside the tileset: 12 (tiles: 12)",
        "{\"tile\": 0, \"variants\": [-1]}|Tile outside the tileset: -1",
        "{\"tile\": 12, \"variants\": [1]}|Tile outside the tileset: 12",
        "{\"tile\": 0, \"variants\": [0]}|Tile 0 given as its own variant",
        "{\"tile\": 0, \"variants\": [4]}|Variant 4 not of the terrain of tile 0",
        "{\"tile\": 0, \"variants\": [1]}, {\"tile\": 2, \"variants\": [1]}|Variant 1 already a variant",
        "{\"tile\": 0, \"variants\": [1.5]}|Expected",
        "{\"tile\": 0}|Missing",
        "{\"variants\": [1]}|Missing",
        "{\"tile\": 0, \"variants\": [1], \"other\": 1}|Unknown"
    })
    void testInvalidVariants(String variants, String message)
    {
        assertRefused(HEADER + TERRAINS + "\"variants\": [" + variants + "], \"rules\": []}", message);
    }
}
