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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Tests of the tiles of the tileset: the water and the tall tiles an arrow cannot cross, and their agreement with the
 * collisions of the tileset of the game (REQ-DOC-001, ADR-0188); the shimmer of the water as animated tiles and the
 * crests of the cliffs placed mirrored (REQ-MAP-012, REQ-MAP-013, ADR-0268).
 */
final class TilesTest
{
    /** Count of grass tiles. */
    static final int GRASS_COUNT = 4;
    /**
     * First of the dirt tiles that round one corner, the grass lying only on the diagonal: north-east, south-east,
     * south-west, north-west.
     */
    static final int DIRT_CORNERS = 88;
    /** First of the ash tiles that round one corner, in the order of the dirt ones. */
    static final int ASH_CORNERS = 92;
    /** Count of masks of a tile that joins its neighbors. */
    static final int MASKS = 16;
    /** Bit of the north side in a mask. */
    private static final int NORTH = 1;
    /** A broken fence, which stops nobody. */
    private static final int FENCE_BROKEN = 52;
    /** Frames of the shimmer of a water tile. */
    static final int SHIMMER_FRAMES = 4;
    /** Duration of a frame of the shimmer, in seconds. */
    static final double SHIMMER_SECONDS = 0.3;
    /** First of the later frames of the shimmer, after the tiles placed in the level. */
    private static final int WATER_FRAMES = 96;
    /**
     * Tiles of the tileset, 22 rows of 8: the tiles placed in the level, the later frames of the shimmer, the variants
     * of the grounds and the upright parts of the low props (ADR-0313).
     */
    private static final int TILE_COUNT = 176;
    /** The low props, in the order of their upright parts. */
    private static final int[] LOWS =
    {
        Tiles.ROCK, Tiles.STONES, Tiles.BUSH, Tiles.STUMP, Tiles.GRAVE, Tiles.CROSS, Tiles.BONES
    };
    /** Step of the game, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Steps of a third of a second, a frame of the shimmer and a little more. */
    static final int THIRD = 20;

    /**
     * Tells whether a tile is water.
     *
     * @param tile The tile.
     * @return {@code true} for the water tiles.
     */
    static boolean isWater(int tile)
    {
        return tile >= Tiles.WATER && tile < Tiles.WATER + MASKS;
    }

    /**
     * Returns the tile a frame of the shimmer of a water tile shows.
     *
     * @param mask The mask of the water tile.
     * @param frame The frame, from {@code 0}.
     * @return The tile: the water tile itself for the first frame, a tile of the last rows for the others.
     */
    static int shimmerTile(int mask, int frame)
    {
        return frame == 0 ? Tiles.WATER + mask : WATER_FRAMES + (frame - 1) * MASKS + mask;
    }

    /**
     * Returns the first cell of a tile in a map, row by row from the bottom.
     *
     * @param map The map.
     * @param tile The tile.
     * @return The column and the row, {@code null} if no cell holds the tile.
     */
    static int[] find(TileMap map, int tile)
    {
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                if (!map.isEmpty(x, y) && map.get(x, y) == tile)
                {
                    return new int[]
                    {
                        x, y
                    };
                }
            }
        }
        return null;
    }

    /**
     * Renders the view of one cell of a map and returns the index of the entry of that cell: drawn at the top-left
     * corner of the view when upright, at its center when oriented.
     *
     * @param commands The command buffer, empty.
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return The entry of the cell, {@code -1} if none.
     */
    static int render(CommandBuffer commands, TileMap map, int x, int y)
    {
        final int size = map.getTileWidth();
        map.render(commands, x * size, y * size, size, size);
        final float half = size / 2.0F;
        for (int entry = 0; entry < commands.size(); entry++)
        {
            final float left = commands.getX(entry);
            final float top = commands.getY(entry);
            final boolean corner = Float.compare(left, 0.0F) == 0 && Float.compare(top, 0.0F) == 0;
            final boolean center = Float.compare(left, half) == 0 && Float.compare(top, half) == 0;
            if (corner || center)
            {
                return entry;
            }
        }
        return -1;
    }

    /**
     * Returns the tile drawn by a cell of a map: the frame its animation reached, for an animated tile.
     *
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return The tile whose cell of the sheet is the source of the entry of the cell, {@code -1} if none.
     */
    static int drawn(TileMap map, int x, int y)
    {
        final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, Game.WIDTH);
        final int entry = render(commands, map, x, y);
        final SpriteSheet sheet = map.getTileset().getSheet();
        for (int tile = 0; entry >= 0 && tile < sheet.getCellCount(); tile++)
        {
            final boolean column = sheet.getCellX(tile) == commands.getSourceX(entry);
            if (column && sheet.getCellY(tile) == commands.getSourceY(entry))
            {
                return tile;
            }
        }
        return -1;
    }

    /**
     * Checks the crests of the cliffs of a map: each upright or mirrored left to right, both kinds present, two
     * crests side by side never alike, the mirrored one drawn turned about its center with the scale {@code (-1, 1)}
     * from the cell of the upright tile.
     *
     * @param things The layer of the things.
     */
    static void assertCrests(TileMap things)
    {
        int mirrored = 0;
        int upright = 0;
        int[] flipped = null;
        for (int y = 0; y < things.getHeight(); y++)
        {
            for (int x = 0; x < things.getWidth(); x++)
            {
                final boolean crest = !things.isEmpty(x, y) && things.get(x, y) == Tiles.CLIFF_TOP;
                final int orientation = things.getOrientation(x, y);
                final boolean turned = crest && orientation == TileOrientation.FLIP_HORIZONTAL;
                assertTrue(orientation == TileOrientation.NONE || turned, "Orientation at " + x + ", " + y);
                if (crest && x + 1 < things.getWidth() && things.get(x + 1, y) == Tiles.CLIFF_TOP)
                {
                    assertNotEquals(orientation, things.getOrientation(x + 1, y));
                }
                if (turned)
                {
                    mirrored++;
                    flipped = new int[]
                    {
                        x, y
                    };
                }
                else if (crest)
                {
                    upright++;
                }
            }
        }
        assertTrue(mirrored > 0);
        assertTrue(upright > 0);

        final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, Game.WIDTH);
        final int entry = render(commands, things, flipped[0], flipped[1]);
        assertEquals(-1.0F, commands.getScaleX(entry));
        assertEquals(1.0F, commands.getScaleY(entry));
        assertEquals(0.0F, commands.getRotation(entry));
        assertEquals(Tiles.CLIFF_TOP, drawn(things, flipped[0], flipped[1]));
    }
    /** The assets. */
    private final Assets assets = LevelTest.load();

    /**
     * Creates the test.
     */
    TilesTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Tall tiles are the walls, the pillar, the cliffs and the rock, and not their neighbors.
     */
    @Test
    void testTall()
    {
        assertTrue(Tiles.isTall(Tiles.WALL));
        assertTrue(Tiles.isTall(Tiles.WALL_TOP));
        assertTrue(Tiles.isTall(Tiles.PILLAR));
        assertTrue(Tiles.isTall(Tiles.CLIFF));
        assertTrue(Tiles.isTall(Tiles.CLIFF_TOP));
        assertTrue(Tiles.isTall(Tiles.ROCK));
        assertFalse(Tiles.isTall(Tiles.CLIFF - 1));
        assertFalse(Tiles.isTall(Tiles.CLIFF_TOP + 1));
        assertFalse(Tiles.isTall(Tiles.WALL + 1));
        assertFalse(Tiles.isTall(Tiles.WALL_TOP_EDGE));
        assertFalse(Tiles.isTall(Tiles.STONES));
        assertFalse(Tiles.isTall(Tiles.GRASS));
        assertFalse(Tiles.isTall(Tiles.WATER));
    }

    /**
     * The low props of the tiles (a rock, small stones, a bush, a stump, a grave, a cross, old bones) have an upright
     * part each, in the last row of the tileset, which stops nothing, is not animated and is placed in no cell of the
     * level; the other tiles have none (ADR-0313).
     */
    @Test
    void testUpright()
    {
        final TileMap things = assets.getLevel().getThings();
        final Tileset tileset = things.getTileset();

        for (int i = 0; i < LOWS.length; i++)
        {
            final int upright = Tiles.getUpright(LOWS[i]);
            assertEquals(Tiles.UPRIGHT + i, upright);
            assertTrue(upright < tileset.getTileCount());
            assertNotEquals(TileCollision.SOLID, tileset.getCollision(upright));
            assertNull(tileset.getAnimation(upright));
            assertNull(find(things, upright));
            assertNull(find(assets.getLevel().getGround(), upright));
        }
        assertTrue(Tiles.getUpright(Tiles.GRASS) < 0);
        assertTrue(Tiles.getUpright(Tiles.WALL) < 0);
        assertTrue(Tiles.getUpright(Tiles.WATER) < 0);
        assertTrue(Tiles.getUpright(Tiles.RUBBLE) < 0);
        assertTrue(Tiles.getUpright(Tiles.UPRIGHT) < 0);
    }

    /**
     * The ground of the level of the game mixes every variant of its grounds with the plain tiles (ADR-0313): the
     * grass with a detail, the grass of the bleak lands, the inner dirt, ash and paving, and the floor without its
     * broken board.
     */
    @Test
    void testGroundVariants()
    {
        final TileMap ground = assets.getLevel().getGround();
        final int[] variants =
        {
            Tiles.GRASS, Tiles.DIRT, Tiles.ASH, Tiles.COBBLE, Tiles.PLANKS, Tiles.PLANKS_VARIANT,
            Tiles.COBBLE_VARIANTS, Tiles.COBBLE_VARIANTS + 1
        };
        for (final int tile : variants)
        {
            assertNotNull(find(ground, tile), "Tile " + tile);
        }
        for (int i = 0; i < Tiles.VARIANT_COUNT; i++)
        {
            assertNotNull(find(ground, Tiles.BLEAK_GRASSES + i));
            assertNotNull(find(ground, Tiles.DIRT_VARIANTS + i));
            assertNotNull(find(ground, Tiles.ASH_VARIANTS + i));
        }
        for (int i = 0; i < Tiles.GRASS_DETAIL_COUNT; i++)
        {
            assertNotNull(find(ground, Tiles.GRASS_DETAILS + i));
        }
    }

    /**
     * In the tileset of the game, water and tall tiles are solid, and the low things a walker crosses are not.
     */
    @Test
    void testCollisions()
    {
        final Tileset tileset = assets.getLevel().getThings().getTileset();

        for (int tile = 0; tile < tileset.getTileCount(); tile++)
        {
            if (isWater(tile) || Tiles.isTall(tile))
            {
                assertEquals(TileCollision.SOLID, tileset.getCollision(tile), "Tile " + tile);
            }
        }
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(FENCE_BROKEN));
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(Tiles.BONES));
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(Tiles.CAMPFIRE));
    }

    /**
     * Each water tile of the tileset shimmers: four frames of 0.3 s that loop, the tile itself and three tiles of the
     * last rows, from the frame its mask gives; no other tile is animated, the empty tile after the crest of a cliff
     * included, which nothing is placed on.
     */
    @Test
    void testShimmer()
    {
        final TileMap things = assets.getLevel().getThings();
        final Tileset tileset = things.getTileset();

        assertEquals(TILE_COUNT, tileset.getTileCount());
        assertEquals(Tiles.GRASS_DETAILS, WATER_FRAMES + (SHIMMER_FRAMES - 1) * MASKS);
        for (int tile = 0; tile < tileset.getTileCount(); tile++)
        {
            final Animation shimmer = tileset.getAnimation(tile);
            if (isWater(tile))
            {
                final int mask = tile - Tiles.WATER;
                assertEquals(SHIMMER_FRAMES, shimmer.getFrameCount());
                assertSame(AnimationLoop.LOOP, shimmer.getLoop());
                for (int frame = 0; frame < SHIMMER_FRAMES; frame++)
                {
                    assertEquals(SHIMMER_SECONDS, shimmer.getFrameDuration(frame), 1.0E-12);
                    assertEquals(shimmerTile(mask, (mask + frame) % SHIMMER_FRAMES), shimmer.getFrame(frame));
                }
            }
            else
            {
                assertNull(shimmer, "Tile " + tile);
            }
        }
        assertNull(find(things, Tiles.CLIFF_TOP + 1));
        assertEquals(TileCollision.EMPTY, tileset.getCollision(Tiles.CLIFF_TOP + 1));
    }

    /**
     * Every cell of a water tile shows the frame of the shimmer reached by the steps of the level at 60 steps per
     * second, the first frame before any; a step of zero, as while the game is paused, shows the same frame.
     */
    @Test
    void testShimmerSteps()
    {
        final Level level = assets.getLevel();
        final TileMap things = level.getThings();
        final int[] still = find(things, Tiles.WATER);
        final int[] bank = find(things, Tiles.WATER + NORTH);

        for (int frame = 0; frame <= SHIMMER_FRAMES; frame++)
        {
            final int shown = frame % SHIMMER_FRAMES;
            assertEquals(shimmerTile(0, shown), drawn(things, still[0], still[1]), "Frame " + frame);
            final int north = shimmerTile(NORTH, (NORTH + shown) % SHIMMER_FRAMES);
            assertEquals(north, drawn(things, bank[0], bank[1]));
            assertEquals(Tiles.WATER, things.get(still[0], still[1]));
            for (int step = 0; step < THIRD; step++)
            {
                level.update(STEP);
            }
            final int before = drawn(things, still[0], still[1]);
            level.update(0.0);
            assertEquals(before, drawn(things, still[0], still[1]));
        }
    }

    /**
     * Half of the crests of the cliffs of the level are the other half mirrored left to right, drawn turned about the
     * center of their cell with the scale {@code (-1, 1)}.
     */
    @Test
    void testMirroredCrests()
    {
        assertCrests(assets.getLevel().getThings());
    }

    /**
     * The class of tiles only holds constants and functions, and cannot be created.
     *
     * @throws ReflectiveOperationException If the constructor cannot be called.
     */
    @Test
    void testPrivateConstructor() throws ReflectiveOperationException
    {
        final Constructor<Tiles> constructor = Tiles.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                                                              constructor::newInstance);

        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }
}
