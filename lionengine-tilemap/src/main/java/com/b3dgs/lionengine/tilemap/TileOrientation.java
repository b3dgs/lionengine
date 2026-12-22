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
 * The orientations of a tile in a cell of a {@link TileMap}: three flip bits, those of the Tiled map editor
 * (REQ-MAP-012, ADR-0229).
 *
 * <p>
 * An orientation is an {@code int} from {@code 0} to {@link #COUNT} minus {@code 1}, a combination of
 * {@link #FLIP_HORIZONTAL} (the tile mirrored left to right), {@link #FLIP_VERTICAL} (mirrored top to bottom) and
 * {@link #FLIP_DIAGONAL} (mirrored about its top-left to bottom-right diagonal: its x and y swapped). The diagonal flip
 * is applied first, then the horizontal one, then the vertical one, as Tiled draws them, so the eight orientations are
 * the four rotations of the tile and the four rotations of its mirror image. The rotations by a multiple of 90 degrees
 * are named: {@link #ROTATE_90} (counter-clockwise, ADR-0013), {@link #ROTATE_180} and {@link #ROTATE_270} (90 degrees
 * clockwise); {@link #NONE} is the tile upright. An orientation with the diagonal bit needs square tiles.
 * </p>
 *
 * <p>
 * The orientation changes how a cell is drawn, never its tile. The collision of the cell ({@link TileCollision})
 * ignores the orientation, except the horizontal flip, which mirrors the heights of a slope and the left and right
 * sides of a sided tile ({@link TileMap#querySlopes(com.b3dgs.lionengine.physics.Box,
 * com.b3dgs.lionengine.physics.Slope[])}, {@link TileMap#querySides(com.b3dgs.lionengine.physics.Box,
 * com.b3dgs.lionengine.physics.SidedBox[])}).
 * </p>
 *
 * @since 11.0.0
 */
public final class TileOrientation
{
    /** The tile upright: no flip. */
    public static final int NONE = 0;
    /** The tile mirrored left to right. */
    public static final int FLIP_HORIZONTAL = 1;
    /** The tile mirrored top to bottom. */
    public static final int FLIP_VERTICAL = 2;
    /** The tile mirrored about its top-left to bottom-right diagonal (its x and y swapped), applied first. */
    public static final int FLIP_DIAGONAL = 4;
    /** The tile turned by 90 degrees counter-clockwise: the diagonal and the vertical flips. */
    public static final int ROTATE_90 = FLIP_DIAGONAL | FLIP_VERTICAL;
    /** The tile turned by 180 degrees: the horizontal and the vertical flips. */
    public static final int ROTATE_180 = FLIP_HORIZONTAL | FLIP_VERTICAL;
    /** The tile turned by 270 degrees counter-clockwise (90 clockwise): the diagonal and the horizontal flips. */
    public static final int ROTATE_270 = FLIP_DIAGONAL | FLIP_HORIZONTAL;
    /** Number of orientations: the values from {@link #NONE} to {@code COUNT - 1}. */
    public static final int COUNT = 8;

    /**
     * Private constructor.
     */
    private TileOrientation()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether a value is an orientation.
     *
     * @param orientation The value.
     * @return {@code true} if it is in {@code [0, COUNT)}.
     */
    public static boolean isValid(int orientation)
    {
        return orientation >= NONE && orientation < COUNT;
    }

    /**
     * Tells whether an orientation swaps the x and y of a tile, which needs square tiles.
     *
     * @param orientation The orientation, valid.
     * @return {@code true} if it has the {@link #FLIP_DIAGONAL} bit.
     */
    public static boolean isDiagonal(int orientation)
    {
        return (orientation & FLIP_DIAGONAL) != 0;
    }
}
