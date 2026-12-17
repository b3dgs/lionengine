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
package com.b3dgs.lionengine.physics;

/**
 * The solid sides of a tile, as an {@code int} mask of the four constants of this class (REQ-MAP-021, ADR-0423).
 *
 * <p>
 * A sided cell blocks a mover crossing one of its solid sides from outside, and nothing else: {@link #LEFT} a mover
 * entering it from its left, {@link #RIGHT} from its right, {@link #TOP} a mover landing on it from above (a floor, the
 * rule of a one-way platform) and {@link #BOTTOM} a mover rising into it from below (a ceiling). The mask of a sided
 * cell is any other set than the four sides of a solid tile and the top alone of a one-way tile, which keep their own
 * rules; {@link #NONE} is a cell without sides. The horizontal flip of a cell swaps {@link #LEFT} and {@link #RIGHT}
 * ({@link #flipHorizontal(int)}); its vertical and diagonal bits change nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileSides
{
    /** No solid side. */
    public static final int NONE = 0;
    /** The left side: a wall stopping a mover moving right into the cell. */
    public static final int LEFT = 1;
    /** The right side: a wall stopping a mover moving left into the cell. */
    public static final int RIGHT = 2;
    /** The top side: a floor holding a mover falling onto the cell. */
    public static final int TOP = 4;
    /** The bottom side: a ceiling stopping a mover rising into the cell. */
    public static final int BOTTOM = 8;
    /** The four sides. */
    public static final int ALL = LEFT | RIGHT | TOP | BOTTOM;

    /**
     * Tells whether a value is a mask of sides.
     *
     * @param sides The value.
     * @return {@code true} if it holds no bit outside {@link #ALL}.
     */
    public static boolean isValid(int sides)
    {
        return (sides & ~ALL) == 0;
    }

    /**
     * Returns the sides of a cell after its horizontal flip: {@link #LEFT} and {@link #RIGHT} swapped, the others kept.
     *
     * @param sides The mask of sides, valid.
     * @return The flipped mask.
     */
    public static int flipHorizontal(int sides)
    {
        final int left = (sides & LEFT) == 0 ? NONE : RIGHT;
        final int right = (sides & RIGHT) == 0 ? NONE : LEFT;
        final int vertical = sides & ~(LEFT | RIGHT);
        return vertical | left | right;
    }

    /**
     * Private constructor.
     */
    private TileSides()
    {
        throw new UnsupportedOperationException();
    }
}
