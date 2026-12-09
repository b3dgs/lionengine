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
package com.b3dgs.lionengine.showcase.bog;

/**
 * What a unit is doing, the states of the machine of the minds ({@link Minds}): batch 1 has the rest and the move,
 * batch 2 the work of the workers ({@link Labor}), batch 4 the fight ({@link Fights}); a unit that dies leaves the
 * world at once, a body taking its place, so it has no state of its own (ADR-0286).
 */
enum Mind
{
    /** At rest: the unit stands where it is, kept apart from the others. */
    IDLE,
    /** Moving: the unit waits for its path, then follows it to its destination. */
    MOVE,
    /** Gathering: a worker on its way to a tree or a mine, striking the tree or inside the mine. */
    GATHER,
    /** Carrying: a worker on its way home with its load. */
    CARRY,
    /** Building: a worker on its way to a site or working at it. */
    BUILD,
    /** Fighting: a unit attacking its target, walking to it, or fighting its way to a point. */
    ATTACK
}
