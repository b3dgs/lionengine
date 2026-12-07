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
package com.b3dgs.lionengine.pathfinding;

/**
 * The moves of a path search from a cell to its neighbours (REQ-PATH-002, ADR-0230).
 *
 * <p>
 * A diagonal move enters a cell only when both cells it passes beside, the one on its column and the one on its row,
 * are passable: a path never cuts the corner of a wall.
 * </p>
 *
 * @since 11.0.0
 */
public enum GridMoves
{
    /** Left, right, down and up. */
    FOUR,
    /** Left, right, down and up, and the four diagonals without cutting a corner. */
    EIGHT
}
