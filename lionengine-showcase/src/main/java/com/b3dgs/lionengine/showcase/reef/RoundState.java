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
 * The state of a round.
 *
 * @since 11.0.0
 */
public enum RoundState
{
    /** The actors wait for the start, the message "ready" shown. */
    READY,
    /** The game runs. */
    PLAYING,
    /** A puffer was caught: it bursts, then everyone goes back to the start. */
    CAUGHT,
    /** The level is over: the maze is cleared, or the jellies caught the puffer of the computer every time. */
    CLEARED,
    /** The game is over. */
    OVER
}
