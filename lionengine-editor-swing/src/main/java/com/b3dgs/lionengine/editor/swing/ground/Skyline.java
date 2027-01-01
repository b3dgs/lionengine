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
import java.util.List;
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
    private final int[][] before;
    /** What each of them costs. */
    private final float[][] costs;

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
        final int count = columns.size();
        final float[][] joins = new float[count][count];
        for (int right = 0; right < count; right++)
        {
            for (int left = 0; left < count; left++)
            {
                joins[right][left] = columns.get(left).isBefore(pairs, columns.get(right)) ? OTHER
                                                                                          : Float.POSITIVE_INFINITY;
            }
        }
        followed.forEach(pair -> joins[pair[1]][pair[0]] = 0.0F);
        cut(joins);
        before = new int[count][];
        costs = new float[count][];
        for (int i = 0; i < count; i++)
        {
            final float[] row = joins[i];
            before[i] = IntStream.range(0, count).filter(left -> Float.isFinite(row[left])).toArray();
            costs[i] = new float[before[i].length];
            for (int j = 0; j < costs[i].length; j++)
            {
                costs[i][j] = row[before[i][j]];
            }
        }
    }

    /**
     * Let any column start or end a skyline that never does in the maps, such as a road from one side to the other.
     * 
     * @param joins What each join costs, by the column at the right then by the one at the left.
     */
    private static void cut(float[][] joins)
    {
        boolean started = false;
        boolean ended = false;
        for (int i = 1; i < joins.length; i++)
        {
            started |= Float.isFinite(joins[i][0]);
            ended |= Float.isFinite(joins[0][i]);
        }
        for (int i = 1; i < joins.length; i++)
        {
            joins[i][0] = started ? joins[i][0] : CUT;
            joins[0][i] = ended ? joins[0][i] : CUT;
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
     * @return Their indexes.
     */
    int[] getBefore(int column)
    {
        return before[column];
    }

    /**
     * Get what the columns before one cost.
     * 
     * @param column The index of the column.
     * @return The costs, in the same order.
     */
    float[] getCosts(int column)
    {
        return costs[column];
    }
}
