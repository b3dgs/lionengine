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

/**
 * The auto-tiling of a {@link TileMap}: the neighbor mask of a cell, and the visits of
 * {@link TileMap#destroy(int, int)}, {@link TileMap#autoTile(int, int, int, int)} and
 * {@link TileMap#place(int, int, int)} (REQ-MAP-006, REQ-MAP-016, ADR-0089, ADR-0272, ADR-0275).
 *
 * <p>
 * Package-private, owned by its map: it shares the cells of the map (not copied), and the map checks that it is open
 * and not inside its listener before each call. The mask of a cell has bit {@code 0} north ({@code ty + 1}), then
 * clockwise, a bit set for each neighbor that is not empty or is outside the map; the first rule that matches it gives
 * the tile of the cell, upright. Every change goes through the change path of the map
 * ({@link TileMap#change(TileChangedListener, int, int, int, int)}): the chunks invalidated, the listener told. A rule
 * never empties a cell, so a visit changes no mask and its result does not depend on the order of the cells. Nothing
 * is allocated.
 * </p>
 */
final class TileAutoTiling
{
    /** Horizontal offset of each neighbor, by bit of the neighbor mask: north, then clockwise. */
    private static final int[] NEIGHBOR_X =
    {
        0, 1, 1, 1, 0, -1, -1, -1
    };
    /** Vertical offset of each neighbor, by bit of the neighbor mask: north, then clockwise. */
    private static final int[] NEIGHBOR_Y =
    {
        1, 1, 0, -1, -1, -1, 0, 1
    };
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";

    /** The cells of the map, shared: row by row from the bottom row. */
    private final int[] cells;
    /** The width of the map in tiles. */
    private final int width;
    /** The height of the map in tiles. */
    private final int height;

    /**
     * Creates the auto-tiling of a map.
     *
     * @param cells The cells of the map, shared.
     * @param width The width of the map in tiles.
     * @param height The height of the map in tiles.
     */
    TileAutoTiling(int[] cells, int width, int height)
    {
        super();

        this.cells = cells;
        this.width = width;
        this.height = height;
    }

    /**
     * Returns the neighbor mask of a cell: bit {@code 0} north then clockwise, a bit set for each neighbor that is not
     * empty or is outside the map (ADR-0032, ADR-0089).
     *
     * @param tx The horizontal tile coordinate, inside the map.
     * @param ty The vertical tile coordinate, inside the map.
     * @return The mask, in {@code [0, 255]}.
     */
    int getNeighbors(int tx, int ty)
    {
        int mask = 0;
        for (int bit = 0; bit < NEIGHBOR_X.length; bit++)
        {
            if (isFilled(tx + NEIGHBOR_X[bit], ty + NEIGHBOR_Y[bit]))
            {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /**
     * Re-evaluates the 8 neighbors of a destroyed cell, from north clockwise: each non-empty one inside the map takes
     * the tile of the first rule that matches its mask, upright, its orientation reset even when the tile stays
     * (ADR-0089, ADR-0231).
     *
     * @param map The map, for its change path.
     * @param current The listener of the call, {@code null} if none.
     * @param rules The rules of the call.
     * @param tx The horizontal tile coordinate of the destroyed cell.
     * @param ty The vertical tile coordinate of the destroyed cell.
     */
    void destroyed(TileMap map, TileChangedListener current, AutoTileRules rules, int tx, int ty)
    {
        for (int bit = 0; bit < NEIGHBOR_X.length; bit++)
        {
            update(map, current, rules, tx + NEIGHBOR_X[bit], ty + NEIGHBOR_Y[bit], false);
        }
    }

    /**
     * Checks an area of {@link TileMap#autoTile(int, int, int, int)}: its size first, then that it overlaps the map.
     *
     * @param tx The horizontal tile coordinate of the bottom-left cell of the area (any value).
     * @param ty The vertical tile coordinate of the bottom-left cell of the area (any value).
     * @param areaWidth The width of the area in tiles.
     * @param areaHeight The height of the area in tiles.
     * @throws IllegalArgumentException If a size is not positive.
     * @throws IndexOutOfBoundsException If the area does not overlap the map.
     */
    void checkArea(int tx, int ty, int areaWidth, int areaHeight)
    {
        if (areaWidth < 1 || areaHeight < 1)
        {
            throw new IllegalArgumentException("Area size not positive: " + areaWidth + TIMES + areaHeight);
        }
        final boolean outsideX = (long) tx + areaWidth <= 0L || tx >= width;
        final boolean outsideY = (long) ty + areaHeight <= 0L || ty >= height;
        if (outsideX || outsideY)
        {
            throw new IndexOutOfBoundsException("Area outside the map: "
                                                + tx
                                                + SEPARATOR
                                                + ty
                                                + " size "
                                                + areaWidth
                                                + TIMES
                                                + areaHeight
                                                + " (map "
                                                + width
                                                + TIMES
                                                + height
                                                + ")");
        }
    }

    /**
     * Auto-tiles an area checked by {@link #checkArea(int, int, int, int)}, clipped to the map: each non-empty cell,
     * by rows from the bottom one, each from the left, takes the tile of the first rule that matches its mask; a cell
     * without a match, or whose tile is the one of its rule, keeps its tile and its orientation.
     *
     * @param map The map, for its change path.
     * @param current The listener of the call, {@code null} if none.
     * @param rules The rules of the call.
     * @param tx The horizontal tile coordinate of the bottom-left cell of the area.
     * @param ty The vertical tile coordinate of the bottom-left cell of the area.
     * @param areaWidth The width of the area in tiles, positive.
     * @param areaHeight The height of the area in tiles, positive.
     */
    void autoTile(TileMap map,
                  TileChangedListener current,
                  AutoTileRules rules,
                  int tx,
                  int ty,
                  int areaWidth,
                  int areaHeight)
    {
        if (rules.size() > 0)
        {
            final int left = Math.max(tx, 0);
            final int right = (int) Math.min((long) tx + areaWidth, width);
            final int bottom = Math.max(ty, 0);
            final int top = (int) Math.min((long) ty + areaHeight, height);
            for (int y = bottom; y < top; y++)
            {
                for (int x = left; x < right; x++)
                {
                    update(map, current, rules, x, y, true);
                }
            }
        }
    }

    /**
     * Places a tile in a cell checked by the map, with its neighbors: the cell takes, upright, the tile of the first
     * rule that matches its mask, or the given tile without a match, in one change; then its non-empty neighbors among
     * the 8, from north clockwise, take the tile of their rule, a cell without a match or whose tile is the one of its
     * rule keeping its tile and its orientation.
     *
     * @param map The map, for its change path.
     * @param current The listener of the call, {@code null} if none.
     * @param rules The rules of the call.
     * @param tx The horizontal tile coordinate, inside the map.
     * @param ty The vertical tile coordinate, inside the map.
     * @param tile The placed tile, a tile of the tileset.
     */
    void place(TileMap map, TileChangedListener current, AutoTileRules rules, int tx, int ty, int tile)
    {
        final int match = rules.match(getNeighbors(tx, ty));
        map.change(current, tx, ty, ty * width + tx, match == AutoTileRules.NO_MATCH ? tile : match);
        for (int bit = 0; bit < NEIGHBOR_X.length; bit++)
        {
            update(map, current, rules, tx + NEIGHBOR_X[bit], ty + NEIGHBOR_Y[bit], true);
        }
    }

    /**
     * Re-evaluates a cell: a non-empty cell inside the map takes the tile of the first rule that matches its mask, if
     * any, upright.
     *
     * @param map The map, for its change path.
     * @param current The listener of the call, {@code null} if none.
     * @param rules The rules of the call.
     * @param tx The horizontal tile coordinate (any value).
     * @param ty The vertical tile coordinate (any value).
     * @param keep {@code true} to keep a cell whose tile is the one of its rule as it is, its orientation included;
     *            {@code false} to set it upright (the destroy of ADR-0089).
     */
    private void update(TileMap map, TileChangedListener current, AutoTileRules rules, int tx, int ty, boolean keep)
    {
        if (isInside(tx, ty) && cells[ty * width + tx] != TileMap.EMPTY)
        {
            final int index = ty * width + tx;
            final int tile = rules.match(getNeighbors(tx, ty));
            final boolean same = keep && tile == TileCells.tileOf(cells[index]);
            if (tile != AutoTileRules.NO_MATCH && !same)
            {
                map.change(current, tx, ty, index, tile);
            }
        }
    }

    /**
     * Tells whether a cell counts as a neighbor of the auto-tiling rules: not empty, or outside the map.
     *
     * @param tx The horizontal tile coordinate (any value).
     * @param ty The vertical tile coordinate (any value).
     * @return {@code true} if the cell is outside the map or not empty.
     */
    private boolean isFilled(int tx, int ty)
    {
        return !isInside(tx, ty) || cells[ty * width + tx] != TileMap.EMPTY;
    }

    /**
     * Tells whether a cell is inside the map.
     *
     * @param tx The horizontal tile coordinate (any value).
     * @param ty The vertical tile coordinate (any value).
     * @return {@code true} if the cell is inside the map.
     */
    private boolean isInside(int tx, int ty)
    {
        return tx >= 0 && tx < width && ty >= 0 && ty < height;
    }
}
