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
package com.b3dgs.lionengine.showcase.reef;

/**
 * Side of the players, the option {@code SIDE} of the menu: the puffer against the jellies of the computer, the jellies
 * against the puffer of the computer (the reverse mode), or none, the computer playing both sides while the players
 * watch (ADR-0378). Its text in the menu is that of the key {@code side.} and its name in small letters (ADR-0204).
 *
 * @since 11.0.0
 */
public enum Side
{
    /** The players are puffers. */
    PUFFER,
    /** The players are jellies, the computer the puffer. */
    JELLY,
    /** The computer plays the puffer and the jellies. */
    SPECTATOR;

    /**
     * Tells whether the computer plays the puffer.
     *
     * @return {@code true} for the jellies and the spectator.
     */
    public boolean isReverse()
    {
        return this != PUFFER;
    }
}
