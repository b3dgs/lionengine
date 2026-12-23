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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Makes a random map from a seed (real-time-strategy.md, "Maps"), fair by a half turn: every cell written is written
 * with its mirror, so the bottom half (rows {@code 0} to {@value #MIDDLE} minus one) made, the map is made.
 *
 * <p>
 * The start of side 1 is placed in the bottom-left quarter, {@value #START_MIN} to {@value #START_MAX} cells from each
 * edge, a clearing of {@value #START_CLEARING} by {@value #START_CLEARING} cells kept around its town hall. Then, in
 * order, each from the random source of the seed: {@value #LAKES_MIN} to {@value #LAKES_MAX} lakes (blobs of
 * {@value #LAKE_MIN} to {@value #LAKE_MAX} cells grown from a cell), {@value #RIDGES_MIN} or {@value #RIDGES_MAX}
 * ridges of crags (walks of {@value #RIDGE_MIN} to {@value #RIDGE_MAX} steps, 2 cells wide), {@value #FORESTS_MIN} to
 * {@value #FORESTS_MAX} forests (blobs of {@value #FOREST_MIN} to {@value #FOREST_MAX} cells), the first of
 * {@value #START_FOREST_MIN} cells or more grown within {@value MapCheck#TREES_REACH} cells of the start, then the mine
 * of the start {@value MapCheck#MINE_NEAR} to {@value MapCheck#MINE_FAR} cells from its town hall and a middle mine in
 * the bottom half within {@value #MIDDLE_REACH} cells of the middle row, a clearing of {@value #MINE_CLEARING} by
 * {@value #MINE_CLEARING} cells kept around each mine. The free cells no start reaches are filled with crags. A map
 * that fails the checks of {@link MapCheck} is made again from the next seed, {@value #ATTEMPTS} times at most.
 * </p>
 *
 * <p>
 * The random source is the engine's, the same numbers on every platform, so the same seed makes the same map
 * everywhere. The map is written into layers created once with the assets (ADR-0188 decision 5), then auto-tiled
 * (REQ-MAP-016, ADR-0275).
 * </p>
 */
final class RandomMap
{
    /** Maps made before giving up. */
    static final int ATTEMPTS = 20;
    /** The first row of the top half. */
    static final int MIDDLE = Level.SIZE / 2;
    /** Least distance of the town hall of side 1 from the left and the bottom edges, in cells. */
    static final int START_MIN = 6;
    /** Largest distance of the town hall of side 1 from the left and the bottom edges, in cells. */
    static final int START_MAX = 10;
    /** Side of the clearing around a town hall, in cells. */
    static final int START_CLEARING = 11;
    /** Least number of lakes. */
    static final int LAKES_MIN = 2;
    /** Largest number of lakes. */
    static final int LAKES_MAX = 4;
    /** Least cells of a lake. */
    static final int LAKE_MIN = 12;
    /** Largest cells of a lake. */
    static final int LAKE_MAX = 40;
    /** Least number of ridges. */
    static final int RIDGES_MIN = 2;
    /** Largest number of ridges. */
    static final int RIDGES_MAX = 3;
    /** Least steps of a ridge. */
    static final int RIDGE_MIN = 8;
    /** Largest steps of a ridge. */
    static final int RIDGE_MAX = 20;
    /** Least number of forests. */
    static final int FORESTS_MIN = 4;
    /** Largest number of forests. */
    static final int FORESTS_MAX = 7;
    /** Least cells of a forest. */
    static final int FOREST_MIN = 20;
    /** Largest cells of a forest. */
    static final int FOREST_MAX = 80;
    /** Least cells of the forest of the start, a tenth above the trees a start needs. */
    static final int START_FOREST_MIN = 66;
    /** Side of the clearing around a mine, in cells. */
    static final int MINE_CLEARING = 7;
    /** Largest distance of the middle of the middle mine from the middle row, in cells. */
    static final int MIDDLE_REACH = 6;
    /** Nothing in a cell: ground. */
    private static final byte GROUND = 0;
    /** Water in a cell. */
    private static final byte WATER = 1;
    /** A crag in a cell. */
    private static final byte CRAG = 2;
    /** A tree in a cell. */
    private static final byte TREE = 3;
    /** Size of the map, in cells. */
    private static final int SIZE = Level.SIZE;
    /** Size of a town hall and of a mine, in cells. */
    private static final int FOOTPRINT = Mine.SIZE;
    /** Places tried for a mine before the map is given up. */
    private static final int TRIES = 64;
    /** Gold of the mine of a start. */
    private static final int START_GOLD = 4000;
    /** Gold of a middle mine. */
    private static final int MIDDLE_GOLD = 6000;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** The four sides of a cell. */
    private static final int[] SIDES =
    {
        0, 1, 1, 0, 0, -1, -1, 0
    };

    /**
     * Makes a random map in a set of layers.
     *
     * @param layers The four layers the map is written in, created with the assets, in the order of
     *            {@link Level#NAMES}.
     * @param seed The seed: the same seed makes the same map.
     * @return The map, standing until the next one is made in the same layers; {@code null} if no map passed its
     *         checks in {@value #ATTEMPTS} attempts.
     */
    static Level create(List<TileMap> layers, long seed)
    {
        Level level = null;
        for (int attempt = 0; attempt < ATTEMPTS && level == null; attempt++)
        {
            final RandomMap map = new RandomMap(seed + attempt);
            if (map.build())
            {
                level = map.write(layers);
            }
        }
        return level;
    }

    /** The random source of the seed. */
    private final RandomSource random;
    /** What fills each cell, row by row from the bottom. */
    private final byte[] cells = new byte[SIZE * SIZE];
    /** The cells kept clear, row by row from the bottom. */
    private final boolean[] kept = new boolean[SIZE * SIZE];
    /** The bottom-left cells of the town halls, {@code x, y} of each side. */
    private final int[] starts = new int[Side.COUNT * 2];
    /** The mines. */
    private final List<MineSpot> mines = new ArrayList<>();
    /** The direction of the forest of the start from its town hall, in radians. */
    private double forestAngle;

    /**
     * Creates the maker of one map.
     *
     * @param seed The seed.
     */
    private RandomMap(long seed)
    {
        random = new RandomSource(seed);
    }

    /**
     * Returns a whole number of a range.
     *
     * @param min The least value.
     * @param max The largest value, included.
     * @return The number.
     */
    private int between(int min, int max)
    {
        return min + random.nextInt(max - min + 1);
    }

    /**
     * Makes the map and checks it.
     *
     * @return {@code true} if it passed the checks.
     */
    private boolean build()
    {
        final int startX = between(START_MIN, START_MAX);
        final int startY = between(START_MIN, START_MAX);
        starts[0] = startX;
        starts[1] = startY;
        starts[2] = SIZE - FOOTPRINT - startX;
        starts[2 + 1] = SIZE - FOOTPRINT - startY;
        final int margin = (START_CLEARING - FOOTPRINT) / 2;
        keep(startX - margin, startY - margin, START_CLEARING);
        final int lakes = between(LAKES_MIN, LAKES_MAX);
        for (int i = 0; i < lakes; i++)
        {
            grow(WATER, between(LAKE_MIN, LAKE_MAX), random.nextInt(SIZE), random.nextInt(MIDDLE), false);
        }
        final int ridges = between(RIDGES_MIN, RIDGES_MAX);
        for (int i = 0; i < ridges; i++)
        {
            ridge(between(RIDGE_MIN, RIDGE_MAX));
        }
        final int forests = between(FORESTS_MIN, FORESTS_MAX);
        startForest();
        for (int i = 1; i < forests; i++)
        {
            grow(TREE, between(FOREST_MIN, FOREST_MAX), random.nextInt(SIZE), random.nextInt(MIDDLE), false);
        }
        final boolean placed = placeStartMine() && placeMiddleMine();
        if (placed)
        {
            fillPockets();
        }
        return placed && check().findProblem() == null;
    }

    /**
     * Writes a cell and its mirror, unless they are kept clear.
     *
     * @param x The column.
     * @param y The row.
     * @param fill What fills it.
     */
    private void put(int x, int y, byte fill)
    {
        if (isInside(x, y) && !kept[y * SIZE + x])
        {
            cells[y * SIZE + x] = fill;
            cells[(SIZE - 1 - y) * SIZE + SIZE - 1 - x] = fill;
        }
    }

    /**
     * Clears a square and its mirror and keeps them clear.
     *
     * @param left The column of its bottom-left cell.
     * @param bottom The row of its bottom-left cell.
     * @param size Its side, in cells.
     */
    private void keep(int left, int bottom, int size)
    {
        for (int y = Math.max(0, bottom); y < Math.min(SIZE, bottom + size); y++)
        {
            for (int x = Math.max(0, left); x < Math.min(SIZE, left + size); x++)
            {
                put(x, y, GROUND);
                kept[y * SIZE + x] = true;
                kept[(SIZE - 1 - y) * SIZE + SIZE - 1 - x] = true;
            }
        }
    }

    /**
     * Grows a blob from a cell, adding at each step a free side of a cell of the blob drawn at random, in the bottom
     * half.
     *
     * @param fill What fills the blob.
     * @param size The cells of the blob.
     * @param x The column of its first cell.
     * @param y The row of its first cell.
     * @param near {@code true} to keep it within {@value MapCheck#TREES_REACH} cells of the start of side 1.
     * @return The cells of the blob, fewer than asked when it had no room.
     */
    private int grow(byte fill, int size, int x, int y, boolean near)
    {
        final int[] blob = new int[size];
        int count = 0;
        if (isOpen(x, y, near))
        {
            put(x, y, fill);
            blob[count] = y * SIZE + x;
            count++;
        }
        for (int tries = 0; count > 0 && count < size && tries < size * SIZE; tries++)
        {
            final int from = blob[random.nextInt(count)];
            final int side = random.nextInt(SIDES.length / 2) * 2;
            final int nx = from % SIZE + SIDES[side];
            final int ny = from / SIZE + SIDES[side + 1];
            if (isOpen(nx, ny, near))
            {
                put(nx, ny, fill);
                blob[count] = ny * SIZE + nx;
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a blob may take a cell: in the bottom half, empty, not kept, and near the start if asked.
     *
     * @param x The column.
     * @param y The row.
     * @param near {@code true} to ask the cell within {@value MapCheck#TREES_REACH} cells of the start of side 1.
     * @return {@code true} if it may.
     */
    private boolean isOpen(int x, int y, boolean near)
    {
        final boolean free = y < MIDDLE && isInside(x, y) && cells[y * SIZE + x] == GROUND;
        return free && !kept[y * SIZE + x] && (!near || isNearStart(x, y));
    }

    /**
     * Tells whether the middle of a cell is within {@value MapCheck#TREES_REACH} cells of the town hall of side 1.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if near.
     */
    private boolean isNearStart(int x, int y)
    {
        final double middle = FOOTPRINT * HALF;
        return Math.hypot(x + HALF - starts[0] - middle, y + HALF - starts[1] - middle) <= MapCheck.TREES_REACH - 1.0;
    }

    /**
     * Grows the forest of the start: {@value #START_FOREST_MIN} cells or more within {@value MapCheck#TREES_REACH}
     * cells of its town hall, from a cell drawn around it.
     */
    private void startForest()
    {
        forestAngle = random.nextDouble() * 2.0 * Math.PI;
        final double distance = MapCheck.MINE_NEAR + random.nextDouble() * 2.0;
        final double middle = FOOTPRINT * HALF;
        final int x = (int) Math.floor(starts[0] + middle + Math.cos(forestAngle) * distance);
        final int y = (int) Math.floor(starts[1] + middle + Math.sin(forestAngle) * distance);
        grow(TREE, between(START_FOREST_MIN, FOREST_MAX), x, y, true);
    }

    /**
     * Draws a ridge of crags: a walk of whole steps in the bottom half, two cells wide.
     *
     * @param steps The steps of the walk.
     */
    private void ridge(int steps)
    {
        int x = random.nextInt(SIZE);
        int y = random.nextInt(MIDDLE);
        final boolean across = random.nextBoolean();
        for (int step = 0; step < steps; step++)
        {
            if (y < MIDDLE)
            {
                put(x, y, CRAG);
                put(across ? x : x + 1, across ? y + 1 : y, CRAG);
            }
            final int side = random.nextInt(SIDES.length / 2) * 2;
            x += SIDES[side];
            y += SIDES[side + 1];
        }
    }

    /**
     * Places the mine of the start {@value MapCheck#MINE_NEAR} to {@value MapCheck#MINE_FAR} cells from its town hall,
     * on the side away from its forest (within a quarter turn of the opposite direction) so that the clearing of the
     * mine spares the forest, its footprint in the bottom half and out of the clearing of the town hall.
     *
     * @return {@code true} if placed.
     */
    private boolean placeStartMine()
    {
        boolean placed = false;
        for (int tries = 0; tries < TRIES && !placed; tries++)
        {
            final double angle = forestAngle + Math.PI + (random.nextDouble() - HALF) * Math.PI;
            final double distance = MapCheck.MINE_NEAR + random.nextDouble() * (MapCheck.MINE_FAR - MapCheck.MINE_NEAR);
            final int x = (int) Math.round(starts[0] + Math.cos(angle) * distance);
            final int y = (int) Math.round(starts[1] + Math.sin(angle) * distance);
            final double away = Math.hypot((double) x - starts[0], (double) y - starts[1]);
            placed = isMinePlace(x, y) && away >= MapCheck.MINE_NEAR && away <= MapCheck.MINE_FAR;
            if (placed)
            {
                addMine(x, y, START_GOLD);
            }
        }
        return placed;
    }

    /**
     * Places the middle mine in the bottom half, its middle within {@value #MIDDLE_REACH} cells of the middle row.
     *
     * @return {@code true} if placed.
     */
    private boolean placeMiddleMine()
    {
        boolean placed = false;
        for (int tries = 0; tries < TRIES && !placed; tries++)
        {
            final int x = between(2, SIZE - FOOTPRINT - 2);
            final int y = between(MIDDLE - MIDDLE_REACH - 1, MIDDLE - FOOTPRINT - 1);
            placed = isMinePlace(x, y);
            if (placed)
            {
                addMine(x, y, MIDDLE_GOLD);
            }
        }
        return placed;
    }

    /**
     * Tells whether a mine may stand on a footprint: inside the bottom half, off the clearings of the town halls and
     * of the mines already placed.
     *
     * @param left The column of its bottom-left cell.
     * @param bottom The row of its bottom-left cell.
     * @return {@code true} if it may.
     */
    private boolean isMinePlace(int left, int bottom)
    {
        final boolean inside = left >= 1 && bottom >= 1 && left + FOOTPRINT < SIZE && bottom + FOOTPRINT < MIDDLE;
        boolean free = inside;
        for (int y = bottom; y < bottom + FOOTPRINT && free; y++)
        {
            for (int x = left; x < left + FOOTPRINT && free; x++)
            {
                free = !kept[y * SIZE + x];
            }
        }
        return free;
    }

    /**
     * Adds a mine and its mirror, with the clearing around them.
     *
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @param gold The gold of each.
     */
    private void addMine(int x, int y, int gold)
    {
        final int margin = (MINE_CLEARING - FOOTPRINT) / 2;
        keep(x - margin, y - margin, MINE_CLEARING);
        mines.add(new MineSpot(x, y, gold));
        mines.add(new MineSpot(SIZE - FOOTPRINT - x, SIZE - FOOTPRINT - y, gold));
    }

    /**
     * Fills with crags the free cells that the start of side 1 does not reach.
     */
    private void fillPockets()
    {
        final MapCheck check = check();
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                final boolean free = cells[y * SIZE + x] == GROUND && !isFootprint(x, y);
                if (free && !check.isReached(1, x, y))
                {
                    cells[y * SIZE + x] = CRAG;
                }
            }
        }
    }

    /**
     * Tells whether a cell is under the footprint of a town hall or a mine.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if under one.
     */
    private boolean isFootprint(int x, int y)
    {
        boolean under = false;
        for (int side = 0; side < Side.COUNT; side++)
        {
            under = under || isIn(x, y, starts[side * 2], starts[side * 2 + 1]);
        }
        for (final MineSpot mine : mines)
        {
            under = under || isIn(x, y, mine.x(), mine.y());
        }
        return under;
    }

    /**
     * Tells whether a cell is inside the map.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if inside.
     */
    private static boolean isInside(int x, int y)
    {
        return x >= 0 && x < SIZE && y >= 0 && y < SIZE;
    }

    /**
     * Tells whether a cell is in a footprint.
     *
     * @param x The column of the cell.
     * @param y The row of the cell.
     * @param left The column of the bottom-left cell of the footprint.
     * @param bottom The row of the bottom-left cell of the footprint.
     * @return {@code true} if in it.
     */
    private static boolean isIn(int x, int y, int left, int bottom)
    {
        return x >= left && x < left + FOOTPRINT && y >= bottom && y < bottom + FOOTPRINT;
    }

    /**
     * Checks the map as it stands.
     *
     * @return The check.
     */
    private MapCheck check()
    {
        final Ground ground = new Ground(SIZE, SIZE);
        final boolean[] trees = new boolean[SIZE * SIZE];
        for (int cell = 0; cell < cells.length; cell++)
        {
            ground.fill(cell % SIZE, cell / SIZE, cells[cell] != GROUND);
            trees[cell] = cells[cell] == TREE;
        }
        for (int side = 0; side < Side.COUNT; side++)
        {
            ground.occupy(starts[side * 2], starts[side * 2 + 1], FOOTPRINT, true);
        }
        for (final MineSpot mine : mines)
        {
            ground.occupy(mine.x(), mine.y(), FOOTPRINT, true);
        }
        return new MapCheck(ground, trees, starts, mines, FOOTPRINT);
    }

    /**
     * Writes the map into its layers, auto-tiled.
     *
     * @param layers The four layers.
     * @return The level.
     */
    private Level write(List<TileMap> layers)
    {
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                final byte fill = cells[y * SIZE + x];
                layers.get(Level.GROUND_LAYER).set(x, y, ground(x, y));
                set(layers.get(Level.WATER_LAYER), x, y, fill == WATER);
                set(layers.get(Level.MOUNTAINS_LAYER), x, y, fill == CRAG);
                set(layers.get(Level.FOREST_LAYER), x, y, fill == TREE);
            }
        }
        final Level level = new Level(layers, starts, mines);
        level.autoTile();
        return level;
    }

    /**
     * Returns the ground of a cell: mud under the water and beside it, moss beside the trees, grass elsewhere, each in
     * its variants drawn at random. A cell of water draws as if it were not, so that the other cells of a seed keep
     * their ground; the mud under it makes the dirt around it count it, the water lying over dirt (ADR-0318).
     *
     * @param x The column.
     * @param y The row.
     * @return The ground tile.
     */
    private int ground(int x, int y)
    {
        final int variant = random.nextInt(2);
        final int tile;
        if (isBeside(x, y, WATER))
        {
            tile = Level.MUD + variant;
        }
        else if (isBeside(x, y, TREE))
        {
            tile = Level.MOSS + variant;
        }
        else
        {
            tile = Level.GRASS + variant + random.nextInt(2) * 2;
        }
        return cells[y * SIZE + x] == WATER ? Level.MUD + variant : tile;
    }

    /**
     * Tells whether a side of a cell holds something.
     *
     * @param x The column.
     * @param y The row.
     * @param fill What is looked for.
     * @return {@code true} if a side of the cell holds it.
     */
    private boolean isBeside(int x, int y, byte fill)
    {
        boolean found = false;
        for (int side = 0; side < SIDES.length && !found; side += 2)
        {
            final int nx = x + SIDES[side];
            final int ny = y + SIDES[side + 1];
            found = isInside(nx, ny) && cells[ny * SIZE + nx] == fill;
        }
        return found;
    }

    /**
     * Writes a cell of a layer that is auto-tiled: a tile of its tileset, given its shape by the auto-tiling, or
     * empty.
     *
     * @param map The layer.
     * @param x The column.
     * @param y The row.
     * @param filled {@code true} if the cell holds the layer.
     */
    private static void set(TileMap map, int x, int y, boolean filled)
    {
        if (filled)
        {
            map.set(x, y, Level.SHAPES - 1);
        }
        else if (!map.isEmpty(x, y))
        {
            map.clear(x, y);
        }
    }
}
