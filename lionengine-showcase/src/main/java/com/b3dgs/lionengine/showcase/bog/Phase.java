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
 * The phases of a computer player (real-time-strategy.md, "The computer player", ADR-0287 decision 6), the states of
 * its {@link com.b3dgs.lionengine.StateMachine}.
 */
enum Phase
{
    /** Its workers, farms and first barracks, no soldier yet. */
    OPENING,
    /** Soldiers trained while it adds workers or barracks. */
    GROWING,
    /** Its economy complete, soldiers trained until the next attack. */
    MASSING,
    /** An attack on its way: its soldiers sent to the other side. */
    ATTACKING,
    /** One of its buildings or workers attacked: its soldiers near there sent to it. */
    DEFENDING
}
