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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The parameters of an auto-tiling rules file, declared once: names, types, ranges and requirements, read by
 * {@link AutoTileRulesLoader} (REQ-MAP-006, REQ-MAP-018, REQ-EDIT-002, ADR-0318, ADR-0331, ADR-0338, ADR-0339).
 *
 * <p>
 * A tile is a tile number of the tileset, not a length, so no parameter has a unit. The upper bound of a tile is the
 * number of tiles of the tileset the rules are loaded for, which no schema knows: it is checked by the loader, with
 * the last tile of a range. The masks, the tiles from zero, the last tile not before the first, the count of terrains
 * and the one range at least of a terrain, the format and the version are enforced by the parameters. The members of
 * version {@code 2} ({@code terrains}, {@code variants} and the {@code terrain} of a rule) are optional here; they
 * are refused in a file of version {@code 1} by the loader, which reads them for version {@code 2} only.
 * </p>
 *
 * @since 11.0.0
 */
final class AutoTileSchema
{
    /** Name of the tile of a rule and of the variants of a tile. */
    private static final String TILE_NAME = "tile";
    /** Name of the variants of a file and of a tile. */
    private static final String VARIANTS_NAME = "variants";
    /** End of the description of a tile below the tile count. */
    private static final String BELOW_COUNT = " below the tile count of the tileset.";

    /** The parameters of a rule. */
    static final Schema RULE = new Schema();
    /** The expected neighbors of a rule. */
    static final Parameter<Integer> NEIGHBORS = RULE.integer("neighbors")
                                                    .description("Expected neighbors, bit 0 north then clockwise.")
                                                    .min(0)
                                                    .max(AutoTileRules.ALL)
                                                    .required();
    /** The care mask of a rule. */
    static final Parameter<Integer> CARE = RULE.integer("care")
                                               .description("Neighbors that count, bit 0 north then clockwise.")
                                               .min(0)
                                               .max(AutoTileRules.ALL)
                                               .required();
    /** The tile of a rule. */
    static final Parameter<Integer> TILE = RULE.integer(TILE_NAME)
                                               .description("Tile the rule gives," + BELOW_COUNT)
                                               .min(0)
                                               .required();
    /** The terrain of a rule. */
    static final Parameter<String> TERRAIN = RULE.text("terrain")
                                                 .description("Name of the terrain of the rule, required when the file"
                                                              + " declares terrains (version 2).")
                                                 .optional();

    /** The parameters of a range of tiles. */
    static final Schema RANGE = new Schema();
    /** The first tile of a range. */
    static final Parameter<Integer> FIRST = RANGE.integer("first")
                                                 .description("First tile of the range," + BELOW_COUNT)
                                                 .min(0)
                                                 .required();
    /** The last tile of a range. */
    static final Parameter<Integer> LAST = RANGE.integer("last")
                                                .description("Last tile of the range, not before the"
                                                             + " first, the first when absent, inside the tileset.")
                                                .min(0)
                                                .notBelow(FIRST)
                                                .optional();

    /** The parameters of a terrain. */
    static final Schema TERRAIN_SCHEMA = new Schema();
    /** The name of a terrain. */
    static final Parameter<String> NAME = TERRAIN_SCHEMA.text("name")
                                                        .minLength(1)
                                                        .description("Name of the terrain, not empty and unique.")
                                                        .required();
    /** The ranges of tiles of a terrain. */
    static final Parameter<List<Configuration>> TILES = TERRAIN_SCHEMA.object("tiles", RANGE)
                                                                      .list()
                                                                      .minCount(1)
                                                                      .description("Ranges of tiles of the terrain, at"
                                                                                   + " least one, no tile in two"
                                                                                   + " terrains.")
                                                                      .required();
    /** The terrains a terrain joins. */
    static final Parameter<List<String>> JOINS = TERRAIN_SCHEMA.text("joins")
                                                               .list()
                                                               .description("Names of the terrains this terrain counts"
                                                                            + " as its own.")
                                                               .optional();

    /** The parameters of the variants of a tile. */
    static final Schema VARIANT = new Schema();
    /** The tile of the variants. */
    static final Parameter<Integer> VARIANT_TILE = VARIANT.integer(TILE_NAME)
                                                           .description("Tile that has variants," + BELOW_COUNT)
                                                           .min(0)
                                                           .required();
    /** The variants of a tile. */
    static final Parameter<List<Integer>> VARIANTS = VARIANT.integer(VARIANTS_NAME)
                                                             .min(0)
                                                             .list()
                                                             .description("Tiles that can replace the tile,"
                                                                          + BELOW_COUNT)
                                                             .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, AutoTileRulesLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(AutoTileRulesLoader.VERSION)
                                                         .required();
    /** The terrains, version 2. */
    static final Parameter<List<Configuration>> TERRAINS = SCHEMA.object("terrains", TERRAIN_SCHEMA)
                                                                 .list()
                                                                 .maxCount(AutoTileRules.MAX_TERRAINS)
                                                                 .description("Terrains, at most "
                                                                              + AutoTileRules.MAX_TERRAINS
                                                                              + ", version 2 only.")
                                                                 .optional();
    /** The variants, version 2. */
    static final Parameter<List<Configuration>> VARIANT_LIST = SCHEMA.object(VARIANTS_NAME, VARIANT)
                                                                      .list()
                                                                      .description("Variants of tiles, version 2 only.")
                                                                      .optional();
    /** The rules, in order: the first that matches wins. */
    static final Parameter<List<Configuration>> RULES = SCHEMA.object("rules", RULE)
                                                              .list()
                                                              .description("Rules in order, the first that matches"
                                                                           + " wins; empty for none.")
                                                              .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private AutoTileSchema()
    {
        throw new UnsupportedOperationException();
    }
}
