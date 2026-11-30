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
package com.b3dgs.lionengine.showcase.reef;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test {@link WalkSystem#walk(Maze, Walker, double)} and {@link Walker}: straight walks, turns at the center of a tile,
 * early wishes, reversals, stops at walls, tunnels and the door of the house (ADR-0110).
 */
final class WalkSystemTest
{
    /** Tolerance of the progress. */
    private static final double EPSILON = 1.0E-9;
    /** Middle row of Coral: its tunnel. */
    private static final int TUNNEL = Maze.HEIGHT / 2;

    /** The maze: Coral. */
    private Maze maze;
    /** The walker. */
    private Walker walker;

    /**
     * Creates the maze and the walker.
     */
    @BeforeEach
    void prepare()
    {
        maze = MazeLayouts.create(0);
        walker = Walker.TYPE.create();
    }

    /**
     * A walker at the center of a tile starts in its wish, and spends the distance tile by tile.
     */
    @Test
    void testStraight()
    {
        final int spawn = maze.getSpawn(1, 0);
        walker.place(spawn, Direction.NONE);
        walker.setWish(Direction.LEFT);

        WalkSystem.walk(maze, walker, 2.25);

        assertEquals(Direction.LEFT, walker.getDirection());
        assertEquals(spawn - 2, walker.getTile());
        assertEquals(0.25, walker.getProgress(), EPSILON);
        assertEquals(Maze.getCenterX(spawn) - 2.25, walker.getX(), EPSILON);
        assertEquals(spawn - 2, walker.getOccupied());
        assertEquals(spawn - 3, walker.getNext());
    }

    /**
     * A wish to go back reverses at once; a wish across is taken at the next center where it can be entered.
     */
    @Test
    void testTurns()
    {
        final int start = Maze.tile(1, 1);
        walker.place(start, Direction.RIGHT);
        WalkSystem.walk(maze, walker, 0.5);
        walker.setWish(Direction.LEFT);
        WalkSystem.walk(maze, walker, 0.25);

        assertEquals(Direction.LEFT, walker.getDirection());
        assertEquals(start + 1, walker.getTile());
        assertEquals(0.75, walker.getProgress(), EPSILON);

        walker.place(start + 1, Direction.RIGHT);
        walker.setWish(Direction.UP);
        WalkSystem.walk(maze, walker, 7.5);
        assertEquals(Direction.UP, walker.getDirection());
        assertEquals(Maze.tile(9, 1), walker.getTile());
        assertEquals(0.5, walker.getProgress(), EPSILON);
    }

    /**
     * A walker stops at the center of a tile before a wall.
     */
    @Test
    void testStop()
    {
        final int corner = Maze.tile(1, 1);
        walker.place(Maze.tile(3, 1), Direction.LEFT);

        WalkSystem.walk(maze, walker, 5.0);

        assertEquals(Direction.NONE, walker.getDirection());
        assertEquals(corner, walker.getTile());
        assertEquals(0.0, walker.getProgress(), 0.0);
    }

    /**
     * Leaving a tunnel on the left comes back on the right.
     */
    @Test
    void testTunnel()
    {
        walker.place(Maze.tile(0, TUNNEL), Direction.LEFT);

        WalkSystem.walk(maze, walker, 1.5);

        assertEquals(Maze.tile(Maze.WIDTH - 1, TUNNEL), walker.getTile());
        assertEquals(Direction.LEFT, walker.getDirection());
    }

    /**
     * Only a walker allowed in the house crosses its door.
     */
    @Test
    void testDoor()
    {
        final int exit = maze.getExit();
        walker.place(exit, Direction.NONE);
        walker.setWish(Direction.DOWN);
        WalkSystem.walk(maze, walker, 1.0);
        assertEquals(exit, walker.getTile());

        walker.setHouse(true);
        WalkSystem.walk(maze, walker, 3.0);
        assertEquals(maze.getHome(), walker.getTile());
    }

    /**
     * Reversing a walker standing still at a center keeps it still; reversing at a center turns it at once.
     */
    @Test
    void testReverse()
    {
        walker.place(Maze.tile(1, 1), Direction.NONE);
        walker.reverse();
        assertEquals(Direction.NONE, walker.getDirection());

        walker.place(Maze.tile(2, 1), Direction.RIGHT);
        walker.reverse();
        assertEquals(Direction.LEFT, walker.getDirection());
        assertEquals(Maze.tile(2, 1), walker.getTile());
    }
}
