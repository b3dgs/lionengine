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

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.Query;

/**
 * The construction of the buildings (ADR-0272, "Economy"): where a building can be built, the building planned when the
 * order is accepted, the site started on its footprint, the work of its workers, the building complete, a site
 * cancelled or destroyed.
 *
 * <p>
 * A footprint can be built when every cell is inside the map and free (no water, crag, tree, building, site or mine
 * footprint, nor a building planned there) and no cell lies within {@value #MINE_MARGIN} cell of a mine footprint. A
 * site takes its footprint when it starts; a cancelled one gives back {@value #REFUND} % of its price, a destroyed one
 * nothing. A complete building provides its food (counted by {@link Economy}); a complete town hall is a home of its
 * side ({@link Homes}).
 * </p>
 */
final class Sites
{
    /** The cells around a mine footprint that cannot be built. */
    static final int MINE_MARGIN = 1;
    /** The part of the price a cancelled site gives back, in percent. */
    static final int REFUND = 75;
    /** The middle of a cell. */
    private static final double HALF = 0.5;
    /** Buildings planned in one step kept at first; the array grows beyond. */
    private static final int FRESH_CAPACITY = 4;
    /** The values kept for a building planned at this step: its id, column, row and size. */
    private static final int STRIDE = 4;
    /** The index of the column in the values of a building planned. */
    private static final int COLUMN = 1;
    /** The index of the row in the values of a building planned. */
    private static final int ROW = 2;
    /** The index of the size in the values of a building planned. */
    private static final int SIZE = 3;

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The sides, side 1 first. */
    private final Side[] sides;
    /** The events of the step. */
    private final Events events;
    /** The fields of the workers. */
    private final Homes homes;
    /** The sight of the sides. */
    private final Sight sight;
    /** The buildings planned at this step, not yet in the world: the id, the column, the row and the size. */
    private long[] fresh = new long[FRESH_CAPACITY * STRIDE];
    /** The number of buildings planned at this step. */
    private int freshCount;

    /**
     * Creates the construction.
     *
     * @param board The objects.
     * @param ground The passability.
     * @param sides The sides, side 1 first.
     * @param events The events of the step.
     * @param homes The fields of the workers.
     * @param sight The sight of the sides: a side builds only on cells it has explored.
     */
    Sites(Board board, Ground ground, Side[] sides, Events events, Homes homes, Sight sight)
    {
        this.sight = sight;
        this.board = board;
        this.ground = ground;
        this.sides = sides;
        this.events = events;
        this.homes = homes;
    }

    /**
     * Tells whether a side can build a building on a footprint: every cell explored by the side (ADR-0272, "Fog").
     *
     * @param kind The building.
     * @param side The side.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return {@code true} if every cell is explored, free and away from the mines.
     */
    boolean canBuild(Kind kind, int side, int x, int y)
    {
        return sight.isExplored(side, x, y, kind.getSize()) && canBuild(kind, x, y);
    }

    /**
     * Tells whether a building can be built on a footprint, whatever the fog.
     *
     * @param kind The building.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return {@code true} if every cell is free and away from the mines.
     */
    private boolean canBuild(Kind kind, int x, int y)
    {
        final int size = kind.getSize();
        boolean free = true;
        for (int row = y; row < y + size && free; row++)
        {
            for (int column = x; column < x + size && free; column++)
            {
                free = ground.isPassable(column, row);
            }
        }
        return free && !isPlanned(x, y, size) && !isFresh(x, y, size) && !isNearMine(x, y, size);
    }

    /**
     * Forgets the buildings planned at the last step: they joined the world at its flush.
     */
    void settle()
    {
        freshCount = 0;
    }

    /**
     * Tells whether a building was planned at this step, not yet in the world.
     *
     * @param id The object.
     * @return {@code true} if planned at this step.
     */
    boolean isFresh(long id)
    {
        boolean found = false;
        for (int i = 0; i < freshCount && !found; i++)
        {
            found = fresh[i * STRIDE] == id;
        }
        return found;
    }

    /**
     * Tells whether a footprint overlaps a building planned at this step.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return {@code true} if it overlaps one.
     */
    private boolean isFresh(int x, int y, int size)
    {
        boolean found = false;
        for (int i = 0; i < freshCount && !found; i++)
        {
            final int index = i * STRIDE;
            final int column = (int) fresh[index + COLUMN];
            found = overlaps(x, y, size, column, (int) fresh[index + ROW], (int) fresh[index + SIZE]);
        }
        return found;
    }

    /**
     * Tells whether a footprint overlaps a building planned.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return {@code true} if it overlaps one.
     */
    private boolean isPlanned(int x, int y, int size)
    {
        final Query buildings = board.getBuildings();
        boolean found = false;
        for (int i = 0; i < buildings.getCount() && !found; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            found = building.getStage() == Building.PLANNED
                    && overlaps(x, y, size, building.getCellX(), building.getCellY(), building.getKind().getSize());
        }
        return found;
    }

    /**
     * Tells whether a footprint lies within the margin of a mine footprint.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return {@code true} if too near a mine.
     */
    private boolean isNearMine(int x, int y, int size)
    {
        final Query mines = board.getMines();
        boolean near = false;
        for (int i = 0; i < mines.getCount() && !near; i++)
        {
            final Mine mine = board.getMine(mines.getId(i));
            final int left = mine.getCellX() - MINE_MARGIN;
            final int bottom = mine.getCellY() - MINE_MARGIN;
            near = overlaps(x, y, size, left, bottom, Mine.SIZE + MINE_MARGIN * 2);
        }
        return near;
    }

    /**
     * Tells whether two squares of cells overlap.
     *
     * @param x The column of the bottom-left cell of the first.
     * @param y The row of the bottom-left cell of the first.
     * @param size The side of the first.
     * @param otherX The column of the bottom-left cell of the second.
     * @param otherY The row of the bottom-left cell of the second.
     * @param otherSize The side of the second.
     * @return {@code true} if they share a cell.
     */
    static boolean overlaps(int x, int y, int size, int otherX, int otherY, int otherSize)
    {
        final boolean across = x < otherX + otherSize && otherX < x + size;
        return across && y < otherY + otherSize && otherY < y + size;
    }

    /**
     * Plans a building: the order to build it accepted, its price paid by the caller.
     *
     * @param kind The building.
     * @param side The side.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return The building planned.
     */
    long plan(Kind kind, int side, int x, int y)
    {
        final long id = board.planBuilding(kind, side, x, y);
        final int index = freshCount * STRIDE;
        if (index == fresh.length)
        {
            fresh = Arrays.copyOf(fresh, fresh.length * 2);
        }
        fresh[index] = id;
        fresh[index + COLUMN] = x;
        fresh[index + ROW] = y;
        fresh[index + SIZE] = kind.getSize();
        freshCount++;
        final double half = kind.getSize() * HALF;
        events.add(Events.PLACED, side, x + half, y + half);
        return id;
    }

    /**
     * Starts a site planned on its footprint, free of units.
     *
     * @param id The building planned.
     */
    void start(long id)
    {
        final Building building = board.getBuilding(id);
        ground.occupy(building.getCellX(), building.getCellY(), building.getKind().getSize(), true);
        building.start();
        add(Events.STARTED, id);
    }

    /**
     * Adds the work of a worker to a site; a site whose work is done is complete.
     *
     * @param id The site.
     * @param seconds The work, in seconds of one worker.
     */
    void work(long id, double seconds)
    {
        final Building building = board.getBuilding(id);
        add(Events.HAMMER, id);
        if (building.build(seconds))
        {
            sides[building.getSide() - 1].tally(Side.BUILT);
            add(Events.BUILT, id);
            add(Events.CONSTRUCTION_COMPLETE, id);
            if (building.getKind().isHall())
            {
                homes.invalidate(building.getSide());
            }
        }
    }

    /**
     * Cancels a building planned or a site: a part of its price given back, its footprint freed.
     *
     * @param id The building, planned or a site.
     * @param percent The part of its price given back, in percent.
     */
    void cancel(long id, int percent)
    {
        final Building building = board.getBuilding(id);
        sides[building.getSide() - 1].refund(building.getKind(), percent);
        remove(id);
    }

    /**
     * Destroys a building or a site: nothing given back (a building that falls, {@link Graves#fall(long)}).
     *
     * @param id The building.
     */
    void destroy(long id)
    {
        final Building building = board.getBuilding(id);
        if (Homes.isHome(building, building.getSide()))
        {
            homes.invalidate(building.getSide());
        }
        remove(id);
    }

    /**
     * Removes a building: its footprint freed if taken, gone at the next flush; a building already removed is left.
     *
     * @param id The building.
     */
    private void remove(long id)
    {
        final Building building = board.getBuilding(id);
        if (building.getStage() == Building.SITE || building.getStage() == Building.COMPLETE)
        {
            ground.occupy(building.getCellX(), building.getCellY(), building.getKind().getSize(), false);
        }
        building.remove();
        board.remove(id);
    }

    /**
     * Adds an event at the middle of a building.
     *
     * @param kind The kind of the event.
     * @param id The building.
     */
    private void add(int kind, long id)
    {
        final Building building = board.getBuilding(id);
        final double half = building.getKind().getSize() * HALF;
        events.add(kind, building.getSide(), building.getCellX() + half, building.getCellY() + half);
    }
}
