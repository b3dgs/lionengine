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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * Tests of the terrains of the tileset (ADR-0320): the rules file its property {@code autotile} names, whose rules
 * give for every neighbor mask the tile the game joined by its four sides and its corners before them; the random
 * hollows shaped by them, equal tile for tile to the hollows made before them; the drawn level, drawn with the rounded corners,
 * left as drawn.
 */
final class TerrainTest
{
    /** Seeds of the random hollows compared. */
    private static final long[] SEEDS =
    {
        0L, 42L, 100L, 399L
    };
    /**
     * Hashes of the three layers of the random hollow of each seed, computed with the plan that joined the tiles
     * itself, before the rules (ADR-0320): the same over the seeds 0 to 399.
     */
    private static final int[] HASHES =
    {
        -1_112_134_285, -1_430_632_066, 623_931_023, 2_070_504_740
    };
    /** Hash of the three layers of the drawn level, as the file holds them, rounded corners included. */
    private static final int DRAWN = 642_793_327;
    /** Bits of the sides in a mask of the rules, in the order of the bits of a joined tile of the game. */
    private static final int[] SIDES =
    {
        AutoTileRules.NORTH, AutoTileRules.EAST, AutoTileRules.SOUTH, AutoTileRules.WEST
    };
    /** Bits of the diagonals in a mask of the rules, in the order of the tiles that round a corner. */
    private static final int[] DIAGONALS =
    {
        AutoTileRules.NORTH_EAST, AutoTileRules.SOUTH_EAST, AutoTileRules.SOUTH_WEST, AutoTileRules.NORTH_WEST
    };

    /** The fixtures. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Creates the test.
     */
    TerrainTest()
    {
        super();
    }

    /**
     * Releases the fixtures.
     */
    @AfterEach
    void release()
    {
        fixtures.close();
    }

    /**
     * Returns the bits of the sides of a cell where another terrain lies, as the game joined its tiles.
     *
     * @param mask The mask of the rules: a bit set for each neighbor of a terrain the cell joins.
     * @return The bits: north, east, south and west.
     */
    private static int sides(int mask)
    {
        int bits = 0;
        for (int side = 0; side < SIDES.length; side++)
        {
            if ((mask & SIDES[side]) == 0)
            {
                bits |= 1 << side;
            }
        }
        return bits;
    }

    /**
     * Returns the tile the game joined a cell of dirt or ash with: by its sides on the grass, or, with none, by the
     * first diagonal on the grass, or its first tile.
     *
     * @param first The first tile of the ground.
     * @param corners The first tile of the ground that rounds a corner.
     * @param mask The mask of the rules.
     * @return The tile.
     */
    private static int joined(int first, int corners, int mask)
    {
        final int sides = sides(mask);
        int tile = first + sides;
        for (int corner = 0; sides == 0 && tile == first && corner < DIAGONALS.length; corner++)
        {
            if ((mask & DIAGONALS[corner]) == 0)
            {
                tile = corners + corner;
            }
        }
        return tile;
    }

    /**
     * Hashes the tiles of the three layers of a level, with their orientation, row by row from the bottom.
     *
     * @param ground The ground.
     * @param things What stands on the ground.
     * @param tops What rises above the walkers.
     * @return The hash.
     */
    private static int hash(TileMap ground, TileMap things, TileMap tops)
    {
        final int cells = ground.getWidth() * ground.getHeight();
        final int[] values = new int[cells * Plan.LAYERS];
        int index = 0;
        for (final TileMap map : new TileMap[]
        {
            ground, things, tops
        })
        {
            for (int y = 0; y < map.getHeight(); y++)
            {
                for (int x = 0; x < map.getWidth(); x++)
                {
                    final boolean empty = map.isEmpty(x, y);
                    values[index] = empty ? -1 : map.get(x, y) * TileOrientation.COUNT + map.getOrientation(x, y);
                    index++;
                }
            }
        }
        return Arrays.hashCode(values);
    }

    /**
     * Hashes the tiles of the three layers of a level.
     *
     * @param level The level.
     * @return The hash.
     */
    private static int hash(Level level)
    {
        return hash(level.getGround(), level.getThings(), level.getTops());
    }

    /**
     * The tileset names the rules of its terrains: the dirt and the ash take, for each of the 256 masks, the tile the
     * game joined them with (the sides on the grass, else the first corner on the grass, else the plain tile), the
     * water a bank on each side without water; the floors keep their tiles; the grass is of no terrain; the inner
     * variants of the grounds are variants of their plain tile (ADR-0313).
     */
    @Test
    void testRules()
    {
        final AutoTileRules rules = fixtures.getLevel().getGround().getTileset().getAutoTileRules();
        final int dirt = rules.getTerrain(Tiles.DIRT);
        final int ash = rules.getTerrain(Tiles.ASH);
        final int water = rules.getTerrain(Tiles.WATER);
        final int floors = rules.getTerrain(Tiles.PLANKS);

        assertTrue(rules.hasTerrains());
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(Tiles.GRASS));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(Tiles.GRASS_DETAILS));
        assertEquals(floors, rules.getTerrain(Tiles.COBBLE_VARIANTS));
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            assertEquals(joined(Tiles.DIRT, TilesTest.DIRT_CORNERS, mask), rules.match(dirt, mask), "Dirt " + mask);
            assertEquals(joined(Tiles.ASH, TilesTest.ASH_CORNERS, mask), rules.match(ash, mask), "Ash " + mask);
            assertEquals(Tiles.WATER + sides(mask), rules.match(water, mask), "Water " + mask);
            assertEquals(AutoTileRules.NO_MATCH, rules.match(floors, mask), "Floors " + mask);
        }
        for (int variant = 0; variant < Tiles.VARIANT_COUNT; variant++)
        {
            assertEquals(Tiles.DIRT, rules.getBaseTile(Tiles.DIRT_VARIANTS + variant));
            assertEquals(Tiles.ASH, rules.getBaseTile(Tiles.ASH_VARIANTS + variant));
        }
        assertEquals(Tiles.PLANKS, rules.getBaseTile(Tiles.PLANKS_VARIANT));
        assertEquals(Tiles.COBBLE, rules.getBaseTile(Tiles.COBBLE_VARIANTS + 1));
        assertTrue(rules.joins(dirt, ash) && rules.joins(ash, dirt) && rules.joins(dirt, floors));
    }

    /**
     * A random hollow shaped by the rules has the tiles of the hollow made with the same seed before them (their
     * hashes), and shaping it again changes nothing: its variants are kept.
     */
    @Test
    void testRandomHollows()
    {
        for (int i = 0; i < SEEDS.length; i++)
        {
            final Level level = fixtures.createWilds(SEEDS[i]);

            assertNotNull(level);
            assertEquals(HASHES[i], hash(level), "Seed " + SEEDS[i]);

            level.getGround().autoTile();
            level.getThings().autoTile();

            assertEquals(HASHES[i], hash(level), "Seed " + SEEDS[i]);
        }
    }

    /**
     * The drawn level, its ground and its water shaped by the rules when loaded, keeps the tiles of its file: shaping
     * it, loaded or not, changes nothing.
     */
    @Test
    void testDrawnLevel()
    {
        assertEquals(DRAWN, hash(fixtures.getLevel()));

        final Resources resources = PackagedResources.create(Level.class);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
        final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, Level.MAP);
        try
        {
            assertEquals(DRAWN,
                         hash(loaded.layers().getMap(Level.GROUND_LAYER),
                              loaded.layers().getMap(Level.THINGS_LAYER),
                              loaded.layers().getMap(Level.TOPS_LAYER)));

            loaded.layers().getMap(Level.GROUND_LAYER).autoTile();
            loaded.layers().getMap(Level.THINGS_LAYER).autoTile();

            assertEquals(DRAWN,
                         hash(loaded.layers().getMap(Level.GROUND_LAYER),
                              loaded.layers().getMap(Level.THINGS_LAYER),
                              loaded.layers().getMap(Level.TOPS_LAYER)));
        }
        finally
        {
            loaded.layers().close();
            group.release();
        }
    }
}
