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
import java.util.Objects;

import com.b3dgs.lionengine.physics.TileSides;

/**
 * A block of tiles: a named rectangle of values cut from a map, put into a map with one call, whose sides carry names
 * that tell which blocks meet (REQ-MAP-025, owner decision 2 A, ADR-0434).
 *
 * <p>
 * The values are those of {@link TileClasses} (a tile with its orientation, or {@link TileClasses#EMPTY_VALUE}), by
 * column {@code bx} from {@code 0} on the left and row {@code by} from {@code 0} at the bottom, empty values included.
 * A block cut with marks holds its own marks per cell ({@link TileMarks#getOwn(int, int)}); a block whose cells have no
 * own mark holds none ({@link #hasMarks()}), equal to the block cut without marks. Each of the four sides
 * ({@link TileSides#LEFT}, {@link TileSides#RIGHT}, {@link TileSides#TOP}, {@link TileSides#BOTTOM}) may carry a name,
 * {@code 1} to {@value #MAX_NAME} characters: two blocks meet on two facing sides of the same name
 * ({@link #meets(int, TileBlock)}).
 * </p>
 *
 * <p>
 * Immutable: {@link #withSide(int, String)} returns another block. Shareable between threads; putting it changes a map,
 * on the runtime thread of the map.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileBlock
{
    /** The most characters of a name of a block or of a side. */
    public static final int MAX_NAME = 64;

    /** The number of sides. */
    private static final int SIDES = 4;
    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";
    /** The kind of the name of a block, in a message. */
    private static final String BLOCK = "Block";

    /**
     * Cuts a block from a rectangle of a map: its values, and the own marks of its cells when marks are given.
     *
     * @param name The name of the block, {@code 1} to {@value #MAX_NAME} characters.
     * @param map The map (never {@code null}); read, never changed.
     * @param marks The marks of the map, {@code null} to cut no mark.
     * @param tx The column of the bottom-left cell of the rectangle.
     * @param ty The row of the bottom-left cell of the rectangle.
     * @param width The width of the rectangle in cells, positive.
     * @param height The height of the rectangle in cells, positive.
     * @return The block, without named side.
     * @throws IllegalArgumentException If the name is {@code null} or of another length, the map is {@code null}, the
     *             marks are of another map, or a size is not positive.
     * @throws IndexOutOfBoundsException If the rectangle is not inside the map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public static TileBlock cut(String name, TileMap map, TileMarks marks, int tx, int ty, int width, int height)
    {
        checkName(name, BLOCK);
        checkMap(map, marks);
        TileFill.checkRectangle(map, tx, ty, width, height);
        final int[] values = new int[width * height];
        final int[] own = marks == null ? null : new int[values.length];
        for (int by = 0; by < height; by++)
        {
            for (int bx = 0; bx < width; bx++)
            {
                values[by * width + bx] = TileClasses.valueAt(map, tx + bx, ty + by);
                if (own != null)
                {
                    own[by * width + bx] = marks.getOwn(tx + bx, ty + by);
                }
            }
        }
        return new TileBlock(name, width, height, values, own);
    }

    /**
     * Checks a name.
     *
     * @param name The name.
     * @param kind The kind of the name, for the message.
     * @throws IllegalArgumentException If the name is {@code null}, empty or longer than {@value #MAX_NAME}.
     */
    static void checkName(String name, String kind)
    {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME)
        {
            throw new IllegalArgumentException(kind + " name not of 1 to " + MAX_NAME + " characters: " + name);
        }
    }

    /**
     * Checks a map and its marks.
     *
     * @param map The map.
     * @param marks The marks, {@code null} for none.
     * @throws IllegalArgumentException If the map is {@code null} or the marks are of another map.
     * @throws IllegalStateException If the map is closed.
     */
    private static void checkMap(TileMap map, TileMarks marks)
    {
        if (map == null)
        {
            throw new IllegalArgumentException("Map is null");
        }
        if (map.isClosed())
        {
            throw new IllegalStateException(TileMap.ERROR_CLOSED);
        }
        if (marks != null && marks.getMap() != map)
        {
            throw new IllegalArgumentException("Marks of another map");
        }
    }

    /**
     * Returns the index of a side.
     *
     * @param side One of {@link TileSides#LEFT}, {@link TileSides#RIGHT}, {@link TileSides#TOP} and
     *            {@link TileSides#BOTTOM}.
     * @return The index, in {@code [0, 3]}.
     * @throws IllegalArgumentException If the side is not one of the four.
     */
    private static int sideIndex(int side)
    {
        if (Integer.bitCount(side) != 1 || (side & TileSides.ALL) == 0)
        {
            throw new IllegalArgumentException("Not one side of TileSides: " + side);
        }
        return Integer.numberOfTrailingZeros(side);
    }

    /**
     * Returns the side facing a side.
     *
     * @param side The side.
     * @return The opposite side.
     */
    private static int opposite(int side)
    {
        final int result;
        if (side == TileSides.LEFT || side == TileSides.RIGHT)
        {
            result = side ^ (TileSides.LEFT | TileSides.RIGHT);
        }
        else
        {
            result = side ^ (TileSides.TOP | TileSides.BOTTOM);
        }
        return result;
    }

    /** The name. */
    private final String name;
    /** The width in cells. */
    private final int width;
    /** The height in cells. */
    private final int height;
    /** The values, row by row from the bottom. */
    private final int[] values;
    /** The own marks, row by row from the bottom, {@code null} for none. */
    private final int[] marks;
    /** The name of each side, by index of side, {@code null} for none. */
    private final String[] names;

    /**
     * Creates a block without named side.
     *
     * @param name The name, {@code 1} to {@value #MAX_NAME} characters.
     * @param width The width in cells, positive.
     * @param height The height in cells, positive.
     * @param values The values, {@code width * height}, rows from the bottom, each from the left; copied.
     * @param marks The own marks of the cells, {@code width * height} as the values, {@code null} for none; copied.
     * @throws IllegalArgumentException If the name is {@code null} or of another length, a size is not positive, the
     *             values are {@code null} or of another number or one is below {@link TileClasses#EMPTY_VALUE}, or the
     *             marks are of another number.
     * @since 11.0.0
     */
    public TileBlock(String name, int width, int height, int[] values, int[] marks)
    {
        this(name, width, height, check(values, width, height), marks, new String[SIDES]);
    }

    /**
     * Creates a block.
     *
     * @param name The name.
     * @param width The width in cells.
     * @param height The height in cells.
     * @param values The values, checked.
     * @param marks The own marks, {@code null} for none.
     * @param sideNames The names of the sides, owned by the block.
     * @throws IllegalArgumentException If the name is {@code null} or of another length, or the marks are of another
     *             number.
     */
    private TileBlock(String name, int width, int height, int[] values, int[] marks, String[] sideNames)
    {
        super();

        checkName(name, BLOCK);
        if (marks != null && marks.length != values.length)
        {
            throw new IllegalArgumentException("Marks not one per cell: " + marks.length + " for " + width + TIMES
                                               + height);
        }
        this.name = name;
        this.width = width;
        this.height = height;
        this.values = values.clone();
        this.marks = hasMark(marks) ? marks.clone() : null;
        this.names = sideNames;
    }

    /**
     * Checks the values of a block.
     *
     * @param values The values.
     * @param width The width.
     * @param height The height.
     * @return The values.
     * @throws IllegalArgumentException If a size is not positive, the values are {@code null} or of another number, or
     *             one is below {@link TileClasses#EMPTY_VALUE}.
     */
    private static int[] check(int[] values, int width, int height)
    {
        if (width < 1 || height < 1 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Block size not positive: " + width + TIMES + height);
        }
        if (values == null || values.length != width * height)
        {
            throw new IllegalArgumentException("Values not one per cell of " + width + TIMES + height);
        }
        for (final int value : values)
        {
            if (value < TileClasses.EMPTY_VALUE)
            {
                throw new IllegalArgumentException("Value not a value of a tileset: " + value);
            }
        }
        return values;
    }

    /**
     * Tells whether marks hold a mark.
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
     * Returns the name.
     *
     * @return The name.
     * @since 11.0.0
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the width.
     *
     * @return The width in cells.
     * @since 11.0.0
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in cells.
     * @since 11.0.0
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns the value of a cell.
     *
     * @param bx The column, from {@code 0} on the left.
     * @param by The row, from {@code 0} at the bottom.
     * @return The value, {@link TileClasses#EMPTY_VALUE} for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the block.
     * @since 11.0.0
     */
    public int getValue(int bx, int by)
    {
        return values[index(bx, by)];
    }

    /**
     * Tells whether the block holds own marks, at least one cell having one.
     *
     * @return {@code true} if the block holds marks.
     * @since 11.0.0
     */
    public boolean hasMarks()
    {
        return marks != null;
    }

    /**
     * Returns the own marks of a cell.
     *
     * @param bx The column, from {@code 0} on the left.
     * @param by The row, from {@code 0} at the bottom.
     * @return The mask of the marks, {@code 0} for none or a block without marks.
     * @throws IndexOutOfBoundsException If the cell is outside the block.
     * @since 11.0.0
     */
    public int getMarks(int bx, int by)
    {
        final int index = index(bx, by);
        return marks == null ? 0 : marks[index];
    }

    /**
     * Returns the name of a side.
     *
     * @param side One of {@link TileSides#LEFT}, {@link TileSides#RIGHT}, {@link TileSides#TOP} and
     *            {@link TileSides#BOTTOM}.
     * @return The name, {@code null} for a side without name.
     * @throws IllegalArgumentException If the side is not one of the four.
     * @since 11.0.0
     */
    public String getSide(int side)
    {
        return names[sideIndex(side)];
    }

    /**
     * Returns this block with a side named.
     *
     * @param side One of {@link TileSides#LEFT}, {@link TileSides#RIGHT}, {@link TileSides#TOP} and
     *            {@link TileSides#BOTTOM}.
     * @param sideName The name, {@code 1} to {@value #MAX_NAME} characters, {@code null} to remove it.
     * @return The block with the side named, this block unchanged.
     * @throws IllegalArgumentException If the side is not one of the four, or the name is of another length.
     * @since 11.0.0
     */
    public TileBlock withSide(int side, String sideName)
    {
        final int index = sideIndex(side);
        if (sideName != null)
        {
            checkName(sideName, "Side");
        }
        final String[] named = names.clone();
        named[index] = sideName;
        return new TileBlock(name, width, height, values, marks, named);
    }

    /**
     * Tells whether another block placed beyond a side of this block meets it: the side of this block and the facing
     * side of the other carry the same name.
     *
     * @param side The side of this block, one of {@link TileSides#LEFT}, {@link TileSides#RIGHT},
     *            {@link TileSides#TOP} and {@link TileSides#BOTTOM}.
     * @param other The other block (never {@code null}).
     * @return {@code true} if both sides are named the same.
     * @throws IllegalArgumentException If the side is not one of the four, or the other block is {@code null}.
     * @since 11.0.0
     */
    public boolean meets(int side, TileBlock other)
    {
        if (other == null)
        {
            throw new IllegalArgumentException("Other block is null");
        }
        final String own = getSide(side);
        return own != null && own.equals(other.getSide(opposite(side)));
    }

    /**
     * Puts the block into a map, in the update phase: every cell of its rectangle takes the value of the block, empty
     * included, through the path of {@link TileMap#set(int, int, int, int)} (one notification per real change, rows
     * from the bottom, each from the left), and the own marks of the block when marks are given ({@code 0} for a block
     * without marks).
     *
     * @param map The map, whose tileset holds every tile of the block (never {@code null}).
     * @param marks The marks of the map, {@code null} to change no mark.
     * @param tx The column of the cell receiving the bottom-left cell of the block.
     * @param ty The row of the cell receiving the bottom-left cell of the block.
     * @throws IllegalArgumentException If the map is {@code null}, the marks are of another map, a tile of the block
     *             is not a tile of the tileset of the map, or a diagonal flip is put on a map whose tiles are not
     *             square; nothing is changed.
     * @throws IndexOutOfBoundsException If the rectangle of the block is not inside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from its tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public void put(TileMap map, TileMarks marks, int tx, int ty)
    {
        checkMap(map, marks);
        TileFill.checkRectangle(map, tx, ty, width, height);
        final int tileCount = map.getTileset().getTileCount();
        for (final int value : values)
        {
            final int tile = TileClasses.tileOf(value);
            TileCells.checkTile(tile, tileCount);
            TileCells.checkOrientation(tile, TileClasses.orientationOf(value), map.getTileWidth(), map.getTileHeight());
        }
        for (int by = 0; by < height; by++)
        {
            for (int bx = 0; bx < width; bx++)
            {
                final int value = values[by * width + bx];
                map.set(tx + bx, ty + by, TileClasses.tileOf(value), TileClasses.orientationOf(value));
                if (marks != null)
                {
                    marks.set(tx + bx, ty + by, getMarks(bx, by));
                }
            }
        }
    }

    /**
     * Returns the index of a cell.
     *
     * @param bx The column.
     * @param by The row.
     * @return The index.
     * @throws IndexOutOfBoundsException If the cell is outside the block.
     */
    private int index(int bx, int by)
    {
        if (bx < 0 || bx >= width || by < 0 || by >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the block: " + bx + ", " + by + " (size " + width + TIMES
                                                + height + ")");
        }
        return by * width + bx;
    }

    @Override
    public boolean equals(Object object)
    {
        final boolean equal;
        if (this == object)
        {
            equal = true;
        }
        else if (object instanceof final TileBlock other)
        {
            final boolean shape = width == other.width && height == other.height && name.equals(other.name);
            equal = shape
                    && Arrays.equals(values, other.values)
                    && Arrays.equals(marks, other.marks)
                    && Arrays.equals(names, other.names);
        }
        else
        {
            equal = false;
        }
        return equal;
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(name, Integer.valueOf(width), Integer.valueOf(height))
               + Arrays.hashCode(values)
               + Arrays.hashCode(marks)
               + Arrays.hashCode(names);
    }

    @Override
    public String toString()
    {
        return "TileBlock " + name + " " + width + TIMES + height;
    }
}
