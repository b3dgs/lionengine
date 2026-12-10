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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Tests of the two maps drawn by the asset script (ADR-0272, "Map and layers", ADR-0283, ADR-0296): their four layers,
 * each over its own tileset, their starts and mines, fair by a half turn, their checks, the water animated, the rules
 * of each layer, the layers unchanged by the auto-tiling at load, and the pixels they show unchanged by the split of
 * the tileset.
 */
final class MapTest
{
    /** Gold of the mine of a start. */
    private static final int START_GOLD = 4000;
    /** Gold of a middle mine. */
    private static final int MIDDLE_GOLD = 6000;
    /** Frames of a water tile. */
    private static final int WATER_FRAMES = 4;
    /** Time of a frame of the water, in seconds. */
    private static final double WATER_FRAME = 0.25;
    /**
     * Cells of the image of the tileset of the ground, 8 columns by 16 rows: 16 grounds, 2 stumps, 4 and 9 tiles of
     * rubble, a cell free, the 47 shapes of the mud, a cell free, the 47 shapes of the peat, the last cell free (a
     * {@link Tileset} counts the cells of its image, ADR-0296, ADR-0314).
     */
    private static final int GROUND_CELLS = 128;
    /** Cells of the image of the tileset of the water, 16 columns by 12 rows: 188 tiles, the last 4 cells free. */
    private static final int WATER_CELLS = 192;
    /** Cells of the image of the tileset of the crags or of the forest, 16 columns by 3 rows: 47 tiles, one free. */
    private static final int SHAPE_CELLS = 48;
    /**
     * The pixels each layer of Mire Crossing shows, hashed by {@link LayerPixels}, by layer: the water and the crags as
     * over the one tileset before the split (ADR-0283 decision 4); the ground with the shapes of its dirt and the
     * forest of 9 pieces as drawn since ADR-0314.
     */
    private static final List<String> CROSSING_PIXELS = List.of("2e6ec7d096c5adfa",
                                                                "f0575012395681a2",
                                                                "69a79805ca99f91e",
                                                                "297533fcade45e90");
    /** The pixels each layer of Twin Barrows shows, by layer, as {@link #CROSSING_PIXELS}. */
    private static final List<String> BARROWS_PIXELS = List.of("3ac8ebac5d353bdc",
                                                               "3a51d35d63ef09b3",
                                                               "347fea4af377e335",
                                                               "6237d182721085af");

    /** The maps. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Releases the maps.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * Checks a map: its size, a cell holding at most one of the water, the crags and the forest, the mirror of its
     * layers, its starts and its mines, and the checks of its survey.
     *
     * @param level The map.
     */
    private static void check(Level level)
    {
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                int filled = 0;
                for (int layer = Level.WATER_LAYER; layer <= Level.FOREST_LAYER; layer++)
                {
                    final TileMap map = level.getMap(layer);
                    if (!map.isEmpty(x, y))
                    {
                        filled++;
                    }
                    assertEquals(map.isEmpty(x, y), map.isEmpty(Level.SIZE - 1 - x, Level.SIZE - 1 - y));
                }
                assertTrue(filled <= 1, x + " " + y);
                assertFalse(level.getMap(Level.GROUND_LAYER).isEmpty(x, y));
            }
        }
        final int hall = Kind.GREAT_HUT.getSize();
        assertEquals(Level.SIZE - hall - level.getStartX(1), level.getStartX(2));
        assertEquals(Level.SIZE - hall - level.getStartY(1), level.getStartY(2));
        final List<Spot> mines = level.getMines();
        assertEquals(Side.COUNT * 2, mines.size());
        for (final Spot mine : mines)
        {
            assertTrue(mines.contains(new Spot(Level.SIZE - Mine.SIZE - mine.x(),
                                               Level.SIZE - Mine.SIZE - mine.y(),
                                               mine.gold())));
        }
        assertEquals(2L, mines.stream().filter(mine -> mine.gold() == START_GOLD).count());
        assertEquals(2L, mines.stream().filter(mine -> mine.gold() == MIDDLE_GOLD).count());
        final Survey survey = Fixtures.survey(level);
        assertNull(survey.findProblem());
        for (int side = 1; side <= Side.COUNT; side++)
        {
            assertTrue(survey.countTrees(side) >= Survey.TREES_MIN);
        }
    }

    /**
     * Mire Crossing: the starts in the bottom-left and top-right corners, its river crossed by fords.
     */
    @Test
    void testCrossing()
    {
        final Level level = fixtures.getMaps().getCrossing();
        check(level);
        assertTrue(level.getStartX(1) < Level.SIZE / 2 && level.getStartY(1) < Level.SIZE / 2);
        int fords = 0;
        boolean wet = false;
        for (int x = 0; x < Level.SIZE; x++)
        {
            final boolean water = !level.getMap(Level.WATER_LAYER).isEmpty(x, Level.SIZE - 1 - x);
            if (wet && !water)
            {
                fords++;
            }
            wet = water;
        }
        assertEquals(2 + 1, fords);
    }

    /**
     * Twin Barrows: the starts at the left and right edges, the ridges with their passes.
     */
    @Test
    void testBarrows()
    {
        final Level level = fixtures.getMaps().getBarrows();
        check(level);
        assertTrue(level.getStartX(1) < Level.SIZE / 4);
        int free = 0;
        for (int y = 0; y < Level.SIZE; y++)
        {
            if (level.getMap(Level.MOUNTAINS_LAYER).isEmpty(Level.SIZE / 2 - 1, y))
            {
                free++;
            }
        }
        assertEquals(5 + 3 + 3, free);
    }

    /**
     * Each layer has its own tileset, its tiles numbered from {@code 0} (ADR-0291 decision 2, ADR-0296): the ground is
     * free and has the rules of the shapes of its dirt (ADR-0314); the water is solid and animated in 4 frames of
     * 0.25 s, the crags and the trees are solid; each layer that is auto-tiled has its rules over its own tiles.
     */
    @Test
    void testTileset()
    {
        for (final Level level : List.of(fixtures.getMaps().getCrossing(), fixtures.getMaps().getBarrows()))
        {
            for (int layer = 0; layer < Level.NAMES.size(); layer++)
            {
                final Tileset tileset = level.getMap(layer).getTileset();
                assertEquals("levels/" + Level.NAMES.get(layer) + ".tsj", tileset.getId().path());
            }
        }
        final Level level = fixtures.getMaps().getCrossing();
        final Tileset ground = level.getMap(Level.GROUND_LAYER).getTileset();
        final Tileset water = level.getMap(Level.WATER_LAYER).getTileset();
        final Tileset mountains = level.getMap(Level.MOUNTAINS_LAYER).getTileset();
        final Tileset forest = level.getMap(Level.FOREST_LAYER).getTileset();
        assertEquals(GROUND_CELLS, ground.getTileCount());
        assertEquals(WATER_CELLS, water.getTileCount());
        assertEquals(SHAPE_CELLS, mountains.getTileCount());
        assertEquals(SHAPE_CELLS, forest.getTileCount());
        for (int tile = 0; tile < GROUND_CELLS; tile++)
        {
            assertEquals(TileCollision.EMPTY, ground.getCollision(tile));
        }
        for (int shape = 0; shape < Level.SHAPES; shape++)
        {
            final Animation animation = water.getAnimation(shape);
            assertEquals(WATER_FRAMES, animation.getFrameCount());
            assertEquals(WATER_FRAME, animation.getFrameDuration(0), 1E-9);
            for (int frame = 0; frame < WATER_FRAMES; frame++)
            {
                assertEquals(frame * Level.FRAME_SLOTS + shape, animation.getFrame(frame));
            }
            assertEquals(TileCollision.SOLID, water.getCollision(shape));
            assertEquals(TileCollision.SOLID, mountains.getCollision(shape));
            assertEquals(TileCollision.SOLID, forest.getCollision(shape));
        }
        assertEquals(Dirt.MUD_EDGE, ground.getAutoTileRules().match(0));
        assertEquals(Dirt.MUD_EDGE + Dirt.FULL, ground.getAutoTileRules().match(AutoTileRules.ALL));
        assertEquals(Level.SHAPES - 1, water.getAutoTileRules().match(AutoTileRules.ALL));
        assertEquals(0, water.getAutoTileRules().match(0));
        assertEquals(0, mountains.getAutoTileRules().match(0));
        assertEquals(Level.SHAPES - 1, mountains.getAutoTileRules().match(AutoTileRules.ALL));
        assertEquals(0, forest.getAutoTileRules().match(0));
        assertEquals(Level.SHAPES - 1, forest.getAutoTileRules().match(AutoTileRules.ALL));
    }

    /**
     * Each layer shows the pixels recorded (ADR-0296; the ground and the forest as redrawn by ADR-0314): every cell,
     * every frame of the water, every orientation.
     */
    @Test
    void testSamePixels()
    {
        final Level crossing = fixtures.getMaps().getCrossing();
        final Level barrows = fixtures.getMaps().getBarrows();
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            assertEquals(CROSSING_PIXELS.get(layer), LayerPixels.hash(crossing.getMap(layer)), Level.NAMES.get(layer));
            assertEquals(BARROWS_PIXELS.get(layer), LayerPixels.hash(barrows.getMap(layer)), Level.NAMES.get(layer));
        }
    }

    /**
     * The maps as written by the asset script already follow the rules: the auto-tiling at load changes no cell, nor
     * the shapes of the dirt of the ground.
     */
    @Test
    void testAutoTileChangesNothing()
    {
        final TiledMapLoader loader = new TiledMapLoader(fixtures.getResources());
        for (final Level loaded : List.of(fixtures.getMaps().getCrossing(), fixtures.getMaps().getBarrows()))
        {
            final TiledLayers layers = loader.loadLayers(fixtures.getGroup(),
                                                         loaded == fixtures.getMaps().getCrossing() ? Maps.CROSSING_KEY
                                                                                                    : Maps.BARROWS_KEY);
            final int[] changes = new int[1];
            for (int layer = Level.WATER_LAYER; layer <= Level.FOREST_LAYER; layer++)
            {
                final TileMap map = layers.getMap(Level.NAMES.get(layer));
                map.getTileset().setAutoTileRules(loaded.getMap(layer).getTileset().getAutoTileRules());
                map.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
                map.autoTile();
                for (int y = 0; y < Level.SIZE; y++)
                {
                    for (int x = 0; x < Level.SIZE; x++)
                    {
                        assertEquals(loaded.getMap(layer).get(x, y), map.get(x, y));
                    }
                }
            }
            final TileMap ground = layers.getMap(Level.GROUND);
            ground.getTileset().setAutoTileRules(loaded.getMap(Level.GROUND_LAYER).getTileset().getAutoTileRules());
            ground.setTileChangedListener((tx, ty, oldTile, newTile) -> changes[0]++);
            Dirt.shape(ground, layers.getMap(Level.WATER));
            assertEquals(0, changes[0]);
            layers.close();
        }
    }
}
