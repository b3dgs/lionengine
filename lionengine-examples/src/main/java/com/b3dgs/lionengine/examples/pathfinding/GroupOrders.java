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
package com.b3dgs.lionengine.examples.pathfinding;

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The order of the group of {@link GroupMoveExample}: its destinations and who takes which (REQ-PATH-005, ADR-0278).
 */
final class GroupOrders
{
    /**
     * Takes the destinations nearest the target, then gives each object, from the nearest to the target to the
     * farthest, the free destination nearest to itself.
     *
     * @param bodies The objects.
     * @return The destination of each object, as {@code y * GroupMoveExample.WIDTH + x}.
     */
    static int[] destinations(Transformable[] bodies)
    {
        final int[] cells = new int[GroupMoveExample.GROUP];
        final CostField field = new CostField(GroupMoveExample.WIDTH, GroupMoveExample.HEIGHT, GridMoves.EIGHT, 1);
        final int target = GroupMoveExample.TARGET_Y * GroupMoveExample.WIDTH + GroupMoveExample.TARGET_X;
        final int count = field.computeNearest(new GroupMoveExample.TextMap(),
                                               GroupMoveExample.toArea(target),
                                               GroupMoveExample.GROUP,
                                               cells);
        final boolean[] taken = new boolean[count];
        final boolean[] served = new boolean[bodies.length];
        final int[] result = new int[bodies.length];
        for (int n = 0; n < bodies.length; n++)
        {
            final int object = nearestObject(bodies, served);
            served[object] = true;
            final int destination = nearestDestination(bodies[object], cells, taken);
            taken[destination] = true;
            result[object] = cells[destination];
        }
        return result;
    }

    /**
     * Returns the object not served yet nearest the target point, the lower index on a tie.
     *
     * @param bodies The objects.
     * @param served {@code true} for each object served.
     * @return The index of the object.
     */
    static int nearestObject(Transformable[] bodies, boolean[] served)
    {
        int best = -1;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < bodies.length; i++)
        {
            final double distance = Math.hypot(GroupMoveExample.toMeters(GroupMoveExample.TARGET_X) - bodies[i].getX(),
                                               GroupMoveExample.toMeters(GroupMoveExample.TARGET_Y) - bodies[i].getY());
            if (!served[i] && distance < nearest)
            {
                best = i;
                nearest = distance;
            }
        }
        return best;
    }

    /**
     * Returns the free destination nearest an object, the one nearer the target on a tie.
     *
     * @param body The object.
     * @param cells The destinations, nearest the target first.
     * @param taken {@code true} for each destination taken.
     * @return The index of the destination.
     */
    private static int nearestDestination(Transformable body, int[] cells, boolean[] taken)
    {
        int best = -1;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < taken.length; i++)
        {
            final double x = GroupMoveExample.toMeters(cells[i] % GroupMoveExample.WIDTH);
            final double y = GroupMoveExample.toMeters(cells[i] / GroupMoveExample.WIDTH);
            final double distance = Math.hypot(x - body.getX(), y - body.getY());
            if (!taken[i] && distance < nearest)
            {
                best = i;
                nearest = distance;
            }
        }
        return best;
    }

    /**
     * Private constructor.
     */
    private GroupOrders()
    {
        throw new UnsupportedOperationException();
    }
}
