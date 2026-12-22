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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JList;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelImport;

/**
 * What the tests of the level tab share: the meadow level of the examples copied into a folder with the files it
 * names, a level whose tileset has auto-tiling rules, the Tiled map of the hills of the examples and the registry of
 * its game, the rows of a list and the view of a tab painted with its overlay.
 */
final class LevelFiles
{
    /** The folder of the resources of the examples, from the folder of this module. */
    static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples");
    /** The key of the meadow level. */
    static final String MEADOW = "level/meadow.json";
    /** The key of the tileset of the meadow. */
    static final String MEADOW_TILESET = "tilemap/tileset/meadow.json";
    /** The key of the image of the tileset of the meadow. */
    static final String MEADOW_IMAGE = "tutorial/platformer/images/tiles.png";
    /** The height of the meadow, in meters. */
    static final double MEADOW_HEIGHT = 3.0;
    /** The scale of the meadow: the cells of its tileset are 32 pixels wide on tiles of one meter. */
    static final double MEADOW_PIXELS_PER_METER = 32.0;
    /** The key of the level of the auto-tiling. */
    static final String PATH = "auto/path.json";
    /** The key of the tileset of the auto-tiling. */
    static final String PATH_TILESET = "auto/tiles.json";
    /** The width of the level of the auto-tiling, in tiles. */
    static final int PATH_WIDTH = 6;
    /** The height of the level of the auto-tiling, in tiles. */
    static final int PATH_HEIGHT = 3;
    /** The Tiled map of the hills, copied at the root of a folder. */
    static final String HILLS = "hills.tmj";
    /** The level imported from the hills. */
    static final String HILLS_LEVEL = "hills.json";
    /** The object kind of the runner of the hills. */
    static final String RUNNER = "examples:runner";
    /** The folder of the hills in the examples. */
    private static final String HILLS_FOLDER = "composition/hills/";
    /** The files of the hills, from their folder in the examples. */
    private static final List<String> HILLS_FILES = List.of(HILLS, "hills.tsj", "tiles.png");
    /** The files the meadow level needs, from the examples. */
    private static final List<String> FILES = List.of(MEADOW,
                                                      MEADOW_TILESET,
                                                      MEADOW_IMAGE,
                                                      "editor/objects/crate.json",
                                                      "editor/particles/dust.json",
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png");
    /** The default time to finish a level, in seconds. */
    private static final int TIME_LIMIT = 120;
    /** The side of a tile of the tileset of the auto-tiling, in pixels. */
    private static final int CELL = 16;
    /** The tiles of the tileset of the auto-tiling. */
    private static final int TILES = 4;
    /** The colors of the tiles of the auto-tiling. */
    private static final Color[] COLORS =
    {
        Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW
    };
    /** The tileset of the auto-tiling: four tiles of 16 pixels and its rules. */
    private static final String PATH_TILESET_TEXT = """
        {
          "format": "lionengine.tileset",
          "version": 1,
          "image": "auto/tiles.png",
          "cellWidth": 16,
          "cellHeight": 16,
          "columns": 4,
          "rows": 1,
          "autoTileRules": "auto/rules.json"
        }
        """;
    /**
     * The rules of the auto-tiling, on the four sides (care 85): alone 0, a neighbor east 1, west 2, both 3; north 1,
     * east 4, south 16, west 64, a neighbor outside the level counted.
     */
    private static final String RULES_TEXT = """
        {
          "format": "lionengine.autotile",
          "version": 1,
          "rules": [
            {"neighbors": 0, "care": 85, "tile": 0},
            {"neighbors": 4, "care": 85, "tile": 1},
            {"neighbors": 64, "care": 85, "tile": 2},
            {"neighbors": 68, "care": 85, "tile": 3}
          ]
        }
        """;
    /** The level of the auto-tiling: one empty tile layer of 6 by 3 cells. */
    private static final String PATH_TEXT = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 6,
          "height": 3,
          "layers": [
            {
              "name": "path",
              "tileset": "auto/tiles.json",
              "rows": [
                ". . . . . .",
                ". . . . . .",
                ". . . . . ."
              ]
            }
          ]
        }
        """;

    /**
     * Returns a registry filled with the extension of the engine modules and the game data of the meadow, as the
     * launcher of the examples gives them: the object kind of its coins with the schema of their values, the schema of
     * its level properties, and the scale its tiles meet its objects at ({@link #MEADOW_PIXELS_PER_METER}).
     *
     * @return The registry.
     */
    static EditorRegistry registry()
    {
        final EditorRegistry registry = Projects.engine();
        final Schema coin = new Schema();
        coin.integer("points").description("Points given when taken.").min(Integer.valueOf(1)).defaultValue(Integer.valueOf(1));
        final Registry<Object> kinds = new Registry<>();
        kinds.register("examples:coin", coin, LevelFiles::notBuilt);
        registry.getLevels().setObjects(kinds);
        final Schema properties = new Schema();
        properties.integer("timeLimit")
                  .description("Time to finish the level.")
                  .min(Integer.valueOf(1))
                  .defaultValue(Integer.valueOf(TIME_LIMIT));
        registry.getLevels().setProperties(properties);
        registry.setPixelsPerMeter(MEADOW_PIXELS_PER_METER);
        return registry;
    }

    /**
     * Returns a registry filled with the extension of the engine modules and the game data of the hills, as the game of
     * the import example gives them: its object kind {@value #RUNNER} with the schema of its values, and its import
     * table, the Tiled objects of type {@code player} imported as runners.
     *
     * @return The registry.
     */
    static EditorRegistry hillsRegistry()
    {
        final EditorRegistry registry = Projects.engine();
        final Schema runner = new Schema();
        runner.real("speed").description("Speed of the run.").min(0.0).defaultValue(Double.valueOf(1.0));
        final Registry<Object> kinds = new Registry<>();
        kinds.register(RUNNER, runner, LevelFiles::notBuilt);
        registry.getLevels().setObjects(kinds);
        registry.getLevels().addImport(new LevelImport("player", null, null, null, RUNNER));
        return registry;
    }

    /**
     * Copies the Tiled map of the hills of the examples, its tileset and its image, at the root of a folder.
     *
     * @param folder The folder receiving them.
     * @return The map of the copy.
     * @throws IOException If a file cannot be copied.
     */
    static File copyHills(Path folder) throws IOException
    {
        Files.createDirectories(folder);
        for (final String name : HILLS_FILES)
        {
            Files.copy(new File(EXAMPLES, HILLS_FOLDER + name).toPath(), folder.resolve(name));
        }
        return Projects.getFile(folder, HILLS);
    }

    /**
     * Copies the meadow level of the examples into a folder, with the files it names at their keys.
     *
     * @param folder The folder receiving them, the resource root of the level.
     * @return The level file of the copy.
     * @throws IOException If a file cannot be copied.
     */
    static File copyMeadow(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            final Path target = folder.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        return Projects.getFile(folder, MEADOW);
    }

    /**
     * Writes the level of the auto-tiling into a folder: its tileset, its image and its rules.
     *
     * @param folder The folder receiving them, the resource root of the level.
     * @return The level file.
     * @throws IOException If a file cannot be written.
     */
    static File writePath(Path folder) throws IOException
    {
        final Path auto = folder.resolve("auto");
        Files.createDirectories(auto);
        final BufferedImage image = new BufferedImage(CELL * TILES, CELL, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        for (int i = 0; i < TILES; i++)
        {
            g.setColor(COLORS[i]);
            g.fillRect(i * CELL, 0, CELL, CELL);
        }
        g.dispose();
        ImageIO.write(image, "png", auto.resolve("tiles.png").toFile());
        Files.writeString(folder.resolve(PATH_TILESET), PATH_TILESET_TEXT, StandardCharsets.UTF_8);
        Files.writeString(auto.resolve("rules.json"), RULES_TEXT, StandardCharsets.UTF_8);
        Files.writeString(folder.resolve(PATH), PATH_TEXT, StandardCharsets.UTF_8);
        return Projects.getFile(folder, PATH);
    }

    /**
     * Returns the rows of a list.
     *
     * @param list The list.
     * @return Its values, from the top.
     */
    static List<String> rows(JList<String> list)
    {
        final List<String> rows = new ArrayList<>();
        for (int i = 0; i < list.getModel().getSize(); i++)
        {
            rows.add(list.getModel().getElementAt(i));
        }
        return rows;
    }

    /**
     * Paints the layer of the view of a tab, with its overlay, into an image.
     *
     * @param tab The tab.
     * @return The image, of the size of the view.
     */
    static BufferedImage paint(LevelTab tab)
    {
        final JComponent layer = (JComponent) tab.getView().getParent();
        layer.setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        layer.doLayout();
        final BufferedImage image = new BufferedImage(LevelTabTest.WIDTH,
                                                      LevelTabTest.HEIGHT,
                                                      BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        try
        {
            layer.paint(g);
        }
        finally
        {
            g.dispose();
        }
        return image;
    }

    /**
     * The factory of the coins, never called by the editor.
     *
     * @param values The values of a coin.
     * @return Never.
     * @throws UnsupportedOperationException Always.
     */
    private static Object notBuilt(Configuration values)
    {
        throw new UnsupportedOperationException("Not built by the editor");
    }

    /**
     * Private constructor.
     */
    private LevelFiles()
    {
        throw new UnsupportedOperationException();
    }
}
