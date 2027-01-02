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
package com.b3dgs.lionengine.showcase.demos.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Tests the demos of the maps and of the cameras.
 */
final class WorldsTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    WorldsTest()
    {
        super();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Copies a map.
     *
     * @param map The map.
     * @return The tile of each cell.
     */
    private static int[] read(TileMap map)
    {
        final int[] tiles = new int[map.getWidth() * map.getHeight()];
        for (int cell = 0; cell < tiles.length; cell++)
        {
            tiles[cell] = map.get(cell % map.getWidth(), cell / map.getWidth());
        }
        return tiles;
    }

    /**
     * Counts the cells that differ.
     *
     * @param first The tiles.
     * @param second The other ones.
     * @return The number of cells.
     */
    private static int compare(int[] first, int[] second)
    {
        int count = 0;
        for (int cell = 0; cell < first.length; cell++)
        {
            count += first[cell] == second[cell] ? 0 : 1;
        }
        return count;
    }

    /**
     * Test the shapes of the shores: 256 neighborhoods give the 47 images, all used.
     */
    @Test
    void testShapes()
    {
        final Set<Integer> shapes = new HashSet<>();
        for (int mask = 0; mask < 256; mask++)
        {
            shapes.add(Integer.valueOf(IslandRules.getShape(mask)));
        }

        assertEquals(IslandRules.SHAPES, shapes.size());
        assertEquals(255, IslandRules.getShape(255));
        assertEquals(0, IslandRules.getShape(0));
    }

    /**
     * Test the islands: the brush changes the land and its shores only around it, new islands change most of them.
     */
    @Test
    void testTiles()
    {
        final TilesDemo demo = fixture.open(TilesDemo::new);
        final int[] before = read(demo.getMap());
        fixture.press(Key.RIGHT);
        fixture.step();
        final int painted = compare(before, read(demo.getMap()));
        fixture.release(Key.RIGHT);

        assertTrue(painted <= 16, "Cells " + painted);

        fixture.play(2.0);

        assertEquals(painted, compare(before, read(demo.getMap())));

        fixture.tap(DemoControls.SECOND);

        assertTrue(compare(before, read(demo.getMap())) > painted);
    }

    /**
     * Test the town: a cell is built on, goes through the things, then is free again.
     */
    @Test
    void testTown()
    {
        final IsometricDemo demo = fixture.open(IsometricDemo::new);
        fixture.play(3.0);
        final Town town = demo.getTown();

        assertTrue(town.isPassable(0, 1));
        assertFalse(town.isPassable(0, 0));
        assertTrue(town.getCost(6, 8) > town.getCost(0, 1));

        town.change(0, 1);

        assertFalse(town.isPassable(0, 1));

        town.change(0, 1);
        town.change(0, 1);
        town.change(0, 1);

        assertTrue(town.isPassable(0, 1));

        final String light = fixture.getLine(0);
        fixture.tap(DemoControls.SECOND);

        assertNotEquals(light, fixture.getLine(0));
    }

    /**
     * Test the way: the piece goes around the wall, one cell after the other, and ends on the goal.
     */
    @Test
    void testRoute()
    {
        final Route route = new Route(new Wall(), GridMoves.FOUR, 0, 0, 4.0);

        assertTrue(route.go(2, 0));
        assertEquals(7, route.getPath().getLength());

        int steps = 0;
        while (!route.isArrived() && steps < 1_000)
        {
            final int x = route.getToX();
            final int y = route.getToY();
            route.update(DemoFixture.STEP);

            assertTrue(Math.abs(route.getToX() - x) + Math.abs(route.getToY() - y) <= 1);
            assertFalse(route.getToX() == 1 && route.getToY() < 2);

            steps++;
        }
        for (int i = 0; i < 60; i++)
        {
            route.update(DemoFixture.STEP);
        }

        assertEquals(2, route.getToX());
        assertEquals(0, route.getToY());
        assertEquals(1.0, route.mix(0.0, 1.0), DELTA);
        assertFalse(route.go(1, 0));
        assertTrue(route.isArrived());
    }

    /**
     * Test the hexagons: the piece moves by itself, and a new land keeps it on its cell.
     */
    @Test
    void testHexagons()
    {
        final HexagonsDemo demo = fixture.open(HexagonsDemo::new);
        final int x = demo.getRoute().getToX();
        final int y = demo.getRoute().getToY();
        fixture.play(5.0);

        assertTrue(demo.getRoute().getToX() != x || demo.getRoute().getToY() != y);

        final int toX = demo.getRoute().getToX();
        final int toY = demo.getRoute().getToY();
        fixture.press(Key.RIGHT);
        fixture.tap(DemoControls.FIRST);

        assertTrue(Math.abs(demo.getRoute().getToX() - toX) <= 1);
        assertTrue(Math.abs(demo.getRoute().getToY() - toY) <= 1);
    }

    /**
     * Test the camera: it follows the red car, and the keys zoom.
     */
    @Test
    void testCamera()
    {
        final CameraDemo demo = fixture.open(CameraDemo::new);
        fixture.play(1.0);
        final double x = demo.getCamera().getX();
        final double scale = demo.getCamera().getPixelsPerMeter();
        fixture.press(Key.UP);
        fixture.play(2.0);

        assertNotEquals(x, demo.getCamera().getX());
        assertTrue(demo.getCamera().getPixelsPerMeter() > scale);

        final String angle = fixture.getLine(1);
        fixture.press(Key.LEFT);
        fixture.play(0.5);

        assertNotEquals(angle, fixture.getLine(1));
    }

    /**
     * Test the circuit: each car stays on the road and turns with it.
     */
    @Test
    void testCircuit()
    {
        final Circuit circuit = new Circuit(fixture.getKit());
        final double first = circuit.getHeading(0);
        for (int i = 0; i < 600; i++)
        {
            circuit.update(DemoFixture.STEP, 1.0);
            for (int car = 0; car < Circuit.CARS; car++)
            {
                final int tile = circuit.getMap().get((int) circuit.getX(car), (int) circuit.getY(car));

                assertEquals(3, tile, "Car " + car + " at step " + i);
            }
        }

        assertNotEquals(first, circuit.getHeading(0));
        assertEquals(-20.0, Circuit.getTurn(10.0, 350.0), DELTA);
        assertEquals(20.0, Circuit.getTurn(350.0, 10.0), DELTA);
    }

    /**
     * Test the split screen: one view at first or several, each with its own part of the frame.
     */
    @Test
    void testSplit()
    {
        final SplitDemo demo = fixture.open(SplitDemo::new);
        final Set<Integer> counts = new HashSet<>();
        for (int i = 0; i < 4; i++)
        {
            fixture.step();
            counts.add(Integer.valueOf(demo.getViews().getCount()));
            fixture.tap(DemoControls.FIRST);
        }

        assertTrue(counts.contains(Integer.valueOf(Circuit.CARS)), counts::toString);
        assertTrue(counts.size() > 1, counts::toString);
    }

    /**
     * Test the developer view: shapes move, touch each other and stay inside.
     */
    @Test
    void testDebug()
    {
        final DebugDemo demo = fixture.open(DebugDemo::new);
        final Arena arena = demo.getArena();
        int contacts = 0;
        for (int i = 0; i < 180; i++)
        {
            fixture.step();
            contacts += arena.getContacts();
        }

        assertEquals(Arena.COUNT, Arena.getCount());
        assertTrue(contacts > 0);
        for (int i = 0; i < Arena.getCount(); i++)
        {
            final double x = arena.getX(i, 1.0);

            assertTrue(x > -1.0 && x < DemoKit.WIDTH / 20.0 + 1.0, "Shape at " + x);
        }
    }

    /**
     * Four columns of three rows, cut by a wall open at the top only.
     */
    private static final class Wall implements CostGrid
    {
        /**
         * Creates the grid.
         */
        Wall()
        {
            super();
        }

        @Override
        public int getWidth()
        {
            return 4;
        }

        @Override
        public int getHeight()
        {
            return 3;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return x != 1 || y == 2;
        }

        @Override
        public double getCost(int x, int y)
        {
            return 1.0;
        }
    }
}
