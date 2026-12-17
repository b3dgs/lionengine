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
package com.b3dgs.lionengine.level;

import java.util.Arrays;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * A tile layer of a level (ADR-0380, decisions 2, 3 and 7 of the level format): the key of its tileset and a tile with
 * its orientation in each cell, on the grid of its level.
 *
 * <p>
 * Cells by column {@code tx} from {@code 0} on the left and row {@code ty} from {@code 0} at the bottom, as
 * {@link TileMap} stores them; the tile of a cell is the index of a cell of the sheet of the tileset, from {@code 0},
 * or {@link TileMap#EMPTY}, and its orientation one of {@link TileOrientation}, {@link TileOrientation#NONE} for an
 * empty cell. In a level file, the row {@code ty} is the text {@code rows[ty]} of the layer, its cells separated by one
 * space, {@code .} for an empty cell, else the tile index followed by the letters of its orientation, {@code d},
 * {@code h} and {@code v} in that order ({@code 5h} mirrored, {@code 7dv} turned by {@link TileOrientation#ROTATE_90}).
 * Whether a tile is inside its tileset is not checked here: the tileset file is read with the level
 * ({@link LevelReader#load(com.b3dgs.lionengine.resources.Resources, ResourceKey, com.b3dgs.lionengine.Schema,
 * ValuesCheck)}) and by the tile maps of a level ({@link LevelMaps}).
 * </p>
 *
 * <p>
 * A layer may hold the own marks of its cells (REQ-MAP-023, ADR-0423), a mask of 32 marks per cell, the mark {@code n}
 * the bit {@code 1 << n}, given to the {@link TileMarks} of its map by {@link LevelMaps}. In a level file they are the
 * optional member {@code marks} of the layer, rows of text as {@code rows}: {@code marks[ty]} the row {@code ty}, its
 * cells separated by one space, {@code .} for a cell without own mark, else its mask in lower-case hexadecimal without
 * prefix ({@code 1} the mark {@code 0}, {@code a} the marks {@code 1} and {@code 3}, {@code 80000000} the mark
 * {@code 31}). A layer whose cells have no mark holds none ({@link #hasMarks()}), and its file has no {@code marks}.
 * </p>
 *
 * <p>
 * Immutable: the cells and the marks are copied at the creation and never change; any thread may read the layer. A
 * cell is packed in one {@code int}, four bytes a cell, and its marks in another one when the layer has marks.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileLayer implements LevelLayer
{
    /** Error start: a tile outside the range of a tileset. */
    private static final String ERROR_TILE = "Invalid tile at index ";
    /** Error start: an invalid orientation. */
    private static final String ERROR_ORIENTATION = "Invalid orientation at index ";
    /** Separator before the faulty value of an error. */
    private static final String SEPARATOR = ": ";
    /** Multiplier of the hash of a field. */
    private static final int HASH = 31;

    /**
     * Checks the cells of a layer and packs them.
     *
     * @param count The number of cells.
     * @param tiles The tiles.
     * @param orientations The orientations, {@code null} for none.
     * @return The packed cells.
     * @throws IllegalArgumentException If an array is not of {@code count} elements, or a cell is invalid.
     */
    private static int[] pack(int count, int[] tiles, int[] orientations)
    {
        LevelChecks.checkNotNull(tiles, "Tiles");
        if (tiles.length != count || orientations != null && orientations.length != count)
        {
            throw new IllegalArgumentException("Cells of another count than the size of the layer: " + count);
        }
        final int[] cells = new int[count];
        for (int i = 0; i < count; i++)
        {
            final int tile = tiles[i];
            int orientation = TileOrientation.NONE;
            if (orientations != null)
            {
                orientation = orientations[i];
            }
            cells[i] = packCell(i, tile, orientation);
        }
        return cells;
    }

    /**
     * Checks a cell and packs it.
     *
     * @param index The index of the cell, for the errors.
     * @param tile The tile.
     * @param orientation The orientation.
     * @return The packed cell.
     * @throws IllegalArgumentException If the tile or the orientation is invalid.
     */
    private static int packCell(int index, int tile, int orientation)
    {
        if (tile < TileMap.EMPTY || tile >= TileMap.MAX_TILES)
        {
            throw new IllegalArgumentException(ERROR_TILE + index + SEPARATOR + tile);
        }
        if (!TileOrientation.isValid(orientation) || tile == TileMap.EMPTY && orientation != TileOrientation.NONE)
        {
            throw new IllegalArgumentException(ERROR_ORIENTATION + index + SEPARATOR + orientation);
        }
        return TileRows.pack(tile, orientation);
    }

    /**
     * Checks the size of a layer.
     *
     * @param width The number of columns.
     * @param height The number of rows.
     * @return The number of cells.
     * @throws IllegalArgumentException If a dimension is below {@code 1}, or the layer has more than
     *             {@link Integer#MAX_VALUE} cells.
     */
    private static int count(int width, int height)
    {
        if (width < 1 || height < 1 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid size of a tile layer: " + width + " x " + height);
        }
        return width * height;
    }

    /** The name, unique in the level. */
    private final String name;
    /** The key of the tileset file. */
    private final ResourceKey tileset;
    /** The number of columns. */
    private final int width;
    /** The number of rows. */
    private final int height;
    /** The packed cells, row by row from the bottom, {@code ty * width + tx}. */
    private final int[] cells;
    /** The own marks of the cells, at the index of the cells, {@code null} for none. */
    private final int[] marks;

    /**
     * Creates a tile layer.
     *
     * @param name The name, unique in its level (never {@code null} or empty).
     * @param tileset The key of the tileset file of the layer (never {@code null}).
     * @param width The number of columns, the width of the level, from {@code 1}.
     * @param height The number of rows, the height of the level, from {@code 1}.
     * @param tiles The tile of each cell, row by row from the bottom, at {@code ty * width + tx}: {@link TileMap#EMPTY}
     *            or in {@code [0, TileMap.MAX_TILES)}; copied.
     * @param orientations The orientation of each cell, at the same index, one of {@link TileOrientation},
     *            {@link TileOrientation#NONE} for an empty cell; copied; {@code null} for none.
     * @throws IllegalArgumentException If an argument is {@code null} (but {@code orientations}), the name is empty, a
     *             dimension is below {@code 1}, the layer has more than {@link Integer#MAX_VALUE} cells, an array is
     *             not of {@code width * height} elements, or a tile or an orientation is invalid.
     */
    public TileLayer(String name, ResourceKey tileset, int width, int height, int[] tiles, int[] orientations)
    {
        this(name, tileset, width, height, tiles, orientations, null);
    }

    /**
     * Creates a tile layer with the own marks of its cells (REQ-MAP-023, ADR-0423).
     *
     * @param name The name, unique in its level (never {@code null} or empty).
     * @param tileset The key of the tileset file of the layer (never {@code null}).
     * @param width The number of columns, the width of the level, from {@code 1}.
     * @param height The number of rows, the height of the level, from {@code 1}.
     * @param tiles The tile of each cell, row by row from the bottom, at {@code ty * width + tx}: {@link TileMap#EMPTY}
     *            or in {@code [0, TileMap.MAX_TILES)}; copied.
     * @param orientations The orientation of each cell, at the same index, one of {@link TileOrientation},
     *            {@link TileOrientation#NONE} for an empty cell; copied; {@code null} for none.
     * @param marks The own marks of each cell, at the same index, a mask of 32 marks, {@code 0} for none; copied;
     *            {@code null} for none.
     * @throws IllegalArgumentException If an argument is {@code null} (but {@code orientations} and {@code marks}), the
     *             name is empty, a dimension is below {@code 1}, the layer has more than {@link Integer#MAX_VALUE}
     *             cells, an array is not of {@code width * height} elements, or a tile or an orientation is invalid.
     * @since 11.0.0
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    public TileLayer(String name,
                     ResourceKey tileset,
                     int width,
                     int height,
                     int[] tiles,
                     int[] orientations,
                     int[] marks)
    {
        this(name, tileset, width, pack(count(width, height), tiles, orientations), copyMarks(width * height, marks));
    }

    /**
     * Creates a tile layer of packed cells, read by the reader of the level.
     *
     * @param name The name.
     * @param tileset The key of the tileset file.
     * @param width The number of columns, from {@code 1}.
     * @param cells The packed cells, valid, {@code width * height} of them, kept.
     * @param marks The own marks of the cells, kept, {@code null} for none; none when no cell has a mark.
     * @throws IllegalArgumentException If the name is {@code null} or empty, or the tileset is {@code null}.
     */
    TileLayer(String name, ResourceKey tileset, int width, int[] cells, int[] marks)
    {
        this.name = LevelChecks.checkName(name, "Name");
        this.tileset = LevelChecks.checkNotNull(tileset, "Tileset");
        this.width = width;
        height = cells.length / width;
        this.cells = cells;
        this.marks = hasMark(marks) ? marks : null;
    }

    /**
     * Checks the marks of a layer and copies them.
     *
     * @param count The number of cells of the layer.
     * @param marks The marks, {@code null} for none.
     * @return The copy, {@code null} for none.
     * @throws IllegalArgumentException If the marks are not of the count.
     */
    private static int[] copyMarks(int count, int[] marks)
    {
        int[] copy = null;
        if (marks != null)
        {
            if (marks.length != count)
            {
                throw new IllegalArgumentException("Marks of another count than the size of the layer: " + count);
            }
            copy = marks.clone();
        }
        return copy;
    }

    /**
     * Tells whether a cell has a mark.
     *
     * @param marks The marks, {@code null} for none.
     * @return {@code true} if a cell has a mark.
     */
    private static boolean hasMark(int[] marks)
    {
        boolean found = false;
        if (marks != null)
        {
            for (int i = 0; i < marks.length && !found; i++)
            {
                found = marks[i] != 0;
            }
        }
        return found;
    }

    /**
     * Creates a tile layer from the cells of a tile map: its size, and the tile and the orientation of each cell
     * (ADR-0381), for an importer or a game that makes a level in code. The tileset of the map is not read: the layer
     * names the tileset file it is given, the one whose tiles the map uses.
     *
     * @param name The name of the layer, unique in its level (never {@code null} or empty).
     * @param tileset The key of the tileset file of the layer (never {@code null}).
     * @param map The map, open (never {@code null}); read, never changed.
     * @return The layer, of the size of the map.
     * @throws IllegalArgumentException If an argument is {@code null}, or the name is empty.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public static TileLayer of(String name, ResourceKey tileset, TileMap map)
    {
        LevelChecks.checkNotNull(map, "Map");
        final int width = map.getWidth();
        final int height = map.getHeight();
        final int[] cells = new int[width * height];
        for (int ty = 0; ty < height; ty++)
        {
            final int offset = ty * width;
            for (int tx = 0; tx < width; tx++)
            {
                cells[offset + tx] = TileRows.pack(map.get(tx, ty), map.getOrientation(tx, ty));
            }
        }
        return new TileLayer(name, tileset, width, cells, null);
    }

    /**
     * Creates a tile layer from the cells of a tile map and the own marks of its cells (REQ-MAP-023, ADR-0423): its
     * size, the tile and the orientation of each cell, and the own marks of each cell ({@link TileMarks#getOwn(int,
     * int)}), the marks of the tiles staying in the tileset.
     *
     * @param name The name of the layer, unique in its level (never {@code null} or empty).
     * @param tileset The key of the tileset file of the layer (never {@code null}).
     * @param marks The marks of the map, whose map is open (never {@code null}); read, never changed.
     * @return The layer, of the size of the map.
     * @throws IllegalArgumentException If an argument is {@code null}, or the name is empty.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public static TileLayer ofMarks(String name, ResourceKey tileset, TileMarks marks)
    {
        LevelChecks.checkNotNull(marks, "Marks");
        final TileLayer layer = of(name, tileset, marks.getMap());
        final int[] own = new int[layer.cells.length];
        for (int ty = 0; ty < layer.height; ty++)
        {
            final int offset = ty * layer.width;
            for (int tx = 0; tx < layer.width; tx++)
            {
                own[offset + tx] = marks.getOwn(tx, ty);
            }
        }
        return new TileLayer(name, tileset, layer.width, layer.cells, own);
    }

    /**
     * Returns the key of the tileset file of the layer.
     *
     * @return The key (never {@code null}).
     */
    public ResourceKey tileset()
    {
        return tileset;
    }

    /**
     * Returns the number of columns of the layer, the width of its level.
     *
     * @return The width, in tiles, from {@code 1}.
     */
    public int width()
    {
        return width;
    }

    /**
     * Returns the number of rows of the layer, the height of its level.
     *
     * @return The height, in tiles, from {@code 1}.
     */
    public int height()
    {
        return height;
    }

    /**
     * Returns the tile of a cell, whatever its orientation.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The tile, {@link TileMap#EMPTY} for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the layer.
     */
    public int getTile(int tx, int ty)
    {
        return TileRows.tileOf(cells[index(tx, ty)]);
    }

    /**
     * Returns the orientation of the tile of a cell.
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The orientation, one of {@link TileOrientation}, {@link TileOrientation#NONE} for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the layer.
     */
    public int getOrientation(int tx, int ty)
    {
        return TileRows.orientationOf(cells[index(tx, ty)]);
    }

    /**
     * Returns the own marks of a cell (REQ-MAP-023, ADR-0423).
     *
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The mask of 32 marks, the mark {@code n} the bit {@code 1 << n}, {@code 0} for none.
     * @throws IndexOutOfBoundsException If the cell is outside the layer.
     * @since 11.0.0
     */
    public int getMarks(int tx, int ty)
    {
        final int index = index(tx, ty);
        return marks == null ? 0 : marks[index];
    }

    /**
     * Tells whether a cell of the layer has a mark (REQ-MAP-023, ADR-0423).
     *
     * @return {@code true} if a cell has a mark; the level file then has the {@code marks} of the layer.
     * @since 11.0.0
     */
    public boolean hasMarks()
    {
        return marks != null;
    }

    /**
     * Returns the text of a row of marks, as the level file writes it.
     *
     * @param ty The row, from {@code 0} at the bottom.
     * @return The text of the row, {@code null} for a layer without marks.
     */
    String getMarksRow(int ty)
    {
        return marks == null ? null : MarkRows.encode(marks, ty * width, width);
    }

    /**
     * Returns the text of a row, as the level file writes it.
     *
     * @param ty The row, from {@code 0} at the bottom.
     * @return The text of the row.
     */
    String getRow(int ty)
    {
        return TileRows.encode(cells, ty * width, width);
    }

    /**
     * Returns the index of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The index in the cells.
     * @throws IndexOutOfBoundsException If the cell is outside the layer.
     */
    private int index(int tx, int ty)
    {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the layer: " + tx + ", " + ty);
        }
        return ty * width + tx;
    }

    /*
     * LevelLayer
     */

    @Override
    public String name()
    {
        return name;
    }

    /*
     * Object
     */

    @Override
    public boolean equals(Object object)
    {
        boolean equal = object == this;
        if (!equal && object instanceof final TileLayer other)
        {
            final boolean same = Arrays.equals(cells, other.cells) && Arrays.equals(marks, other.marks);
            equal = name.equals(other.name) && tileset.equals(other.tileset) && width == other.width && same;
        }
        return equal;
    }

    @Override
    public int hashCode()
    {
        int hash = name.hashCode();
        hash = HASH * hash + tileset.hashCode();
        hash = HASH * hash + width;
        hash = HASH * hash + Arrays.hashCode(cells);
        return HASH * hash + Arrays.hashCode(marks);
    }

    @Override
    public String toString()
    {
        return "TileLayer[name=" + name + ", tileset=" + tileset + ", width=" + width + ", height=" + height + ']';
    }
}
