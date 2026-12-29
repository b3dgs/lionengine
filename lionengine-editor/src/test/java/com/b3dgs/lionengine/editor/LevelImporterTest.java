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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelGrid;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * Test of {@link LevelImporter} (level-format.md, "Import of Tiled and LDtk"): the level and the tileset file written
 * from a Tiled map of the test game ({@link ImportFixture}), the object of each entry of the import table with its
 * values typed by their parameters, the shapes of the objects of no entry, the properties left to review and kept in
 * the comment of their object, the tile size, an LDtk level with its references, and the arguments refused.
 */
final class LevelImporterTest
{
    /** The output folder, in the root of the test game. */
    private static final String OUT = "out";
    /** The level file of the test map. */
    private static final String LEVEL = "map.json";
    /** The tileset file of the test map. */
    private static final String TILES = "tiles-tiles.json";
    /** The bounds of an object of the cell {@code (1, 1)}: its center at {@code (1.5, 1.5)} cells. */
    private static final int[] CELL_1_1 =
    {
        8, 0, 8, 8
    };
    /** The bounds of a point at {@code (2, 0.5)} cells. */
    private static final int[] POINT =
    {
        16, 12, 0, 0
    };

    /**
     * Returns a JSON object.
     *
     * @param text The text of the object.
     * @return The object.
     */
    private static JsonObject json(String text)
    {
        return new JsonReader().read(text, "expected").asObject();
    }

    /**
     * Returns the text of a value in the one layout of the JSON writer, to compare values.
     *
     * @param value The value.
     * @return The text.
     */
    private static String text(JsonValue value)
    {
        final JsonWriter writer = new JsonWriter();
        writer.value(value);
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Returns the text of a JSON object, in the one layout of the JSON writer.
     *
     * @param json The text of the object.
     * @return The text.
     */
    private static String text(String json)
    {
        return text(json(json));
    }

    /**
     * Imports the test map into the output folder.
     *
     * @param root The root folder of the test game.
     * @param tileSize The tile size.
     * @return The report.
     * @throws IOException If a file cannot be read or written.
     */
    private static ImportReport importMap(Path root, double tileSize) throws IOException
    {
        return new LevelImporter(ImportFixture.registry()).importLevel(root.resolve(ImportFixture.MAP).toFile(),
                                                                       null,
                                                                       tileSize,
                                                                       root.resolve(OUT).toFile());
    }

    /**
     * Reads an imported level back with the engine reader.
     *
     * @param root The root folder of the game.
     * @param name The name of the level file in the output folder.
     * @return The level.
     */
    private static Level read(Path root, String name)
    {
        return new LevelLoader(new Resources(new FileProvider(root.toFile()))).load(new ResourceKey(OUT + "/" + name));
    }

    /**
     * Returns the object layer of a level, its last layer.
     *
     * @param level The level.
     * @return The object layer.
     */
    private static ObjectLayer objects(Level level)
    {
        return (ObjectLayer) level.layers().get(level.layers().size() - 1);
    }

    /**
     * Returns the comment of an object or a shape of the object layer of the imported level, its second layer.
     *
     * @param root The root folder of the game.
     * @param list The list of the object layer: {@code objects} or {@code shapes}.
     * @param index The index of the object or the shape in the list.
     * @return The text of its comment.
     * @throws IOException If the file cannot be read.
     */
    private static String comment(Path root, String list, int index) throws IOException
    {
        final JsonValue level = new JsonReader().read(Files.readAllBytes(root.resolve(OUT).resolve(LEVEL)), LEVEL);
        final JsonObject layer = level.asObject().get("layers").asArray().get(1).asObject();
        return layer.get(list).asArray().get(index).asObject().get("comment").asString();
    }

    /**
     * Returns the review line of a property of an object of the test map.
     *
     * @param root The root folder of the game.
     * @param object The description of the object.
     * @param text The property, its text and the reason.
     * @return The line.
     */
    private static String line(Path root, String object, String text)
    {
        return root.resolve(ImportFixture.MAP).toFile().getPath() + ": " + object + ": " + text;
    }

    /**
     * The level and its tileset are written into the folder, the tiles and the objects of the entries of the import
     * table read back with their values typed by their parameters: a boolean, a text, a real given as an integer, a
     * list given as one text, an integer.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTypedValues(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        ImportFixture.objects(root,
                              ImportFixture.object("door",
                                                   "front",
                                                   CELL_1_1,
                                                   "locked",
                                                   "bool",
                                                   "true",
                                                   "label",
                                                   "string",
                                                   "\"Front\"",
                                                   "speed",
                                                   "int",
                                                   "2",
                                                   "keys",
                                                   "string",
                                                   "\"[1, 2]\"")
                                            + ", "
                                            + ImportFixture.object("coin", "", POINT, "points", "int", "3"));

        final ImportReport report = importMap(root, TileMap.DEFAULT_TILE_SIZE);

        assertEquals(List.of(), report.review());
        assertFalse(report.hasReview());
        assertEquals(root.resolve(OUT).resolve(LEVEL).toFile(), report.level());
        assertEquals(List.of(root.resolve(OUT).resolve(TILES).toFile(), report.level()), report.written());
        assertEquals(List.of(LEVEL, TILES), ImportFixture.names(root.resolve(OUT)));
        final Level level = read(root, LEVEL);
        assertEquals(3, level.width());
        assertEquals(2, level.height());
        assertEquals(TileMap.DEFAULT_TILE_SIZE, level.tileSize());
        final TileLayer ground = (TileLayer) level.layers().get(0);
        assertEquals("ground", ground.name());
        assertEquals(new ResourceKey(OUT + "/" + TILES), ground.tileset());
        assertEquals(0, ground.getTile(0, 0));
        assertEquals(1, ground.getTile(1, 0));
        assertEquals(TileMap.EMPTY, ground.getTile(2, 0));
        assertEquals(1, ground.getTile(2, 1));
        final ObjectLayer objects = objects(level);
        assertEquals(ImportObjects.LAYER, objects.name());
        assertEquals(List.of(new LevelObject(null,
                                             ImportFixture.DOOR,
                                             "front",
                                             1.5,
                                             1.5,
                                             json("""
                                                 {"locked": true, "label": "Front", "speed": 2.0, "keys": [1, 2]}""")),
                             new LevelObject(null, ImportFixture.COIN, null, 2.0, 0.5, json("{\"points\": 3}"))),
                     objects.objects());
        assertEquals(List.of(), objects.shapes());
    }

    /**
     * A property no parameter names and the values their parameters refuse are left out of the values, reported one
     * line each with the file and the object, and kept in the comment of the object, which the engine reader accepts.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValuesToReview(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        ImportFixture.objects(root,
                              ImportFixture.object("door",
                                                   "back",
                                                   CELL_1_1,
                                                   "locked",
                                                   "string",
                                                   "\"maybe\"",
                                                   "speed",
                                                   "string",
                                                   "\"fast\"",
                                                   "color",
                                                   "string",
                                                   "\"red\"",
                                                   "label",
                                                   "int",
                                                   "7")
                                            + ", "
                                            + ImportFixture.object("coin", "", POINT, "points", "int", "0"));

        final ImportReport report = importMap(root, TileMap.DEFAULT_TILE_SIZE);

        final String door = "object 0 door \"back\"";
        final String refused = ImportValues.REFUSED + "not a value of type ";
        final String coin = line(root, "object 1 coin", "points = 0 (" + ImportValues.REFUSED);
        assertEquals(List.of(line(root, door, "locked = maybe (" + refused + "BOOLEAN)"),
                             line(root, door, "speed = fast (" + refused + "REAL)"),
                             line(root, door, "color = red (" + ImportValues.NO_PARAMETER + ")")),
                     report.review().subList(0, 3));
        assertEquals(4, report.review().size());
        assertTrue(report.review().get(3).startsWith(coin), report.review().get(3));
        assertTrue(report.hasReview());
        final ObjectLayer objects = objects(read(root, LEVEL));
        assertEquals(text("{\"label\": \"7\"}"), text(objects.objects().get(0).values()));
        assertEquals(text("{}"), text(objects.objects().get(1).values()));
        assertEquals("To review: locked = maybe (" + refused + "BOOLEAN); speed = fast (" + refused
                     + "REAL); color = red (" + ImportValues.NO_PARAMETER + ")",
                     comment(root, "objects", 0));
        assertTrue(comment(root, "objects", 1).startsWith("To review: points = 0 ("), comment(root, "objects", 1));
    }

    /**
     * An object of an entry of an object file, chosen by the value of a property, has the properties the schemas of
     * the traits of the file name, each under the id of the first trait that has it; the property of the entry is not
     * a value.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testObjectFile(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        ImportFixture.objects(root,
                              ImportFixture.object("body",
                                                   "box",
                                                   CELL_1_1,
                                                   "definition",
                                                   "string",
                                                   "\"crate\"",
                                                   "width",
                                                   "float",
                                                   "2.5",
                                                   "z",
                                                   "float",
                                                   "3.0",
                                                   "glow",
                                                   "bool",
                                                   "true"));

        final ImportReport report = importMap(root, TileMap.DEFAULT_TILE_SIZE);

        assertEquals(List.of(line(root, "object 0 body \"box\"", "glow = true (" + ImportValues.NO_PARAMETER + ")")),
                     report.review());
        assertEquals(List.of(new LevelObject(new ResourceKey(ImportFixture.CRATE), null, "box", 1.5, 1.5, json("""
            {"lionengine:collidable": {"width": 2.5}, "lionengine:depth": {"z": 3.0}}"""))),
                     objects(read(root, LEVEL)).objects());
    }

    /**
     * An object takes the first entry of its type whose property has its value, wherever the entry of its type alone
     * is in the table; else the first entry of its type alone; else none.
     */
    @Test
    void testMatch()
    {
        final LevelImport alone = new LevelImport("monster", null, null, null, "game:monster");
        final LevelImport second = new LevelImport("monster", null, null, null, "game:other");
        final LevelImport bat = new LevelImport("monster", "kind", "bat", null, "game:bat");
        final LevelImport rat = new LevelImport("monster", "kind", "rat", new ResourceKey("rat.json"), null);
        final List<LevelImport> imports = List.of(alone, second, bat, rat);

        assertSame(bat, ImportObjects.match(imports, source("monster", Map.of("kind", "bat"))));
        assertSame(rat, ImportObjects.match(imports, source("monster", Map.of("kind", "rat"))));
        assertSame(alone, ImportObjects.match(imports, source("monster", Map.of("kind", "cat"))));
        assertSame(alone, ImportObjects.match(imports, source("monster", Map.of())));
        assertNull(ImportObjects.match(imports, source("coin", Map.of("kind", "bat"))));
        assertNull(ImportObjects.match(List.of(bat), source("monster", Map.of())));
    }

    /**
     * Returns an object of a source.
     *
     * @param type The type.
     * @param properties The properties.
     * @return The object, a point at the origin.
     */
    private static SourceObject source(String type, Map<String, String> properties)
    {
        return new SourceObject(type, "", 0.0, 0.0, 0.0, 0.0, properties, Map.of(), Set.of());
    }

    /**
     * An object of no entry becomes a shape named after its type, else its name: a rectangle for an object of an
     * area, an ellipse included, else a point at its center; its properties and a name other than its type are left to
     * review; an object without a type and a name is left out. Positions and sizes are scaled by the tile size.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testShapes(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final int[] wide =
        {
            0, 8, 16, 8
        };
        ImportFixture.objects(root,
                              ImportFixture.object("spike", "trap", wide, "damage", "int", "2") + ", "
                                    + ImportFixture.object("spawn", "spawn", POINT)
                                    + ", "
                                    + ImportFixture.object("", "marker", POINT)
                                    + ", "
                                    + ImportFixture.object("", "", POINT)
                                    + ", "
                                    + ImportFixture.object("pool", "", CELL_1_1).replace("}", ", \"ellipse\": true}"));

        final ImportReport report = importMap(root, 2.0);

        assertEquals(List.of(line(root, "object 0 spike \"trap\"", "name = trap (" + ImportObjects.SHAPE_NAME + ")"),
                             line(root, "object 0 spike \"trap\"", "damage = 2 (" + ImportObjects.SHAPE + ")"),
                             line(root, "object 3", "no type and no name, left out")),
                     report.review());
        final Level level = read(root, LEVEL);
        assertEquals(2.0, level.tileSize());
        final ObjectLayer objects = objects(level);
        assertEquals(List.of(), objects.objects());
        assertEquals(List.of(new LevelShape("spike", LevelShape.Kind.RECTANGLE, List.of(0.0, 0.0, 4.0, 2.0)),
                             new LevelShape("spawn", LevelShape.Kind.POINT, List.of(4.0, 1.0)),
                             new LevelShape("marker", LevelShape.Kind.POINT, List.of(4.0, 1.0)),
                             new LevelShape("pool", LevelShape.Kind.RECTANGLE, List.of(2.0, 2.0, 2.0, 2.0))),
                     objects.shapes());
        assertEquals("To review: name = trap (" + ImportObjects.SHAPE_NAME + "); damage = 2 (" + ImportObjects.SHAPE
                     + ")",
                     comment(root, "shapes", 0));
    }

    /**
     * A map without objects gives a level of its tile layers alone, and the tile size given places them.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTilesOnly(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        ImportFixture.map(root, ImportFixture.GROUND + ", " + ImportFixture.GROUND.replace("ground", "decor"));

        final ImportReport report = importMap(root, 0.5);

        assertFalse(report.hasReview());
        final Level level = read(root, LEVEL);
        assertEquals(0.5, level.tileSize());
        assertEquals(2, level.layers().size());
        assertEquals("decor", level.layers().get(1).name());
        assertEquals(((TileLayer) level.layers().get(0)).tileset(), ((TileLayer) level.layers().get(1)).tileset());
    }

    /**
     * An LDtk level: its entities of an entry of the table are objects with their fields and array fields typed, a
     * reference to another entity left to review; the others are shapes.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLdtk(@TempDir Path folder) throws IOException
    {
        ImportFixture.copy(ImportFixture.EXAMPLES, folder, ImportFixture.EXAMPLES_ROOT + "/tilemap/ldtk");
        final Path root = folder.resolve(ImportFixture.EXAMPLES_ROOT);
        Files.createDirectories(root.resolve(OUT));
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addRoot(ImportFixture.EXAMPLES_ROOT);
        final Schema door = new Schema();
        door.bool("locked").description("Whether the door is locked.").defaultValue(Boolean.FALSE);
        door.real("speed").description("Speed.").min(0.0).defaultValue(Double.valueOf(1.0));
        door.text("path").description("Points of the path.").list().defaultValue(List.of());
        final Registry<String> kinds = new Registry<>();
        kinds.register(ImportFixture.DOOR, door, values -> ImportFixture.DOOR);
        registry.getLevels().setObjects(kinds);
        registry.getLevels().addImport(new LevelImport("Door", null, null, null, ImportFixture.DOOR));
        registry.getLevels().addImport(new LevelImport("Bat", null, null, null, ImportFixture.DOOR));
        final File cave = root.resolve("tilemap/ldtk/cave.ldtk").toFile();

        final ImportReport report = new LevelImporter(registry).importLevel(cave,
                                                                             "Cave",
                                                                             TileMap.DEFAULT_TILE_SIZE,
                                                                             root.resolve(OUT).toFile());

        assertEquals(root.resolve(OUT).resolve("Cave.json").toFile(), report.level());
        final String lever = cave.getPath() + ": object 3 Door: lever = 6c1f0a22-b4e2-11ef-8a3d-5f1c2b7e9d22 ("
                             + ImportValues.REFERENCE + ")";
        assertTrue(report.review().contains(lever), report.review().toString());
        final ObjectLayer objects = objects(read(root, "Cave.json"));
        assertEquals(text("{\"speed\": 1.5, \"path\": [\"3.5,5.5\", \"8.5,5.5\", \"8.5,3.5\"]}"),
                     text(objects.objects().get(0).values()));
        assertEquals(text("{\"locked\": true}"), text(objects.objects().get(1).values()));
        assertEquals(List.of("Start", "Lever", "Chest"), objects.shapes().stream().map(LevelShape::name).toList());
    }

    /**
     * An LDtk level whose layers have other grids, or two layers of one name, cannot be held by the format: refused,
     * nothing written.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLdtkRefused(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final Path big = root.resolve("images/big.png");
        assertTrue(ImageIO.write(new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", big.toFile()));
        final LevelImporter importer = new LevelImporter(ImportFixture.registry());
        final File out = root.resolve(OUT).toFile();
        final String[][] cases =
        {
            {
                layer("Small", 2, 1, 1) + ", " + layer("Large", 4, 2, 0), "Tile layers of different sizes: Small"
            },
            {
                layer("Wide", 4, 2, 1) + ", " + layer("Large", 4, 2, 0), "Tilesets of different cell sizes: Wide"
            },
            {
                layer("Large", 4, 2, 0) + ", " + layer("Large", 4, 2, 0),
                "Tile layer without a name, or two layers of one name: Large"
            }
        };
        for (final String[] refused : cases)
        {
            final File project = ImportFixture.write(root.resolve("levels/grids.ldtk"), """
                {"jsonVersion": "1.5.3", "worlds": [],
                 "defs": {"tilesets": [
                   {"uid": 1, "identifier": "Tiles", "relPath": "../images/tiles.png", "pxWid": 16, "pxHei": 8,
                    "tileGridSize": 8, "__cWid": 2, "__cHei": 1, "padding": 0, "spacing": 0},
                   {"uid": 2, "identifier": "Big", "relPath": "../images/big.png", "pxWid": 32, "pxHei": 16,
                    "tileGridSize": 16, "__cWid": 2, "__cHei": 1, "padding": 0, "spacing": 0}]},
                 "levels": [{"identifier": "Grids", "pxWid": 32, "pxHei": 16, "layerInstances": [LAYERS]}]}
                """.replace("LAYERS", refused[0]));

            final DefinitionException exception = assertThrows(DefinitionException.class,
                                                               () -> importer.importLevel(project, "Grids", 1.0, out));

            assertEquals(refused[1] + " (levels/grids.ldtk:0:0)", exception.getMessage());
            assertEquals(List.of(), ImportFixture.names(root.resolve(OUT)));
        }
    }

    /**
     * Returns a tiles layer of an LDtk level, without tiles.
     *
     * @param name The identifier of the layer.
     * @param columns The columns.
     * @param rows The rows.
     * @param tileset The tileset: {@code 0} of cells of 8 pixels, {@code 1} of 16 pixels.
     * @return The layer.
     */
    private static String layer(String name, int columns, int rows, int tileset)
    {
        return "{\"__identifier\": \"" + name + "\", \"__type\": \"Tiles\", \"__cWid\": " + columns
               + ", \"__cHei\": " + rows + ", \"__gridSize\": " + (tileset == 0 ? "8" : "16")
               + ", \"__tilesetDefUid\": " + (tileset + 1)
               + ", \"gridTiles\": [], \"autoLayerTiles\": [], \"entityInstances\": []}";
    }

    /**
     * The arguments refused.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testArguments(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, "");
        final File out = root.resolve(OUT).toFile();
        final LevelImporter importer = new LevelImporter(ImportFixture.registry());
        final double size = TileMap.DEFAULT_TILE_SIZE;
        final File ldtk = ImportFixture.write(root.resolve("levels/map.ldtk"), "{}");

        assertThrows(IllegalArgumentException.class, () -> new LevelImporter(null));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(null, null, size, out));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(map, null, size, null));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(map, null, 0.0, out));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(map, null, Double.NaN, out));
        assertThrows(IllegalArgumentException.class,
                     () -> importer.importLevel(map, null, Double.POSITIVE_INFINITY, out));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(map, "Level", size, out));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(ldtk, null, size, out));
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(ldtk, "", size, out));
        final File crate = root.resolve(ImportFixture.CRATE).toFile();
        final File none = root.resolve("levels/none.tmj").toFile();
        assertThrows(IllegalArgumentException.class, () -> importer.importLevel(crate, null, size, out));
        assertThrows(NoSuchFileException.class, () -> importer.importLevel(none, null, size, out));
        assertThrows(NoSuchFileException.class, () -> importer.importLevel(map, null, size, map));
        assertEquals(List.of(), ImportFixture.names(root.resolve(OUT)));
    }

    /**
     * A registry without the formats of the engine cannot check the files of an import: refused, nothing written.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWithoutEngineFormats(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, "");
        final EditorRegistry registry = new EditorRegistry();
        ImportFixture.register(registry);
        final LevelImporter importer = new LevelImporter(registry);
        final File out = root.resolve(OUT).toFile();

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> importer.importLevel(map, null, 1.0, out));

        assertTrue(exception.getMessage().startsWith("Format not registered"), exception.getMessage());
        assertEquals(List.of(), ImportFixture.names(root.resolve(OUT)));
    }

    /**
     * The report copies its lists and refuses {@code null}.
     */
    @Test
    void testReport()
    {
        final File level = new File("level.json");
        final List<File> written = List.of(level);
        final List<String> review = List.of();

        assertThrows(IllegalArgumentException.class, () -> new ImportReport(null, written, review));
        assertThrows(IllegalArgumentException.class, () -> new ImportReport(level, null, review));
        assertThrows(IllegalArgumentException.class, () -> new ImportReport(level, written, null));
        assertFalse(new ImportReport(level, written, List.of()).hasReview());
        assertTrue(new ImportReport(level, List.of(), List.of("line")).hasReview());
        assertEquals(written, new ImportReport(level, new ArrayList<>(written), List.of()).written());
    }

    /**
     * An isometric map gives a level of an isometric grid, its cells as those of a square map, a rectangle of the
     * ground a diamond on the image and a point where it is seen (REQ-MAP-028).
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testIsometric(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final String room = ImportFixture.object("room", "", new int[] {4, 0, 4, 4});
        final String coin = ImportFixture.object("coin", "", new int[] {4, 4, 0, 0});
        ImportFixture.map(root,
                          "\"orientation\": \"isometric\", \"tilewidth\": 8, \"tileheight\": 4",
                          ImportFixture.GROUND + ", " + ImportFixture.layer(room + ", " + coin));

        assertEquals(List.of(), importMap(root, 1.0).review());

        final Level level = read(root, LEVEL);
        assertEquals(LevelGrid.isometric(8, 4), level.grid());
        assertEquals(1, ((TileLayer) level.layers().get(0)).getTile(2, 1));
        assertEquals(List.of(new LevelShape("room",
                                            LevelShape.Kind.POLYGON,
                                            List.of(1.0, 0.75, 1.5, 0.5, 2.0, 0.75, 1.5, 1.0))),
                     objects(level).shapes());
        final LevelObject placed = objects(level).objects().get(0);
        assertEquals(1.0, placed.x());
        assertEquals(0.75, placed.y());
    }

    /**
     * The layer of the heights of a Tiled map gives the heights of the level, and no tile layer (REQ-MAP-030).
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testHeights(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final String heights = "{\"type\": \"tilelayer\", \"name\": \"heights\", \"data\": [0, 0, 2, 1, 0, 0],"
                               + " \"properties\": [{\"name\": \"heightStep\", \"type\": \"int\", \"value\": 6}]}";
        ImportFixture.map(root,
                          "\"orientation\": \"isometric\", \"tilewidth\": 8, \"tileheight\": 4",
                          ImportFixture.GROUND + ", " + heights);

        assertEquals(List.of(), importMap(root, 1.0).review());

        final Level level = read(root, LEVEL);
        assertEquals(1, level.layers().size());
        assertEquals(new TileHeights(3, 2, 6, new int[] {0, 0, 0, 0, 0, 1}), level.heights());
    }

    /**
     * A hexagonal map gives a level of a hexagonal grid, its rows counted from the bottom, its rectangles kept.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testHexagonal(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        ImportFixture.map(root,
                          "\"orientation\": \"hexagonal\", \"tilewidth\": 8, \"tileheight\": 8, \"hexsidelength\": 4,"
                                + " \"staggeraxis\": \"y\", \"staggerindex\": \"odd\"",
                          ImportFixture.GROUND + ", " + ImportFixture.layer(ImportFixture.object("room", "", POINT)));

        assertEquals(List.of(), importMap(root, 1.0).review());

        final Level level = read(root, LEVEL);
        assertEquals(LevelGrid.hexagonal(8, 8, 4, TileStagger.EVEN_ROWS), level.grid());
        assertEquals(List.of(new LevelShape("room", LevelShape.Kind.POINT, List.of(2.0, 0.25))),
                     objects(level).shapes());
        final ImportPlane plane = new ImportPlane(1.0, level.grid().createLayout(3, 2));
        assertEquals(new LevelShape("zone", LevelShape.Kind.RECTANGLE, List.of(1.0, 0.5, 2.0, 1.0)),
                     plane.toShape("zone",
                                   new SourceObject("zone", "", 1.0, 0.5, 2.0, 1.0, Map.of(), Map.of(), Set.of())));
    }
}
