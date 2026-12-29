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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * The shape of the grid of a Tiled map: its orientation and the {@link TileLayout} of an orientation that is not
 * orthogonal (REQ-MAP-027, ADR-0610).
 *
 * <p>
 * Fields read, beside the size of the map: {@code orientation}, and for {@code staggered} and {@code hexagonal} maps
 * {@code staggeraxis} ({@code "x"} or {@code "y"}, the default), {@code staggerindex} ({@code "odd"}, the default, or
 * {@code "even"}), and {@code hexsidelength} of a hexagonal map ({@code 0} by default). Tiled counts the rows from the
 * top and shifts columns down, the engine counts them from the bottom and shifts columns up: the parity of shifted rows
 * changes when the number of rows is even, the one of shifted columns always. The last pixel of an odd tile size of a
 * staggered or hexagonal map is left out, as Tiled does.
 * </p>
 */
final class TiledGrid
{
    /** Field of the orientation. */
    private static final String ORIENTATION = "orientation";
    /** Orientation of a map of squares side by side. */
    private static final String ORTHOGONAL = "orthogonal";
    /** Orientation of a map of diamonds. */
    private static final String ISOMETRIC = "isometric";
    /** Orientation of a map of diamonds in shifted rows or columns. */
    private static final String STAGGERED = "staggered";
    /** Orientation of a map of hexagons. */
    private static final String HEXAGONAL = "hexagonal";
    /** Field of the axis of the stagger. */
    private static final String STAGGER_AXIS = "staggeraxis";
    /** Shifted columns. */
    private static final String AXIS_X = "x";
    /** Shifted rows. */
    private static final String AXIS_Y = "y";
    /** Field of the parity of the stagger. */
    private static final String STAGGER_INDEX = "staggerindex";
    /** Odd rows or columns shifted. */
    private static final String ODD = "odd";
    /** Even rows or columns shifted. */
    private static final String EVEN = "even";
    /** Field of the side of a hexagon. */
    private static final String SIDE_LENGTH = "hexsidelength";

    /**
     * Reads the grid of a map.
     *
     * @param root The root object of the map.
     * @param shapes {@code true} to accept every shape, {@code false} for orthogonal maps only.
     * @param width The width in tiles, checked.
     * @param height The height in tiles, checked.
     * @return The grid.
     * @throws DefinitionException If the orientation is not accepted, or a field of its shape is not valid.
     */
    static TiledGrid read(Configuration root, boolean shapes, int width, int height)
    {
        final String orientation = root.getString(ORIENTATION);
        final TileLayout layout;
        if (ORTHOGONAL.equals(orientation))
        {
            layout = null;
        }
        else if (shapes && isShape(orientation))
        {
            layout = createLayout(root, orientation, width, height);
        }
        else
        {
            throw root.createError(ORIENTATION, "Unsupported orientation: " + orientation);
        }
        return new TiledGrid(layout, HEXAGONAL.equals(orientation));
    }

    /**
     * Tells whether an orientation is one of the shapes with a layout.
     *
     * @param orientation The orientation.
     * @return {@code true} if it is.
     */
    private static boolean isShape(String orientation)
    {
        return ISOMETRIC.equals(orientation) || STAGGERED.equals(orientation) || HEXAGONAL.equals(orientation);
    }

    /**
     * Creates the layout of a map.
     *
     * @param root The root object of the map.
     * @param orientation The orientation, one with a layout.
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @return The layout.
     * @throws DefinitionException If a field is not valid.
     */
    private static TileLayout createLayout(Configuration root, String orientation, int width, int height)
    {
        final int tileWidth = TiledTileset.readPositive(root, TiledTileset.TILE_WIDTH);
        final int tileHeight = TiledTileset.readPositive(root, TiledTileset.TILE_HEIGHT);
        try
        {
            final TileLayout layout;
            if (ISOMETRIC.equals(orientation))
            {
                layout = new IsometricLayout(width, height, tileWidth, tileHeight);
            }
            else
            {
                layout = new HexagonalLayout(width,
                                             height,
                                             tileWidth & ~1,
                                             tileHeight & ~1,
                                             HEXAGONAL.equals(orientation) ? root.getInt(SIDE_LENGTH, 0) : 0,
                                             readStagger(root, height));
            }
            return layout;
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = root.createError(ORIENTATION, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the stagger of a map, as counted by the engine.
     *
     * @param root The root object of the map.
     * @param height The height in tiles.
     * @return The stagger.
     * @throws DefinitionException If a field has another value than those of Tiled.
     */
    private static TileStagger readStagger(Configuration root, int height)
    {
        final boolean rows = readChoice(root, STAGGER_AXIS, AXIS_Y, AXIS_X);
        final boolean odd = readChoice(root, STAGGER_INDEX, ODD, EVEN);
        final boolean kept = rows && (height & 1) != 0;
        return TileStagger.of(rows, odd == kept);
    }

    /**
     * Reads a field of two values.
     *
     * @param root The root object of the map.
     * @param name The field.
     * @param first The first value, the default one.
     * @param second The second value.
     * @return {@code true} for the first value, {@code false} for the second one.
     * @throws DefinitionException If the field has another value.
     */
    private static boolean readChoice(Configuration root, String name, String first, String second)
    {
        final String value = root.getString(name, first);
        if (!first.equals(value) && !second.equals(value))
        {
            throw root.createError(name, "Neither " + first + " nor " + second + ": " + value);
        }
        return first.equals(value);
    }

    /** The layout, {@code null} for squares. */
    private final TileLayout layout;
    /** {@code true} for hexagons. */
    private final boolean hexagonal;

    /**
     * Creates a grid.
     *
     * @param layout The layout, {@code null} for squares.
     * @param hexagonal {@code true} for the orientation of hexagons, whose tiles turn by sixths.
     */
    private TiledGrid(TileLayout layout, boolean hexagonal)
    {
        super();

        this.layout = layout;
        this.hexagonal = hexagonal;
    }

    /**
     * Returns the layout.
     *
     * @return The layout, {@code null} for an orthogonal map.
     */
    TileLayout getLayout()
    {
        return layout;
    }

    /**
     * Tells whether the map is hexagonal.
     *
     * @return {@code true} for the orientation of hexagons.
     */
    boolean isHexagonal()
    {
        return hexagonal;
    }
}
