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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the tileset and level formats in the editor, through the command {@code validate} and an edit document
 * (level-format.md, "Reading and writing" and "Game data of the editor", ADR-0384, REQ-EDIT-003, REQ-EDIT-010): a
 * tileset read with its image, a level read with its tileset files, the schema of the level properties and the check of
 * the values of its objects over the game data of the launcher, each error at its line and path.
 */
final class LevelFormatsTest
{
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The resource root of the test game. */
    private static final String ROOT = "com/game";
    /** The registry id of a coin. */
    private static final String COIN = "game:coin";
    /** Side of a tile of the test image, in pixels: two tiles side by side. */
    private static final int CELL = 8;
    /** The key of the tileset file. */
    private static final String TILESET_KEY = "levels/tiles.json";
    /** The key of the level file. */
    private static final String LEVEL_KEY = "levels/meadow.json";
    /** A tileset of two tiles over {@code images/tiles.png}, the second solid. */
    private static final String TILESET = """
        {
          "format": "lionengine.tileset",
          "version": 1,
          "image": "images/tiles.png",
          "cellWidth": 8,
          "cellHeight": 8,
          "columns": 2,
          "rows": 1,
          "tiles": [{"tile": 1, "collision": "solid"}]
        }
        """;
    /** A crate, an object definition file of engine traits. */
    private static final String CRATE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {"lionengine:collidable": {"width": 1.0, "height": 1.0}}
        }
        """;
    /** A level of two cells over {@link #TILESET}, a crate and a coin of {@code POINTS} points. */
    private static final String LEVEL = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 2,
          "height": 1,
          "layers": [
            {"name": "ground", "tileset": "levels/tiles.json", "rows": ["0 1"]},
            {"name": "things", "objects": [
              {"file": "objects/crate.json", "x": 0.5, "y": 1.0},
              {"id": "game:coin", "x": 1.5, "y": 1.0, "values": {
                "points": POINTS
              }}
            ]}
          ],
          "properties": {"timeLimit": 30}
        }
        """;
    /** The summary of the three files of the project, validated. */
    private static final String VALID = "Checked 3 files: 3 validated, 0 with errors, 0 skipped.\n";

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name The file name, with its sub-folders.
     * @param text The content.
     * @return The file.
     * @throws IOException If the file cannot be written.
     */
    private static File write(Path folder, String name, String text) throws IOException
    {
        final Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file.toFile();
    }

    /**
     * Writes the project of the test game under its resource root: the image of two tiles, the tileset, the crate and
     * the level.
     *
     * @param folder The project folder.
     * @param level The content of the level file.
     * @return The level file.
     * @throws IOException If a file cannot be written.
     */
    private static File project(Path folder, String level) throws IOException
    {
        final Path game = folder.resolve(ROOT);
        final Path image = game.resolve("images/tiles.png");
        Files.createDirectories(image.getParent());
        assertTrue(ImageIO.write(new BufferedImage(CELL + CELL, CELL, BufferedImage.TYPE_INT_ARGB),
                                 "png",
                                 image.toFile()));
        write(game, TILESET_KEY, TILESET);
        write(game, "objects/crate.json", CRATE);
        return write(game, LEVEL_KEY, level);
    }

    /**
     * The extension of the test game: its resource root, the schema of its level properties and its object kind
     * {@value #COIN} with the schema of its points.
     *
     * @param registry The registry.
     */
    private static void game(EditorRegistry registry)
    {
        registry.addRoot(ROOT);
        final Schema properties = new Schema();
        properties.integer("timeLimit").description("Time to finish the level.").min(1).defaultValue(Integer.valueOf(60));
        registry.getLevels().setProperties(properties);
        final Schema coin = new Schema();
        coin.integer("points").description("Points given when taken.").min(1).defaultValue(Integer.valueOf(1));
        final Registry<String> kinds = new Registry<>();
        kinds.register(COIN, coin, values ->
        {
            throw new UnsupportedOperationException("The editor calls no factory");
        });
        registry.getLevels().setObjects(kinds);
    }

    /**
     * Runs the command with the engine extension and an extension.
     *
     * @param extension The extension of the game.
     * @param paths The paths to validate.
     * @return The result.
     */
    private static Launch run(EditorExtension extension, String... paths)
    {
        final String[] args = new String[paths.length + 1];
        args[0] = VALIDATE;
        System.arraycopy(paths, 0, args, 1, paths.length);
        return Launch.run(args, new EngineExtension(), extension);
    }

    /**
     * Returns the line of a text holding a part.
     *
     * @param text The text.
     * @param part The part.
     * @return The line, from {@code 1}.
     */
    private static int line(String text, String part)
    {
        final List<String> lines = text.lines().toList();
        int index = 0;
        while (!lines.get(index).contains(part))
        {
            index++;
        }
        return index + 1;
    }

    /**
     * Test a tileset, a level and an object file of a game under its resource root, with the game data of its levels:
     * the three validated, no factory of the game called.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValid(@TempDir Path folder) throws IOException
    {
        project(folder, LEVEL.replace("POINTS", "5"));

        final Launch launch = run(LevelFormatsTest::game, folder.toString());

        assertEquals("", launch.err());
        assertEquals(VALID, launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test a wrong value of an object of a registry id: refused at its line and path in the level file, by the schema
     * of the object kind the game gives.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWrongValue(@TempDir Path folder) throws IOException
    {
        final String text = LEVEL.replace("POINTS", "0");
        final File level = project(folder, text);

        final Launch launch = run(LevelFormatsTest::game, folder.toString());

        final String prefix = level.getPath() + ":" + line(text, "\"points\"") + ":";
        assertTrue(launch.out().startsWith(prefix), launch.out());
        assertTrue(launch.out().contains("path $.layers[1].objects[1].values.points"), launch.out());
        assertTrue(launch.out().endsWith("Checked 3 files: 3 validated, 1 with errors, 0 skipped.\n"), launch.out());
        assertEquals(CommandLine.INVALID, launch.code());
    }

    /**
     * Test a level without the game data of its game: the registry id of its coin is not an object kind, refused at
     * its {@code id}; without the object kind, its level properties are refused.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWithoutGameData(@TempDir Path folder) throws IOException
    {
        final String text = LEVEL.replace("POINTS", "5");
        final File level = project(folder, text);
        final File properties = write(folder.resolve(ROOT),
                                      "levels/properties.json",
                                      text.replace("{\"file\": \"objects/crate.json\", \"x\": 0.5, \"y\": 1.0},", "")
                                          .replace("\"id\": \"game:coin\", ", "\"file\": \"objects/crate.json\", ")
                                          .replace("\"points\": 5", "\"lionengine:collidable\": {\"width\": 2.0}"));

        final Launch launch = run(registry -> registry.addRoot(ROOT), level.getPath(), properties.getPath());

        final String id = level.getPath() + ":" + line(text, "game:coin") + ":";
        assertTrue(launch.out().startsWith(id), launch.out());
        assertTrue(launch.out().contains("Unknown object kind: game:coin (path $.layers[1].objects[1].id"),
                   launch.out());
        assertTrue(launch.out().contains("\n" + properties.getPath() + ":"), launch.out());
        assertTrue(launch.out().contains("path $.properties.timeLimit"), launch.out());
        assertEquals(CommandLine.INVALID, launch.code());
    }

    /**
     * Test a level whose tileset file is missing, refused at the {@code tileset} of its layer; and a tile outside its
     * tileset, refused at its row.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTiles(@TempDir Path folder) throws IOException
    {
        final String valid = LEVEL.replace("POINTS", "5");
        project(folder, valid);
        final Path game = folder.resolve(ROOT);
        final File missing = write(game, "levels/missing.json", valid.replace(TILESET_KEY, "levels/none.json"));
        final File outside = write(game, "levels/outside.json", valid.replace("\"0 1\"", "\"0 2\""));

        final Launch launch = run(LevelFormatsTest::game, missing.getPath(), outside.getPath());

        final int layer = line(valid, TILESET_KEY);
        assertTrue(launch.out().startsWith(missing.getPath() + ":" + layer + ":"), launch.out());
        assertTrue(launch.out().contains("MISSING: levels/none.json (path $.layers[0].tileset, parameter tileset)"),
                   launch.out());
        assertTrue(launch.out().contains("\n" + outside.getPath() + ":" + layer + ":"), launch.out());
        assertTrue(launch.out().contains("path $.layers[0].rows[0]"), launch.out());
        assertTrue(launch.out().endsWith("Checked 2 files: 2 validated, 2 with errors, 0 skipped.\n"), launch.out());
    }

    /**
     * Test the errors of a tileset file: an image missing at {@code image}, a rules file missing at
     * {@code autoTileRules}, a tile outside the tileset at its place.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTilesetErrors(@TempDir Path folder) throws IOException
    {
        project(folder, LEVEL.replace("POINTS", "5"));
        final Path game = folder.resolve(ROOT);
        final File image = write(game, "levels/image.json", TILESET.replace("tiles.png", "none.png"));
        final File rules = write(game,
                                 "levels/rules.json",
                                 TILESET.replace("\"rows\": 1,", "\"rows\": 1,\n  \"autoTileRules\": \"levels/none\","));
        final File tile = write(game, "levels/tile.json", TILESET.replace("\"tile\": 1", "\"tile\": 2"));

        final Launch launch = run(LevelFormatsTest::game, image.getPath(), rules.getPath(), tile.getPath());

        assertTrue(launch.out().startsWith(image.getPath() + ":" + line(TILESET, "image") + ":"), launch.out());
        assertTrue(launch.out().contains("MISSING: images/none.png (path $.image, parameter image)"), launch.out());
        assertTrue(launch.out().contains("MISSING: levels/none (path $.autoTileRules, parameter autoTileRules)"),
                   launch.out());
        assertTrue(launch.out().contains("\n" + tile.getPath() + ":" + line(TILESET, "\"tiles\"") + ":"),
                   launch.out());
        assertTrue(launch.out().endsWith("Checked 3 files: 3 validated, 3 with errors, 0 skipped.\n"), launch.out());
    }

    /**
     * Test a level opened as an edit document with the edit format of the registry: a group setting a wrong value is
     * refused by the check of the format, the document unchanged; a group setting a right one is applied.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testEditDocument(@TempDir Path folder) throws IOException
    {
        final File file = project(folder, LEVEL.replace("POINTS", "5"));
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        game(registry);
        final EditFormat format = registry.getEditFormat(LevelReader.FORMAT);
        final Resources resources = new Resources(new FileProvider(folder.resolve(ROOT).toFile()));
        final EditDocument document = EditDocument.open(Files.readAllBytes(file.toPath()),
                                                        new ResourceKey(LEVEL_KEY),
                                                        format,
                                                        resources);
        final String points = "/layers/1/objects/1/values/points";
        final OperationGroup wrong = new OperationGroup(List.of(Operation.replace(points, 0L)), "points");
        final OperationGroup right = new OperationGroup(List.of(Operation.replace(points, 7L)), "points");

        assertThrows(DefinitionException.class, () -> document.apply(wrong));
        assertEquals(0, document.getRevision());

        document.apply(right);

        assertEquals(1, document.getRevision());
        assertEquals(7, document.getRoot().asObject().get("layers").asArray().get(1).asObject().get("objects").asArray()
                                .get(1).asObject().get("values").asObject().get("points").asInt());
    }
}
