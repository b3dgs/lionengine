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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the formats whose reader reads what the game gives, through the command {@code validate}: the sprite
 * sheets (their image found in the resource root of the game, decoded by the engine or by ImageIO), the bindings (the
 * actions of the game) and the auto-tiling rules (the tile count of their tileset) (REQ-EDIT-010, ADR-0334 decision 5,
 * editor-command-line.md, "Formats and traits of the engine").
 */
final class GameFormatsTest
{
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The resource root of the test game. */
    private static final String ROOT = "com/game";
    /** Side of the test images, in pixels: two cells of 8 by 8 pixels side by side. */
    private static final int CELL = 8;
    /** A sheet of two cells, its image named by the placeholder {@code IMAGE}. */
    private static final String SHEET = """
        {
          "format": "lionengine.sheet",
          "version": 1,
          "image": "IMAGE",
          "cellWidth": 8,
          "cellHeight": 8,
          "animations": {"idle": {"frames": [0, 1], "frameDuration": 0.1, "loop": "loop"}}
        }
        """;
    /** A bindings file of the actions jump and move. */
    private static final String BINDINGS = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {"jump": ["KEY_SPACE"], "move": ["-KEY_LEFT", "KEY_RIGHT"]}
        }
        """;
    /** An auto-tiling rules file whose rules give the tiles 0 and the placeholder {@code TILE}. */
    private static final String RULES = """
        {
          "format": "lionengine.autotile",
          "version": 1,
          "rules": [{"neighbors": 0, "care": 0, "tile": 0}, {"neighbors": 255, "care": 255, "tile": TILE}]
        }
        """;
    /** The key of the rules file in its root. */
    private static final String RULES_KEY = "levels/ground.autotile";
    /** The tile count of the tileset of the rules. */
    private static final int TILE_COUNT = 4;
    /** The summary of one file validated. */
    private static final String ONE_VALID = "Checked 1 files: 1 validated, 0 with errors, 0 skipped.\n";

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
     * Writes an image of two cells.
     *
     * @param folder The folder.
     * @param name The file name, with its sub-folders.
     * @param type The ImageIO format name.
     * @throws IOException If the image cannot be written.
     */
    private static void image(Path folder, String name, String type) throws IOException
    {
        final Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        final BufferedImage image = new BufferedImage(CELL + CELL, CELL, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(image, type, file.toFile()));
    }

    /**
     * Runs the command with the engine extension and the extension of the test game.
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
     * Test sprite sheets under the resource root of the game, their images decoded by the engine (PNG) and by ImageIO
     * (JPEG, BMP): validated.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSheets(@TempDir Path folder) throws IOException
    {
        final Path game = folder.resolve(ROOT);
        image(game, "images/hero.png", "png");
        image(game, "images/sky.jpg", "jpg");
        image(game, "images/wall.bmp", "bmp");
        write(game, "sheets/hero.json", SHEET.replace("IMAGE", "images/hero.png"));
        write(game, "sheets/sky.json", SHEET.replace("IMAGE", "images/sky.jpg"));
        write(game, "sheets/wall.json", SHEET.replace("IMAGE", "images/wall.bmp"));

        final Launch launch = run(registry -> registry.addRoot(ROOT), folder.toString());

        assertEquals("", launch.err());
        assertEquals("Checked 3 files: 3 validated, 0 with errors, 0 skipped.\n", launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test the errors of a sprite sheet: an image not found outside the resource root, an image that is not one, both
     * located at the member {@code image}; a frame outside the image, reported by the engine.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSheetErrors(@TempDir Path folder) throws IOException
    {
        final Path game = folder.resolve(ROOT);
        image(game, "images/hero.png", "png");
        write(game, "images/broken.png", "Not an image.");
        final File missing = write(game, "sheets/hero.json", SHEET.replace("IMAGE", "images/hero.png"));
        final File broken = write(game, "broken.json", SHEET.replace("IMAGE", "images/broken.png"));
        final File frame = write(game, "frame.json", SHEET.replace("IMAGE", "images/hero.png").replace("1]", "2]"));

        final Launch outside = run(registry ->
        {
            // No resource root: the image key is read from the folder of the file.
        }, missing.getPath());
        final Launch errors = run(registry -> registry.addRoot(ROOT), broken.getPath(), frame.getPath());

        assertTrue(outside.out().startsWith(missing.getPath() + ":4:12: "), outside.out());
        assertTrue(outside.out().contains("(path $.image, parameter image)"), outside.out());
        assertEquals(CommandLine.INVALID, outside.code());
        assertTrue(errors.out().startsWith(broken.getPath() + ":4:12: "), errors.out());
        assertTrue(errors.out().contains("\n" + frame.getPath() + ":"), errors.out());
        assertTrue(errors.out().endsWith("Checked 2 files: 2 validated, 2 with errors, 0 skipped.\n"), errors.out());
    }

    /**
     * Test a bindings file: validated for the actions of the game; without them, its first action is not declared.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testBindings(@TempDir Path folder) throws IOException
    {
        final File file = write(folder, "bindings.json", BINDINGS);
        final EditorExtension game = registry ->
        {
            registry.addAction(new Action(0, "jump", ActionKind.DIGITAL));
            registry.addAction(new Action(1, "move", ActionKind.ANALOG));
        };

        final Launch valid = run(game, file.getPath());
        final Launch engine = Launch.engine(VALIDATE, file.getPath());

        assertEquals(ONE_VALID, valid.out());
        assertEquals(CommandLine.SUCCESS, valid.code());
        assertTrue(engine.out().contains("Action not declared by the game"), engine.out());
        assertEquals(CommandLine.INVALID, engine.code());
    }

    /**
     * Test an auto-tiling rules file, named on the command line: validated for the tile count the game gives; a tile
     * outside it is an error, and so is a file without tile count.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRules(@TempDir Path folder) throws IOException
    {
        final Path game = folder.resolve(ROOT);
        final File valid = write(game, RULES_KEY, RULES.replace("TILE", "3"));
        final File outside = write(game, "levels/outside.autotile", RULES.replace("TILE", "4"));
        final EditorExtension extension = registry ->
        {
            registry.addRoot(ROOT);
            registry.addTileCount(new ResourceKey(RULES_KEY), TILE_COUNT);
            registry.addTileCount(new ResourceKey("levels/outside.autotile"), TILE_COUNT);
        };

        final Launch checked = run(extension, valid.getPath());
        final Launch tile = run(extension, outside.getPath());
        final Launch engine = Launch.engine(VALIDATE, valid.getPath());

        assertEquals(ONE_VALID, checked.out());
        assertTrue(tile.out().contains("Tile outside the tileset: 4 (tiles: 4)"), tile.out());
        assertEquals(CommandLine.INVALID, tile.code());
        assertEquals(valid.getPath() + ":1:1: " + RulesReader.ERROR_NO_TILE_COUNT + "ground.autotile (path $)\n"
                     + "Checked 1 files: 1 validated, 1 with errors, 0 skipped.\n",
                     engine.out());
    }
}
