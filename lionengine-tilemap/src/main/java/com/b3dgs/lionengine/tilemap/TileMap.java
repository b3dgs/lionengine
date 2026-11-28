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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A single-layer grid of tiles over a tileset, edited by tile coordinates (REQ-MAP-001, REQ-MAP-003, REQ-SHEET-001,
 * REQ-RES-003, ADR-0009, ADR-0028, ADR-0086).
 *
 * <p>
 * The map has {@link #getWidth()} &times; {@link #getHeight()} cells. Tile coordinates are {@code int} indices with
 * the origin at the bottom-left cell and Y up, like the world (ADR-0013, ADR-0028): {@code (0, 0)} is the bottom-left
 * cell and {@code (width - 1, height - 1)} the top-right one. Each cell is {@link #EMPTY} or a tile of the
 * {@link Tileset}, the index of a cell of its sprite sheet, from {@code 0} to {@link Tileset#getTileCount()} minus
 * {@code 1}; a new map is empty. The tile size is the cell size of the sheet, in pixels of the logical frame
 * (ADR-0002, ADR-0003).
 * </p>
 *
 * <p>
 * The cells are stored in one flat {@code int[]}, row by row from the bottom row: the cell {@code (tx, ty)} is at
 * index {@code ty * width + tx}, 4 bytes per cell (about 4 MB for 1000 &times; 1000 cells, ADR-0028).
 * {@link #get(int, int)}, {@link #set(int, int, int)} and {@link #clear(int, int)} check the coordinates, throw an
 * {@link IndexOutOfBoundsException} outside the map and allocate nothing otherwise.
 * </p>
 *
 * <p>
 * Ownership (ADR-0028, decision 5): the map refers to its tileset by the id of a sprite sheet in a
 * {@link SheetGroup}, acquires its own handle on the group when it is created and releases it when it is closed, so
 * the images of the group stay cached while the map is open. The scene that creates or loads the map owns it and
 * closes it on exit (ADR-0021). {@link #close()} is idempotent; once closed, every call but {@link #close()} and
 * {@link #isClosed()} throws an {@link IllegalStateException}, on the map and its tileset.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018). The map changes in the update phase only (REQ-LOOP-003) and is read, never
 * changed, by rendering (REQ-LOOP-006). The rule is documented, not checked by the map (ADR-0055 checks the caches
 * only); the constructor and {@link #close()} go through the group, which throws an {@link IllegalStateException} on
 * another thread than the owner of the image cache.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMap
{
    /** Value of an empty cell, below every tile of the tileset. */
    public static final int EMPTY = -1;

    /** Error message of a closed map, shared with its tileset. */
    static final String ERROR_CLOSED = "Tile map closed";
    /** Largest number of cells of one map: the largest length of an {@code int[]}. */
    private static final long MAX_CELLS = Integer.MAX_VALUE;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";
    /** End of the detail of a message. */
    private static final String END = ")";

    /** Width in tiles. */
    private final int width;
    /** Height in tiles. */
    private final int height;
    /** Width of a tile, in pixels of the logical frame. */
    private final int tileWidth;
    /** Height of a tile, in pixels of the logical frame. */
    private final int tileHeight;
    /** Number of tiles of the tileset. */
    private final int tileCount;
    /** Cells, row by row from the bottom row, {@link #EMPTY} or a tile. */
    private final int[] cells;
    /** The tileset, holding the map's handle on the sheet group. */
    private final Tileset tileset;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates an empty map over a sheet of a group, and acquires a handle on the group for the map.
     *
     * @param group The sheet group holding the tileset (never {@code null}); the caller keeps its own handle and
     *            releases it on its own.
     * @param tileset The id of the tileset sheet in the group (never {@code null}).
     * @param width The width in tiles (positive).
     * @param height The height in tiles (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, or
     *             {@code width * height} exceeds {@link Integer#MAX_VALUE}, the largest number of cells of one map.
     * @throws IllegalStateException If the tileset is not in the group, if the group handle is released, or if called
     *             on another thread than the owner of the image cache; no handle is acquired then.
     */
    public TileMap(SheetGroup group, ResourceKey tileset, int width, int height)
    {
        super();

        checkNotNull(group, "Sheet group");
        checkNotNull(tileset, "Tileset");
        checkSize(width, height);
        if (!group.has(tileset))
        {
            throw new IllegalStateException("Tileset not in the sheet group: " + tileset);
        }
        this.width = width;
        this.height = height;
        cells = new int[width * height];
        Arrays.fill(cells, EMPTY);

        final SheetGroup handle = group.acquire();
        final SpriteSheet sheet = handle.get(tileset);
        tileWidth = sheet.getCellWidth();
        tileHeight = sheet.getCellHeight();
        tileCount = sheet.getCellCount();
        this.tileset = new Tileset(tileset, sheet, handle);
    }

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " is null");
        }
    }

    /**
     * Checks the size of a map.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @throws IllegalArgumentException If a size is not positive or the number of cells exceeds {@link #MAX_CELLS}.
     */
    private static void checkSize(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Map size not positive: " + width + TIMES + height);
        }
        if ((long) width * height > MAX_CELLS)
        {
            throw new IllegalArgumentException("Too many cells: " + width + TIMES + height);
        }
    }

    /**
     * Returns the width.
     *
     * @return The width in tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getWidth()
    {
        checkOpen();
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getHeight()
    {
        checkOpen();
        return height;
    }

    /**
     * Returns the width of a tile: the cell width of the tileset sheet.
     *
     * @return The tile width, in pixels of the logical frame, positive.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileWidth()
    {
        checkOpen();
        return tileWidth;
    }

    /**
     * Returns the height of a tile: the cell height of the tileset sheet.
     *
     * @return The tile height, in pixels of the logical frame, positive.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileHeight()
    {
        checkOpen();
        return tileHeight;
    }

    /**
     * Returns the tileset of the map.
     *
     * @return The tileset, owned by the map.
     * @throws IllegalStateException If the map is closed.
     */
    public Tileset getTileset()
    {
        checkOpen();
        return tileset;
    }

    /**
     * Returns the tile of a cell. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return The tile, or {@link #EMPTY}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     */
    public int get(int tx, int ty)
    {
        checkOpen();
        return cells[index(tx, ty)];
    }

    /**
     * Tells whether a cell is empty. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return {@code true} if the cell is {@link #EMPTY}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     */
    public boolean isEmpty(int tx, int ty)
    {
        return get(tx, ty) == EMPTY;
    }

    /**
     * Sets the tile of a cell, in the update phase. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @param tile The tile, from {@code 0} to {@link Tileset#getTileCount()} minus {@code 1}, or {@link #EMPTY}, which
     *            empties the cell like {@link #clear(int, int)}.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalArgumentException If the tile is neither {@link #EMPTY} nor a tile of the tileset; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void set(int tx, int ty, int tile)
    {
        checkOpen();
        final int index = index(tx, ty);
        cells[index] = checkTile(tile);
    }

    /**
     * Empties a cell, in the update phase. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void clear(int tx, int ty)
    {
        checkOpen();
        cells[index(tx, ty)] = EMPTY;
    }

    /**
     * Tells whether the map is closed.
     *
     * @return {@code true} once {@link #close()} succeeded.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Closes the map: releases its handle on the sheet group of its tileset, whose last release releases the images of
     * the group. Idempotent: a second call has no effect. Called by the scene that owns the map, on exit.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache; the map stays open
     *             then.
     */
    public void close()
    {
        if (!closed)
        {
            tileset.release();
            closed = true;
        }
    }

    /**
     * Returns the cells, shared and not copied, for the renderer, the loaders and the tests of the module: row by row
     * from the bottom row, the cell {@code (tx, ty)} at {@code ty * width + tx}.
     *
     * @return The cells of the map.
     */
    int[] getCells()
    {
        return cells;
    }

    /**
     * Returns the index of a cell in the cell array.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @return The index of the cell, {@code ty * width + tx}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    private int index(int tx, int ty)
    {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the map: "
                                                + tx
                                                + SEPARATOR
                                                + ty
                                                + " (size "
                                                + width
                                                + TIMES
                                                + height
                                                + END);
        }
        return ty * width + tx;
    }

    /**
     * Checks that a tile is {@link #EMPTY} or a tile of the tileset.
     *
     * @param tile The tile.
     * @return The tile.
     * @throws IllegalArgumentException If the tile is neither {@link #EMPTY} nor a tile of the tileset.
     */
    private int checkTile(int tile)
    {
        if (tile < EMPTY || tile >= tileCount)
        {
            throw new IllegalArgumentException("Tile outside the tileset: " + tile + " (tiles: " + tileCount + END);
        }
        return tile;
    }

    /**
     * Checks that the map is open.
     *
     * @throws IllegalStateException If the map is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
