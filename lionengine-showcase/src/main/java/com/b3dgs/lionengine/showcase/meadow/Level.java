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
package com.b3dgs.lionengine.showcase.meadow;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The level as designed: a text file of rows of characters, the top row first, one character per tile, read once.
 *
 * <p>
 * Characters: {@code .} empty, {@code #} ground (grass on top, dirt under), {@code S} stone, {@code B} brick,
 * {@code C} a bonus block holding a coin, {@code H} a bonus block holding a heart, {@code =} a one-way plank,
 * {@code o} a coin, {@code @} the start of the fox, {@code G} the den (the goal), the monsters of {@link Kind}
 * ({@code h}, {@code k}, {@code e}, {@code v}), and the decorations, which block nothing: {@code f} flower, {@code w}
 * tall grass, {@code u} bush, {@code s} sign. The bottom row is row {@code 0}, like the world; outside the level,
 * nothing is solid: the fox falls into the pits under the bottom row.
 * </p>
 */
final class Level
{
    /** The level of the game. */
    static final ResourceKey MEADOW = new ResourceKey("levels/meadow.txt");
    /** Empty. */
    static final char EMPTY = '.';
    /** Ground. */
    static final char GROUND = '#';
    /** Stone. */
    static final char STONE = 'S';
    /** Brick. */
    static final char BRICK = 'B';
    /** Bonus block with a coin. */
    static final char COIN_BLOCK = 'C';
    /** Bonus block with a heart. */
    static final char HEART_BLOCK = 'H';
    /** One-way plank. */
    static final char PLANK = '=';
    /** Coin. */
    static final char COIN = 'o';
    /** Start of the fox. */
    static final char START = '@';
    /** The den. */
    static final char GOAL = 'G';

    /** Solid characters. */
    private static final String SOLIDS = "#SBCH";

    /**
     * Reads a level.
     *
     * @param resources The resources.
     * @param key The key of the level file.
     * @return The level.
     * @throws UncheckedIOException If the file cannot be read.
     * @throws IllegalArgumentException If the level is not valid.
     */
    static Level load(Resources resources, ResourceKey key)
    {
        final List<String> rows = new ArrayList<>();
        try (InputStream input = resources.open(key);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8)))
        {
            String line = reader.readLine();
            while (line != null)
            {
                if (!line.isEmpty())
                {
                    rows.add(line);
                }
                line = reader.readLine();
            }
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return new Level(rows.toArray(new String[0]));
    }

    /** Rows, the bottom row first. */
    private final char[][] cells;
    /** Width, in tiles. */
    private final int width;
    /** Monster spawns, as tile indices {@code y * width + x}. */
    private final int[] spawns;
    /** Tile of the start. */
    private final int startTile;
    /** Tile of the den. */
    private final int goalTile;

    /**
     * Creates a level.
     *
     * @param rows The rows, the top row first, all of the same width.
     * @throws IllegalArgumentException If the rows differ in width, or the start or the den is missing or given twice.
     */
    Level(String... rows)
    {
        width = rows[0].length();
        cells = new char[rows.length][];
        final List<Integer> monsters = new ArrayList<>();
        int foundStart = -1;
        int foundGoal = -1;
        for (int y = 0; y < rows.length; y++)
        {
            final String row = rows[rows.length - 1 - y];
            if (row.length() != width)
            {
                throw new IllegalArgumentException("Row " + y + " is not " + width + " wide");
            }
            cells[y] = row.toCharArray();
            for (int x = 0; x < width; x++)
            {
                final char symbol = cells[y][x];
                if (symbol == START)
                {
                    foundStart = unique(foundStart, y * width + x, "start");
                }
                else if (symbol == GOAL)
                {
                    foundGoal = unique(foundGoal, y * width + x, "den");
                }
                else if (Kind.of(symbol) != null)
                {
                    monsters.add(Integer.valueOf(y * width + x));
                }
            }
        }
        if (foundStart < 0 || foundGoal < 0)
        {
            throw new IllegalArgumentException("No start or no den");
        }
        startTile = foundStart;
        goalTile = foundGoal;
        spawns = monsters.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Checks that a tile is given once.
     *
     * @param previous The tile found before, negative if none.
     * @param tile The tile found.
     * @param name The name of the tile, for the error.
     * @return The tile.
     * @throws IllegalArgumentException If a tile was found before.
     */
    private static int unique(int previous, int tile, String name)
    {
        if (previous >= 0)
        {
            throw new IllegalArgumentException("Two of: " + name);
        }
        return tile;
    }

    /**
     * Returns the width.
     *
     * @return The width, in tiles.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height, in tiles.
     */
    int getHeight()
    {
        return cells.length;
    }

    /**
     * Returns the character of a tile.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return The character, {@link #EMPTY} outside the level.
     */
    char get(int x, int y)
    {
        if (x < 0 || x >= width || y < 0 || y >= cells.length)
        {
            return EMPTY;
        }
        return cells[y][x];
    }

    /**
     * Tells whether a tile is solid as designed: ground, stone, brick and bonus blocks.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return {@code true} if solid; {@code false} outside the level.
     */
    boolean isSolid(int x, int y)
    {
        return SOLIDS.indexOf(get(x, y)) >= 0;
    }

    /**
     * Returns the monster spawns.
     *
     * @return The tiles, {@code y * width + x}, row by row from the bottom; shared, not to be changed.
     */
    int[] getSpawns()
    {
        return spawns;
    }

    /**
     * Returns the tile of the start of the fox.
     *
     * @return The tile, {@code y * width + x}.
     */
    int getStart()
    {
        return startTile;
    }

    /**
     * Returns the tile of the den.
     *
     * @return The tile, {@code y * width + x}.
     */
    int getGoal()
    {
        return goalTile;
    }
}
