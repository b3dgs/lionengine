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
package com.b3dgs.lionengine.edit.live;

/**
 * An operation a game lets its players make on a level, declared on a {@link PlayerScope} (ADR-0335 decisions 1 and
 * 5, REQ-EDIT-005): each applies only to the objects whose definition the game lists for the level.
 *
 * @since 11.0.0
 */
public enum LevelOperation
{
    /** Adds an object of a listed definition at the end of the objects of an object layer. */
    PLACE,
    /** Moves an object of a listed definition: its {@code x} and {@code y}. */
    MOVE,
    /** Removes an object of a listed definition. */
    REMOVE,
    /**
     * Changes the {@code player-editable} values of an object of a listed registry id, through the schema of its
     * id.
     */
    VALUES;
}
