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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The values of the cells of a tileset and their classes, the collision each value has (REQ-MAP-024, ADR-0434).
 *
 * <p>
 * <b>A value</b> is what a cell holds: a tile with its orientation, {@code tile * TileOrientation.COUNT +
 * orientation} ({@link #valueOf(int, int)}), or {@link #EMPTY_VALUE} for an empty cell; two cells holding the same
 * tile turned otherwise hold two values. <b>The class of a value</b> is its collision as the shape queries of the map
 * see it, its orientation applied: its {@link TileCollision}, the two heights of a slope swapped by the horizontal
 * flip, the solid sides of its tile with the left and the right swapped by the horizontal flip (the vertical and
 * diagonal flips change neither, as {@link TileMap#querySlopes(com.b3dgs.lionengine.physics.Box,
 * com.b3dgs.lionengine.physics.Slope[])} and {@link TileMap#querySides(com.b3dgs.lionengine.physics.Box,
 * com.b3dgs.lionengine.physics.SidedBox[])}), and the marks of its tile ({@link Tileset#getMarks(int)}). Two values of
 * one class are interchangeable for the collision.
 * </p>
 *
 * <p>
 * The classes are numbered in a fixed order: {@link #EMPTY} first, the class of the empty value and of every tile of
 * collision {@link TileCollision#EMPTY} without sides and marks; then the other classes in the order of the first value
 * of each, by tile then orientation. The classes are read from the tileset once, at the creation: a later change of
 * the tileset changes no class (create the classes again). Immutable, so shareable between threads once created; the
 * creation reads the tileset on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileClasses
{
    /** The class of the empty value, and of the tiles without collision, sides and marks. */
    public static final int EMPTY = 0;
    /** The value of an empty cell, {@link TileMap#EMPTY}. */
    public static final int EMPTY_VALUE = TileMap.EMPTY;

    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** End of a message. */
    private static final String END = ")";

    /**
     * Returns the value of a tile with its orientation.
     *
     * @param tile The tile, in {@code [0, TileMap.MAX_TILES)}, or {@link TileMap#EMPTY} with
     *            {@link TileOrientation#NONE}.
     * @param orientation The orientation, one of {@link TileOrientation}.
     * @return The value: {@code tile * TileOrientation.COUNT + orientation}, or {@link #EMPTY_VALUE}.
     * @throws IllegalArgumentException If the tile is outside its range, the orientation is outside {@code [0, 7]}, or
     *             an orientation other than {@link TileOrientation#NONE} is given with {@link TileMap#EMPTY}.
     * @since 11.0.0
     */
    public static int valueOf(int tile, int orientation)
    {
        if (!TileOrientation.isValid(orientation))
        {
            throw new IllegalArgumentException("Orientation not in [0, 7]: " + orientation);
        }
        final int value;
        if (tile == TileMap.EMPTY && orientation == TileOrientation.NONE)
        {
            value = EMPTY_VALUE;
        }
        else if (tile >= 0 && tile < TileMap.MAX_TILES)
        {
            value = tile * TileOrientation.COUNT + orientation;
        }
        else
        {
            throw new IllegalArgumentException("Tile not a tile of a tileset: " + tile + SEPARATOR + orientation);
        }
        return value;
    }

    /**
     * Returns the value a cell of a map holds.
     *
     * @param map The map (never {@code null}).
     * @param tx The horizontal tile coordinate, inside the map.
     * @param ty The vertical tile coordinate, inside the map.
     * @return The value of the cell, {@link #EMPTY_VALUE} for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public static int valueAt(TileMap map, int tx, int ty)
    {
        return valueOf(map.get(tx, ty), map.getOrientation(tx, ty));
    }

    /**
     * Returns the tile of a value.
     *
     * @param value The value, {@link #EMPTY_VALUE} included.
     * @return The tile, {@link TileMap#EMPTY} for {@link #EMPTY_VALUE}.
     * @since 11.0.0
     */
    public static int tileOf(int value)
    {
        return value < 0 ? TileMap.EMPTY : value / TileOrientation.COUNT;
    }

    /**
     * Returns the orientation of a value.
     *
     * @param value The value, {@link #EMPTY_VALUE} included.
     * @return The orientation, {@link TileOrientation#NONE} for {@link #EMPTY_VALUE}.
     * @since 11.0.0
     */
    public static int orientationOf(int value)
    {
        return value < 0 ? TileOrientation.NONE : value % TileOrientation.COUNT;
    }

    /** The id of the tileset. */
    private final ResourceKey tilesetId;
    /** The number of tiles of the tileset. */
    private final int tileCount;
    /** The class of each value of a tile, indexed by value. */
    private final int[] classes;
    /** The collision of each class, as the shape queries see it. */
    private final Shape[] shapes;

    /**
     * Reads the classes of the values of a tileset.
     *
     * @param tileset The tileset, of an open map (never {@code null}); read, never changed.
     * @throws IllegalArgumentException If the tileset is {@code null}, or has {@link TileMap#MAX_TILES} tiles, whose
     *             values would not fit in an {@code int}.
     * @throws IllegalStateException If the map of the tileset is closed.
     * @since 11.0.0
     */
    public TileClasses(Tileset tileset)
    {
        super();

        if (tileset == null)
        {
            throw new IllegalArgumentException("Tileset is null");
        }
        tilesetId = tileset.getId();
        tileCount = tileset.getTileCount();
        if ((long) tileCount * TileOrientation.COUNT > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Too many tiles for the values: " + tileCount);
        }
        classes = new int[tileCount * TileOrientation.COUNT];
        final Map<Shape, Integer> found = new HashMap<>();
        final Shape empty = new Shape(TileCollision.EMPTY, 0.0, 0.0, TileSides.NONE, 0);
        found.put(empty, Integer.valueOf(EMPTY));
        final List<Shape> list = new ArrayList<>();
        list.add(empty);
        for (int value = 0; value < classes.length; value++)
        {
            final Shape shape = Shape.of(tileset, tileOf(value), orientationOf(value));
            final Integer known = found.get(shape);
            if (known == null)
            {
                final int index = found.size();
                found.put(shape, Integer.valueOf(index));
                list.add(shape);
                classes[value] = index;
            }
            else
            {
                classes[value] = known.intValue();
            }
        }
        shapes = list.toArray(new Shape[0]);
    }

    /**
     * Returns the id of the tileset of the classes, the sheet id of its maps.
     *
     * @return The id.
     * @since 11.0.0
     */
    public ResourceKey getTilesetId()
    {
        return tilesetId;
    }

    /**
     * Returns the number of tiles of the tileset of the classes.
     *
     * @return The number of tiles.
     * @since 11.0.0
     */
    public int getTileCount()
    {
        return tileCount;
    }

    /**
     * Returns the number of classes, {@link #EMPTY} included.
     *
     * @return The number of classes, at least {@code 1}.
     * @since 11.0.0
     */
    public int getCount()
    {
        return shapes.length;
    }

    /**
     * Returns the number of values of the tiles of the tileset, {@link #EMPTY_VALUE} excluded: the values are
     * {@code 0} to this number minus {@code 1}.
     *
     * @return The number of tiles times {@link TileOrientation#COUNT}.
     * @since 11.0.0
     */
    public int getValueCount()
    {
        return classes.length;
    }

    /**
     * Returns the class of a value.
     *
     * @param value The value, {@link #EMPTY_VALUE} or in {@code [0, getValueCount())}.
     * @return The class, {@link #EMPTY} for {@link #EMPTY_VALUE}.
     * @throws IllegalArgumentException If the value is not a value of the tileset.
     * @since 11.0.0
     */
    public int classOf(int value)
    {
        final int result;
        if (value == EMPTY_VALUE)
        {
            result = EMPTY;
        }
        else
        {
            checkValue(value);
            result = classes[value];
        }
        return result;
    }

    /**
     * Returns the collision of a class.
     *
     * @param index The class, in {@code [0, getCount())}.
     * @return The collision.
     * @throws IllegalArgumentException If the class is outside its range.
     * @since 11.0.0
     */
    public TileCollision getCollision(int index)
    {
        return shapes[checkClass(index)].collision();
    }

    /**
     * Returns the height of the left edge of a slope class, the horizontal flip applied.
     *
     * @param index The class, in {@code [0, getCount())}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a class that is not a
     *         slope.
     * @throws IllegalArgumentException If the class is outside its range.
     * @since 11.0.0
     */
    public double getSlopeLeft(int index)
    {
        return shapes[checkClass(index)].left();
    }

    /**
     * Returns the height of the right edge of a slope class, the horizontal flip applied.
     *
     * @param index The class, in {@code [0, getCount())}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a class that is not a
     *         slope.
     * @throws IllegalArgumentException If the class is outside its range.
     * @since 11.0.0
     */
    public double getSlopeRight(int index)
    {
        return shapes[checkClass(index)].right();
    }

    /**
     * Returns the solid sides of a class, the horizontal flip applied.
     *
     * @param index The class, in {@code [0, getCount())}.
     * @return The mask of {@link TileSides}.
     * @throws IllegalArgumentException If the class is outside its range.
     * @since 11.0.0
     */
    public int getSides(int index)
    {
        return shapes[checkClass(index)].sides();
    }

    /**
     * Returns the marks of the tiles of a class.
     *
     * @param index The class, in {@code [0, getCount())}.
     * @return The mask of the marks.
     * @throws IllegalArgumentException If the class is outside its range.
     * @since 11.0.0
     */
    public int getMarks(int index)
    {
        return shapes[checkClass(index)].marks();
    }

    /**
     * Tells whether a map is of the tileset of the classes: the same id and number of tiles.
     *
     * @param map The map, open.
     * @return {@code true} if the map is of the tileset.
     * @throws IllegalStateException If the map is closed.
     */
    boolean isOf(TileMap map)
    {
        final Tileset tileset = map.getTileset();
        return tileset.getId().equals(tilesetId) && tileset.getTileCount() == tileCount;
    }

    /**
     * Checks that a map is of the tileset of the classes.
     *
     * @param map The map (never {@code null} once checked).
     * @throws IllegalArgumentException If the map is {@code null} or of another tileset.
     * @throws IllegalStateException If the map is closed.
     */
    void checkMap(TileMap map)
    {
        if (map == null)
        {
            throw new IllegalArgumentException("Map is null");
        }
        if (!isOf(map))
        {
            throw new IllegalArgumentException("Map of another tileset: "
                                               + map.getTileset().getId()
                                               + " (classes of "
                                               + tilesetId
                                               + END);
        }
    }

    /**
     * Checks a value of a tile.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the value is outside {@code [0, getValueCount())}.
     */
    private void checkValue(int value)
    {
        if (value < 0 || value >= classes.length)
        {
            throw new IllegalArgumentException("Value not a value of the tileset: "
                                               + value
                                               + " (values: "
                                               + classes.length
                                               + END);
        }
    }

    /**
     * Checks a class.
     *
     * @param index The class.
     * @return The class.
     * @throws IllegalArgumentException If the class is outside {@code [0, getCount())}.
     */
    private int checkClass(int index)
    {
        if (index < 0 || index >= shapes.length)
        {
            throw new IllegalArgumentException("Class outside the classes: " + index + " (classes: "
                                               + shapes.length + END);
        }
        return index;
    }

    /**
     * The collision of a value as the shape queries see it.
     *
     * @param collision The collision of the tile.
     * @param left The height of the left edge of a slope, the horizontal flip applied, {@code 0} otherwise.
     * @param right The height of the right edge of a slope, the horizontal flip applied, {@code 0} otherwise.
     * @param sides The solid sides, the horizontal flip applied.
     * @param marks The marks of the tile.
     */
    private record Shape(TileCollision collision, double left, double right, int sides, int marks)
    {
        /**
         * Reads the shape of a value.
         *
         * @param tileset The tileset.
         * @param tile The tile.
         * @param orientation The orientation.
         * @return The shape.
         */
        static Shape of(Tileset tileset, int tile, int orientation)
        {
            final boolean flipped = (orientation & TileOrientation.FLIP_HORIZONTAL) != 0;
            final TileCollision collision = tileset.getCollision(tile);
            final double left = tileset.getSlopeLeft(tile);
            final double right = tileset.getSlopeRight(tile);
            final int sides = tileset.getSides(tile);
            return new Shape(collision,
                             flipped ? right : left,
                             flipped ? left : right,
                             flipped ? TileSides.flipHorizontal(sides) : sides,
                             tileset.getMarks(tile));
        }
    }
}
