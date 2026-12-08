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

import java.nio.charset.StandardCharsets;

/**
 * Builds LDtk JSON projects, levels, layers, tiles, entities and fields for the tests, with the fields LDtk 1.5 writes
 * (ADR-0264, ADR-0267).
 */
final class LdtkJson
{
    /** Identifier of the level of {@link #project(String)}. */
    static final String LEVEL = "Level_0";
    /** Tileset of uid {@code 1}: 3 by 2 tiles of 16 pixels, image next to the project, tags Solid, One_way, Water. */
    static final String TILESET = """
        {"__cWid": 3, "__cHei": 2, "identifier": "Terrain", "uid": 1, "relPath": "tiles.png", "embedAtlas": null,
         "pxWid": 48, "pxHei": 32, "tileGridSize": 16, "spacing": 0, "padding": 0, "tags": [],
         "tagsSourceEnumUid": 5, "enumTags": [{"enumValueId": "Solid", "tileIds": [0]},
         {"enumValueId": "One_way", "tileIds": [1]}, {"enumValueId": "Water", "tileIds": [2, 9]}],
         "customData": [], "savedSelections": [], "cachedPixelData": null}""";
    /** LDtk's own icons, never used by a layer of the tests. */
    static final String ICONS = """
        {"__cWid": 4, "__cHei": 4, "identifier": "Internal_Icons", "uid": 7, "relPath": null,
         "embedAtlas": "LdtkIcons", "pxWid": 64, "pxHei": 64, "tileGridSize": 16, "spacing": 0, "padding": 0,
         "tags": [], "tagsSourceEnumUid": null, "enumTags": [], "customData": [], "savedSelections": [],
         "cachedPixelData": null}""";
    /** Tiles of the ground: top row 0, 1, empty; bottom row empty, 3, 5. */
    static final String GROUND = tile(0, 0, 0, 0) + ", " + tile(16, 0, 1, 0) + ", " + tile(16, 16, 3, 0) + ", "
                                 + tile(32, 16, 5, 0);

    /** Project with placeholders for its tilesets and its levels. */
    private static final String PROJECT = """
        {
          "__header__": {"fileType": "LDtk Project JSON", "app": "LDtk", "appVersion": "1.5.3"},
          "iid": "4d9f2c10-2a5b-11ef-9f6b-3b7e1c0d1a01",
          "jsonVersion": "1.5.3",
          "appBuildId": 473703,
          "nextUid": 12,
          "identifierStyle": "Capitalize",
          "toc": [],
          "worldLayout": "Free",
          "worldGridWidth": 256,
          "worldGridHeight": 256,
          "defaultLevelWidth": 48,
          "defaultLevelHeight": 32,
          "defaultPivotX": 0,
          "defaultPivotY": 0,
          "defaultGridSize": 16,
          "bgColor": "#40465B",
          "externalLevels": false,
          "exportTiled": false,
          "simplifiedExport": false,
          "flags": [],
          "defs": {"layers": [], "entities": [], "tilesets": [TILESETS], "enums": [], "externalEnums": [],
                   "levelFields": []},
          "levels": [LEVELS],
          "worlds": [],
          "dummyWorldIid": "4d9f2c11-2a5b-11ef-9f6b-3b7e1c0d1a01"
        }
        """;
    /** Level of 3 by 2 cells of 16 pixels, with placeholders for its identifier and its layers. */
    private static final String LEVEL_OBJECT = """
        {"identifier": "NAME", "iid": "4d9f2c12-2a5b-11ef-9f6b-3b7e1c0d1a01", "uid": 0, "worldX": 0, "worldY": 0,
         "worldDepth": 0, "pxWid": 48, "pxHei": 32, "__bgColor": "#40465B", "bgColor": null, "useAutoIdentifier": true,
         "bgRelPath": null, "bgPos": null, "bgPivotX": 0.5, "bgPivotY": 0.5, "__smartColor": "#ADADB5",
         "__bgPos": null, "externalRelPath": null, "fieldInstances": [], "layerInstances": [LAYERS],
         "__neighbours": []}""";
    /** Layer of 3 by 2 cells of 16 pixels, with placeholders. */
    private static final String LAYER = """
        {"__identifier": "NAME", "__type": "TYPE", "__cWid": 3, "__cHei": 2, "__gridSize": 16, "__opacity": 1,
         "__pxTotalOffsetX": 0, "__pxTotalOffsetY": 0, "__tilesetDefUid": UID, "__tilesetRelPath": null,
         "iid": "4d9f2c13-2a5b-11ef-9f6b-3b7e1c0d1a01", "levelId": 0, "layerDefUid": 2, "pxOffsetX": 0,
         "pxOffsetY": 0, "visible": true, "optionalRules": [], "intGridCsv": [], "autoLayerTiles": [AUTO],
         "seed": 4242, "overrideTilesetUid": null, "gridTiles": [GRID], "entityInstances": []}""";

    /** Entity with placeholders, of definition uid {@code 9}. */
    private static final String ENTITY = """
        {"__identifier": "NAME", "__grid": [0, 0], "__pivot": [PIVOT], "__tags": [], "__tile": null,
         "__smartColor": "#BE4A2F", "iid": "IID", "width": WIDTH, "height": HEIGHT, "defUid": 9, "px": [POSITION],
         "fieldInstances": [FIELDS], "__worldX": 0, "__worldY": 0}""";
    /** Field instance with placeholders, of definition uid {@code 10}. */
    private static final String FIELD = """
        {"__identifier": "NAME", "__type": "TYPE", "__value": VALUE, "__tile": null, "defUid": 10,
         "realEditorValues": []}""";

    /**
     * Private constructor.
     */
    private LdtkJson()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns a tile.
     *
     * @param x The horizontal position in the layer, in pixels.
     * @param y The vertical position in the layer, in pixels, Y down.
     * @param tile The tile of the tileset.
     * @param flips The flip bits.
     * @return The tile.
     */
    static String tile(int x, int y, int tile, int flips)
    {
        return "{\"px\": [" + x + ", " + y + "], \"src\": [0, 0], \"f\": " + flips + ", \"t\": " + tile
               + ", \"d\": [0], \"a\": 1}";
    }

    /**
     * Returns a layer of 3 by 2 cells.
     *
     * @param name The identifier.
     * @param type The type: {@code Tiles} has its tiles in {@code gridTiles}, the others in {@code autoLayerTiles}.
     * @param tileset The uid of the tileset, {@code -1} for none.
     * @param tiles The tiles, separated by commas.
     * @return The layer.
     */
    static String layer(String name, String type, int tileset, String tiles)
    {
        final boolean grid = "Tiles".equals(type);
        return LAYER.replace("NAME", name)
                    .replace("TYPE", type)
                    .replace("UID", tileset < 0 ? "null" : String.valueOf(tileset))
                    .replace("GRID", grid ? tiles : "")
                    .replace("AUTO", grid ? "" : tiles);
    }

    /**
     * Returns an entities layer of 3 by 2 cells of 16 pixels.
     *
     * @param name The identifier.
     * @param entities The entities, separated by commas.
     * @return The layer.
     */
    static String entities(String name, String entities)
    {
        return layer(name, "Entities", -1, "").replace("\"entityInstances\": []",
                                                        "\"entityInstances\": [" + entities + "]");
    }

    /**
     * Returns an entity.
     *
     * @param identifier The identifier of its definition.
     * @param iid The instance identifier.
     * @param position The position of its pivot in pixels, Y down, as {@code "x, y"}.
     * @param pivot The pivot, as {@code "x, y"}.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param fields The field instances, separated by commas.
     * @return The entity.
     */
    static String entity(String identifier,
                         String iid,
                         String position,
                         String pivot,
                         int width,
                         int height,
                         String fields)
    {
        return ENTITY.replace("NAME", identifier)
                     .replace("IID", iid)
                     .replace("POSITION", position)
                     .replace("PIVOT", pivot)
                     .replace("WIDTH", String.valueOf(width))
                     .replace("HEIGHT", String.valueOf(height))
                     .replace("FIELDS", fields);
    }

    /**
     * Returns a field instance.
     *
     * @param identifier The identifier of the field.
     * @param type The type, such as {@code Int} or {@code Array<Point>}.
     * @param value The JSON value.
     * @return The field instance.
     */
    static String field(String identifier, String type, String value)
    {
        return FIELD.replace("NAME", identifier).replace("TYPE", type).replace("VALUE", value);
    }

    /**
     * Returns a level of 3 by 2 cells.
     *
     * @param name The identifier.
     * @param layers The layers, from the top one, separated by commas.
     * @return The level.
     */
    static String level(String name, String layers)
    {
        return LEVEL_OBJECT.replace("NAME", name).replace("LAYERS", layers);
    }

    /**
     * Returns a project.
     *
     * @param tilesets The tileset definitions, separated by commas.
     * @param levels The levels, separated by commas.
     * @return The project.
     */
    static String project(String tilesets, String levels)
    {
        return PROJECT.replace("TILESETS", tilesets).replace("LEVELS", levels);
    }

    /**
     * Returns a project of {@link #TILESET} and {@link #ICONS} and one level {@link #LEVEL}.
     *
     * @param layers The layers of the level, from the top one, separated by commas.
     * @return The project.
     */
    static String project(String layers)
    {
        return project(TILESET + ", " + ICONS, level(LEVEL, layers));
    }

    /**
     * Returns a project of one level whose tiles layer has the ground tiles.
     *
     * @return The project.
     */
    static String project()
    {
        return project(layer("Ground", "Tiles", 1, GROUND));
    }

    /**
     * Encodes a text in UTF-8.
     *
     * @param text The text.
     * @return The bytes.
     */
    static byte[] utf8(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
