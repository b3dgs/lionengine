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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.LdtkLevel;
import com.b3dgs.lionengine.tilemap.LdtkMapLoader;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * Integration test of the importers over the Tiled and LDtk files of {@code examples} and the maps of the three
 * showcase games (REQ-EDIT-008, REQ-EDIT-010, level-format.md batch 7, acceptance): each map imported into a folder of
 * its resource root, the level read back by the engine reader and its maps created by {@link LevelMaps} equal, cell by
 * cell, to those the loader of the engine gives from the source, with the same tiles (collision, slopes, animation,
 * rules file); the files written clean for {@code validate}. The source files are copied into a temporary folder under
 * their resource root, so that nothing is written into the modules.
 */
final class ImportedLevelsTest
{
    /** The folder of the imported files, in the resource root. */
    private static final String OUT = "imported";
    /** The tile size given to the imports. */
    private static final double TILE_SIZE = TileMap.DEFAULT_TILE_SIZE;

    /**
     * Returns the extension of a showcase game: its resource root, without game data, so that its objects become
     * shapes.
     *
     * @param game The name of the game.
     * @return The extension.
     */
    private static EditorExtension showcase(String game)
    {
        return registry -> registry.addRoot(ImportFixture.SHOWCASE_ROOT + game);
    }

    /**
     * Imports a map, reads the level back and compares its maps with the maps of the loader, then validates the files
     * of the folder.
     *
     * @param game The extension of the game, after the engine extension.
     * @param root The resource root folder holding the source.
     * @param map The key of the source in the root.
     * @param level The LDtk level, {@code null} for a Tiled map.
     * @return The report.
     * @throws IOException If a file cannot be read or written.
     */
    private static ImportReport check(EditorExtension game, Path root, String map, String level) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        game.register(registry);
        final Path out = Files.createDirectories(root.resolve(OUT));
        final ImportReport report = new LevelImporter(registry).importLevel(root.resolve(map).toFile(),
                                                                             level,
                                                                             TILE_SIZE,
                                                                             out.toFile());
        final Resources resources = new Resources(new FileProvider(root.toFile()));
        final Level read = LevelReader.load(resources,
                                            new ResourceKey(OUT + "/" + report.level().getName()),
                                            registry.getLevelProperties(),
                                            null);
        final SheetGroup source = SheetReader.group(resources);
        final SheetGroup imported = SheetReader.group(resources);
        final LevelMaps maps = LevelMaps.create(read, imported, resources);
        try
        {
            if (level == null)
            {
                final TiledLayers layers = new TiledMapLoader(resources).loadLayers(source, new ResourceKey(map));
                compare(layers.names(), layers.maps(), maps);
                layers.close();
            }
            else
            {
                final LdtkLevel layers = new LdtkMapLoader(resources).load(source, new ResourceKey(map), level);
                compare(layers.names(), layers.maps(), maps);
                layers.close();
            }
        }
        finally
        {
            maps.close();
            imported.release();
            source.release();
        }
        assertEquals(TILE_SIZE, read.tileSize());
        final Launch validate = Launch.run(new String[]
        {
            "validate", out.toString()
        }, new EngineExtension(), game);
        assertTrue(validate.out().contains(" 0 with errors, 0 skipped."), validate.out());
        return report;
    }

    /**
     * Compares the maps of a source with those of the imported level: names, sizes, cells and tiles.
     *
     * @param names The names of the maps of the source.
     * @param expected The maps of the source.
     * @param actual The maps of the imported level.
     */
    private static void compare(List<String> names, List<TileMap> expected, LevelMaps actual)
    {
        assertEquals(names, actual.getNames());
        final int count = expected.size();
        for (int i = 0; i < count; i++)
        {
            final TileMap source = expected.get(i);
            final TileMap map = actual.getMaps().get(i);
            assertEquals(source.getWidth(), map.getWidth());
            assertEquals(source.getHeight(), map.getHeight());
            assertEquals(source.getTileWidth(), map.getTileWidth());
            assertEquals(source.getTileHeight(), map.getTileHeight());
            for (int ty = 0; ty < source.getHeight(); ty++)
            {
                for (int tx = 0; tx < source.getWidth(); tx++)
                {
                    assertEquals(source.get(tx, ty), map.get(tx, ty), names.get(i) + " " + tx + " " + ty);
                    assertEquals(source.getOrientation(tx, ty), map.getOrientation(tx, ty));
                }
            }
            compare(TilesetDefinition.of(source.getTileset()), TilesetDefinition.of(map.getTileset()));
        }
    }

    /**
     * Compares the tiles of the tileset of a source with those of the imported tileset file: the grid, the collision,
     * the slopes and the animation of each tile, and the rules file; the terrain rules of a Tiled wang set are left
     * out.
     *
     * @param expected The tileset of the source.
     * @param actual The tileset read from the imported file.
     */
    private static void compare(TilesetDefinition expected, TilesetDefinition actual)
    {
        assertEquals(expected.getImage(), actual.getImage());
        assertEquals(expected.getGrid(), actual.getGrid());
        assertEquals(expected.getTileCount(), actual.getTileCount());
        for (int tile = 0; tile < expected.getTileCount(); tile++)
        {
            assertEquals(expected.getCollision(tile), actual.getCollision(tile));
            assertEquals(expected.getSlopeLeft(tile), actual.getSlopeLeft(tile));
            assertEquals(expected.getSlopeRight(tile), actual.getSlopeRight(tile));
            assertEquals(expected.getAnimation(tile), actual.getAnimation(tile));
        }
        assertEquals(expected.getAutoTileRulesKey(), actual.getAutoTileRulesKey());
        if (expected.getAutoTileRulesKey() != null)
        {
            assertEquals(expected.getAutoTileRules().size(), actual.getAutoTileRules().size());
        }
    }

    /**
     * Returns the names of the files written by an import.
     *
     * @param report The report.
     * @return The names.
     */
    private static List<String> written(ImportReport report)
    {
        return report.written().stream().map(File::getName).toList();
    }

    /**
     * The Tiled maps and the LDtk level of {@code examples}: the start of {@code hills.tmj} a runner, the coins of
     * {@code level.tmj} coins and its other objects shapes, the wang set of {@code shore.tmj} reported, the entities of
     * {@code cave.ldtk} shapes with their fields reported.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testExamples(@TempDir Path folder) throws IOException
    {
        final String root = ImportFixture.EXAMPLES_ROOT + "/";
        ImportFixture.copy(ImportFixture.EXAMPLES,
                           folder,
                           root + "composition/hills/hills.tmj",
                           root + "composition/hills/hills.tsj",
                           root + "composition/hills/tiles.png",
                           root + "tutorial/platformer/levels",
                           root + "tutorial/platformer/images/tiles.png",
                           root + "tilemap/wang",
                           root + "tilemap/ldtk");
        final Path examples = folder.resolve(ImportFixture.EXAMPLES_ROOT);
        final ExamplesGame registry = new ExamplesGame();

        final ImportReport hills = check(registry, examples, "composition/hills/hills.tmj", null);
        final ImportReport level = check(registry, examples, "tutorial/platformer/levels/level.tmj", null);
        final ImportReport shore = check(registry, examples, "tilemap/wang/shore.tmj", null);
        final ImportReport cave = check(registry, examples, "tilemap/ldtk/cave.ldtk", "Cave");

        assertEquals(List.of("hills-tiles.json", "hills.json"), written(hills));
        assertEquals(List.of(), hills.review());
        assertEquals(List.of("meadow-tiles.json", "level.json"), written(level));
        assertEquals(1, level.review().size());
        assertTrue(level.review().get(0).endsWith(": object 15 goal \"den\": name = den ("
                                                  + ImportObjects.SHAPE_NAME
                                                  + ")"),
                   level.review().get(0));
        assertEquals(List.of("shore-tiles.json", "shore.json"), written(shore));
        assertEquals(List.of(examples.resolve("tilemap/wang/shore.tmj").toFile().getPath()
                             + ": tileset tilemap/wang/shore.tsj: the terrain rules of its Tiled wang set are not "
                             + "written, a tileset file names a rules file"),
                     shore.review());
        assertEquals(List.of("cave-tiles.json", "Cave.json"), written(cave));
        assertEquals(8, cave.review().size());
    }

    /**
     * The maps of the three showcase games, without their game data: every object a shape, its properties reported;
     * the two maps of the bog share their tilesets, kept by the second import.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testShowcase(@TempDir Path folder) throws IOException
    {
        final String meadow = ImportFixture.SHOWCASE_ROOT + "meadow";
        final String hollow = ImportFixture.SHOWCASE_ROOT + "hollow";
        final String bog = ImportFixture.SHOWCASE_ROOT + "bog";
        ImportFixture.copy(ImportFixture.SHOWCASE,
                           folder,
                           meadow + "/levels",
                           meadow + "/images/tiles.png",
                           hollow + "/levels",
                           hollow + "/images/tiles.png",
                           bog + "/levels");

        final ImportReport foxHop = check(showcase("meadow"), folder.resolve(meadow), "levels/meadow.tmj", null);
        final ImportReport hollowLevel = check(showcase("hollow"), folder.resolve(hollow), "levels/hollow.tmj", null);
        final ImportReport crossing = check(showcase("bog"), folder.resolve(bog), "levels/crossing.tmj", null);
        final ImportReport barrows = check(showcase("bog"), folder.resolve(bog), "levels/barrows.tmj", null);

        assertEquals(List.of("meadow-tiles.json", "meadow.json"), written(foxHop));
        assertTrue(foxHop.hasReview());
        assertEquals(List.of("hollow-tiles.json", "hollow.json"), written(hollowLevel));
        assertTrue(hollowLevel.hasReview());
        assertEquals(List.of("ground-tiles.json",
                             "water-tiles.json",
                             "mountains-tiles.json",
                             "forest-tiles.json",
                             "crossing.json"),
                     written(crossing));
        assertEquals(List.of("barrows.json"), written(barrows));
    }
}
