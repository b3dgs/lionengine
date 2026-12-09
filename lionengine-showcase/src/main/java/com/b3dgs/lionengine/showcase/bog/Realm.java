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
 * The state of the rules of a match that its systems share (ADR-0272, "World, steps and orders"): the map, its
 * passability, the objects, the two sides, the events of the step, the wood of the trees, the fields of the workers and
 * the sites. Made once with the match; the systems read and change it at the steps, and the view reads it.
 */
final class Realm
{
    /** The map. */
    private final Level level;
    /** The passability. */
    private final Ground ground;
    /** The objects. */
    private final Board board;
    /** The sides, side 1 first. */
    private final Side[] sides;
    /** The events of the step. */
    private final Events events = new Events();
    /** The wood of the trees. */
    private final Woods woods;
    /** The fields of the workers. */
    private final Homes homes;
    /** The sites. */
    private final Sites sites;

    /**
     * Creates the state of a match on a map: its passability read, no object yet.
     *
     * @param level The map, its layers auto-tiled.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param seed The seed of the match.
     */
    Realm(Level level, Faction first, Faction second, long seed)
    {
        this.level = level;
        ground = new Ground(Level.SIZE, Level.SIZE);
        ground.read(level);
        board = new Board(ground, seed);
        sides = new Side[]
        {
            new Side(1, first), new Side(2, second)
        };
        woods = Woods.create(level, ground);
        homes = new Homes(board, ground, woods);
        sites = new Sites(board, ground, sides, events, homes);
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the passability.
     *
     * @return The passability.
     */
    Ground getGround()
    {
        return ground;
    }

    /**
     * Returns the objects.
     *
     * @return The objects.
     */
    Board getBoard()
    {
        return board;
    }

    /**
     * Returns a side.
     *
     * @param number The number of the side, {@code 1} or {@code 2}.
     * @return The side.
     */
    Side getSide(int number)
    {
        return sides[number - 1];
    }

    /**
     * Returns the events of the step.
     *
     * @return The events.
     */
    Events getEvents()
    {
        return events;
    }

    /**
     * Returns the wood of the trees.
     *
     * @return The woods.
     */
    Woods getWoods()
    {
        return woods;
    }

    /**
     * Returns the fields of the workers.
     *
     * @return The fields.
     */
    Homes getHomes()
    {
        return homes;
    }

    /**
     * Returns the sites.
     *
     * @return The sites.
     */
    Sites getSites()
    {
        return sites;
    }
}
