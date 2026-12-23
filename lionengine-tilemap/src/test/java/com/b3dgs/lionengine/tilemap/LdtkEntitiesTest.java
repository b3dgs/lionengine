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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the entities of {@link LdtkMapLoader}: the rectangle of an entity from its pivot and its size, in cells of
 * the grid of its layer from the bottom-left corner, Y up; the order of the entities and of their layers; the text of
 * every field kind, the points, the references, the tiles and the arrays; and each refused entity or field at the JSON
 * path of its error, the group left unchanged (REQ-MAP-015, ADR-0229, ADR-0267).
 */
final class LdtkEntitiesTest
{
    /** Key of the project. */
    private static final ResourceKey PROJECT = new ResourceKey("maps/world.ldtk");
    /** Key of the tileset image next to the project. */
    private static final ResourceKey IMAGE = new ResourceKey("maps/tiles.png");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Identifier of the entities layer. */
    private static final String THINGS = "Things";
    /** Identifier of the entity of the field tests. */
    private static final String CHEST = "Chest";
    /** Path of the first entity. */
    private static final String ENTITY = "$.levels[0].layerInstances[0].entityInstances[0]";
    /** Path of the value of the first field of the first entity. */
    private static final String VALUE = ENTITY + ".fieldInstances[0].__value";
    /** Pivot at the top-left corner. */
    private static final String TOP_LEFT = "0, 0";
    /** Position at the top-left corner of the level. */
    private static final String ORIGIN = "0, 0";
    /** Type of an integer field. */
    private static final String INT = "Int";
    /** Type of a point field. */
    private static final String POINT = "Point";
    /** Type of a tile field. */
    private static final String TILE_TYPE = "Tile";
    /** Name of the field of the refused tests. */
    private static final String NAME = "value";
    /** Start of the message of a value of the wrong JSON kind. */
    private static final String EXPECTED = "Expected";
    /** Message of a missing value. */
    private static final String MISSING = "Missing value";
    /** Placeholder of a tile rectangle. */
    private static final String RECT = "@RECT@";

    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The loader. */
    private LdtkMapLoader loader;

    /**
     * Creates the test.
     */
    LdtkEntitiesTest()
    {
        super();
    }

    /**
     * Returns a project of one level: an entities layer of one entity of 16 by 16 pixels at the top-left corner with
     * fields, over the ground tiles layer.
     *
     * @param fields The field instances of the entity, separated by commas.
     * @return The project.
     */
    private static String withFields(String fields)
    {
        return withEntity(LdtkJson.entity(CHEST, "chest", ORIGIN, TOP_LEFT, TILE, TILE, fields));
    }

    /**
     * Returns a project of one level: an entities layer of one entity over the ground tiles layer.
     *
     * @param entity The entity.
     * @return The project.
     */
    private static String withEntity(String entity)
    {
        return LdtkJson.project(LdtkJson.entities(THINGS, entity) + ", "
                                + LdtkJson.layer("Ground", "Tiles", 1, LdtkJson.GROUND));
    }

    /**
     * Returns a tile rectangle.
     *
     * @param tileset The uid of the tileset.
     * @param x The left edge in the image, in pixels.
     * @param y The top edge in the image, in pixels.
     * @param size The width and height, in pixels.
     * @return The rectangle.
     */
    private static String rect(int tileset, int x, int y, int size)
    {
        return "{\"tilesetUid\": " + tileset + ", \"x\": " + x + ", \"y\": " + y + ", \"w\": " + size + ", \"h\": "
               + size + "}";
    }

    /**
     * Prepares the resources with the tileset image next to the project, a cache owned by the test thread and a
     * group.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(3 * TILE, 2 * TILE, new int[3 * TILE * 2 * TILE]).write());
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new LdtkMapLoader(resources);
    }

    /**
     * Loads the level {@link LdtkJson#LEVEL} of a project text.
     *
     * @param json The project.
     * @return The level.
     */
    private LdtkLevel load(String json)
    {
        provider.put(PROJECT, LdtkJson.utf8(json));
        return loader.load(group, PROJECT, LdtkJson.LEVEL);
    }

    /**
     * Loads the fields of the one entity of a project text.
     *
     * @param fields The field instances, separated by commas.
     * @return The entity.
     */
    private LdtkEntity loadFields(String fields)
    {
        final LdtkLevel level = load(withFields(fields));
        final LdtkEntity entity = level.getObject("chest");
        level.layers().close();
        return entity;
    }

    /**
     * Checks that a project text is refused with a definition exception whose message starts with a text, at a JSON
     * path, and that nothing is left: no sheet in the group, no image in the cache, no stream open.
     *
     * @param json The project.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     */
    private void assertRefused(String json, String message, String path)
    {
        provider.put(PROJECT, LdtkJson.utf8(json));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(group, PROJECT, LdtkJson.LEVEL));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(path, exception.getPath());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Checks that a field is refused at a JSON path.
     *
     * @param field The field instance.
     * @param message The start of the message.
     * @param path The JSON path of the error.
     */
    private void assertFieldRefused(String field, String message, String path)
    {
        assertRefused(withFields(field), message, path);
    }

    /**
     * The rectangle of an entity is placed from its pivot, in cells of the grid of its layer from the bottom-left
     * corner of the level, Y up: a pivot at the middle of the bottom edge, at the top-left corner, at the center, and
     * an entity of no size.
     */
    @Test
    void testPivotsAndSizes()
    {
        final String entities = String.join(", ",
                                            LdtkJson.entity("Start", "start", "24, 32", "0.5, 1", TILE, TILE, ""),
                                            LdtkJson.entity("Zone", "zone", ORIGIN, TOP_LEFT, 48, 8, ""),
                                            LdtkJson.entity("Bat", "bat", "40, 8", "0.5, 0.5", 8, 8, ""),
                                            LdtkJson.entity("Mark", "mark", "16, 16", "1, 0", 0, 0, ""));

        final LdtkLevel level = load(withEntity(entities));

        assertEquals(new LdtkEntity("Start", "start", 1.0, 0.0, 1.0, 1.0, Map.of(), Map.of()),
                     level.getObject("start"));
        assertEquals(new LdtkEntity("Zone", "zone", 0.0, 1.5, 3.0, 0.5, Map.of(), Map.of()), level.getObject("zone"));
        assertEquals(new LdtkEntity("Bat", "bat", 2.25, 1.25, 0.5, 0.5, Map.of(), Map.of()), level.getObject("bat"));
        assertEquals(new LdtkEntity("Mark", "mark", 1.0, 1.0, 0.0, 0.0, Map.of(), Map.of()), level.getObject("mark"));
        assertEquals(1.5, level.getObject("start").getCenterX());
        assertEquals(0.5, level.getObject("start").getCenterY());
        assertEquals(List.of("Ground"), level.layers().getNames());
        level.layers().close();
    }

    /**
     * The cells of an entity are those of the grid of its layer: a layer of 8 pixels and 4 rows over a level of 32
     * pixels.
     */
    @Test
    void testGridOfTheLayer()
    {
        final String layer = LdtkJson.entities(THINGS, LdtkJson.entity("Coin", "coin", "8, 8", TOP_LEFT, 8, 8, ""))
                                     .replace("\"__gridSize\": 16", "\"__gridSize\": 8")
                                     .replace("\"__cWid\": 3, \"__cHei\": 2", "\"__cWid\": 6, \"__cHei\": 4");

        final LdtkLevel level = load(LdtkJson.project(layer));

        assertEquals(new LdtkEntity("Coin", "coin", 1.0, 2.0, 1.0, 1.0, Map.of(), Map.of()), level.objects().get(0));
        assertTrue(level.layers().getMaps().isEmpty());
    }

    /**
     * The entities are those of the bottom layer first, LDtk listing the layers from the top one, each layer in the
     * order of the file; the entities of a definition are found by its identifier, an entity by its instance
     * identifier.
     */
    @Test
    void testOrder()
    {
        final String front = LdtkJson.entities("Front", LdtkJson.entity("Coin", "c", ORIGIN, TOP_LEFT, 0, 0, ""));
        final String back = LdtkJson.entities("Back",
                                              LdtkJson.entity("Coin", "a", ORIGIN, TOP_LEFT, 0, 0, "") + ", "
                                                      + LdtkJson.entity("Door", "b", ORIGIN, TOP_LEFT, 0, 0, ""));

        final LdtkLevel level = load(LdtkJson.project(front + ", " + back));

        final List<LdtkEntity> objects = level.objects();
        assertEquals("a", objects.get(0).iid());
        assertEquals("b", objects.get(1).iid());
        assertEquals("c", objects.get(2).iid());
        assertEquals(2, level.getObjects("Coin").size());
        assertTrue(level.hasObject("b"));
        assertFalse(level.hasObject("d"));
        assertThrows(UnsupportedOperationException.class, objects::clear);
    }

    /**
     * Every kind of field is a text: an integer, a number (an integer one included), a boolean, a string of one or
     * several lines, a color, a file, the values of an enum of the project and of an external one; a field of no value
     * is absent, the first field of an identifier is kept.
     */
    @Test
    void testFields()
    {
        final String fields = String.join(", ",
                                          LdtkJson.field("gold", INT, "-7"),
                                          LdtkJson.field("speed", "Float", "2.5"),
                                          LdtkJson.field("weight", "Float", "3"),
                                          LdtkJson.field("locked", "Bool", "true"),
                                          LdtkJson.field("name", "String", "\"Old chest\""),
                                          LdtkJson.field("text", "Multilines", "\"Open\\nme\""),
                                          LdtkJson.field("tint", "Color", "\"#FF8000\""),
                                          LdtkJson.field("sound", "FilePath", "\"sounds/creak.wav\""),
                                          LdtkJson.field("loot", "LocalEnum.Item", "\"Crystal\""),
                                          LdtkJson.field("key", "ExternEnum.Key", "\"Gold\""),
                                          LdtkJson.field("note", "String", "null"),
                                          LdtkJson.field("kind", "LocalEnum.Item", "null"),
                                          LdtkJson.field("gold", INT, "99"));

        final LdtkEntity chest = loadFields(fields);

        final Map<String, String> expected = Map.of("gold",
                                                    "-7",
                                                    "speed",
                                                    "2.5",
                                                    "weight",
                                                    "3.0",
                                                    "locked",
                                                    "true",
                                                    "name",
                                                    "Old chest",
                                                    "text",
                                                    "Open\nme",
                                                    "tint",
                                                    "#FF8000",
                                                    "sound",
                                                    "sounds/creak.wav",
                                                    "loot",
                                                    "Crystal",
                                                    "key",
                                                    "Gold");
        assertEquals(expected, chest.fields());
        assertTrue(chest.arrays().isEmpty());
        assertEquals("Crystal", chest.getProperty("loot", "None"));
        assertEquals("None", chest.getProperty("note", "None"));
        assertEquals("none", chest.getProperty("kind", "none"));
    }

    /**
     * A field without its value member is absent, as a field of no value.
     */
    @Test
    void testFieldWithoutValue()
    {
        final LdtkEntity chest = loadFields("{\"__identifier\": \"gold\", \"__type\": \"Int\"}");

        assertTrue(chest.fields().isEmpty());
    }

    /**
     * A point is the center of its cell in cells of the grid of the layer from the bottom-left corner, Y up; a
     * reference is the instance identifier of its entity, found in the level; a tile is the index of its cell in its
     * tileset, the embedded atlas of LDtk's icons included, only the grid being read.
     */
    @Test
    void testPointsReferencesAndTiles()
    {
        final String reference = "{\"entityIid\": \"lever\", \"layerIid\": \"l\", \"levelIid\": \"v\", "
                                 + "\"worldIid\": \"w\"}";
        final String chest = LdtkJson.entity(CHEST,
                                             "chest",
                                             ORIGIN,
                                             TOP_LEFT,
                                             TILE,
                                             TILE,
                                             String.join(", ",
                                                         LdtkJson.field("target", POINT, "{\"cx\": 2, \"cy\": 0}"),
                                                         LdtkJson.field("lever", "EntityRef", reference),
                                                         LdtkJson.field("icon", TILE_TYPE, rect(1, 16, 16, TILE)),
                                                         LdtkJson.field("mark", TILE_TYPE, rect(7, 48, 0, TILE))));
        final String lever = LdtkJson.entity("Lever", "lever", "40, 16", TOP_LEFT, TILE, TILE, "");

        final LdtkLevel level = load(withEntity(chest + ", " + lever));

        final LdtkEntity found = level.getObject("chest");
        assertEquals("2.5,1.5", found.getProperty("target", null));
        assertEquals("lever", found.getProperty("lever", null));
        assertEquals("Lever", level.getObject(found.getProperty("lever", null)).identifier());
        assertEquals("4", found.getProperty("icon", null));
        assertEquals("3", found.getProperty("mark", null));
        level.layers().close();
    }

    /**
     * A tile of a tileset with a margin and a spacing is the cell at its rectangle; a rectangle in the margin or the
     * spacing is refused.
     */
    @Test
    void testTileOfSpacedTileset()
    {
        final String spaced = LdtkJson.TILESET.replace("\"spacing\": 0, \"padding\": 0",
                                                       "\"spacing\": 2, \"padding\": 1");
        final String json = LdtkJson.project(spaced + ", " + LdtkJson.ICONS,
                                             LdtkJson.level(LdtkJson.LEVEL,
                                                            LdtkJson.entities(THINGS,
                                                                              LdtkJson.entity(CHEST,
                                                                                              "chest",
                                                                                              ORIGIN,
                                                                                              TOP_LEFT,
                                                                                              0,
                                                                                              0,
                                                                                              LdtkJson.field(NAME,
                                                                                                             TILE_TYPE,
                                                                                                             RECT)))));

        final LdtkLevel level = load(json.replace(RECT, rect(1, 37, 19, TILE)));
        assertEquals("5", level.getObject("chest").getProperty(NAME, null));
        assertRefused(json.replace(RECT, rect(1, 36, 19, TILE)),
                      "Tile not one cell of the tileset Terrain: 36, 19, 16, 16",
                      VALUE + ".x");
        assertRefused(json.replace(RECT, rect(1, 0, 1, TILE)), "Tile not one cell", VALUE + ".x");
    }

    /**
     * The array fields are in the arrays, the text of each element in its order, an element of no value an empty text,
     * an empty array an empty list, an array of no value absent; they are not in the fields.
     */
    @Test
    void testArrays()
    {
        final String fields = String.join(", ",
                                          LdtkJson.field("hits", "Array<Int>", "[1, 2]"),
                                          LdtkJson.field("path", "Array<Point>", "[{\"cx\": 0, \"cy\": 1}, "
                                                                                 + "{\"cx\": 2, \"cy\": 0}]"),
                                          LdtkJson.field("loot", "Array<LocalEnum.Item>", "[\"Gem\", null]"),
                                          LdtkJson.field("tags", "Array<String>", "[]"),
                                          LdtkJson.field("links", "Array<EntityRef>", "null"),
                                          LdtkJson.field("icons", "Array<Tile>", "[" + rect(1, 32, 0, TILE) + "]"));

        final LdtkEntity chest = loadFields(fields);

        assertTrue(chest.fields().isEmpty());
        assertEquals(Map.of("hits",
                            List.of("1", "2"),
                            "path",
                            List.of("0.5,0.5", "2.5,1.5"),
                            "loot",
                            List.of("Gem", ""),
                            "tags",
                            List.of(),
                            "icons",
                            List.of("2")),
                     chest.arrays());
        final List<String> hits = chest.arrays().get("hits");
        assertThrows(UnsupportedOperationException.class, hits::clear);
        final Map<String, List<String>> arrays = chest.arrays();
        assertThrows(UnsupportedOperationException.class, arrays::clear);
        final Map<String, String> texts = chest.fields();
        assertThrows(UnsupportedOperationException.class, texts::clear);
    }

    /**
     * A field of an unknown type, an array of an unknown element type, a value of the wrong JSON kind, a point without
     * its cell, a reference without its entity, an array that is not one and an element of the wrong kind are refused
     * at their place.
     */
    @Test
    void testFieldsRefused()
    {
        final String type = ENTITY + ".fieldInstances[0].__type";

        assertFieldRefused(LdtkJson.field(NAME, "Dynamic", "1"), "Unknown field type: Dynamic", type);
        assertFieldRefused(LdtkJson.field(NAME, "Array<Dynamic>", "[]"), "Unknown field type: Array<Dynamic>", type);
        assertFieldRefused(LdtkJson.field(NAME, "Array<Array<Int>>", "null"), "Unknown field type", type);
        assertFieldRefused(LdtkJson.field(NAME, "Array<Int", "[]"), "Unknown field type: Array<Int", type);
        assertFieldRefused(LdtkJson.field(NAME, INT, "2.5"), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, INT, "\"3\""), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "Float", "\"2.5\""), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "Bool", "1"), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "Color", "16744448"), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "LocalEnum.Item", "0"), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, POINT, "\"1,2\""), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, POINT, "{\"cx\": 1}"), MISSING, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, POINT, "{\"cx\": 1, \"cy\": 0.5}"), EXPECTED, VALUE + ".cy");
        assertFieldRefused(LdtkJson.field(NAME, "EntityRef", "{\"levelIid\": \"v\"}"), MISSING, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "Array<Int>", "3"), EXPECTED, VALUE);
        assertFieldRefused(LdtkJson.field(NAME, "Array<Int>", "[1, \"a\"]"), EXPECTED, VALUE + "[1]");
        assertFieldRefused("{\"__identifier\": \"value\", \"__value\": 1}", MISSING, ENTITY + ".fieldInstances[0]");
        assertFieldRefused("3", EXPECTED, ENTITY + ".fieldInstances[0]");
    }

    /**
     * A tile of an unknown tileset, or whose rectangle is not one cell of the grid of its tileset, is refused at its
     * rectangle.
     */
    @Test
    void testTilesRefused()
    {
        final String message = "Tile not one cell of the tileset Terrain: ";

        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(9, 0, 0, TILE)),
                           "Unknown tileset: 9",
                           VALUE + ".tilesetUid");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, 0, 0, 2 * TILE)),
                           message + "0, 0, 32, 32",
                           VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, "{\"tilesetUid\": 1, \"x\": 0, \"y\": 0, \"w\": 16, "
                                                           + "\"h\": 32}"),
                           message + "0, 0, 16, 32",
                           VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, 8, 0, TILE)), message + "8, 0", VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, 48, 0, TILE)), message + "48, 0", VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, 0, 32, TILE)), message + "0, 32", VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, -16, 0, TILE)), message + "-16, 0", VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, rect(1, 0, -16, TILE)), message + "0, -16", VALUE + ".x");
        assertFieldRefused(LdtkJson.field(NAME, TILE_TYPE, "{\"tilesetUid\": 1, \"x\": 0, \"y\": 0, \"w\": 16}"),
                           MISSING,
                           VALUE);
    }

    /**
     * An entity whose position or pivot is not two numbers, whose pivot is outside {@code [0, 1]}, whose size is
     * negative, without its instance identifier or its fields, and an entities layer without its grid or its entities
     * are refused at their place.
     */
    @Test
    void testEntitiesRefused()
    {
        final String layer = "$.levels[0].layerInstances[0]";

        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", "0", TOP_LEFT, 0, 0, "")),
                      "Entity position not two numbers",
                      ENTITY + ".px");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", "0, \"0\"", TOP_LEFT, 0, 0, "")),
                      EXPECTED,
                      ENTITY + ".px[1]");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", ORIGIN, "0.5", 0, 0, "")),
                      "Entity pivot not two numbers",
                      ENTITY + ".__pivot");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", ORIGIN, "1.5, 0", 0, 0, "")),
                      "Entity pivot not in [0, 1]: 1.5",
                      ENTITY + ".__pivot");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", ORIGIN, "0, -0.5", 0, 0, "")),
                      "Entity pivot not in [0, 1]: -0.5",
                      ENTITY + ".__pivot");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", ORIGIN, TOP_LEFT, -1, 0, "")),
                      "Negative: -1",
                      ENTITY + ".width");
        assertRefused(withEntity(LdtkJson.entity(CHEST, "c", ORIGIN, TOP_LEFT, 0, -2, "")),
                      "Negative: -2",
                      ENTITY + ".height");
        final String entity = LdtkJson.entity(CHEST, "c", ORIGIN, TOP_LEFT, 0, 0, "");
        assertRefused(withEntity(entity.replace("\"iid\": \"c\", ", "")), MISSING, ENTITY);
        assertRefused(withEntity(entity.replace("\"fieldInstances\": [], ", "")), MISSING, ENTITY);
        assertRefused(withEntity("[]"), EXPECTED, ENTITY);
        assertRefused(withEntity(entity).replaceFirst("\"__gridSize\": 16", "\"__gridSize\": 0"),
                      "Not positive: 0",
                      layer + ".__gridSize");
        assertRefused(withEntity(entity).replace("\"Entities\", \"__cWid\": 3, \"__cHei\": 2,",
                                                 "\"Entities\", \"__cWid\": 3,"),
                      MISSING,
                      layer);
        assertRefused(LdtkJson.project(LdtkJson.layer(THINGS, "Entities", -1, "")
                                               .replace(", \"entityInstances\": []", "")),
                      MISSING,
                      layer);
    }
}
