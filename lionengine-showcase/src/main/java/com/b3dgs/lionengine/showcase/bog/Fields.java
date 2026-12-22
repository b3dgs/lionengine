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
import com.b3dgs.lionengine.pathfinding.GridMoves;

/**
 * The fields of the workers (ADR-0272, "Economy"; REQ-PATH-004, ADR-0278): for each side, the cost to the nearest of
 * its complete town halls from every cell, the cells beside each town hall its sources; and the cost to the nearest
 * tree with wood the side has explored, the cells beside each such tree its sources (ADR-0284 decision 7, ADR-0286:
 * a field of the trees per side once the fog splits what the sides know).
 *
 * <p>
 * A field is computed again only when a worker needs it and its sources or the passability changed since its last
 * computation: a town hall completed or removed ({@link #invalidate(int)}), a tree felled, a footprint taken or freed,
 * new cells explored by the side.
 * A worker follows a field from its cell, each cell to its next one, to a goal cell: its path without a search
 * ({@link #route(CostField, double, double, double[])}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Fields
{
    /** The most town halls a side has. */
    private static final int HALLS = 16;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The field home of each side. */
    private final CostField[] homes = new CostField[Side.COUNT];
    /** {@code true} for each field to compute again. */
    private final boolean[] stale = new boolean[Side.COUNT];
    /** The revision of the passability of each field. */
    private final int[] revisions = new int[Side.COUNT];
    /** The field of the trees of each side. */
    private final CostField[] trees = new CostField[Side.COUNT];
    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The trees. */
    private final Woods woods;
    /** The revision of the passability of the field of the trees of each side, one behind it at first. */
    private final int[] treeRevisions = new int[Side.COUNT];
    /** The discoveries of each side at the last computation of its field of the trees. */
    private final int[] treeDiscoveries = new int[Side.COUNT];
    /** The sight of the sides. */
    private final Sight sight;

    /**
     * Creates the fields, all to compute.
     *
     * @param board The objects.
     * @param ground The passability.
     * @param woods The trees.
     * @param sight The sight of the sides: the trees a side has explored.
     */
    Fields(Board board, Ground ground, Woods woods, Sight sight)
    {
        this.board = board;
        this.ground = ground;
        this.woods = woods;
        this.sight = sight;
        final int most = Math.max(1, woods.getCount());
        for (int side = 0; side < Side.COUNT; side++)
        {
            homes[side] = new CostField(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT, HALLS);
            stale[side] = true;
            trees[side] = new CostField(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT, most);
            treeRevisions[side] = ground.getRevision() - 1;
        }
    }

    /**
     * Marks the field of a side to compute again: one of its town halls was completed or removed.
     *
     * @param side The side, {@code 1} or {@code 2}.
     */
    void invalidate(int side)
    {
        stale[side - 1] = true;
    }

    /**
     * Returns the field home of a side, computed again if needed.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The field.
     */
    CostField getHome(int side)
    {
        final int index = side - 1;
        if (stale[index] || revisions[index] != ground.getRevision())
        {
            final CostField field = homes[index];
            field.clearSources();
            final Query buildings = board.getBuildings();
            for (int i = 0; i < buildings.getCount(); i++)
            {
                final Building building = board.getBuilding(buildings.getId(i));
                if (isHome(building, side) && field.getSourceCount() < HALLS)
                {
                    field.addSource(building.getArea());
                }
            }
            field.compute(ground);
            stale[index] = false;
            revisions[index] = ground.getRevision();
        }
        return homes[index];
    }

    /**
     * Tells whether a building is a complete town hall of a side.
     *
     * @param building The building.
     * @param side The side.
     * @return {@code true} if a home of the side.
     */
    public static boolean isHome(Building building, int side)
    {
        return building.getSide() == side && building.isComplete() && building.getKind().isHall();
    }

    /**
     * Returns the field of the trees with wood a side has explored, computed again if needed.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The field.
     */
    public CostField getTrees(int side)
    {
        final int index = side - 1;
        final boolean moved = treeRevisions[index] != ground.getRevision();
        if (moved || treeDiscoveries[index] != sight.getDiscoveries(side))
        {
            final CostField field = trees[index];
            field.clearSources();
            for (int y = 0; y < ground.getHeight(); y++)
            {
                addTrees(field, side, y);
            }
            field.compute(ground);
            treeRevisions[index] = ground.getRevision();
            treeDiscoveries[index] = sight.getDiscoveries(side);
        }
        return trees[index];
    }

    /**
     * Adds the trees with wood of a row that a side has explored as sources of its field of the trees.
     *
     * @param field The field of the trees of the side.
     * @param side The side.
     * @param y The row.
     */
    private void addTrees(CostField field, int side, int y)
    {
        for (int x = 0; x < ground.getWidth(); x++)
        {
            if (woods.isTree(x, y) && sight.isExplored(side, x, y))
            {
                field.addSource(ground.getBeside(x, y));
            }
        }
    }

    /**
     * Returns the goal cell a field leads to from a point.
     *
     * @param field The field.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The cell, {@code y * width + x}, {@code -1} if no goal is reached from there.
     */
    int goal(CostField field, double x, double y)
    {
        int cell = Paths.start(ground, x, y);
        if (cell >= 0 && !field.isReached(cell % ground.getWidth(), cell / ground.getWidth()))
        {
            cell = -1;
        }
        while (cell >= 0 && field.getNext(cell % ground.getWidth(), cell / ground.getWidth()) != CostField.NONE)
        {
            cell = field.getNext(cell % ground.getWidth(), cell / ground.getWidth());
        }
        return cell;
    }

    /**
     * Writes the path along a field from a point: the middle of each cell after the cell of the point, to the goal.
     *
     * @param field The field.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param points The points, {@code x, y} pairs, of at least two per cell of the map.
     * @return The number of points, {@code 0} on a goal cell, {@code -1} if no goal is reached from there.
     */
    int route(CostField field, double x, double y, double[] points)
    {
        int cell = Paths.start(ground, x, y);
        int count = -1;
        if (cell >= 0 && field.isReached(cell % ground.getWidth(), cell / ground.getWidth()))
        {
            count = 0;
            cell = field.getNext(cell % ground.getWidth(), cell / ground.getWidth());
            while (cell != CostField.NONE)
            {
                final int row = cell / ground.getWidth();
                points[count * 2] = cell % ground.getWidth() + HALF;
                points[count * 2 + 1] = row + HALF;
                count++;
                cell = field.getNext(cell % ground.getWidth(), cell / ground.getWidth());
            }
        }
        return count;
    }
}
