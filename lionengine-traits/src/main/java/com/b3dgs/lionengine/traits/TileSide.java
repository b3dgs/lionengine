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
package com.b3dgs.lionengine.traits;

/**
 * The side of an object that a solid shape or a one-way platform stopped during the tile push-out of
 * {@link CollisionSystem} (REQ-STD-012, ADR-0136).
 *
 * @since 11.0.0
 */
public enum TileSide
{
    /** The left side: the object moved left into a wall. */
    LEFT,
    /** The right side: the object moved right into a wall. */
    RIGHT,
    /** The bottom: the object landed on a floor or a platform. */
    FLOOR,
    /** The top: the object rose into a ceiling, for example a block hit from below. */
    CEILING
}
