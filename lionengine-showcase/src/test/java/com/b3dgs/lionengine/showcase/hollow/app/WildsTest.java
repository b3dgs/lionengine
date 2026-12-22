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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Plan;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.showcase.hollow.Wilds;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Tests of the random levels made by the generator and its plan: the layers it reuses, the size of a level, its start,
 * its monsters, its lairs, its props, the cells a walker can reach, and the same level for the same seed
 * (REQ-DOC-001, ADR-0188); the shimmer of its water and its crests placed mirrored, as in the level of the game
 * (ADR-0268).
 */
final class WildsTest
{
    /** Count of seeds tried. */
    private static final int SEEDS = 40;
    /** First seed. */
    private static final long FIRST = 100L;
    /** Farthest from the start a monster may stand at the least, in meters. */
    private static final double AWAY = 8.0;
    /** Tolerance of the distances, in meters. */
    private static final double DELTA = 1.0e-6;

    /** The assets. */
    private final Assets assets = LevelTest.load();

    /**
     * Creates the test.
     */
    WildsTest()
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
     * Tells which cells can be reached from the start by the four straight moves over free cells.
     *
     * @param level The level.
     * @return For each cell, row after row from the bottom, {@code true} if it can be reached.
     */
    private static boolean[] reach(Level level)
    {
        final int width = level.getWidth();
        final boolean[] seen = new boolean[width * level.getHeight()];
        final Deque<int[]> queue = new ArrayDeque<>();
        final int startX = (int) Math.floor(level.getStartX());
        final int startY = (int) Math.floor(level.getStartY());
        seen[startY * width + startX] = true;
        queue.add(new int[]
        {
            startX, startY
        });
        final int[][] moves =
        {
            {
                1, 0
            },
            {
                -1, 0
            },
            {
                0, 1
            },
            {
                0, -1
            }
        };
        while (!queue.isEmpty())
        {
            final int[] cell = queue.poll();
            for (final int[] move : moves)
            {
                final int x = cell[0] + move[0];
                final int y = cell[1] + move[1];
                if (level.isFree(x, y) && !seen[y * width + x])
                {
                    seen[y * width + x] = true;
                    queue.add(new int[]
                    {
                        x, y
                    });
                }
            }
        }
        return seen;
    }

    /**
     * Copies what makes a level: the tiles of its three layers, its start, its monsters, its lairs and its props.
     *
     * @param level The level.
     * @return The copy, which stays as it is when the layers are drawn over.
     */
    private static List<Object> snapshot(Level level)
    {
        final List<Object> copy = new ArrayList<>();
        for (final TileMap map : List.of(level.getGround(), level.getThings(), level.getTops()))
        {
            final List<Integer> tiles = new ArrayList<>();
            for (int y = 0; y < level.getHeight(); y++)
            {
                for (int x = 0; x < level.getWidth(); x++)
                {
                    tiles.add(map.isEmpty(x, y) ? -1 : map.get(x, y));
                }
            }
            copy.add(tiles);
        }
        copy.add(List.of(level.getStartX(), level.getStartY()));
        copy.add(List.copyOf(level.getMonsters()));
        copy.add(List.copyOf(level.getLairs()));
        copy.add(List.copyOf(level.getProps()));
        return copy;
    }

    /**
     * Counts the cells of the things layer that hold water.
     *
     * @param level The level.
     * @return The count.
     */
    private static int water(Level level)
    {
        int count = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                count += !level.getThings().isEmpty(x, y) && TilesTest.isWater(level.getThings().get(x, y)) ? 1 : 0;
            }
        }
        return count;
    }

    /**
     * A level is 80 by 60 tiles with its three layers, with one start on a free cell, and its border is closed.
     */
    @Test
    void testSize()
    {
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final Level level = assets.createWilds(seed);

            assertNotSame(assets.getLevel(), level, "Seed " + seed);
            assertEquals(Wilds.WIDTH, level.getWidth());
            assertEquals(Wilds.HEIGHT, level.getHeight());
            for (final TileMap map : List.of(level.getGround(), level.getThings(), level.getTops()))
            {
                assertEquals(Wilds.WIDTH, map.getWidth());
                assertEquals(Wilds.HEIGHT, map.getHeight());
            }
            assertTrue(level.isFree((int) level.getStartX(), (int) level.getStartY()), "Seed " + seed);
            for (int x = 0; x < Wilds.WIDTH; x++)
            {
                assertFalse(level.isFree(x, 0), "Seed " + seed);
                assertFalse(level.isFree(x, Wilds.HEIGHT - 1), "Seed " + seed);
            }
            for (int y = 0; y < Wilds.HEIGHT; y++)
            {
                assertFalse(level.isFree(0, y), "Seed " + seed);
                assertFalse(level.isFree(Wilds.WIDTH - 1, y), "Seed " + seed);
            }
        }
    }

    /**
     * Every free cell can be reached from the start, as no pocket stays closed, and every monster and every lair stands
     * on a free cell that can be reached.
     */
    @Test
    void testReach()
    {
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final Level level = assets.createWilds(seed);
            final boolean[] reached = reach(level);

            for (int y = 0; y < Wilds.HEIGHT; y++)
            {
                for (int x = 0; x < Wilds.WIDTH; x++)
                {
                    assertEquals(level.isFree(x, y), reached[y * Wilds.WIDTH + x], "Seed " + seed + " " + x + "," + y);
                }
            }
            for (final Level.Place place : level.getMonsters())
            {
                assertTrue(reached[(int) place.y() * Wilds.WIDTH + (int) place.x()], "Seed " + seed + " " + place);
            }
            for (final Level.Place place : level.getLairs())
            {
                assertTrue(reached[(int) place.y() * Wilds.WIDTH + (int) place.x()], "Seed " + seed + " " + place);
            }
        }
    }

    /**
     * The monsters are of every family but not too many, each on a cell of its own, and away from the start.
     */
    @Test
    void testMonsters()
    {
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final Level level = assets.createWilds(seed);
            final Set<Kind> kinds = EnumSet.noneOf(Kind.class);
            final Set<Integer> cells = new HashSet<>();
            for (final Level.Place place : level.getMonsters())
            {
                kinds.add(place.kind());
                assertTrue(cells.add((int) place.y() * Wilds.WIDTH + (int) place.x()), "Seed " + seed);
                assertTrue(Math.hypot(place.x() - level.getStartX(), place.y() - level.getStartY()) >= AWAY - DELTA,
                           "Seed " + seed + " " + place);
            }

            assertTrue(kinds.contains(Kind.TROLL), "Seed " + seed);
            assertTrue(kinds.contains(Kind.SKELETON), "Seed " + seed);
            assertTrue(kinds.contains(Kind.GOBLIN), "Seed " + seed);
            assertTrue(level.getMonsters().size() <= Tuning.MAX_MONSTERS, "Seed " + seed);
            assertFalse(level.getLairs().isEmpty());
            for (final Level.Place lair : level.getLairs())
            {
                assertTrue(lair.kind() == Kind.SKELETON || lair.kind() == Kind.GOBLIN, "Seed " + seed);
            }
        }
    }

    /**
     * Each level has water, a prop of each of the four kinds, and every standing prop is on its own cell.
     */
    @Test
    void testProps()
    {
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final Level level = assets.createWilds(seed);
            final Set<PropKind> kinds = EnumSet.noneOf(PropKind.class);
            final Set<Integer> cells = new HashSet<>();
            for (final Level.Prop prop : level.getProps())
            {
                kinds.add(prop.kind());
                assertTrue(cells.add((int) prop.y() * Wilds.WIDTH + (int) prop.x()), "Seed " + seed + " " + prop);
            }

            assertEquals(EnumSet.allOf(PropKind.class), kinds, "Seed " + seed);
            assertTrue(water(level) > 0, "Seed " + seed);
        }
    }

    /**
     * The water of a level stops walkers like the walls: no water cell is free.
     */
    @Test
    void testWaterIsSolid()
    {
        final Level level = assets.createWilds(FIRST);

        for (int y = 0; y < Wilds.HEIGHT; y++)
        {
            for (int x = 0; x < Wilds.WIDTH; x++)
            {
                if (!level.getThings().isEmpty(x, y) && TilesTest.isWater(level.getThings().get(x, y)))
                {
                    assertFalse(level.isFree(x, y));
                    assertEquals(TileCollision.SOLID,
                                 level.getThings().getTileset().getCollision(level.getThings().get(x, y)));
                }
            }
        }
    }

    /**
     * The layers of a random level have the animations of the tileset of the game: its water shimmers with the steps
     * of the level; half of the crests of its cliffs are mirrored left to right, as in the level of the game.
     */
    @Test
    void testShimmerAndCrests()
    {
        final Level level = assets.createWilds(FIRST);
        final TileMap things = level.getThings();
        final Tileset game = assets.getLevel().getThings().getTileset();
        int[] cell = null;
        for (int mask = 0; mask < TilesTest.MASKS && cell == null; mask++)
        {
            cell = TilesTest.find(things, Tiles.WATER + mask);
        }
        assertNotNull(cell);
        final int tile = things.get(cell[0], cell[1]);
        final int mask = tile - Tiles.WATER;

        for (int layer = 0; layer < 2; layer++)
        {
            final Tileset tileset = (layer == 0 ? level.getGround() : things).getTileset();
            assertEquals(game.getAnimation(tile), tileset.getAnimation(tile));
        }
        final int first = TilesTest.shimmerTile(mask, mask % TilesTest.SHIMMER_FRAMES);
        assertEquals(first, TilesTest.drawn(things, cell[0], cell[1]));
        for (int step = 0; step < TilesTest.THIRD; step++)
        {
            level.update(TilesTest.STEP);
        }
        final int next = (mask + 1) % TilesTest.SHIMMER_FRAMES;
        assertEquals(TilesTest.shimmerTile(mask, next), TilesTest.drawn(things, cell[0], cell[1]));
        TilesTest.assertCrests(things);
    }

    /**
     * The same seed gives the same level, another seed gives another one.
     */
    @Test
    void testSeed()
    {
        final List<Object> first = snapshot(assets.createWilds(FIRST));
        final List<Object> again = snapshot(assets.createWilds(FIRST));
        final List<Object> other = snapshot(assets.createWilds(FIRST + 1000L));

        assertEquals(first, again);
        assertNotEquals(first, other);
    }

    /**
     * A level made after others reuses the layers and shows nothing of them: the first level made again is the same.
     */
    @Test
    void testReuse()
    {
        final List<Object> first = snapshot(assets.createWilds(FIRST));
        final List<Object> second = snapshot(assets.createWilds(FIRST + 1L));
        final List<Object> third = snapshot(assets.createWilds(FIRST + 2L));
        final List<Object> again = snapshot(assets.createWilds(FIRST));

        assertEquals(first, again);
        assertNotEquals(first, second);
        assertNotEquals(second, third);
    }

    /**
     * The layers made by the generator are three maps of the size of the level, with the collisions of the tileset
     * given, in a list that cannot change; a level made on them is made of them.
     */
    @Test
    void testLayers()
    {
        final Resources resources = Assets.createResources();
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
        final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, Level.MAP);
        final Tileset tileset = loaded.getMap(Level.THINGS_LAYER).getTileset();
        final List<TileMap> layers = Wilds.layers(group, tileset);
        try
        {
            assertEquals(Plan.LAYERS, layers.size());
            for (final TileMap map : layers)
            {
                assertEquals(Wilds.WIDTH, map.getWidth());
                assertEquals(Wilds.HEIGHT, map.getHeight());
                for (int tile = 0; tile < tileset.getTileCount(); tile++)
                {
                    assertEquals(tileset.getCollision(tile), map.getTileset().getCollision(tile));
                }
            }
            final TileMap first = layers.get(0);
            assertThrows(UnsupportedOperationException.class, () -> layers.add(first));

            final Level level = Wilds.create(layers, FIRST);

            assertNotNull(level);
            assertEquals(layers.get(1), level.getThings());
            assertTrue(level.isFree((int) level.getStartX(), (int) level.getStartY()));
        }
        finally
        {
            for (final TileMap map : layers)
            {
                map.close();
            }
            loaded.close();
            group.release();
        }
    }

    /**
     * A dirt or ash cell with no side on the grass but a diagonal one rounds that corner, with the tile of the first
     * corner on the grass; a cell with a side on the grass keeps its joined tile, and the corner tiles appear in the
     * levels.
     */
    @Test
    void testCorners()
    {
        final int[][] diagonals =
        {
            {
                1, 1
            },
            {
                1, -1
            },
            {
                -1, -1
            },
            {
                -1, 1
            }
        };
        int found = 0;
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final TileMap ground = assets.createWilds(seed).getGround();
            for (int y = 1; y < ground.getHeight() - 1; y++)
            {
                for (int x = 1; x < ground.getWidth() - 1; x++)
                {
                    final int tile = ground.get(x, y);
                    final boolean dirt = tile >= TilesTest.DIRT_CORNERS && tile < TilesTest.DIRT_CORNERS + diagonals.length;
                    final boolean ash = tile >= TilesTest.ASH_CORNERS && tile < TilesTest.ASH_CORNERS + diagonals.length;
                    if (dirt || ash)
                    {
                        final int corner = tile - (dirt ? TilesTest.DIRT_CORNERS : TilesTest.ASH_CORNERS);
                        assertTrue(isGrass(ground.get(x + diagonals[corner][0], y + diagonals[corner][1])));
                        assertFalse(isGrass(ground.get(x, y + 1)) || isGrass(ground.get(x + 1, y))
                                    || isGrass(ground.get(x, y - 1)) || isGrass(ground.get(x - 1, y)));
                        found++;
                    }
                }
            }
        }
        assertTrue(found > 0);
    }

    /**
     * Tells whether a ground tile is grass.
     *
     * @param tile The tile.
     * @return {@code true} for grass.
     */
    private static boolean isGrass(int tile)
    {
        final boolean plain = tile >= Tiles.GRASS && tile < Tiles.GRASS + TilesTest.GRASS_COUNT;
        final boolean detail = tile >= Tiles.GRASS_DETAILS && tile < Tiles.GRASS_DETAILS + Tiles.GRASS_DETAIL_COUNT;
        return plain || detail || isIn(tile, Tiles.BLEAK_GRASSES, Tiles.VARIANT_COUNT);
    }

    /**
     * Tells whether a tile is in a run of tiles.
     *
     * @param tile The tile.
     * @param first The first tile of the run.
     * @param count The count of tiles of the run.
     * @return {@code true} if the tile is in the run.
     */
    private static boolean isIn(int tile, int first, int count)
    {
        return tile >= first && tile < first + count;
    }

    /**
     * The grounds of the random levels mix the variants of their tiles (ADR-0313): over the seeds, every grass tile
     * with a detail, every grass tile of the bleak lands and every inner variant of the dirt and of the ash appear; an
     * inner variant of the dirt or of the ash has no grass on any side nor on any diagonal; the same seed gives the
     * same ground.
     */
    @Test
    void testGroundVariety()
    {
        final Set<Integer> seen = new HashSet<>();
        for (long seed = FIRST; seed < FIRST + SEEDS; seed++)
        {
            final TileMap ground = assets.createWilds(seed).getGround();
            for (int y = 1; y < ground.getHeight() - 1; y++)
            {
                for (int x = 1; x < ground.getWidth() - 1; x++)
                {
                    final int tile = ground.get(x, y);
                    seen.add(Integer.valueOf(tile));
                    if (isIn(tile, Tiles.DIRT_VARIANTS, Tiles.VARIANT_COUNT)
                        || isIn(tile, Tiles.ASH_VARIANTS, Tiles.VARIANT_COUNT))
                    {
                        assertFalse(isGrassAround(ground, x, y), "Seed " + seed + " at " + x + ", " + y);
                    }
                }
            }
        }
        final int[] firsts =
        {
            Tiles.GRASS_DETAILS, Tiles.BLEAK_GRASSES, Tiles.DIRT_VARIANTS, Tiles.ASH_VARIANTS
        };
        final int[] counts =
        {
            Tiles.GRASS_DETAIL_COUNT, Tiles.VARIANT_COUNT, Tiles.VARIANT_COUNT, Tiles.VARIANT_COUNT
        };
        for (int run = 0; run < firsts.length; run++)
        {
            for (int tile = firsts[run]; tile < firsts[run] + counts[run]; tile++)
            {
                assertTrue(seen.contains(Integer.valueOf(tile)), "Tile " + tile);
            }
        }
        assertTrue(seen.contains(Integer.valueOf(Tiles.DIRT)));
        assertEquals(snapshot(assets.createWilds(FIRST)).get(0), snapshot(assets.createWilds(FIRST)).get(0));
    }

    /**
     * Tells whether grass lies around a cell, on a side or on a diagonal.
     *
     * @param ground The ground.
     * @param x The column, not on an edge.
     * @param y The row, not on an edge.
     * @return {@code true} if one of the eight cells around is grass.
     */
    private static boolean isGrassAround(TileMap ground, int x, int y)
    {
        boolean grass = false;
        for (int dy = -1; dy <= 1; dy++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                grass |= isGrass(ground.get(x + dx, y + dy));
            }
        }
        return grass;
    }
}
