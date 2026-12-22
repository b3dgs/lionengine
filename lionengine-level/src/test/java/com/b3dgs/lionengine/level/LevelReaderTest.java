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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link LevelReader}: a level with every member gives its model, a level with its required members only the
 * defaults, and each mistake of the format (the header, the size and its limit, the rows and their cells, the tile
 * index limit, the layers, the objects, the shapes, the properties without schema, the references) is reported with its
 * file, line, column, JSON path and member (REQ-EDIT-008, REQ-DEF-002, ADR-0333, ADR-0380).
 */
final class LevelReaderTest
{
    /** Source name of the documents. */
    static final String SOURCE = "levels/test.json";
    /** A level with every member, written as the writer writes it. */
    static final String FULL = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 8,
          "height": 3,
          "tileSize": 0.5,
          "layers": [
            {
              "name": "ground",
              "tileset": "levels/tiles.json",
              "rows": [
                "0 0 1 1 2 . . 3",
                ". . . . . . 5h .",
                ". . 7dv . . . . ."
              ]
            },
            {
              "name": "things",
              "objects": [
                {
                  "id": "game:monster",
                  "x": 5.0,
                  "y": 1.0,
                  "values": {
                    "kind": "hedgehog"
                  }
                },
                {
                  "file": "objects/crate.json",
                  "name": "gate-crate",
                  "x": 6.5,
                  "y": 1.0,
                  "values": {
                    "game:health": {
                      "points": 5
                    }
                  }
                }
              ],
              "shapes": [
                {
                  "name": "start",
                  "point": [
                    1.5,
                    1.0
                  ]
                },
                {
                  "name": "exit",
                  "rectangle": [
                    7.0,
                    1.0,
                    1.0,
                    2.0
                  ]
                },
                {
                  "name": "pond",
                  "polygon": [
                    [
                      1.0,
                      0.0
                    ],
                    [
                      2.0,
                      0.0
                    ],
                    [
                      1.5,
                      0.5
                    ]
                  ]
                },
                {
                  "name": "patrol",
                  "polyline": [
                    [
                      2.0,
                      1.0
                    ],
                    [
                      4.0,
                      1.0
                    ]
                  ]
                }
              ]
            }
          ],
          "properties": {
            "timeLimit": 300
          },
          "particles": [
            {
              "file": "particles/dust.json",
              "x": 3.0,
              "y": 0.5
            }
          ],
          "backgrounds": [
            "backgrounds/meadow.json",
            "backgrounds/hills.json"
          ],
          "music": "music/meadow.ogg"
        }
        """;

    /** Header of a level of 3 by 2 tiles, without its braces. */
    private static final String HEADER = "\"format\": \"lionengine.level\", \"version\": 1, \"width\": 3, \"height\": 2";
    /** Tolerance of a value read. */
    private static final double TOLERANCE = 1.0e-12;

    /**
     * Reads a level text.
     *
     * @param text The text.
     * @return The root value.
     */
    static JsonValue json(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /**
     * Builds a level of 3 by 2 tiles from its header and members.
     *
     * @param members The members after the header.
     * @return The text, on one line.
     */
    private static String file(String members)
    {
        return "{" + HEADER + ", " + members + "}";
    }

    /**
     * Builds a level of one tile layer.
     *
     * @param rows The elements of its rows.
     * @return The text, on one line.
     */
    private static String tiles(String rows)
    {
        return file("\"layers\": [{\"name\": \"ground\", \"tileset\": \"tiles.json\", \"rows\": [" + rows + "]}]");
    }

    /**
     * Builds a level of one object layer.
     *
     * @param objects The elements of its objects.
     * @return The text, on one line.
     */
    private static String objects(String objects)
    {
        return file("\"layers\": [{\"name\": \"things\", \"objects\": [" + objects + "]}]");
    }

    /**
     * Builds a level of one object layer without object.
     *
     * @param shapes The elements of its shapes.
     * @return The text, on one line.
     */
    private static String shapes(String shapes)
    {
        return file("\"layers\": [{\"name\": \"things\", \"objects\": [], \"shapes\": [" + shapes + "]}]");
    }

    /**
     * Returns the invalid levels, the path of the error, the member it names and the start of its message.
     *
     * @return The cases: level, JSON path, member, message start.
     */
    static Stream<Arguments> invalid()
    {
        final String objectStart = "$.layers[0].objects[0]";
        final String shapeStart = "$.layers[0].shapes[0]";
        final String rows = "layers.rows";
        final String row0 = "$.layers[0].rows[0]";
        return Stream.of(Arguments.of("{\"format\": \"lionengine.sheet\", \"version\": 1, \"width\": 3, \"height\": 2}",
                                      "$.format",
                                      "format",
                                      ""),
                         Arguments.of("{\"format\": \"lionengine.level\", \"version\": 2, \"width\": 3, \"height\": 2}",
                                      "$.version",
                                      "version",
                                      ""),
                         Arguments.of("{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 3}",
                                      "$",
                                      "height",
                                      "Missing value"),
                         Arguments.of(file("\"tileSize\": 0"), "$.tileSize", "tileSize", ""),
                         Arguments.of(file("\"foo\": 1"), "$.foo", "foo", "Unknown field"),
                         Arguments.of("{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 65536,"
                                      + " \"height\": 65536}",
                                      "$.height",
                                      "height",
                                      LevelFile.ERROR_CELLS),
                         Arguments.of(tiles("\"0 0 0\""), "$.layers[0].rows", rows, LayerFile.ERROR_ROWS),
                         Arguments.of(tiles("\"0 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_COUNT),
                         Arguments.of(tiles("\"0 0 0\", \"0 0 0 0\""), "$.layers[0].rows[1]", rows, TileRows.ERROR_COUNT),
                         Arguments.of(tiles("\"0  0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 0 \", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 x 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 01 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 -1 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 5vh 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 5hh 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 d 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_CELL),
                         Arguments.of(tiles("\"0 268435456 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_LIMIT),
                         Arguments.of(tiles("\"0 99999999999 0\", \"0 0 0\""), row0, rows, TileRows.ERROR_LIMIT),
                         Arguments.of(tiles("1, \"0 0 0\""), row0, rows, ""),
                         Arguments.of(file("\"layers\": [{\"name\": \"a\", \"tileset\": \"../t.json\", \"rows\": []}]"),
                                      "$.layers[0].tileset",
                                      "layers.tileset",
                                      ""),
                         Arguments.of(file("\"layers\": [{\"tileset\": \"t.json\", \"rows\": []}]"),
                                      "$.layers[0]",
                                      "layers.name",
                                      "Missing value"),
                         Arguments.of(file("\"layers\": [{\"name\": \"a\"}]"), "$.layers[0]", "layers.layer", ""),
                         Arguments.of(file("\"layers\": [{\"name\": \"a\", \"tileset\": \"t.json\", \"objects\": []}]"),
                                      "$.layers[0].objects",
                                      "layers.objects",
                                      ""),
                         Arguments.of(file("\"layers\": [{\"name\": \"a\", \"shapes\": []}]"),
                                      "$.layers[0]",
                                      "layers.objects",
                                      "Missing value"),
                         Arguments.of(file("\"layers\": [{\"name\": \"a\", \"objects\": []},"
                                           + " {\"name\": \"a\", \"objects\": []}]"),
                                      "$.layers[1].name",
                                      "layers.name",
                                      LevelFile.ERROR_NAME),
                         Arguments.of(objects("{\"x\": 1, \"y\": 1}"), objectStart, "layers.objects.definition", ""),
                         Arguments.of(objects("{\"file\": \"o.json\", \"id\": \"game:a\", \"x\": 1, \"y\": 1}"),
                                      objectStart + ".id",
                                      "layers.objects.id",
                                      ""),
                         Arguments.of(objects("{\"id\": \"Game:a\", \"x\": 1, \"y\": 1}"),
                                      objectStart + ".id",
                                      "layers.objects.id",
                                      ""),
                         Arguments.of(objects("{\"file\": \"/o.json\", \"x\": 1, \"y\": 1}"),
                                      objectStart + ".file",
                                      "layers.objects.file",
                                      ""),
                         Arguments.of(objects("{\"id\": \"game:a\", \"y\": 1}"),
                                      objectStart,
                                      "layers.objects.x",
                                      "Missing value"),
                         Arguments.of(objects("{\"id\": \"game:a\", \"name\": \"\", \"x\": 1, \"y\": 1}"),
                                      objectStart + ".name",
                                      "layers.objects.name",
                                      ""),
                         Arguments.of(objects("{\"id\": \"game:a\", \"x\": 1, \"y\": 1, \"values\": 3}"),
                                      objectStart + ".values",
                                      "layers.objects.values",
                                      LayerFile.ERROR_VALUES),
                         Arguments.of(objects("{\"id\": \"game:a\", \"x\": 1, \"y\": 1, \"z\": 1}"),
                                      objectStart + ".z",
                                      "layers.objects.z",
                                      "Unknown field"),
                         Arguments.of(shapes("{\"name\": \"a\", \"rectangle\": [0, 0, 0, 1]}"),
                                      shapeStart + ".rectangle",
                                      "layers.shapes.rectangle",
                                      LayerFile.ERROR_RECTANGLE),
                         Arguments.of(shapes("{\"name\": \"a\", \"rectangle\": [0, 0, 1, -1]}"),
                                      shapeStart + ".rectangle",
                                      "layers.shapes.rectangle",
                                      LayerFile.ERROR_RECTANGLE),
                         Arguments.of(shapes("{\"name\": \"a\", \"point\": [0, 0, 0]}"),
                                      shapeStart + ".point",
                                      "layers.shapes.point",
                                      ""),
                         Arguments.of(shapes("{\"name\": \"a\", \"polygon\": [[0, 0], [1, 0]]}"),
                                      shapeStart + ".polygon",
                                      "layers.shapes.polygon",
                                      ""),
                         Arguments.of(shapes("{\"name\": \"a\", \"polygon\": [[0, 0], [1, 0], [1, 1, 1]]}"),
                                      shapeStart + ".polygon[2]",
                                      "layers.shapes.polygon",
                                      ""),
                         Arguments.of(shapes("{\"name\": \"a\", \"polyline\": [[0, 0]]}"),
                                      shapeStart + ".polyline",
                                      "layers.shapes.polyline",
                                      ""),
                         Arguments.of(shapes("{\"name\": \"a\", \"point\": [0, 0], \"polyline\": [[0, 0], [1, 1]]}"),
                                      shapeStart + ".polyline",
                                      "layers.shapes.polyline",
                                      ""),
                         Arguments.of(shapes("{\"name\": \"a\"}"), shapeStart, "layers.shapes.shape", ""),
                         Arguments.of(file("\"properties\": {\"timeLimit\": 300}"),
                                      "$.properties.timeLimit",
                                      "properties",
                                      LevelFile.ERROR_NO_SCHEMA),
                         Arguments.of(file("\"properties\": [1]"),
                                      "$.properties",
                                      "properties",
                                      LevelFile.ERROR_PROPERTIES),
                         Arguments.of(file("\"particles\": [{\"file\": \"p.json\", \"y\": 1}]"),
                                      "$.particles[0]",
                                      "particles.x",
                                      "Missing value"),
                         Arguments.of(file("\"particles\": [{\"file\": \"a//p.json\", \"x\": 1, \"y\": 1}]"),
                                      "$.particles[0].file",
                                      "particles.file",
                                      ""),
                         Arguments.of(file("\"backgrounds\": [\"b.json\", \"b/../c.json\"]"),
                                      "$.backgrounds[1]",
                                      "backgrounds",
                                      ""),
                         Arguments.of(file("\"backgrounds\": [1]"), "$.backgrounds[0]", "backgrounds", ""),
                         Arguments.of(file("\"music\": \"m\\\\music.ogg\""), "$.music", "music", ""));
    }

    /**
     * Each mistake is refused with its file, line, path, member and message.
     *
     * @param text The level.
     * @param path The JSON path of the faulty value.
     * @param member The member the error names.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String text, String path, String member, String message)
    {
        final JsonValue root = json(text);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertEquals(SOURCE, error.getSource(), error.getMessage());
        assertEquals(1, error.getLine(), error.getMessage());
        assertTrue(error.getColumn() >= 1, error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(member, error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * A level with every member gives its size, its tile layer and its references.
     */
    @Test
    void testRead()
    {
        final Level level = LevelReader.read(json(FULL), LevelReaderPropertiesTest.TIME, null);

        assertEquals(8, level.width());
        assertEquals(3, level.height());
        assertEquals(0.5, level.tileSize(), TOLERANCE);
        assertEquals(2, level.layers().size());
        final TileLayer ground = (TileLayer) level.layers().get(0);
        assertEquals("ground", ground.name());
        assertEquals(new ResourceKey("levels/tiles.json"), ground.tileset());
        assertEquals(0, ground.getTile(0, 0));
        assertEquals(3, ground.getTile(7, 0));
        assertEquals(TileMap.EMPTY, ground.getTile(5, 0));
        assertEquals(5, ground.getTile(6, 1));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, ground.getOrientation(6, 1));
        assertEquals(7, ground.getTile(2, 2));
        assertEquals(TileOrientation.ROTATE_90, ground.getOrientation(2, 2));
        assertEquals(TileOrientation.NONE, ground.getOrientation(0, 0));
        assertEquals(300, new Configuration(level.properties()).getInt("timeLimit"));
        final LevelReferences references = level.references();
        assertEquals(List.of(new LevelEmitter(new ResourceKey("particles/dust.json"), 3.0, 0.5)),
                     references.particles());
        assertEquals(List.of(new ResourceKey("backgrounds/meadow.json"), new ResourceKey("backgrounds/hills.json")),
                     references.backgrounds());
        assertEquals(new ResourceKey("music/meadow.ogg"), references.music());
    }

    /**
     * A level with every member gives its objects and its shapes, the values of an object located in the file.
     */
    @Test
    void testReadObjects()
    {
        final Level level = LevelReader.read(json(FULL), LevelReaderPropertiesTest.TIME, null);

        final ObjectLayer things = (ObjectLayer) level.layers().get(1);
        assertEquals("things", things.name());
        final LevelObject monster = things.objects().get(0);
        assertNull(monster.file());
        assertEquals("game:monster", monster.id());
        assertNull(monster.name());
        assertEquals(5.0, monster.x(), TOLERANCE);
        assertEquals(1.0, monster.y(), TOLERANCE);
        assertEquals("hedgehog", monster.values().get("kind").asString());
        assertEquals("$.layers[1].objects[0].values", monster.values().getPath());
        final LevelObject crate = things.objects().get(1);
        assertEquals(new ResourceKey("objects/crate.json"), crate.file());
        assertNull(crate.id());
        assertEquals("gate-crate", crate.name());
        assertEquals(5, crate.values().get("game:health").asObject().get("points").asInt());
        assertEquals(SOURCE, crate.values().getSource());
        assertEquals(List.of(new LevelShape("start", LevelShape.Kind.POINT, List.of(1.5, 1.0)),
                             new LevelShape("exit", LevelShape.Kind.RECTANGLE, List.of(7.0, 1.0, 1.0, 2.0)),
                             new LevelShape("pond", LevelShape.Kind.POLYGON, List.of(1.0, 0.0, 2.0, 0.0, 1.5, 0.5)),
                             new LevelShape("patrol", LevelShape.Kind.POLYLINE, List.of(2.0, 1.0, 4.0, 1.0))),
                     things.shapes());
    }

    /**
     * A level of its required members only gives the defaults: a tile of 1 m, no layer, no property, no reference.
     */
    @Test
    void testDefaults()
    {
        final Level level = LevelReader.read(json("{" + HEADER + "}"), null, null);

        assertEquals(3, level.width());
        assertEquals(2, level.height());
        assertEquals(TileMap.DEFAULT_TILE_SIZE, level.tileSize(), TOLERANCE);
        assertTrue(level.layers().isEmpty());
        assertEquals(0, level.properties().size());
        assertEquals(LevelReferences.NONE, level.references());
    }

    /**
     * An object layer may be empty, its objects given as an empty list, and a member {@code comment} is allowed
     * anywhere, in the properties without schema too.
     */
    @Test
    void testCommentAndEmptyLayer()
    {
        final String text = "{\"comment\": \"A level.\", " + HEADER + ", \"layers\": [{\"comment\": \"Empty.\","
                            + " \"name\": \"things\", \"objects\": [{\"comment\": \"A coin.\", \"id\": \"game:coin\","
                            + " \"x\": 1, \"y\": 1}], \"shapes\": [{\"comment\": \"Start.\", \"name\": \"s\","
                            + " \"point\": [0, 0]}]}], \"properties\": {\"comment\": \"None.\"}}";

        final Level level = LevelReader.read(json(text), null, null);

        final ObjectLayer things = (ObjectLayer) level.layers().get(0);
        assertEquals(1, things.objects().size());
        assertEquals(1, things.shapes().size());
        final Level empty = LevelReader.read(json(objects("")), null, null);
        assertTrue(((ObjectLayer) empty.layers().get(0)).objects().isEmpty());
    }

    /**
     * The largest tile index of a tileset is read, and the error of a row on a later line names that line and the
     * column of the row.
     */
    @Test
    void testRowLocation()
    {
        final Level level = LevelReader.read(json(tiles("\"0 268435455dhv 0\", \". . .\"")), null, null);
        final TileLayer layer = (TileLayer) level.layers().get(0);
        assertEquals(TileMap.MAX_TILES - 1, layer.getTile(1, 0));
        assertEquals(TileOrientation.FLIP_DIAGONAL | TileOrientation.FLIP_HORIZONTAL | TileOrientation.FLIP_VERTICAL,
                     layer.getOrientation(1, 0));
        assertEquals(TileMap.EMPTY, layer.getTile(2, 1));

        final JsonValue root = json(FULL.replace("\". . 7dv . . . . .\"", "\". . 7dv . . . . 1x\""));
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertEquals(14, error.getLine(), error.getMessage());
        assertEquals(9, error.getColumn(), error.getMessage());
        assertEquals("$.layers[0].rows[2]", error.getPath(), error.getMessage());
        assertTrue(error.getMessage().startsWith(TileRows.ERROR_CELL + "7, expected"), error.getMessage());
        assertInstanceOf(IllegalArgumentException.class, error.getCause(), error.getMessage());
    }

    /**
     * A token longer than what an error shows is cut in the message.
     */
    @Test
    void testLongToken()
    {
        final JsonValue root = json(tiles("\"0 " + "x".repeat(40) + " 0\", \"0 0 0\""));

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertTrue(error.getMessage().contains(": " + "x".repeat(32) + "... ("), error.getMessage());
    }

    /**
     * The check of the values is called for each object, in the order of the file, with the object and its source.
     */
    @Test
    void testCheck()
    {
        final StringBuilder calls = new StringBuilder();
        final ValuesCheck check = (object, source) -> calls.append(object.id())
                                                           .append(object.file())
                                                           .append('@')
                                                           .append(source.getLine())
                                                           .append(';');

        LevelReader.read(json(FULL), LevelReaderPropertiesTest.TIME, check);

        assertEquals("game:monsternull@20;nullobjects/crate.json@28;", calls.toString());
    }

    /**
     * An error of the check of the values reaches the caller as thrown, located where the check located it.
     */
    @Test
    void testCheckRefuses()
    {
        final ValuesCheck check = (object, source) ->
        {
            throw new DefinitionException("Unknown trait", object.values().getValue(0), null, "values");
        };
        final JsonValue root = json(FULL);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root,
                                                                              LevelReaderPropertiesTest.TIME,
                                                                              check));
        assertEquals("$.layers[1].objects[0].values.kind", error.getPath());
        assertEquals(25, error.getLine());
    }

    /**
     * A level is loaded from its resources with the tileset of its tile layer and its key as the source of its errors;
     * a missing file is a resource error.
     */
    @Test
    void testLoad()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey key = new ResourceKey(SOURCE);
        provider.put(key, FULL.getBytes(StandardCharsets.UTF_8));
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(16, 16, 8));
        final Resources resources = new Resources(provider);

        final Level level = new LevelLoader(resources).withProperties(LevelReaderPropertiesTest.TIME).load(key);

        assertEquals(LevelReader.read(json(FULL), LevelReaderPropertiesTest.TIME, null), level);
        assertEquals(0, provider.getUnclosed());
        final ResourceKey missing = new ResourceKey("levels/missing.json");
        final LevelLoader loader = new LevelLoader(resources);
        assertThrows(ResourceException.class, () -> loader.load(missing));
    }

    /**
     * A root that is not an object is refused; the arguments are checked.
     */
    @Test
    void testArguments()
    {
        final JsonValue array = json("[]");
        assertThrows(DefinitionException.class, () -> LevelReader.read(array, null, null));
        assertThrows(IllegalArgumentException.class, () -> LevelReader.read(null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new LevelLoader(null));
        final Resources resources = new Resources(new FakeResourceProvider(false));
        assertThrows(IllegalArgumentException.class, () -> new LevelLoader(resources, null));
        final LevelLoader loader = new LevelLoader(resources);
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> loader.withProperties(null));
        assertThrows(IllegalArgumentException.class, () -> loader.withCheck(null));
    }

    /**
     * A loader with a check calls it for each object and leaves the loader it comes from without check; the limits of
     * its JSON reader apply (ADR-0462).
     */
    @Test
    void testLoader()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey key = new ResourceKey(SOURCE);
        provider.put(key, FULL.getBytes(StandardCharsets.UTF_8));
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(16, 16, 8));
        final Resources resources = new Resources(provider);
        final List<LevelObject> checked = new ArrayList<>();
        final LevelLoader loader = new LevelLoader(resources).withProperties(LevelReaderPropertiesTest.TIME);

        final Level level = loader.withCheck((object, place) -> checked.add(object)).load(key);
        assertEquals(level.getObjects(), checked);
        assertFalse(checked.isEmpty());

        final int count = checked.size();
        assertEquals(level, loader.load(key));
        assertEquals(count, checked.size());
        final LevelLoader small = new LevelLoader(resources, new JsonReader(16, 4, 16));
        assertThrows(DefinitionException.class, () -> small.load(key));
    }

    /**
     * The schema of the format is the one the reader reads through, the same at each call.
     */
    @Test
    void testSchema()
    {
        assertSame(LevelReader.getSchema(), LevelReader.getSchema());
        assertSame(LevelSchema.SCHEMA, LevelReader.getSchema());
        assertEquals(LevelReader.FORMAT, LevelSchema.KIND.getChoices().get(0));
        assertEquals(LevelReader.VERSION, LevelSchema.FILE_VERSION.getMax().intValue());
        final ParameterBuilder<Integer> builder = LevelReader.getSchema().integer("extra").description("Extra.");
        assertThrows(IllegalStateException.class, builder::required);
    }
}
