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

import java.util.Locale;

import com.b3dgs.lionengine.pathfinding.GridDistances;
import com.b3dgs.lionengine.pathfinding.PathGrid;

/**
 * The layout of a maze: its walls, its corridors, the house of the jellies and its door, the pearls and the sea stars
 * at the start of a level, and the spawns of the puffers.
 *
 * <p>
 * A layout is written as {@value #HEIGHT} rows of {@value #WIDTH} characters, the top row first: {@code #} a wall,
 * {@code .} a corridor with a pearl, {@code o} a corridor with a sea star, {@code _} a corridor without anything,
 * {@code P} a spawn of a puffer (two of them, on one row: player 1 on the left, player 2 on the right, a single puffer
 * between them), {@code =} the door of the house and {@code h} the house. A row whose two ends are corridors is a
 * tunnel: leaving it on one side comes back on the other.
 * </p>
 *
 * <p>
 * A tile is the index {@code y * WIDTH + x}, {@code y} counted up from the bottom row, as the world. The distances to
 * the exit of the house (the tile above the door) and to its center are computed once, through the door, for the
 * jellies that leave or come back home. Immutable once created.
 * </p>
 */
final class Maze
{
    /** Width, in tiles. */
    static final int WIDTH = 35;
    /** Height, in tiles. */
    static final int HEIGHT = 21;
    /** Number of tiles. */
    static final int SIZE = WIDTH * HEIGHT;
    /** No tile. */
    static final int NONE = -1;
    /** Distance of a tile that cannot be reached. */
    static final int FAR = GridDistances.UNREACHABLE;
    /** A wall. */
    static final char WALL = '#';
    /** A corridor with a pearl. */
    static final char PEARL = '.';
    /** A corridor with a sea star. */
    static final char STAR = 'o';
    /** A corridor without anything. */
    static final char FLOOR = '_';
    /** A spawn of a puffer. */
    static final char SPAWN = 'P';
    /** The door of the house. */
    static final char DOOR = '=';
    /** The house of the jellies. */
    static final char HOUSE = 'h';

    /** Half a tile. */
    private static final double HALF = 0.5;
    /** Cell that nothing enters. */
    private static final byte BLOCKED = 0;
    /** Corridor. */
    private static final byte PATH = 1;
    /** Door of the house. */
    private static final byte GATE = 2;
    /** Inside of the house. */
    private static final byte ROOM = 3;
    /** Start of the key of the text of the name of a layout. */
    static final String KEY_START = "maze.";
    /** Error of an invalid layout. */
    private static final String ERROR_LAYOUT = "Invalid maze layout: ";

    /**
     * Returns the tile at a position.
     *
     * @param x The column, from the left.
     * @param y The row, from the bottom.
     * @return The tile.
     */
    static int tile(int x, int y)
    {
        return y * WIDTH + x;
    }

    /**
     * Returns the column of a tile.
     *
     * @param tile The tile.
     * @return The column, from the left.
     */
    static int getX(int tile)
    {
        return tile % WIDTH;
    }

    /**
     * Returns the row of a tile.
     *
     * @param tile The tile.
     * @return The row, from the bottom.
     */
    static int getY(int tile)
    {
        return tile / WIDTH;
    }

    /**
     * Returns the horizontal position of the center of a tile.
     *
     * @param tile The tile.
     * @return The position, in meters.
     */
    static double getCenterX(int tile)
    {
        return getX(tile) + HALF;
    }

    /**
     * Returns the vertical position of the center of a tile.
     *
     * @param tile The tile.
     * @return The position, in meters.
     */
    static double getCenterY(int tile)
    {
        return getY(tile) + HALF;
    }

    /**
     * Tells whether a layout character is a corridor.
     *
     * @param cell The character.
     * @return {@code true} for a corridor, with or without a pearl, a star or a spawn.
     */
    static boolean isCorridor(char cell)
    {
        return cell == PEARL || cell == STAR || cell == FLOOR || cell == SPAWN;
    }

    /**
     * Tells whether a layout can be played: it has the expected size, every corridor leads somewhere (two corridors
     * around it at least, tunnels included) and every corridor can be reached from any other.
     *
     * @param grid The layout, the top row first.
     * @return {@code true} if playable.
     */
    static boolean isPlayable(char[][] grid)
    {
        boolean playable = grid.length == HEIGHT;
        int corridors = 0;
        int first = NONE;
        for (int row = 0; row < grid.length && playable; row++)
        {
            playable = grid[row].length == WIDTH;
            for (int x = 0; x < WIDTH && playable; x++)
            {
                if (isCorridor(grid[row][x]))
                {
                    corridors++;
                    first = row * WIDTH + x;
                    playable = countCorridors(grid, x, row) >= 2;
                }
            }
        }
        return playable && first != NONE && countConnected(grid, first) == corridors;
    }

    /**
     * Counts the corridors around a cell of a layout, the two ends of a row being neighbors.
     *
     * @param grid The layout, the top row first.
     * @param x The column.
     * @param row The row, from the top.
     * @return The number of corridors around.
     */
    private static int countCorridors(char[][] grid, int x, int row)
    {
        int count = 0;
        for (final Direction direction : Direction.MOVES)
        {
            final int around = row - direction.getDy();
            if (around >= 0 && around < HEIGHT && isCorridor(grid[around][Math.floorMod(x + direction.getDx(), WIDTH)]))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Counts the corridors connected to one of them.
     *
     * @param grid The layout, the top row first.
     * @param start The corridor, as {@code row * WIDTH + x}, the row from the top.
     * @return The number of corridors connected, the start included.
     */
    private static int countConnected(char[][] grid, int start)
    {
        final boolean[] seen = new boolean[SIZE];
        final int[] queue = new int[SIZE];
        int tail = 0;
        queue[0] = start;
        tail++;
        seen[start] = true;
        int head = 0;
        while (head < tail)
        {
            final int cell = queue[head];
            head++;
            for (final Direction direction : Direction.MOVES)
            {
                final int row = cell / WIDTH - direction.getDy();
                final int next = row * WIDTH + Math.floorMod(cell % WIDTH + direction.getDx(), WIDTH);
                if (row >= 0 && row < HEIGHT && !seen[next] && isCorridor(grid[row][next % WIDTH]))
                {
                    seen[next] = true;
                    queue[tail] = next;
                    tail++;
                }
            }
        }
        return tail;
    }

    /** Name of the layout, such as {@code CORAL}. */
    private final String name;
    /** Key of the text of the name shown in the menu and the display, such as {@code maze.coral}. */
    private final String key;
    /** Kind of each tile. */
    private final byte[] cells = new byte[SIZE];
    /** Tiles with a pearl at the start of a level. */
    private final boolean[] pearls = new boolean[SIZE];
    /** Tiles with a sea star at the start of a level. */
    private final boolean[] stars = new boolean[SIZE];
    /** Spawns of player 1 and player 2. */
    private final int[] spawns =
    {
        NONE, NONE
    };
    /** Tile above the door. */
    private final int exit;
    /** Center of the house. */
    private final int home;
    /** Tiles of the house, the nearest to its center first. */
    private final int[] rooms;
    /** Distance of each tile to the exit, through the door. */
    private final int[] toExit = new int[SIZE];
    /** Distance of each tile to the center of the house, through the door. */
    private final int[] toHome = new int[SIZE];
    /** Breadth-first search of the distances. */
    private final GridDistances search = new GridDistances(WIDTH, HEIGHT);

    /**
     * Reads a layout.
     *
     * @param name The name of the layout, whose text in the strings has the key {@code maze.} and the name in small
     *            letters.
     * @param grid The layout, the top row first.
     * @throws IllegalArgumentException If the layout is not playable, or lacks the door or a spawn.
     */
    Maze(String name, char[][] grid)
    {
        if (!isPlayable(grid))
        {
            throw new IllegalArgumentException(ERROR_LAYOUT + name);
        }
        this.name = name;
        key = KEY_START + name.toLowerCase(Locale.ROOT);
        final int door = read(grid);
        if (door == NONE || spawns[1] == NONE || getY(spawns[0]) != getY(spawns[1]))
        {
            throw new IllegalArgumentException(ERROR_LAYOUT + name);
        }
        exit = door + WIDTH;
        home = door - 2 * WIDTH;
        distances(exit, toExit);
        distances(home, toHome);
        rooms = sortHouse();
    }

    /**
     * Reads the cells, the pearls, the sea stars and the spawns of a layout.
     *
     * @param grid The layout, the top row first.
     * @return The door, {@link #NONE} if none.
     */
    private int read(char[][] grid)
    {
        int door = NONE;
        for (int row = 0; row < HEIGHT; row++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                final int tile = tile(x, HEIGHT - 1 - row);
                final char cell = grid[row][x];
                cells[tile] = kind(cell);
                pearls[tile] = cell == PEARL;
                stars[tile] = cell == STAR;
                if (cell == DOOR)
                {
                    door = tile;
                }
                else if (cell == SPAWN)
                {
                    spawns[spawns[0] == NONE ? 0 : 1] = tile;
                }
            }
        }
        return door;
    }

    /**
     * Returns the kind of a layout character.
     *
     * @param cell The character.
     * @return The kind.
     */
    private static byte kind(char cell)
    {
        final byte kind;
        if (isCorridor(cell))
        {
            kind = PATH;
        }
        else if (cell == DOOR)
        {
            kind = GATE;
        }
        else if (cell == HOUSE)
        {
            kind = ROOM;
        }
        else
        {
            kind = BLOCKED;
        }
        return kind;
    }

    /**
     * Lists the tiles of the house, the nearest to its center first.
     *
     * @return The tiles.
     */
    private int[] sortHouse()
    {
        int size = 0;
        for (int tile = 0; tile < SIZE; tile++)
        {
            if (cells[tile] == ROOM)
            {
                size++;
            }
        }
        final int[] tiles = new int[size];
        int count = 0;
        for (int distance = 0; count < size; distance++)
        {
            for (int tile = 0; tile < SIZE; tile++)
            {
                if (cells[tile] == ROOM && toHome[tile] == distance)
                {
                    tiles[count] = tile;
                    count++;
                }
            }
        }
        return tiles;
    }

    /**
     * Computes the distance of every tile to a target, through the door and the tunnels, by a breadth-first search.
     *
     * @param target The target.
     * @param out The distances, {@link #FAR} where the target cannot be reached.
     */
    private void distances(int target, int[] out)
    {
        search.compute(new HouseGrid(), getX(target), getY(target), true, false, out);
    }

    /**
     * Returns the tile next to another in a direction, through the tunnels.
     *
     * @param tile The tile.
     * @param direction The direction, {@link Direction#NONE} for the tile itself.
     * @return The next tile, {@link #NONE} above the top row or below the bottom row.
     */
    static int step(int tile, Direction direction)
    {
        final int y = getY(tile) + direction.getDy();
        final int next;
        if (y < 0 || y >= HEIGHT)
        {
            next = NONE;
        }
        else
        {
            next = tile(Math.floorMod(getX(tile) + direction.getDx(), WIDTH), y);
        }
        return next;
    }

    /**
     * Tells whether a tile can be entered.
     *
     * @param tile The tile, {@link #NONE} for none.
     * @param house {@code true} for a jelly allowed through the door and inside the house.
     * @return {@code true} for a corridor, or the door and the house when allowed.
     */
    boolean canEnter(int tile, boolean house)
    {
        return tile != NONE && (cells[tile] == PATH || house && cells[tile] != BLOCKED);
    }

    /**
     * Tells whether a position is a wall, outside the maze included.
     *
     * @param x The column.
     * @param y The row, from the bottom.
     * @return {@code true} for a wall or outside.
     */
    boolean isWall(int x, int y)
    {
        final boolean outside = x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT;
        return outside || cells[tile(x, y)] == BLOCKED;
    }

    /**
     * Tells whether a tile is the door of the house.
     *
     * @param tile The tile.
     * @return {@code true} for the door.
     */
    boolean isDoor(int tile)
    {
        return cells[tile] == GATE;
    }

    /**
     * Tells whether a tile has a pearl at the start of a level.
     *
     * @param tile The tile.
     * @return {@code true} if it has.
     */
    boolean hasPearl(int tile)
    {
        return pearls[tile];
    }

    /**
     * Tells whether a tile has a sea star at the start of a level.
     *
     * @param tile The tile.
     * @return {@code true} if it has.
     */
    boolean hasStar(int tile)
    {
        return stars[tile];
    }

    /**
     * Returns the name.
     *
     * @return The name of the layout, such as {@code CORAL}.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the key of the text of the name, shown in the menu and the display in the language of the player.
     *
     * @return The key, {@code maze.} and the name in small letters.
     */
    String getKey()
    {
        return key;
    }

    /**
     * Returns the spawn of a puffer.
     *
     * @param players The number of puffers.
     * @param player The index of the puffer.
     * @return The tile: the middle of the two spawns for a single puffer.
     */
    int getSpawn(int players, int player)
    {
        final int spawn;
        if (players == 1)
        {
            spawn = (spawns[0] + spawns[1]) / 2;
        }
        else
        {
            spawn = spawns[player];
        }
        return spawn;
    }

    /**
     * Returns the tile above the door, where the jellies leave the house.
     *
     * @return The tile.
     */
    int getExit()
    {
        return exit;
    }

    /**
     * Returns the center of the house, where the eaten jellies go back.
     *
     * @return The tile.
     */
    int getHome()
    {
        return home;
    }

    /**
     * Returns a tile of the house.
     *
     * @param index The index, {@code 0} for the center, then the next nearest; wraps around.
     * @return The tile.
     */
    int getHouse(int index)
    {
        return rooms[index % rooms.length];
    }

    /**
     * Returns the distance of a tile to the exit of the house, through the door.
     *
     * @param tile The tile.
     * @return The distance, in tiles, {@link #FAR} if it cannot be reached.
     */
    int getDistanceToExit(int tile)
    {
        return toExit[tile];
    }

    /**
     * Returns the distance of a tile to the center of the house, through the door.
     *
     * @param tile The tile.
     * @return The distance, in tiles, {@link #FAR} if it cannot be reached.
     */
    int getDistanceToHome(int tile)
    {
        return toHome[tile];
    }

    /**
     * The maze as a grid for the search: a tile is passable when a jelly may enter it, the door and the house included.
     */
    private final class HouseGrid implements PathGrid
    {
        /**
         * Creates the view of the maze.
         */
        HouseGrid()
        {
            super();
        }

        @Override
        public int getWidth()
        {
            return WIDTH;
        }

        @Override
        public int getHeight()
        {
            return HEIGHT;
        }

        @Override
        public boolean isPassable(int x, int y)
        {
            return canEnter(tile(x, y), true);
        }
    }
}
