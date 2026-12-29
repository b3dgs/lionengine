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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The files of the import tests (level-format.md, "Import of Tiled and LDtk"): a test game under its resource root
 * {@value #ROOT}, an image of two tiles of {@value #CELL} pixels, the Tiled tileset {@value #TILESET} over it, an
 * object file {@value #CRATE} of engine traits and Tiled maps of three by two cells written from their layers; its
 * extension, with object kinds and an import table; and the copy of the source files of the examples and the showcase
 * games.
 */
final class ImportFixture
{
    /** The resource root of the test game. */
    static final String ROOT = "com/game";
    /** Side of a tile of the test image, in pixels. */
    static final int CELL = 8;
    /** The Tiled tileset, in the root. */
    static final String TILESET = "levels/tiles.tsj";
    /** The object file of a crate, in the root. */
    static final String CRATE = "objects/crate.json";
    /** The map of the tests, in the root. */
    static final String MAP = "levels/map.tmj";
    /** The registry id of a coin, of an integer {@code points} from {@code 1}. */
    static final String COIN = "game:coin";
    /** The registry id of a door: {@code locked}, {@code label}, {@code speed} and the list {@code keys}. */
    static final String DOOR = "game:door";
    /** The registry id of a sign, of a required {@code text}. */
    static final String SIGN = "game:sign";
    /** The tile layer of the maps, three by two cells: the bottom row {@code 0 1 .}, the top one {@code . . 1}. */
    static final String GROUND = """
        {"id": 1, "name": "ground", "type": "tilelayer", "x": 0, "y": 0, "width": 3, "height": 2,
         "data": [0, 0, 2, 1, 2, 0]}""";
    /** The folder of the examples resources. */
    static final Path EXAMPLES = Path.of("..", "lionengine-examples", "src", "main", "resources");
    /** The folder of the showcase resources. */
    static final Path SHOWCASE = Path.of("..", "lionengine-showcase", "src", "main", "resources");
    /** The resource root of the examples. */
    static final String EXAMPLES_ROOT = ExamplesGame.ROOT;
    /** The resource root of the showcase games, followed by the name of a game. */
    static final String SHOWCASE_ROOT = "com/b3dgs/lionengine/showcase/";

    /** The Tiled tileset of two tiles over {@code images/tiles.png}, the second solid. */
    private static final String TSJ = """
        {"type": "tileset", "name": "tiles", "image": "../images/tiles.png", "imagewidth": 16, "imageheight": 8,
         "tilewidth": 8, "tileheight": 8, "columns": 2, "tilecount": 2,
         "tiles": [{"id": 1, "properties": [{"name": "collision", "type": "string", "value": "solid"}]}]}""";
    /** The crate: a collidable box and a depth. */
    private static final String CRATE_FILE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:collidable": {"width": 1.0, "height": 1.0},
            "lionengine:depth": {}
          }
        }
        """;

    /**
     * Writes a file.
     *
     * @param file The file.
     * @param text The content.
     * @return The file.
     * @throws IOException If the file cannot be written.
     */
    static File write(Path file, String text) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file.toFile();
    }

    /**
     * Writes the files of the test game under its root: the image, the tileset and the crate.
     *
     * @param folder The project folder, which holds the root.
     * @return The root folder.
     * @throws IOException If a file cannot be written.
     */
    static Path game(Path folder) throws IOException
    {
        final Path root = folder.resolve(ROOT);
        final Path image = root.resolve("images/tiles.png");
        Files.createDirectories(image.getParent());
        assertTrue(ImageIO.write(new BufferedImage(CELL + CELL, CELL, BufferedImage.TYPE_INT_ARGB),
                                 "png",
                                 image.toFile()));
        write(root.resolve(TILESET), TSJ);
        write(root.resolve(CRATE), CRATE_FILE);
        Files.createDirectories(root.resolve("out"));
        return root;
    }

    /**
     * Writes the Tiled map of the tests, three by two cells over the tileset.
     *
     * @param root The root folder of the game.
     * @param layers The layers, JSON objects separated by commas.
     * @return The map file.
     * @throws IOException If the file cannot be written.
     */
    static File map(Path root, String layers) throws IOException
    {
        return map(root, "\"orientation\": \"orthogonal\", \"tilewidth\": 8, \"tileheight\": 8", layers);
    }

    /**
     * Writes a Tiled map of three by two cells over the tileset, of any shape.
     *
     * @param root The root folder of the game.
     * @param grid The members of its grid: its orientation, the size of its cells and its stagger.
     * @param layers The layers, JSON objects separated by commas.
     * @return The map file.
     * @throws IOException If the file cannot be written.
     */
    static File map(Path root, String grid, String layers) throws IOException
    {
        return write(root.resolve(MAP), """
            {"type": "map", GRID, "infinite": false, "width": 3, "height": 2,
             "tilesets": [{"firstgid": 1, "source": "tiles.tsj"}],
             "layers": [LAYERS]}""".replace("GRID", grid).replace("LAYERS", layers));
    }

    /**
     * Writes the Tiled map of the tests with {@link #GROUND} and an object layer.
     *
     * @param root The root folder of the game.
     * @param objects The objects, JSON objects separated by commas.
     * @return The map file.
     * @throws IOException If the file cannot be written.
     */
    static File objects(Path root, String objects) throws IOException
    {
        return map(root, GROUND + ", " + layer(objects));
    }

    /**
     * Returns an object layer.
     *
     * @param objects The objects, JSON objects separated by commas.
     * @return The layer.
     */
    static String layer(String objects)
    {
        return "{\"id\": 2, \"name\": \"things\", \"type\": \"objectgroup\", \"objects\": [" + objects + "]}";
    }

    /**
     * Returns a Tiled object.
     *
     * @param type The type.
     * @param name The name.
     * @param bounds The left edge, the top edge (Y down), the width and the height, in pixels.
     * @param properties The properties, each {@code name}, {@code type} and value as JSON, in a row.
     * @return The object.
     */
    static String object(String type, String name, int[] bounds, String... properties)
    {
        final List<String> members = new ArrayList<>();
        for (int i = 0; i + 2 < properties.length; i += 3)
        {
            members.add("{\"name\": \"" + properties[i] + "\", \"type\": \"" + properties[i + 1] + "\", \"value\": "
                        + properties[i + 2] + "}");
        }
        return "{\"name\": \"" + name + "\", \"type\": \"" + type + "\", \"x\": " + bounds[0] + ", \"y\": " + bounds[1]
               + ", \"width\": " + bounds[2] + ", \"height\": " + bounds[3] + ", \"properties\": ["
               + String.join(", ", members) + "]}";
    }

    /**
     * The extension of the test game: its root, its object kinds {@value #COIN}, {@value #DOOR} and {@value #SIGN},
     * and its import table: {@code coin} a coin, {@code door} a door, {@code sign} a sign, {@code body} whose
     * {@code definition} is {@code crate} the crate.
     *
     * @param registry The registry.
     */
    static void register(EditorRegistry registry)
    {
        registry.addRoot(ROOT);
        final Schema coin = new Schema();
        coin.integer("points").description("Points given when taken.").min(1).defaultValue(Integer.valueOf(1));
        final Schema door = new Schema();
        door.bool("locked").description("Whether the door is locked.").defaultValue(Boolean.FALSE);
        door.text("label").description("Label of the door.").defaultValue("");
        door.real("speed").description("Opening speed.").min(0.0).defaultValue(Double.valueOf(1.0));
        door.integer("keys").description("Keys opening the door.").list().defaultValue(List.of());
        final Schema sign = new Schema();
        sign.text("text").description("Text of the sign.").required();
        final Registry<String> kinds = new Registry<>();
        kinds.register(COIN, coin, values -> COIN);
        kinds.register(DOOR, door, values -> DOOR);
        kinds.register(SIGN, sign, values -> SIGN);
        registry.getLevels().setObjects(kinds);
        registry.getLevels().addImport(new LevelImport("coin", null, null, null, COIN));
        registry.getLevels().addImport(new LevelImport("door", null, null, null, DOOR));
        registry.getLevels().addImport(new LevelImport("sign", null, null, null, SIGN));
        registry.getLevels().addImport(new LevelImport("body", "definition", "crate", new ResourceKey(CRATE), null));
    }

    /**
     * Returns a registry with the engine extension and the extension of the test game.
     *
     * @return The registry.
     */
    static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        register(registry);
        return registry;
    }

    /**
     * Copies files of a resource tree, keeping their paths.
     *
     * @param tree The resource tree.
     * @param folder The folder receiving the copies.
     * @param paths The paths of the files in the tree, or of folders whose files are copied.
     * @throws IOException If a file cannot be copied.
     */
    static void copy(Path tree, Path folder, String... paths) throws IOException
    {
        for (final String path : paths)
        {
            final Path source = tree.resolve(path);
            final List<Path> files;
            if (Files.isDirectory(source))
            {
                try (Stream<Path> listed = Files.list(source))
                {
                    files = listed.filter(Files::isRegularFile).toList();
                }
            }
            else
            {
                files = List.of(source);
            }
            for (final Path file : files)
            {
                final Path target = folder.resolve(tree.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
    }

    /**
     * Lists the files of a folder.
     *
     * @param folder The folder.
     * @return The names of its files, sorted.
     * @throws IOException If the folder cannot be listed.
     */
    static List<String> names(Path folder) throws IOException
    {
        try (Stream<Path> listed = Files.list(folder))
        {
            return listed.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    /**
     * Private constructor.
     */
    private ImportFixture()
    {
        throw new UnsupportedOperationException();
    }
}
