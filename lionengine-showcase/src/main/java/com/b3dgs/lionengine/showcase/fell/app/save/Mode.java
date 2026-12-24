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
package com.b3dgs.lionengine.showcase.fell.app.save;

import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * Who plays the two soldiers of a match.
 *
 * @since 11.0.0
 */
public enum Mode
{
    /** A player, in crimson, against the computer. */
    VS_CPU,
    /** Two players, in crimson and in azure. */
    TWO_PLAYERS,
    /** The computer against itself: a match to watch. */
    CPU_VS_CPU;

    /**
     * Tells whether a player plays a side.
     *
     * @param side The side.
     * @return {@code true} for a player, {@code false} for the computer.
     */
    public boolean isPlayer(Side side)
    {
        return this == TWO_PLAYERS || this == VS_CPU && side == Side.LEFT;
    }
}
