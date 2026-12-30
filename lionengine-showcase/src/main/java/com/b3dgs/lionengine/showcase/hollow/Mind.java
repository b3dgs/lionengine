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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * What a monster has in mind. {@link #ALIVE}, {@link #CALM} and {@link #FIGHT} hold the others
 * ({@link MindMachine#MINDS}): a monster is always in one that holds none.
 */
enum Mind
{
    /** Any mind of a monster not slain: holds {@link #CALM} and {@link #FIGHT}. */
    ALIVE,
    /** Unaware of the soldier: holds {@link #REST} and {@link #WANDER}. */
    CALM,
    /** After the soldier: holds {@link #CHASE}, {@link #STRIKE} and {@link #RECOVER}. */
    FIGHT,
    /** Standing a moment between two walks. */
    REST,
    /** Walking to a place nearby. */
    WANDER,
    /** Running after the soldier. */
    CHASE,
    /** Swinging at the soldier: the blow lands partway. */
    STRIKE,
    /** Catching its breath after a blow. */
    RECOVER,
    /** Slain. */
    DEAD
}
