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
 * The orders a side gives (real-time-strategy.md, "World, steps and orders"): the move and the stop, the orders of the
 * economy, the attack and the attack-move, and the surrender (ADR-0286).
 *
 * @since 11.0.0
 */
public enum OrderType
{
    /** Units sent to a point: each takes its own destination around it. */
    MOVE,
    /** Units stopped where they are. */
    STOP,
    /** Workers sent to a tree (its cell) or a mine (its object). */
    GATHER,
    /** Workers carrying sent home with their load, to wait there. */
    RETURN,
    /** Workers sent to build a kind on a footprint (its bottom-left cell), or to help a site (its object). */
    BUILD,
    /** A building planned or a site cancelled: {@value Sites#REFUND} % of its price given back. */
    CANCEL_BUILD,
    /** A unit added to the queue of a building. */
    TRAIN,
    /** A unit removed from the queue of a building, its whole price given back. */
    CANCEL_TRAIN,
    /** The rally point of a building that trains. */
    RALLY,
    /** Units sent to attack a target (its object): a unit of another side it sees, a building it knows. */
    ATTACK,
    /** Units sent to a point, fighting what they meet on the way. */
    ATTACK_MOVE,
    /** The side gives up: defeated at once. */
    SURRENDER
}
