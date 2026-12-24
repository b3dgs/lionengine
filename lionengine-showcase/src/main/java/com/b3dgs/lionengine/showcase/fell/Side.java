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
package com.b3dgs.lionengine.showcase.fell;

/**
 * The two armies of a duel, named after the side of the fell their soldier enters from.
 *
 * @since 11.0.0
 */
public enum Side
{
    /** The crimson army, which enters from the left: the first player. */
    LEFT,
    /** The azure army, which enters from the right: the second player. */
    RIGHT;

    /**
     * Returns the opponent.
     *
     * @return The other side.
     */
    public Side getOther()
    {
        return this == LEFT ? RIGHT : LEFT;
    }

    /**
     * Returns the direction the soldier of this side faces when it enters.
     *
     * @return {@code 1} to the right for {@link #LEFT}, {@code -1} to the left for {@link #RIGHT}.
     */
    public int getFacing()
    {
        return this == LEFT ? 1 : -1;
    }
}
