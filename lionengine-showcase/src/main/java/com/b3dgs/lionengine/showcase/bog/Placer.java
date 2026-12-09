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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.pathfinding.CostField;

/**
 * Where a computer player places its buildings (ADR-0272, "Computer player", ADR-0287 decision 9): the first
 * footprint met on squares of cells around a middle cell, from {@value #NEAREST} to {@value #FARTHEST} cells away, each
 * square walked from its bottom-left cell counter-clockwise, the cell met being the bottom-left cell of the footprint.
 * A footprint is taken when the side may build there ({@link Sites#canBuild(Kind, int, int, int)}: free ground, no
 * other building, away from the mines, explored) and the ring of cells around it is inside the map, free ground and
 * outside the footprint of a building planned, so that its workers are never walled in, and reached from its town halls
 * along its field home when it has one (a footprint across the water of a random map is never chosen), and outside the
 * lane of its gold, the box spanned by its first town hall and its mine, which its workers walk all the time (a
 * footprint there waits for them to leave it until its order is cancelled). Reusable: no allocation.
 */
final class Placer
{
    /** Distance of the first square from the middle cell, in cells. */
    static final int NEAREST = 4;
    /** Distance of the last square from the middle cell, in cells. */
    static final int FARTHEST = 12;

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The sites. */
    private final Sites sites;
    /** The fields home. */
    private final Homes homes;
    /** The left column of the lane, inclusive. */
    private int laneLeft;
    /** The bottom row of the lane, inclusive. */
    private int laneBottom;
    /** The right column of the lane, inclusive; below the left one when there is no lane. */
    private int laneRight = -1;
    /** The top row of the lane, inclusive. */
    private int laneTop;
    /** The field home of the side of the search, {@code null} when it has no town hall. */
    private CostField reach;
    /** The column of the footprint found. */
    private int foundX;
    /** The row of the footprint found. */
    private int foundY;

    /**
     * Creates the placement.
     *
     * @param realm The state of the rules.
     */
    Placer(Realm realm)
    {
        board = realm.getBoard();
        ground = realm.getGround();
        sites = realm.getSites();
        homes = realm.getHomes();
    }

    /**
     * Sets the lane of the gold the footprints keep out of: the box spanned by two squares of cells.
     *
     * @param x The column of the bottom-left cell of the first square.
     * @param y The row of the bottom-left cell of the first square.
     * @param size The side of the first square.
     * @param otherX The column of the bottom-left cell of the second square.
     * @param otherY The row of the bottom-left cell of the second square.
     * @param otherSize The side of the second square.
     */
    void setLane(int x, int y, int size, int otherX, int otherY, int otherSize)
    {
        laneLeft = Math.min(x, otherX);
        laneBottom = Math.min(y, otherY);
        laneRight = Math.max(x + size, otherX + otherSize) - 1;
        laneTop = Math.max(y + size, otherY + otherSize) - 1;
    }

    /**
     * Forgets the lane of the gold.
     */
    void clearLane()
    {
        laneRight = laneLeft - 1;
    }

    /**
     * Looks for the footprint of a building around a middle cell; the footprint found is read by {@link #getX()} and
     * {@link #getY()}.
     *
     * @param kind The building.
     * @param side The side that builds it.
     * @param middleX The column of the middle cell.
     * @param middleY The row of the middle cell.
     * @return {@code true} if a footprint was found.
     */
    boolean find(Kind kind, int side, int middleX, int middleY)
    {
        final CostField home = homes.getHome(side);
        reach = home.getSourceCount() > 0 ? home : null;
        boolean found = false;
        for (int distance = NEAREST; distance <= FARTHEST && !found; distance++)
        {
            found = walk(kind, side, middleX, middleY, distance);
        }
        return found;
    }

    /**
     * Walks a square from its bottom-left cell counter-clockwise: the bottom row to the right, the right column up,
     * the top row to the left, the left column down.
     *
     * @param kind The building.
     * @param side The side that builds it.
     * @param middleX The column of the middle cell.
     * @param middleY The row of the middle cell.
     * @param distance The distance of the square from the middle cell, in cells.
     * @return {@code true} if a footprint was found.
     */
    private boolean walk(Kind kind, int side, int middleX, int middleY, int distance)
    {
        final int left = middleX - distance;
        final int bottom = middleY - distance;
        final int length = distance * 2;
        boolean found = false;
        for (int i = 0; i < length * (2 + 2) && !found; i++)
        {
            final int edge = i / length;
            final int along = i % length;
            final int x = switch (edge)
            {
                case 0 -> left + along;
                case 1 -> left + length;
                case 2 -> left + length - along;
                default -> left;
            };
            final int y = switch (edge)
            {
                case 0 -> bottom;
                case 1 -> bottom + along;
                case 2 -> bottom + length;
                default -> bottom + length - along;
            };
            found = isTaken(kind, side, x, y);
        }
        return found;
    }

    /**
     * Tells whether a footprint is taken, and keeps it.
     *
     * @param kind The building.
     * @param side The side that builds it.
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @return {@code true} if taken.
     */
    private boolean isTaken(Kind kind, int side, int x, int y)
    {
        final int size = kind.getSize();
        final boolean free = isClear(x, y, size) && !isInLane(x, y, size);
        final boolean taken = free && isReached(x, y) && sites.canBuild(kind, side, x, y);
        if (taken)
        {
            foundX = x;
            foundY = y;
        }
        return taken;
    }

    /**
     * Tells whether a footprint grown by its ring overlaps the lane of the gold.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return {@code true} if in the lane.
     */
    private boolean isInLane(int x, int y, int size)
    {
        final boolean across = x - 1 <= laneRight && x + size >= laneLeft;
        return laneRight >= laneLeft && across && y - 1 <= laneTop && y + size >= laneBottom;
    }

    /**
     * Tells whether a footprint whose ring is clear is reached from the town halls of the side, when it has one.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @return {@code true} if reached, or when the side has no town hall.
     */
    private boolean isReached(int x, int y)
    {
        return reach == null || reach.isReached(x - 1, y - 1);
    }

    /**
     * Tells whether a footprint and the ring of cells around it are inside the map, free ground and outside every
     * footprint planned.
     *
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint, in cells.
     * @return {@code true} if clear.
     */
    private boolean isClear(int x, int y, int size)
    {
        boolean clear = true;
        for (int row = y - 1; row <= y + size && clear; row++)
        {
            for (int column = x - 1; column <= x + size && clear; column++)
            {
                clear = ground.isInside(column, row) && ground.isPassable(column, row);
            }
        }
        return clear && !isNearPlanned(x - 1, y - 1, size + 2);
    }

    /**
     * Tells whether an area overlaps the footprint of a building planned, not yet a site.
     *
     * @param x The column of the bottom-left cell of the area.
     * @param y The row of the bottom-left cell of the area.
     * @param size The side of the area, in cells.
     * @return {@code true} if it overlaps one.
     */
    private boolean isNearPlanned(int x, int y, int size)
    {
        final Query buildings = board.getBuildings();
        boolean near = false;
        for (int i = 0; i < buildings.getCount() && !near; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            near = building.getStage() == Building.PLANNED
                   && Sites.overlaps(x,
                                     y,
                                     size,
                                     building.getCellX(),
                                     building.getCellY(),
                                     building.getKind().getSize());
        }
        return near;
    }

    /**
     * Returns the column of the bottom-left cell of the footprint found.
     *
     * @return The column.
     */
    int getX()
    {
        return foundX;
    }

    /**
     * Returns the row of the bottom-left cell of the footprint found.
     *
     * @return The row.
     */
    int getY()
    {
        return foundY;
    }
}
