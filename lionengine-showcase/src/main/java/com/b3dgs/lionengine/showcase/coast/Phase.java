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
package com.b3dgs.lionengine.showcase.coast;

/**
 * The phases of a run.
 *
 * @since 11.0.0
 */
public enum Phase
{
    /** The count before the start: the roadster waits on the line. */
    COUNTDOWN,
    /** The run: the clock goes down. */
    RACING,
    /** The clock is at zero: the roadster rolls on without its engine, and a checkpoint reached still saves the run. */
    COASTING,
    /** The roadster stopped with the clock at zero: the run is lost. */
    OVER,
    /** The goal is crossed: the run is won. */
    GOAL
}
