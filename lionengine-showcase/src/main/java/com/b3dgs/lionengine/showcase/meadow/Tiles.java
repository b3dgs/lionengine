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
 * The tiles of the tileset {@code levels/meadow.tsj}, 32 by 32 pixels, one meter each, as the level uses them.
 *
 * <p>
 * The ground joins its neighbors: grass on top when nothing solid is above, dirt under it, with a rounded edge on a
 * side left open ({@link #GROUND} plus {@code 1} for the left side, {@code 2} for the right side, {@code 4} for dirt).
 * A plank has its left and right ends. The collision of each tile is in the tileset: the ground, the stone and the
 * blocks {@code solid}, the planks {@code one-way}, the decorations empty. {@link #HIDDEN} is solid and drawn empty: a
 * block takes it while the stage draws it bumping.
 * </p>
 */
final class Tiles
{
    /** First ground tile: grass with both sides joined. */
    static final int GROUND = 0;
    /** Stone. */
    static final int STONE = 8;
    /** Brick. */
    static final int BRICK = 9;
    /** Bonus block, not hit yet. */
    static final int BONUS = 10;
    /** Bonus block once hit. */
    static final int USED = 11;
    /** Left end of a plank. */
    static final int PLANK_LEFT = 12;
    /** Middle of a plank. */
    static final int PLANK = 13;
    /** Right end of a plank. */
    static final int PLANK_RIGHT = 14;
    /** Solid and drawn empty, while a block bumps. */
    static final int HIDDEN = 15;
    /** A crate, drawn over the level (it is no tile of the map). */
    static final int CRATE = 22;

    /**
     * Private constructor.
     */
    private Tiles()
    {
        throw new UnsupportedOperationException();
    }
}
