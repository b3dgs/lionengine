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

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.b3dgs.lionengine.ecs.Query;

/**
 * A match on the open field of the skirmishes for the tests of the fights, the sight and the end ({@link Skirmish}):
 * grass everywhere, the town halls at {@code (2, 2)} and {@code (59, 59)} with their four workers, no mine; the events
 * of its steps kept.
 */
public final class Arena implements AutoCloseable
{
    /** The field. */
    private final Skirmish skirmish = new Skirmish();
    /** The match. */
    private final Match match;
    /** The events seen, by step. */
    private final List<Rules.Seen> seen = new ArrayList<>();
    /** Steps run. */
    private int step;

    /**
     * Opens a match on the field.
     *
     * @param fog The fog.
     */
    public Arena(Fog fog)
    {
        match = skirmish.open(fog);
    }

    /**
     * Brings down every building of a side and kills its workers, outside a step.
     *
     * @param match The match.
     * @param side The side.
     */
    public static void ruin(Match match, int side)
    {
        final Board board = match.getBoard();
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            if (board.getBuilding(buildings.getId(i)).getSide() == side)
            {
                match.getRealm().getGraves().fall(buildings.getId(i));
            }
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            if (unit.getSide() == side && unit.getKind().isWorker())
            {
                match.getRealm().getGraves().kill(units.getId(i), Side.COUNT + 1 - side);
            }
        }
    }

    /**
     * Returns the match.
     *
     * @return The match.
     */
    public Match getMatch()
    {
        return match;
    }

    /**
     * Returns the fixtures of the field.
     *
     * @return The fixtures.
     */
    public Fixtures getFixtures()
    {
        return skirmish.getFixtures();
    }

    /**
     * Adds a unit, joined at once.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The horizontal coordinate of its feet, in meters.
     * @param y The vertical coordinate of its feet, in meters.
     * @return Its id.
     */
    public long unit(Kind kind, int side, double x, double y)
    {
        final long id = match.addUnit(kind, side, x, y);
        match.getBoard().flush();
        return id;
    }

    /**
     * Adds a building complete, joined at once, its footprint taken.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @return Its id.
     */
    public long building(Kind kind, int side, int x, int y)
    {
        final long id = match.getBoard().addBuilding(kind, side, x, y);
        match.getGround().occupy(x, y, kind.getSize(), true);
        match.getBoard().flush();
        return id;
    }

    /**
     * Gives an order.
     *
     * @param type Its type.
     * @param side Its side.
     * @param units Its units.
     * @param x The horizontal coordinate of its point, in meters.
     * @param y The vertical coordinate of its point, in meters.
     */
    void order(OrderType type, int side, long[] units, double x, double y)
    {
        match.give(new Order(type, side, units, x, y));
    }

    /**
     * Gives an attack.
     *
     * @param side Its side.
     * @param units Its units.
     * @param target Its target.
     */
    void attack(int side, long[] units, long target)
    {
        match.give(Order.toward(OrderType.ATTACK, side, units, target));
    }

    /**
     * Runs a step, its events kept.
     */
    void step()
    {
        match.update(Fixtures.STEP);
        step++;
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            seen.add(new Rules.Seen(step, events.getKind(i), events.getSide(i), events.getX(i), events.getY(i)));
        }
    }

    /**
     * Runs steps.
     *
     * @param count The steps.
     */
    public void run(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step();
        }
    }

    /**
     * Runs steps until a condition holds.
     *
     * @param condition The condition.
     * @param most The most steps.
     * @return {@code true} if it held.
     */
    boolean until(BooleanSupplier condition, int most)
    {
        boolean held = condition.getAsBoolean();
        for (int i = 0; i < most && !held; i++)
        {
            step();
            held = condition.getAsBoolean();
        }
        return held;
    }

    /**
     * Returns the events of a kind seen so far.
     *
     * @param kind The kind.
     * @return The events.
     */
    List<Rules.Seen> seen(int kind)
    {
        final List<Rules.Seen> found = new ArrayList<>();
        for (final Rules.Seen event : seen)
        {
            if (event.kind() == kind)
            {
                found.add(event);
            }
        }
        return found;
    }

    /**
     * Returns the steps run.
     *
     * @return The steps.
     */
    int getStep()
    {
        return step;
    }

    @Override
    public void close()
    {
        match.close();
        skirmish.close();
    }
}
