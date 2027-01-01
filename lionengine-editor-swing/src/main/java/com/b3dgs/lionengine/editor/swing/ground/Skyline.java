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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * What the maps of a tileset without a ground to walk on show over their width: banks of clouds, or the trees along a
 * road, whose pieces come back again and again. It keeps their whole columns, and which one may follow another.
 */
final class Skyline
{
    /** What it costs to leave the order of a map, for a join that the maps show elsewhere. */
    private static final float OTHER = 0.4F;
    /** What it costs to cut a skyline that has no end in the maps. */
    private static final float CUT = 30.0F;
    /** The columns seen once, one in this number at most: more is a picture, not a skyline. */
    private static final int ONCE = 2;

    /** The columns, the empty one first. */
    private final List<SkylineColumn> columns;
    /** The columns that may be before each one. */
    private final List<List<SkylineJoint>> joints;
    /** The column each one shows the picture of, itself for most of them. */
    private final int[] looks;

    /**
     * Create a skyline.
     * 
     * @param pairs The pairs seen.
     * @param maps The maps.
     */
    private Skyline(GroundPairs pairs, List<GroundMap> maps)
    {
        super();
        columns = new ArrayList<>();
        final int high = maps.stream().mapToInt(GroundMap::getHeight).max().orElse(1);
        final int[] empty = new int[high];
        Arrays.fill(empty, pairs.getOutside());
        columns.add(SkylineColumn.of(pairs, empty, new int[high]));
        final List<int[]> followed = new ArrayList<>();
        for (final GroundMap map : maps)
        {
            int last = -1;
            for (int x = 0; x < map.getWidth(); x++)
            {
                final int one = find(SkylineColumn.of(pairs, map, x, high));
                if (last >= 0)
                {
                    followed.add(new int[]
                    {
                        last, one
                    });
                }
                last = one;
            }
        }
        looks = columns.stream().mapToInt(this::findLook).toArray();
        final Set<SkylineJoint> known = new HashSet<>();
        followed.forEach(pair -> known.add(getKnown(pair[0], pair[1])));
        joints = IntStream.range(0, looks.length)
                          .parallel()
                          .mapToObj(i -> looks[i] == i ? join(pairs, i, known) : List.<SkylineJoint>of())
                          .toList();
        cut();
    }

    /**
     * Find the highest column with the picture of one.
     * 
     * @param column The column.
     * @return Its index, the one of the column for most of them.
     */
    private int findLook(SkylineColumn column)
    {
        int look = find(column);
        for (int i = 0; i < columns.size(); i++)
        {
            look = columns.get(i).top() > columns.get(look).top() && column.isLower(columns.get(i)) ? i : look;
        }
        return look;
    }

    /**
     * Get the joint of two columns beside each other in a map.
     * 
     * @param left The index of the left one.
     * @param right The index of the right one.
     * @return The joint of the columns with their pictures, its limit being the index of the right one.
     */
    private SkylineJoint getKnown(int left, int right)
    {
        final int one = looks[left];
        final int other = looks[right];
        final int down = columns.get(one).top() - columns.get(left).top();
        final int lower = columns.get(other).top() - columns.get(right).top();
        return new SkylineJoint(one, one == 0 || other == 0 ? 0 : lower - down, other, 0.0F);
    }

    /**
     * Find the columns that may be before one, at the same height or not.
     * 
     * @param pairs The pairs seen.
     * @param right The index of the column.
     * @param known The joints of the maps.
     * @return The joints.
     */
    private List<SkylineJoint> join(GroundPairs pairs, int right, Set<SkylineJoint> known)
    {
        final List<SkylineJoint> found = new ArrayList<>();
        final int highest = isFixed() ? 0 : columns.get(right).values().length - 1;
        for (final int left : IntStream.range(0, looks.length).filter(i -> looks[i] == i).toArray())
        {
            final int most = Math.min(left, right) == 0 ? 0 : highest;
            for (int rise = -most; rise <= most; rise++)
            {
                final int limit = SkylineJoint.getLimit(pairs, columns.get(left), columns.get(right), rise);
                if (limit > -getShown(left, right, rise))
                {
                    final boolean seen = known.contains(new SkylineJoint(left, rise, right, 0.0F));
                    found.add(new SkylineJoint(left, rise, limit, seen ? 0.0F : OTHER));
                }
            }
        }
        return found;
    }

    /**
     * Get how high the lower of two columns side by side is.
     * 
     * @param left The index of the left one.
     * @param right The index of the right one, 0 for none: the left one counts alone.
     * @param rise The rows the left one is higher.
     * @return The height, rows from the bottom of the right one.
     */
    private int getShown(int left, int right, int rise)
    {
        final int top = columns.get(left).top();
        return right == 0 ? top : Math.min(columns.get(right).top(), top + rise);
    }

    /**
     * Let any column start or end a skyline that never does in the maps, such as a road from one side to the other.
     */
    private void cut()
    {
        final List<SkylineJoint> last = joints.get(0);
        final boolean ended = last.stream().anyMatch(joint -> joint.left() > 0);
        final boolean started = joints.stream()
                                      .skip(1)
                                      .anyMatch(list -> list.stream().anyMatch(joint -> joint.left() == 0));
        for (int i = 1; i < joints.size(); i++)
        {
            if (!ended)
            {
                last.add(new SkylineJoint(i, 0, SkylineJoint.FREE, CUT));
            }
            if (!started)
            {
                joints.get(i).add(new SkylineJoint(0, 0, SkylineJoint.FREE, CUT));
            }
        }
    }

    /**
     * Learn the skyline of some maps.
     * 
     * @param pairs The pairs seen.
     * @param maps The maps.
     * @return The skyline, {@code null} if the maps have none: their columns are not seen again.
     */
    static Skyline learn(GroundPairs pairs, List<GroundMap> maps)
    {
        int drawn = 0;
        final List<SkylineColumn> seen = new ArrayList<>();
        for (final GroundMap map : maps)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                final SkylineColumn column = SkylineColumn.of(pairs, map, x, map.getHeight());
                final boolean shown = column.top() > 0;
                drawn += shown ? 1 : 0;
                if (shown && seen.stream().noneMatch(column::isSame))
                {
                    seen.add(column);
                }
            }
        }
        return drawn == 0 || seen.size() * ONCE > drawn ? null : new Skyline(pairs, maps);
    }

    /**
     * Find a column, added if it is new.
     * 
     * @param column The column.
     * @return Its index.
     */
    private int find(SkylineColumn column)
    {
        int found = 0;
        while (found < columns.size() && !columns.get(found).isSame(column))
        {
            found++;
        }
        if (found == columns.size())
        {
            columns.add(column);
        }
        return found;
    }

    /**
     * Tell whether the skyline keeps the height it has in the maps, as a road does: it never goes out at the bottom.
     * 
     * @return {@code true} if it does.
     */
    boolean isFixed()
    {
        return columns.stream().allMatch(column -> column.bottom() > 0);
    }

    /**
     * Get the columns.
     * 
     * @return The columns, the empty one first.
     */
    List<SkylineColumn> getColumns()
    {
        return columns;
    }

    /**
     * Get the columns that may be before one.
     * 
     * @param column The index of the column.
     * @return The joints.
     */
    List<SkylineJoint> getJoints(int column)
    {
        return joints.get(column);
    }

    /**
     * Get the column that one shows the picture of: the same cloud is drawn at several heights.
     * 
     * @param column The index of the column.
     * @return The index of the highest column with its picture.
     */
    int getLook(int column)
    {
        return looks[column];
    }
}
