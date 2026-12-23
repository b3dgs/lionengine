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
 * Objects of the rules in the state a test of the application asks for, on their own or in a match (ADR-0456): events,
 * a unit at each of its poses, a building at each of its stages, a mine at each of its states.
 */
public final class Samples
{
    /**
     * Creates the events of a step, none.
     *
     * @return The events.
     */
    public static Events events()
    {
        return new Events();
    }

    /**
     * Adds an event.
     *
     * @param events The events.
     * @param kind Its kind.
     * @param side The side it concerns.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    public static void add(Events events, int kind, int side, double x, double y)
    {
        events.add(kind, side, x, y);
    }

    /**
     * Forgets events.
     *
     * @param events The events.
     */
    public static void clear(Events events)
    {
        events.clear();
    }

    /**
     * Creates a unit, whole and at rest.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @return The unit.
     */
    public static Unit unit(Kind kind, int side)
    {
        final Unit unit = new Unit();
        unit.spawn(kind, side);
        return unit;
    }

    /**
     * Gives a unit another kind and side, whole and at rest, as a unit used again.
     *
     * @param unit The unit.
     * @param kind The kind.
     * @param side The side.
     */
    public static void spawn(Unit unit, Kind kind, int side)
    {
        unit.spawn(kind, side);
    }

    /**
     * Makes a unit walk down the screen, for one step.
     *
     * @param unit The unit.
     */
    public static void walk(Unit unit)
    {
        unit.show(true, Facing.DOWN, Fixtures.STEP);
    }

    /**
     * Makes a unit stand, facing down the screen, for one step.
     *
     * @param unit The unit.
     */
    public static void stand(Unit unit)
    {
        unit.show(false, Facing.DOWN, Fixtures.STEP);
    }

    /**
     * Adds to the load of a worker.
     *
     * @param unit The worker.
     * @param load What is carried.
     * @param amount How much is added.
     */
    public static void carry(Unit unit, Load load, int amount)
    {
        unit.getChore().carry(load, amount);
    }

    /**
     * Empties the load of a worker.
     *
     * @param unit The worker.
     */
    public static void drop(Unit unit)
    {
        unit.getChore().drop();
    }

    /**
     * Makes a worker strike beside its target.
     *
     * @param unit The worker.
     */
    public static void strike(Unit unit)
    {
        unit.getChore().startWork(Chore.WORK, Chore.STRIKE);
    }

    /**
     * Makes a worker hammer beside its site.
     *
     * @param unit The worker.
     */
    public static void hammer(Unit unit)
    {
        unit.getChore().startWork(Chore.WORK, Chore.BUILD);
    }

    /**
     * Takes all its health away from a unit.
     *
     * @param unit The unit.
     */
    public static void strikeDown(Unit unit)
    {
        unit.hurt(unit.getHealth());
    }

    /**
     * Creates a site just started.
     *
     * @param kind The kind of the building.
     * @param side Its side.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @return The site.
     */
    public static Building site(Kind kind, int side, int x, int y)
    {
        final Building building = new Building();
        building.plan(kind, side, x, y);
        building.start();
        return building;
    }

    /**
     * Adds work to a site.
     *
     * @param building The site.
     * @param seconds The work, in seconds of one worker.
     */
    public static void build(Building building, double seconds)
    {
        building.build(seconds);
    }

    /**
     * Takes health away from a building.
     *
     * @param building The building.
     * @param amount The health taken, positive.
     */
    public static void hurt(Building building, int amount)
    {
        building.hurt(amount);
    }

    /**
     * Creates a mine.
     *
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @param loads The gold in it, in loads of a worker.
     * @return The mine.
     */
    public static Mine mine(int x, int y, int loads)
    {
        final Mine mine = new Mine();
        mine.open(x, y, Labor.LOAD * loads);
        return mine;
    }

    /**
     * Counts a worker going in a mine.
     *
     * @param mine The mine.
     */
    public static void enter(Mine mine)
    {
        mine.enter();
    }

    /**
     * Takes gold out of a mine.
     *
     * @param mine The mine.
     * @param loads The most gold taken, in loads of a worker.
     */
    public static void take(Mine mine, int loads)
    {
        mine.take(Labor.LOAD * loads);
    }

    /**
     * Private constructor: static methods only.
     */
    private Samples()
    {
        super();
    }
}
