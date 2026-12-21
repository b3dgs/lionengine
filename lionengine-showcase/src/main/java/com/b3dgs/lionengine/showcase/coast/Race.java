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
 * The rules of a run (ADR-0454).
 */
final class Race
{
    /** Event: a count of the start. */
    static final int EVENT_COUNT = 1;
    /** Event: the start. */
    static final int EVENT_GO = 1 << 1;
    /** Event: a vehicle touched. */
    static final int EVENT_BUMP = 1 << 2;
    /** Event: a roadside object hit. */
    static final int EVENT_CRASH = 1 << 3;
    /** Event: a checkpoint crossed. */
    static final int EVENT_CHECKPOINT = 1 << 4;
    /** Event: a close pass. */
    static final int EVENT_CLOSE = 1 << 5;
    /** Event: a turbo charge fired. */
    static final int EVENT_TURBO = 1 << 6;
    /** Event: a tick of the last seconds. */
    static final int EVENT_WARN = 1 << 7;
    /** Event: the clock at zero. */
    static final int EVENT_TIME_UP = 1 << 8;
    /** Event: the run lost. */
    static final int EVENT_OVER = 1 << 9;
    /** Event: the goal crossed. */
    static final int EVENT_GOAL = 1 << 10;

    /**
     * Creates the rules.
     */
    Race()
    {
        super();
    }
}
