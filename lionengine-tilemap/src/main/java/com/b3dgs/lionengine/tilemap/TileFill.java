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
package com.b3dgs.lionengine.tilemap;

import com.b3dgs.lionengine.physics.TileSides;

/**
 * Fills cells of a map with values whose every pair of neighbors was seen in the maps an adjacency learnt
 * (REQ-MAP-024, owner decision 1 A, ADR-0434).
 *
 * <p>
 * <b>The cells to fill</b> are the cells of a rectangle of the map whose class ({@link TileClasses}) is not
 * {@link #KEEP}: each takes a value of its class, or of any class for {@link #ANY}, such that every pair with its four
 * neighbors, inside the rectangle or outside, was seen ({@link TileAdjacency}); a neighbor outside the map constrains
 * nothing. The cells not filled, kept cells of the rectangle and cells outside it, are never changed. The candidates of
 * a cell are the values of its class seen at least once; a candidate without a seen partner among the candidates of a
 * neighbor, or beside a fixed neighbor, is removed; the cell with the fewest candidates is decided next (ties: the
 * lowest row, then the lowest column), its value drawn among its candidates with a weight of the number of cells that
 * held it in the learning, by a {@link com.b3dgs.lionengine.RandomSource} of the seed; a cell left without candidate
 * undoes the last choices, at most {@value #BOUND} times the number of cells to fill choices undone in all.
 * </p>
 *
 * <p>
 * <b>Where nothing fits</b>, once the bound is reached, every cell is decided again from its first candidates, each
 * once: a cell left without candidate takes the value of its class with the fewest pairs never seen with its decided
 * neighbors (ties: the larger count, then a seeded draw), and every cell with a pair never seen is reported with it
 * ({@link TileFillResult}). A cell whose class has no value seen is left unchanged and reported. The same map, cells,
 * classes, adjacency and seed give the same values and the same report on every platform: integer arithmetic only.
 * </p>
 *
 * <p>
 * <b>Effects.</b> Every value goes through the path of {@link TileMap#set(int, int, int, int)}: the collision at once,
 * the chunks baked again, the tile-changed listener told of each real change, rows from the bottom, each from the
 * left, as {@link TileMap#autoTile(int, int, int, int)}. The arguments are checked before any change; a call from the
 * listener is refused by the first change. An editor operation, not a per-frame one: a call allocates its working
 * arrays. Runtime thread, like the map.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileFill
{
    /** The class of a cell filled with a value of any class. */
    public static final int ANY = -1;
    /** The class of a cell of the rectangle not filled, kept as it is. */
    public static final int KEEP = -2;
    /** The number of choices the search may undo, per cell to fill. */
    public static final int BOUND = 10;

    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";
    /** End of a message. */
    private static final String END = ")";

    /** The adjacency. */
    private final TileAdjacency adjacency;
    /** The classes of the adjacency. */
    private final TileClasses classes;

    /**
     * Creates the fill of an adjacency, read at each call: a map learnt later counts in the next fill.
     *
     * @param adjacency The pairs learnt (never {@code null}).
     * @throws IllegalArgumentException If the adjacency is {@code null}.
     * @since 11.0.0
     */
    public TileFill(TileAdjacency adjacency)
    {
        super();

        if (adjacency == null)
        {
            throw new IllegalArgumentException("Adjacency is null");
        }
        this.adjacency = adjacency;
        classes = adjacency.getClasses();
    }

    /**
     * Fills the cells of a rectangle of a map, in the update phase.
     *
     * @param map The map, of the tileset of the adjacency (never {@code null}).
     * @param tx The column of the bottom-left cell of the rectangle.
     * @param ty The row of the bottom-left cell of the rectangle.
     * @param width The width of the rectangle in cells, positive.
     * @param height The height of the rectangle in cells, positive.
     * @param cellClasses The class of each cell of the rectangle, rows from the bottom, each from the left: a class of
     *            {@link TileClasses}, {@link #ANY} or {@link #KEEP}; {@code width * height} classes, read, not kept.
     * @param seed The seed of the draws.
     * @return The cells changed and the cells reported.
     * @throws IllegalArgumentException If the map is {@code null} or of another tileset, a size is not positive, the
     *             classes are {@code null}, of another number or one is out of range; nothing is changed.
     * @throws IndexOutOfBoundsException If the rectangle is not inside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from its tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public TileFillResult fill(TileMap map, int tx, int ty, int width, int height, int[] cellClasses, long seed)
    {
        classes.checkMap(map);
        checkRectangle(map, tx, ty, width, height);
        checkClasses(cellClasses, width, height);
        final TileFillCells cells = new TileFillCells(map, adjacency, tx, ty, width, cellClasses);
        final TileFillProblem problem = cells.createProblem(seed);
        final int[] values = new int[problem.getCount()];
        final TileFillSearch search = new TileFillSearch(problem, BOUND * problem.getCount());
        final boolean solved = search.solve(values);
        if (!solved)
        {
            new TileFillGreedy(problem).solve(values);
        }
        final TileFillResult result = new TileFillResult(cells.getCells());
        result.setSearch(search.getUndone(), !solved);
        cells.apply(values, result);
        report(map, cells, result);
        return result;
    }

    /**
     * Reports the cells filled with a pair never seen, and the cells left unchanged.
     *
     * @param map The map, filled.
     * @param cells The cells to fill.
     * @param result The result, receiving the cells reported.
     */
    private void report(TileMap map, TileFillCells cells, TileFillResult result)
    {
        final int count = cells.getRectangleCells();
        for (int i = 0; i < count; i++)
        {
            if (cells.isToFill(i))
            {
                final int x = cells.getX(i);
                final int y = cells.getY(i);
                final int sides = unseenSides(map, x, y);
                final boolean unfilled = cells.isUnfilled(i);
                if (sides != TileSides.NONE || unfilled)
                {
                    result.addReported(x, y, sides, unfilled);
                }
            }
        }
    }

    /**
     * Returns the sides of a cell across which its pair with its neighbor inside the map was never seen.
     *
     * @param map The map.
     * @param x The column of the cell.
     * @param y The row of the cell.
     * @return The mask of {@link TileSides}.
     */
    private int unseenSides(TileMap map, int x, int y)
    {
        final int value = TileClasses.valueAt(map, x, y);
        int sides = TileSides.NONE;
        if (x > 0 && isUnseen(TileAdjacency.HORIZONTAL, TileClasses.valueAt(map, x - 1, y), value))
        {
            sides |= TileSides.LEFT;
        }
        if (x + 1 < map.getWidth() && isUnseen(TileAdjacency.HORIZONTAL, value, TileClasses.valueAt(map, x + 1, y)))
        {
            sides |= TileSides.RIGHT;
        }
        if (y > 0 && isUnseen(TileAdjacency.VERTICAL, TileClasses.valueAt(map, x, y - 1), value))
        {
            sides |= TileSides.BOTTOM;
        }
        if (y + 1 < map.getHeight() && isUnseen(TileAdjacency.VERTICAL, value, TileClasses.valueAt(map, x, y + 1)))
        {
            sides |= TileSides.TOP;
        }
        return sides;
    }

    /**
     * Tells whether a pair was never seen.
     *
     * @param direction The direction of the pair.
     * @param first The left or lower value.
     * @param second The right or upper value.
     * @return {@code true} if the pair was never seen.
     */
    private boolean isUnseen(int direction, int first, int second)
    {
        return adjacency.getCount(direction, first, second) == 0;
    }

    /**
     * Checks the rectangle: its size, then that it is inside the map.
     *
     * @param map The map.
     * @param tx The column of the bottom-left cell.
     * @param ty The row of the bottom-left cell.
     * @param width The width.
     * @param height The height.
     * @throws IllegalArgumentException If a size is not positive.
     * @throws IndexOutOfBoundsException If the rectangle is not inside the map.
     */
    static void checkRectangle(TileMap map, int tx, int ty, int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Rectangle size not positive: " + width + TIMES + height);
        }
        final boolean insideX = tx >= 0 && (long) tx + width <= map.getWidth();
        final boolean insideY = ty >= 0 && (long) ty + height <= map.getHeight();
        if (!insideX || !insideY)
        {
            throw new IndexOutOfBoundsException("Rectangle not inside the map: "
                                                + tx
                                                + ", "
                                                + ty
                                                + " size "
                                                + width
                                                + TIMES
                                                + height
                                                + " (map "
                                                + map.getWidth()
                                                + TIMES
                                                + map.getHeight()
                                                + END);
        }
    }

    /**
     * Checks the classes of the cells.
     *
     * @param cellClasses The classes.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @throws IllegalArgumentException If the classes are {@code null}, of another number, or one is out of range.
     */
    private void checkClasses(int[] cellClasses, int width, int height)
    {
        if (cellClasses == null || cellClasses.length != width * height)
        {
            throw new IllegalArgumentException("Classes not one per cell of the rectangle: "
                                               + (cellClasses == null ? "null" : cellClasses.length));
        }
        final int count = classes.getCount();
        for (int i = 0; i < cellClasses.length; i++)
        {
            if (cellClasses[i] < KEEP || cellClasses[i] >= count)
            {
                throw new IllegalArgumentException("Class out of range at cell " + i + ": " + cellClasses[i]
                                                   + " (classes: " + count + END);
            }
        }
    }
}
