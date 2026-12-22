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
package com.b3dgs.lionengine.showcase.meadow;

/**
 * The tiles of the tileset file {@code levels/meadow-tiles.json}, 32 by 32 pixels, one meter each, as the level uses
 * them.
 *
 * <p>
 * The ground joins its neighbors: grass on top when nothing solid is above, dirt under it, with a rounded edge on a
 * side left open ({@link #GROUND} plus {@code 1} for the left side, {@code 2} for the right side, {@code 4} for dirt).
 * A plank has its left and right ends. The collision of each tile is in the tileset: the ground, the stone and the
 * blocks {@code solid}, the planks {@code one-way}, the decorations empty. {@link #HIDDEN} is solid and drawn empty: a
 * block takes it while the stage draws it bumping.
 * </p>
 *
 * <p>
 * The hills are slope tiles (REQ-MAP-014, REQ-STD-018, ADR-0268), the tileset giving their heights at their left and
 * right sides: each is drawn rising to the right, and a hill descends by the same tile placed mirrored left to right,
 * which swaps its heights (REQ-MAP-012). The flat top of a hill is a slope of full height, not a solid tile, so that a
 * walker coming up the hill is not lifted onto a step (ADR-0263); the cells under a hill are dirt. The cell under the
 * low end of a rise is a foot tile (ADR-0298): dirt with, in its upper corner, the grass of the slope coming down to
 * the grass of the ground beside it, mirrored under a descent as the slope above it is. A ramp of one tile over four
 * has a foot tile under each of its first two quarters, whose grass goes below their cell (ADR-0311).
 * </p>
 *
 * @since 11.0.0
 */
public final class Tiles
{
    /** First ground tile: grass with both sides joined. */
    public static final int GROUND = 0;
    /** Stone. */
    public static final int STONE = 8;
    /** Brick. */
    public static final int BRICK = 9;
    /** Bonus block, not hit yet. */
    public static final int BONUS = 10;
    /** Bonus block once hit. */
    public static final int USED = 11;
    /** Left end of a plank. */
    public static final int PLANK_LEFT = 12;
    /** Middle of a plank. */
    public static final int PLANK = 13;
    /** Right end of a plank. */
    public static final int PLANK_RIGHT = 14;
    /** Solid and drawn empty, while a block bumps. */
    public static final int HIDDEN = 15;
    /** A crate, drawn over the level (it is no tile of the map). */
    public static final int CRATE = 22;
    /** Slope of a hill rising 45 degrees to the right: heights {@code 0} and {@code 1}. */
    public static final int HILL = 24;
    /** Low half of a slope rising one tile over two to the right: heights {@code 0} and {@code 0.5}. */
    public static final int HILL_LOW = 25;
    /** High half of a slope rising one tile over two to the right: heights {@code 0.5} and {@code 1}. */
    public static final int HILL_HIGH = 26;
    /** Flat top of a hill: a slope of heights {@code 1} and {@code 1}, drawn as the ground. */
    public static final int HILL_TOP = 27;
    /** Solid earth under the low end of {@link #HILL}: dirt, and the grass of the slope reaching the ground. */
    public static final int HILL_FOOT = 28;
    /** Solid earth under the low end of {@link #HILL_LOW}: dirt, and the grass of the slope reaching the ground. */
    public static final int HILL_LOW_FOOT = 29;
    /** First quarter of a ramp rising one tile over four to the right: heights {@code 0} and {@code 0.25}. */
    public static final int RAMP_1 = 32;
    /** Second quarter of a ramp rising one tile over four to the right: heights {@code 0.25} and {@code 0.5}. */
    public static final int RAMP_2 = 33;
    /** Third quarter of a ramp rising one tile over four to the right: heights {@code 0.5} and {@code 0.75}. */
    public static final int RAMP_3 = 34;
    /** Last quarter of a ramp rising one tile over four to the right: heights {@code 0.75} and {@code 1}. */
    public static final int RAMP_4 = 35;
    /** Solid earth under {@link #RAMP_1}: dirt, and the grass of the ramp reaching the ground. */
    public static final int RAMP_1_FOOT = 36;
    /** Solid earth under {@link #RAMP_2}: dirt, and the grass of the ramp going below its cell. */
    public static final int RAMP_2_FOOT = 37;

    /**
     * Private constructor.
     */
    private Tiles()
    {
        throw new UnsupportedOperationException();
    }
}
