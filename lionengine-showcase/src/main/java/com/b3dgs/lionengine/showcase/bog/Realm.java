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
 * passability, the objects, the two sides, the events of the step, the wood of the trees, the fields of the workers,
 * the sites, the sight of the sides, the deaths and the falls, the result and the time of the match (ADR-0286). Made
 * once with the match; the systems read and change it at the steps, and the view reads it.
 *
 * @since 11.0.0
 */
public final class Realm
{
    /** Result of a match still played. */
    public static final int PLAYING = 0;
    /** Result of a match whose two sides were defeated in the same step. */
    public static final int DRAW = -1;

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
    private final Fields fields;
    /** The sites. */
    private final Sites sites;
    /** The sight of the sides. */
    private final Sight sight;
    /** The deaths and the falls. */
    private final Graves graves;
    /** The result: {@link #PLAYING}, the side that won, or {@link #DRAW}. */
    private int result;
    /** Time of the match, in seconds. */
    private double time;

    /**
     * Returns the passability of a map, without footprint.
     *
     * @param level The map.
     * @return Its passability.
     */
    static Ground read(Level level)
    {
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        ground.read(level);
        return ground;
    }

    /**
     * Creates the state of a match on a map: no object yet.
     *
     * @param level The map, its layers auto-tiled.
     * @param first The faction of side 1.
     * @param second The faction of side 2.
     * @param fog The option of the fog.
     * @param ground The passability of the map ({@link #read(Level)}).
     * @param board The objects of the match, none yet.
     */
    Realm(Level level, Faction first, Faction second, Fog fog, Ground ground, Board board)
    {
        this.level = level;
        this.ground = ground;
        this.board = board;
        sides = new Side[]
        {
            new Side(1, first), new Side(2, second)
        };
        woods = Woods.create(level, ground);
        sight = Sight.create(board, fog);
        fields = new Fields(board, ground, woods, sight);
        sites = new Sites(board, ground, sides, events, fields, sight);
        graves = Graves.create(board, sides, events, sites, level.getMap(Level.GROUND_LAYER));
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
    public Woods getWoods()
    {
        return woods;
    }

    /**
     * Returns the fields of the workers.
     *
     * @return The fields.
     */
    public Fields getFields()
    {
        return fields;
    }

    /**
     * Returns the sites.
     *
     * @return The sites.
     */
    public Sites getSites()
    {
        return sites;
    }

    /**
     * Returns the sight of the sides.
     *
     * @return The sight.
     */
    Sight getSight()
    {
        return sight;
    }

    /**
     * Returns the deaths and the falls.
     *
     * @return The graves.
     */
    public Graves getGraves()
    {
        return graves;
    }

    /**
     * Sets the time of the match, in the view of a player in network play: the time of the server (ADR-0288).
     *
     * @param seconds The time, in seconds.
     */
    void setTime(double seconds)
    {
        time = seconds;
    }

    /**
     * Ends the match.
     *
     * @param winner The side that won, or {@link #DRAW}.
     */
    void end(int winner)
    {
        result = winner;
    }

    /**
     * Returns the result of the match.
     *
     * @return {@link #PLAYING}, the side that won, or {@link #DRAW}.
     */
    int getResult()
    {
        return result;
    }

    /**
     * Counts the time of the match.
     *
     * @param seconds The time passed, in seconds.
     */
    void tick(double seconds)
    {
        time += seconds;
    }

    /**
     * Returns the time of the match.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }
}
