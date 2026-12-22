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
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A match of the tests of the economy, headless: Mire Crossing between the goblins (side 1) and the skeletons (side
 * 2), stepped by the tests, the events of every step kept with their step.
 */
public final class Rules implements AutoCloseable
{
    /** Most steps a wait runs: five minutes of the match. */
    public static final int LONG = 18_000;
    /** The neighbours of a cell, north first, clockwise. */
    private static final int[] NEIGHBOURS =
    {
        0, 1, 1, 1, 1, 0, 1, -1, 0, -1, -1, -1, -1, 0, -1, 1
    };

    /**
     * An event seen.
     *
     * @param step The step of the event.
     * @param kind The kind.
     * @param side The side.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    record Seen(int step, int kind, int side, double x, double y)
    {
        // Value type of the tests.
    }

    /** The maps. */
    private final Fixtures fixtures = new Fixtures();
    /** The events seen. */
    private final List<Seen> seen = new ArrayList<>();
    /** The match. */
    private final Match match;
    /** The steps run. */
    private int step;

    /**
     * Creates a match on Mire Crossing.
     */
    Rules()
    {
        match = new Match(fixtures.getMaps().getCrossing(), Faction.GOBLINS, Faction.SKELETONS, 3L);
    }

    /**
     * Creates a match on Mire Crossing with other mines.
     *
     * @param mines The mines.
     */
    Rules(List<MineSpot> mines)
    {
        final Level crossing = fixtures.getMaps().getCrossing();
        final List<TileMap> maps = new ArrayList<>();
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            maps.add(crossing.getMap(layer));
        }
        final int[] starts =
        {
            crossing.getStartX(1), crossing.getStartY(1), crossing.getStartX(2), crossing.getStartY(2)
        };
        match = new Match(new Level(maps, starts, mines), Faction.GOBLINS, Faction.SKELETONS, 3L);
    }

    /**
     * Returns the match.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }

    /**
     * Returns the steps run.
     *
     * @return The count.
     */
    int getStep()
    {
        return step;
    }

    /**
     * Runs steps.
     *
     * @param count The number of steps.
     */
    void run(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step();
        }
    }

    /**
     * Runs one step and keeps its events.
     */
    void step()
    {
        match.update(Fixtures.STEP);
        step++;
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            seen.add(new Seen(step, events.getKind(i), events.getSide(i), events.getX(i), events.getY(i)));
        }
    }

    /**
     * Runs steps until a condition holds.
     *
     * @param condition The condition, tested after each step.
     * @param most The most steps.
     * @return {@code true} if it held within them.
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
     * Returns the events of a kind seen, in order.
     *
     * @param kind The kind.
     * @return The events.
     */
    List<Seen> seen(int kind)
    {
        final List<Seen> found = new ArrayList<>();
        for (final Seen event : seen)
        {
            if (event.kind() == kind)
            {
                found.add(event);
            }
        }
        return found;
    }

    /**
     * Forgets the events seen.
     */
    void forget()
    {
        seen.clear();
    }

    /**
     * Returns the workers of a side, by their id.
     *
     * @param side The side.
     * @return The workers.
     */
    long[] workers(int side)
    {
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        final List<Long> found = new ArrayList<>();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            if (unit.getSide() == side && unit.getKind().isWorker())
            {
                found.add(Long.valueOf(units.getId(i)));
            }
        }
        found.sort(null);
        final long[] ids = new long[found.size()];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = found.get(i).longValue();
        }
        return ids;
    }

    /**
     * Returns the first object of the buildings of a kind.
     *
     * @param kind The kind.
     * @return The building, {@code -1} if none.
     */
    long building(Kind kind)
    {
        final Board board = match.getBoard();
        final Query buildings = board.getBuildings();
        long found = -1L;
        for (int i = 0; i < buildings.getCount() && found < 0; i++)
        {
            if (board.getBuilding(buildings.getId(i)).getKind() == kind)
            {
                found = buildings.getId(i);
            }
        }
        return found;
    }

    /**
     * Returns the mine nearest a point.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The mine.
     */
    long mine(double x, double y)
    {
        final Board board = match.getBoard();
        final Query mines = board.getMines();
        long found = -1L;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < mines.getCount(); i++)
        {
            final Transformable position = board.getPosition(mines.getId(i));
            final double distance = Math.hypot(position.getX() - x, position.getY() - y);
            if (distance < nearest)
            {
                nearest = distance;
                found = mines.getId(i);
            }
        }
        return found;
    }

    /**
     * Returns the tree with wood nearest a point along the field of the trees.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The cell of the tree, {@code y * width + x}.
     */
    int tree(double x, double y)
    {
        final Fields fields = match.getRealm().getFields();
        final CostField field = fields.getTrees(1);
        final int goal = fields.goal(field, x, y);
        final int gx = goal % Level.SIZE;
        final int gy = goal / Level.SIZE;
        int tree = -1;
        for (int i = 0; i < NEIGHBOURS.length && tree < 0; i += 2)
        {
            if (match.getRealm().getWoods().isTree(gx + NEIGHBOURS[i], gy + NEIGHBOURS[i + 1]))
            {
                tree = (gy + NEIGHBOURS[i + 1]) * Level.SIZE + gx + NEIGHBOURS[i];
            }
        }
        return tree;
    }

    /**
     * Gives an order of side 1 to units.
     *
     * @param type The type.
     * @param units The units.
     * @param x The horizontal coordinate of its point, in meters.
     * @param y The vertical coordinate of its point, in meters.
     */
    void order(OrderType type, long[] units, double x, double y)
    {
        match.give(new Order(type, 1, units, x, y));
    }

    /**
     * Returns the first footprint that can be built from a cell, row by row.
     *
     * @param kind The building.
     * @param x The column to start from.
     * @param y The row to start from.
     * @return The bottom-left cell of the footprint, {@code y * width + x}.
     */
    int free(Kind kind, int x, int y)
    {
        int found = -1;
        for (int cell = y * Level.SIZE + x; cell < Level.SIZE * Level.SIZE && found < 0; cell++)
        {
            if (match.canBuild(kind, 1, cell % Level.SIZE, cell / Level.SIZE))
            {
                found = cell;
            }
        }
        return found;
    }

    /**
     * Adds a complete building, its footprint taken; it joins the match after one step.
     *
     * @param kind The building.
     * @param side The side.
     * @param cell The bottom-left cell of its footprint, {@code y * width + x}.
     * @return The building.
     */
    long raise(Kind kind, int side, int cell)
    {
        final int x = cell % Level.SIZE;
        final int y = cell / Level.SIZE;
        final long id = match.getBoard().addBuilding(kind, side, x, y);
        match.getGround().occupy(x, y, kind.getSize(), true);
        step();
        return id;
    }

    @Override
    public void close()
    {
        match.close();
        fixtures.close();
    }
}
