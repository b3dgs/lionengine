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
 * The side of a mover that touches what stopped, pushed or lifted it in the push-out of {@link CollisionSystem}: a
 * tile ({@link TileContactListener}) or an object ({@link SolidContactListener}) (REQ-STD-012, REQ-STD-016, ADR-0136,
 * ADR-0463).
 *
 * <p>
 * Named from the mover, not from what it meets: a mover moving right touches the left side of a wall
 * ({@link com.b3dgs.lionengine.physics.TileSides#LEFT}) with its {@link #RIGHT} side.
 * </p>
 *
 * @since 11.0.0
 */
public enum MoverSide
{
    /** The left side: the mover moved left into a wall, or a wall moving right pushed it. */
    LEFT,
    /** The right side: the mover moved right into a wall, or a wall moving left pushed it. */
    RIGHT,
    /** The bottom: the mover landed on a floor or a platform. */
    FLOOR,
    /** The top: the mover rose into a ceiling, for example a block hit from below. */
    CEILING
}
