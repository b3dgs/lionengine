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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.MapLayers;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * Tests of the level: its file, its three layers, its start, its monsters and its lairs, the cells a walker can enter,
 * the places a monster can walk to from the start, and the refused maps (REQ-DOC-001, REQ-MAP-011, ADR-0182,
 * ADR-0183).
 */
final class LevelTest
{
    /** Width of the level, in tiles. */
    private static final int WIDTH = 80;
    /** Height of the level, in tiles. */
    private static final int HEIGHT = 60;
    /** Column of the start of the soldier, in tiles. */
    private static final double START_X = 40.5;
    /** Row of the start of the soldier, in tiles. */
    private static final double START_Y = 30.5;
    /** Monsters of the level at the start. */
    private static final int MONSTERS = 31;
    /** Lairs of the level. */
    private static final int LAIRS = 9;
    /** A step of the rules, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Type of an object of the level. */
    private static final String START = "start";
    /** Type of an object of the level. */
    private static final String MONSTER = "monster";

    /** The fixtures. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Creates the test.
     */
    LevelTest()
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
     * Tells whether a place is open ground: inside the map, in a cell without wall, rock or water. The cell of a tree
     * is open ground, as only its trunk stops a walker.
     *
     * @param level The level.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if the place is open.
     */
    static boolean isOpen(Level level, double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        final TileMap things = level.getThings();
        final boolean inside = column >= 0 && column < level.getWidth() && row >= 0 && row < level.getHeight();
        return inside && (things.isEmpty(column, row)
                          || things.getTileset().getCollision(things.get(column, row)) != TileCollision.SOLID);
    }

    /**
     * Tells whether a cell can be reached from the start, walking by the four straight moves.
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
     * Loads the layers of the level of the game, on a cache of its own, and rebuilds them with other objects.
     *
     * @param objects The objects of the new layers.
     * @param names The names of the layers.
     * @return The level made of them.
     */
    private static Level rebuild(List<TiledObject> objects, List<String> names)
    {
        final Resources resources = PackagedResources.create(Level.class);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
        try
        {
            final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, Level.MAP);
            final List<TileMap> maps = new ArrayList<>();
            for (final String name : names)
            {
                maps.add(loaded.layers().getMap(name));
            }
            return new Level(new TiledLayers(new MapLayers(names, maps), objects));
        }
        finally
        {
            group.release();
        }
    }

    /**
     * The level is 80 by 60 tiles, its three layers have that size, and the start is where the soldier stands.
     */
    @Test
    void testFile()
    {
        final Level level = fixtures.getLevel();

        assertEquals(WIDTH, level.getWidth());
        assertEquals(HEIGHT, level.getHeight());
        for (final TileMap map : List.of(level.getGround(), level.getThings(), level.getTops()))
        {
            assertEquals(WIDTH, map.getWidth());
            assertEquals(HEIGHT, map.getHeight());
        }
        assertEquals(START_X, level.getStartX());
        assertEquals(START_Y, level.getStartY());
        assertTrue(level.isFree((int) START_X, (int) START_Y));
    }

    /**
     * The monsters and the lairs stand on free cells, at most as many monsters as the hunt lets live, of the two
     * families, and the lairs are all farther from the start than a lair has to be to let a monster out.
     */
    @Test
    void testPlaces()
    {
        final Level level = fixtures.getLevel();
        final List<Level.Place> places = new ArrayList<>(level.getMonsters());
        places.addAll(level.getLairs());

        assertEquals(MONSTERS, level.getMonsters().size());
        assertTrue(level.getMonsters().size() <= Tuning.MAX_MONSTERS);
        assertEquals(LAIRS, level.getLairs().size());
        for (final Level.Place place : places)
        {
            assertTrue(level.isFree((int) Math.floor(place.x()), (int) Math.floor(place.y())), place.toString());
        }
        for (final Level.Place lair : level.getLairs())
        {
            assertTrue(Math.hypot(lair.x() - level.getStartX(), lair.y() - level.getStartY())
                       > Tuning.RESPAWN_DISTANCE);
        }
        for (final boolean bony : new boolean[]
        {
            true, false
        })
        {
            assertTrue(level.getMonsters().stream().anyMatch(place -> place.kind().isBony() == bony));
            assertTrue(level.getLairs().stream().anyMatch(place -> place.kind().isBony() == bony));
        }
        final List<Level.Place> monsters = level.getMonsters();
        final List<Level.Place> lairs = level.getLairs();
        assertThrows(UnsupportedOperationException.class, monsters::clear);
        assertThrows(UnsupportedOperationException.class, lairs::clear);
    }

    /**
     * A cell is free inside the map when nothing solid stands in it, and never outside; the grid of the paths agrees
     * with it inside, and the walls are in the level.
     */
    @Test
    void testCells()
    {
        final Level level = fixtures.getLevel();
        int solid = 0;

        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                assertEquals(level.isFree(x, y), level.isPassable(x, y));
                solid += level.isFree(x, y) ? 0 : 1;
            }
        }

        assertTrue(solid > 0);
        assertTrue(solid < WIDTH * HEIGHT);
        assertFalse(level.isFree(-1, 0));
        assertFalse(level.isFree(0, -1));
        assertFalse(level.isFree(WIDTH, 0));
        assertFalse(level.isFree(0, HEIGHT));
        assertFalse(level.isFree(0, 0));
        assertFalse(level.isFree(24, 40));
    }

    /**
     * Every monster and every lair can be reached from the start, so that a monster that sees the soldier can come to
     * it.
     */
    @Test
    void testReachable()
    {
        final Level level = fixtures.getLevel();
        final boolean[] seen = reach(level);

        for (final Level.Place place : level.getMonsters())
        {
            assertTrue(seen[(int) Math.floor(place.y()) * WIDTH + (int) Math.floor(place.x())], place.toString());
        }
        for (final Level.Place place : level.getLairs())
        {
            assertTrue(seen[(int) Math.floor(place.y()) * WIDTH + (int) Math.floor(place.x())], place.toString());
        }
    }

    /**
     * A map without start, with two starts, with an unknown kind of monster or without one of the layers is refused;
     * a map with a start and nothing else is a level without monsters.
     */
    @Test
    void testRefused()
    {
        final List<String> names = List.of(Level.GROUND_LAYER, Level.THINGS_LAYER, Level.TOPS_LAYER);
        final TiledObject start = new TiledObject("", START, 1.0, 1.0, 0.0, 0.0, Map.of());
        final TiledObject dragon = new TiledObject("", MONSTER, 3.0, 1.0, 0.0, 0.0, Map.of("kind", "dragon"));
        final TiledObject goblin = new TiledObject("", MONSTER, 3.0, 1.0, 0.0, 0.0, Map.of("kind", "goblin"));
        final TiledObject nameless = new TiledObject("", MONSTER, 3.0, 1.0, 0.0, 0.0, Map.of());

        final List<TiledObject> alone = List.of(start);
        final List<TiledObject> none = List.of(goblin);
        final List<TiledObject> twice = List.of(start, start);
        final List<TiledObject> unknown = List.of(start, dragon);
        final List<TiledObject> unnamed = List.of(start, nameless);
        final List<String> two = List.of(Level.GROUND_LAYER, Level.THINGS_LAYER);

        assertThrows(IllegalArgumentException.class, () -> rebuild(none, names));
        assertThrows(IllegalArgumentException.class, () -> rebuild(twice, names));
        assertThrows(IllegalArgumentException.class, () -> rebuild(unknown, names));
        assertThrows(IllegalArgumentException.class, () -> rebuild(unnamed, names));
        assertThrows(IllegalArgumentException.class, () -> rebuild(alone, two));
        final Level bare = rebuild(alone, names);
        assertNotNull(bare);
        assertEquals(0, bare.getMonsters().size());
        assertEquals(0, bare.getLairs().size());
        assertEquals(1.0, bare.getStartX());
        assertEquals(1.0, bare.getStartY());
        bare.close();
    }

    /**
     * A hunt on a level without lair goes on with no monster coming out, past the time a lair would let one out
     * (regression: the draw of a lair among none was refused by the random source).
     */
    @Test
    void testNoLair()
    {
        final TiledObject start = new TiledObject("", START, 1.0, 1.0, 0.0, 0.0, Map.of());
        final Level bare = rebuild(List.of(start), List.of(Level.GROUND_LAYER, Level.THINGS_LAYER, Level.TOPS_LAYER));
        final Stage stage = new Stage(bare, fixtures.getCatalog(), 1L);
        final int steps = (int) Math.ceil((Tuning.READY_TIME + Tuning.RESPAWN_TIME * 3.0) / STEP);

        for (int i = 0; i < steps; i++)
        {
            stage.update(STEP);
        }

        assertEquals(Phase.HUNTING, stage.getPhase());
        assertEquals(0, stage.getAlive());
        assertEquals(0, stage.getKills());
        bare.close();
    }

    /**
     * The hollow has a house of boards and a paved chapel, their insides sheltered; the start, the walls and what is
     * outside the map are not, and only the cells of the map that hold a wall are walls.
     */
    @Test
    void testShelter()
    {
        final Level level = fixtures.getLevel();
        int house = 0;
        int chapel = 0;
        int walls = 0;
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final Shelter shelter = level.getShelter(x + 0.5, y + 0.5);
                house += shelter == Shelter.HOUSE ? 1 : 0;
                chapel += shelter == Shelter.CHAPEL ? 1 : 0;
                walls += level.isWall(x, y) ? 1 : 0;
            }
        }
        assertTrue(house > LAIRS);
        assertTrue(chapel > LAIRS);
        assertTrue(walls > house + chapel);
        assertTrue(house + chapel < WIDTH * HEIGHT / LAIRS);
        assertEquals(Shelter.NONE, level.getShelter(START_X, START_Y));
        assertEquals(Shelter.NONE, level.getShelter(-1.0, START_Y));
        assertEquals(Shelter.NONE, level.getShelter(START_X, HEIGHT));
        assertFalse(level.isWall(-1, 0));
        assertFalse(level.isWall(0, HEIGHT));
    }
}
