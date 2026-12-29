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
package com.b3dgs.lionengine.showcase.ridge.app.net;

/**
 * Why a match over the network cannot start or go on.
 *
 * @since 11.0.0
 */
public enum Trouble
{
    /** The network cannot be used, or another game of this machine already waits for its opponent. */
    CLOSED,
    /** The host has its opponent, or refused. */
    FULL,
    /** The other machine has another version of the game. */
    VERSION,
    /** The opponent left. */
    LEFT,
    /** The other machine does not answer any more. */
    SILENT,
    /** The two machines do not compute the same match. */
    DIFFERENT
}
