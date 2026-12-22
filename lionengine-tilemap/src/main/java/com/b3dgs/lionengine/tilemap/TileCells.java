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
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The arithmetic of the cells of a {@link TileMap}, shared by the map, its {@link TileMapChunks} and the loaders:
 * the value of a cell (a tile and its orientation in one {@code int}, ADR-0231), the checks of a tile and an
 * orientation, the range of cells in view (ADR-0087) and the render transform of an oriented cell.
 *
 * <p>
 * A non-empty cell holds its tile in bits {@code 0} to {@code 27} and its orientation in bits {@code 28} to
 * {@code 30}, so it is never negative; an empty cell is {@link TileMap#EMPTY}, {@code -1}, and has no orientation.
 * </p>
 */
final class TileCells
{
    /** First bit of the orientation in a cell, above the 28 bits of the tile (ADR-0231). */
    static final int ORIENTATION_SHIFT = Integer.numberOfTrailingZeros(TileMap.MAX_TILES);
    /** Bits of the tile in a non-empty cell; a larger cell is an oriented one. */
    static final int TILE_MASK = TileMap.MAX_TILES - 1;

    /** Start of the message of a map of too many cells. */
    private static final String ERROR_CELLS = "Too many cells: ";
    /** The separator of the two sizes of a message. */
    private static final String TIMES = "x";
    /** End of the detail of a message. */
    private static final String END = ")";
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** A quarter turn, in degrees, counter-clockwise on screen. */
    private static final float QUARTER_TURN = 90.0F;
    /** Three quarter turns, in degrees, counter-clockwise on screen: a quarter turn clockwise. */
    private static final float THREE_QUARTER_TURNS = 270.0F;
    /** No mirror. */
    private static final float KEEP = 1.0F;
    /** Mirror on an axis. */
    private static final float MIRROR = -1.0F;
    /**
     * Horizontal scale of the render entry by orientation, applied before the rotation (ADR-0231): with
     * {@link #ROTATION}, the eight orientations of {@link TileOrientation} about the center of the tile.
     */
    private static final float[] SCALE_X =
    {
        KEEP, MIRROR, KEEP, MIRROR, MIRROR, KEEP, KEEP, MIRROR
    };
    /** Vertical scale of the render entry by orientation, applied before the rotation (ADR-0231). */
    private static final float[] SCALE_Y =
    {
        KEEP, KEEP, MIRROR, MIRROR, KEEP, KEEP, KEEP, KEEP
    };
    /** Rotation of the render entry by orientation, in degrees counter-clockwise on screen (ADR-0231). */
    private static final float[] ROTATION =
    {
        0.0F, 0.0F, 0.0F, 0.0F, QUARTER_TURN, THREE_QUARTER_TURNS, QUARTER_TURN, THREE_QUARTER_TURNS
    };

    /**
     * Private constructor.
     */
    private TileCells()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks that a size is positive.
     *
     * @param value The size.
     * @param name The name of the size, for the message.
     * @throws IllegalArgumentException If the size is not positive.
     */
    static void checkPositive(int value, String name)
    {
        if (value < 1)
        {
            throw new IllegalArgumentException(name + " not positive: " + value);
        }
    }

    /**
     * Checks the size of a map.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @throws IllegalArgumentException If a size is not positive or the number of cells exceeds
     *             {@link TileMap#MAX_CELLS}.
     */
    static void checkMapSize(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Map size not positive: " + width + TIMES + height);
        }
        if (!isMapSize(width, height, 1))
        {
            throw new IllegalArgumentException(ERROR_CELLS + width + TIMES + height);
        }
    }

    /**
     * Checks the size of a map read from a file, before its cells are allocated.
     *
     * @param object The object holding the size, for the location of the error.
     * @param name The field of the width.
     * @param width The width in tiles, positive.
     * @param height The height in tiles, positive.
     * @param maps The number of maps of that size the file needs, positive.
     * @throws DefinitionException If the maps have more than {@link TileMap#MAX_CELLS} cells together.
     */
    static void checkMapSize(Configuration object, String name, int width, int height, int maps)
    {
        if (!isMapSize(width, height, maps))
        {
            final StringBuilder message = new StringBuilder(ERROR_CELLS).append(width).append(TIMES).append(height);
            if (maps > 1)
            {
                message.append(" in ").append(maps).append(" maps");
            }
            throw object.createError(name, message.toString());
        }
    }

    /**
     * Tells whether maps of a size hold at most {@link TileMap#MAX_CELLS} cells together.
     *
     * @param width The width in tiles, positive.
     * @param height The height in tiles, positive.
     * @param maps The number of maps, positive.
     * @return {@code true} if they do.
     */
    private static boolean isMapSize(int width, int height, int maps)
    {
        return (long) width * height <= TileMap.MAX_CELLS / maps;
    }

    /**
     * Checks the number of tiles of a tileset: at most {@link TileMap#MAX_TILES}, so that a tile fits under the
     * orientation in a cell.
     *
     * @param count The number of tiles, the cell count of the sheet.
     * @throws IllegalArgumentException If there are more than {@link TileMap#MAX_TILES} tiles.
     */
    static void checkTileCount(int count)
    {
        if (count > TileMap.MAX_TILES)
        {
            throw new IllegalArgumentException("Too many tiles in the tileset: "
                                               + count
                                               + " (at most "
                                               + TileMap.MAX_TILES
                                               + END);
        }
    }

    /**
     * Checks that a tile is {@link TileMap#EMPTY} or a tile of the tileset.
     *
     * @param tile The tile.
     * @param tileCount The number of tiles of the tileset.
     * @throws IllegalArgumentException If the tile is neither {@link TileMap#EMPTY} nor a tile of the tileset.
     */
    static void checkTile(int tile, int tileCount)
    {
        if (tile < TileMap.EMPTY || tile >= tileCount)
        {
            throw new IllegalArgumentException("Tile outside the tileset: " + tile + " (tiles: " + tileCount + END);
        }
    }

    /**
     * Checks the orientation of a tile placed in a cell.
     *
     * @param tile The tile, checked, or {@link TileMap#EMPTY}.
     * @param orientation The orientation.
     * @param tileWidth The width of a tile in pixels.
     * @param tileHeight The height of a tile in pixels.
     * @throws IllegalArgumentException If the orientation is outside {@code [0, 7]}, is not
     *             {@link TileOrientation#NONE} with {@link TileMap#EMPTY}, or swaps the axes of tiles that are not
     *             square.
     */
    static void checkOrientation(int tile, int orientation, int tileWidth, int tileHeight)
    {
        if (!TileOrientation.isValid(orientation))
        {
            throw new IllegalArgumentException("Orientation outside [0, " + (TileOrientation.COUNT - 1) + "]: "
                                               + orientation);
        }
        if (tile == TileMap.EMPTY && orientation != TileOrientation.NONE)
        {
            throw new IllegalArgumentException("Orientation of an empty cell: " + orientation);
        }
        if (TileOrientation.isDiagonal(orientation) && tileWidth != tileHeight)
        {
            throw new IllegalArgumentException("Diagonal flip of tiles that are not square: "
                                               + tileWidth
                                               + TIMES
                                               + tileHeight);
        }
    }

    /**
     * Returns the tile of a cell value.
     *
     * @param cell The value of a cell.
     * @return The tile, or {@link TileMap#EMPTY}.
     */
    static int tileOf(int cell)
    {
        if (cell == TileMap.EMPTY)
        {
            return TileMap.EMPTY;
        }
        return cell & TILE_MASK;
    }

    /**
     * Returns the orientation of a cell value.
     *
     * @param cell The value of a cell.
     * @return The orientation, {@link TileOrientation#NONE} for an empty cell.
     */
    static int orientationOf(int cell)
    {
        if (cell == TileMap.EMPTY)
        {
            return TileOrientation.NONE;
        }
        return cell >>> ORIENTATION_SHIFT;
    }

    /**
     * Returns the value of a cell holding a tile with an orientation.
     *
     * @param tile The tile, or {@link TileMap#EMPTY}, checked.
     * @param orientation The orientation, {@link TileOrientation#NONE} for {@link TileMap#EMPTY}, checked.
     * @return The value of the cell.
     */
    static int cellOf(int tile, int orientation)
    {
        if (tile == TileMap.EMPTY)
        {
            return TileMap.EMPTY;
        }
        return tile | orientation << ORIENTATION_SHIFT;
    }

    /**
     * Returns the first tile of a range that intersects a span of pixels, widened by a margin and clamped to the map.
     * The returned value is above the last one of {@link #lastTile(int, int, int, int, int)} when no tile intersects.
     *
     * @param start The first pixel of the span, in map pixels (any value).
     * @param tileSize The size of a tile in pixels (positive).
     * @param margin The number of tiles added before the span (at least {@code 0}).
     * @return The first tile of the range, at least {@code 0}.
     */
    static long firstTile(int start, int tileSize, int margin)
    {
        return Math.max(0L, Math.floorDiv((long) start, (long) tileSize) - margin);
    }

    /**
     * Returns the last tile of a range that intersects a span of pixels, widened by a margin and clamped to the map.
     *
     * @param start The first pixel of the span, in map pixels (any value).
     * @param length The length of the span in pixels (positive).
     * @param tileSize The size of a tile in pixels (positive).
     * @param margin The number of tiles added after the span (at least {@code 0}).
     * @param count The number of tiles of the map along the span (positive).
     * @return The last tile of the range, at most {@code count - 1}; below {@code 0} when no tile intersects.
     */
    static long lastTile(int start, int length, int tileSize, int margin, int count)
    {
        final long last = Math.floorDiv((long) start + length - 1L, (long) tileSize) + margin;
        return Math.min(count - 1L, last);
    }

    /**
     * Turns the entry just added for an oriented cell about the center of its tile: pivot and position at the center,
     * scale and rotation of the orientation (ADR-0231).
     *
     * @param commands The command buffer, its last entry the cell at its upright place.
     * @param orientation The orientation of the cell, not {@link TileOrientation#NONE}.
     * @param screenX The horizontal position of the left edge of the cell, relative to the viewport.
     * @param screenY The vertical position of the top edge of the cell, relative to the viewport, Y down.
     * @param tileWidth The width of a tile in pixels.
     * @param tileHeight The height of a tile in pixels.
     */
    static void orient(CommandBuffer commands,
                       int orientation,
                       long screenX,
                       long screenY,
                       int tileWidth,
                       int tileHeight)
    {
        final double halfWidth = tileWidth * HALF;
        final double halfHeight = tileHeight * HALF;
        commands.pivot((float) halfWidth, (float) halfHeight)
                .position((float) (screenX + halfWidth), (float) (screenY + halfHeight))
                .scale(SCALE_X[orientation], SCALE_Y[orientation])
                .rotation(ROTATION[orientation]);
    }
}
