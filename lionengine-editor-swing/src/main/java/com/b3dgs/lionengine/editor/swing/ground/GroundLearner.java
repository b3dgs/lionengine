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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.editor.swing.ground.GroundColumn.Bottom;

/**
 * Cuts the maps of a tileset into columns of ground: each surface of each column of a map, with its body down to the
 * outside, to the plain inside of the ground or to the bottom of the map. What stands over its rim is left out.
 */
final class GroundLearner
{
    /** The rows of a body that a column holds. */
    private static final int BODY = 12;
    /** What the cut of a ground that goes on costs. */
    private static final double CUT = 4.0;
    /** What a cell that shows the outside costs, deep in a filled ground. */
    private static final double HOLE = 0.5;
    /** What each plain cell inside a ground that hangs costs: the shallowest one is drawn. */
    private static final double PLAIN = 0.3;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The clean rims. */
    private final GroundRims rims;
    /** The columns found with the number of times each was seen. */
    private final List<GroundColumn> columns = new ArrayList<>();
    /** The index of each column. */
    private final Map<GroundColumn, Integer> indexes = new HashMap<>();
    /** The pairs of columns that follow each other in a map: the left one in the high bits. */
    private final Set<Long> follows = new HashSet<>();
    /** The number of times each column was seen. */
    private final List<Integer> uses = new ArrayList<>();

    /**
     * Create the learner.
     * 
     * @param pairs The pairs seen.
     * @param rims The clean rims.
     */
    GroundLearner(GroundPairs pairs, GroundRims rims)
    {
        super();
        this.pairs = pairs;
        this.rims = rims;
    }

    /**
     * Get the columns found.
     * 
     * @return The columns, each once.
     */
    List<GroundColumn> getColumns()
    {
        return columns;
    }

    /**
     * Get the number of times a column was seen.
     * 
     * @param column The index of the column.
     * @return The number of times.
     */
    int getUses(int column)
    {
        return uses.get(column).intValue();
    }

    /**
     * Tell whether a column was seen on the right of another one.
     * 
     * @param left The index of the left one.
     * @param right The index of the right one.
     * @return {@code true} if it was.
     */
    boolean isFollowing(int left, int right)
    {
        return follows.contains(Long.valueOf(join(left, right)));
    }

    /**
     * Get the pairs of columns that follow each other.
     * 
     * @return The pairs, the left one in the high bits.
     */
    Set<Long> getFollows()
    {
        return follows;
    }

    /**
     * Join two indexes.
     * 
     * @param left The left one.
     * @param right The right one.
     * @return Both.
     */
    private static long join(int left, int right)
    {
        return (long) left << Integer.SIZE | right;
    }

    /**
     * Learn the columns of a map.
     * 
     * @param scan What the map holds.
     */
    void learn(GroundScan scan)
    {
        Map<Integer, List<Integer>> before = Map.of();
        Map<Integer, List<Integer>> here = new HashMap<>();
        int x = 0;
        for (final GroundScan.Found one : scan.getFound())
        {
            if (one.x() != x)
            {
                before = one.x() == x + 1 ? here : Map.of();
                here = new HashMap<>();
                x = one.x();
            }
            final int index = add(cut(scan.getMap(), one));
            before.getOrDefault(Integer.valueOf(one.left()), List.of())
                  .forEach(left -> follows.add(Long.valueOf(join(left.intValue(), index))));
            here.computeIfAbsent(Integer.valueOf(one.right()), key -> new ArrayList<>()).add(Integer.valueOf(index));
        }
    }

    /**
     * Add a column.
     * 
     * @param column The column.
     * @return Its index.
     */
    private int add(GroundColumn column)
    {
        final Integer known = indexes.putIfAbsent(column, Integer.valueOf(columns.size()));
        final int index = known == null ? columns.size() : known.intValue();
        if (known == null)
        {
            columns.add(column);
            uses.add(Integer.valueOf(1));
        }
        else
        {
            uses.set(index, Integer.valueOf(uses.get(index).intValue() + 1));
        }
        return index;
    }

    /**
     * Cut the column of a surface, without what stands on its rim.
     * 
     * @param map The map.
     * @param found The surface.
     * @return The column.
     */
    private GroundColumn cut(GroundMap map, GroundScan.Found found)
    {
        final int[] cells = pairs.createColumn();
        final int[] marks = new int[GroundColumn.ROWS];
        final int base = getBase(found);
        final int row = base + GroundColumn.DOWN;
        final Bottom bottom = getBottom(map, found);
        cutBody(map, found, bottom, cells, marks);
        final int over = found.y() + 1;
        double cut = bottom == Bottom.DEEP ? CUT : PLAIN * countPlain(map, found);
        if (bottom == Bottom.FILLED)
        {
            cut += HOLE * (countOpen(map, found) + (findHole(map, found) < 0 ? 0 : 2));
        }
        final boolean covered = map.isIn(found.x(), over) && pairs.isBody(map.get(found.x(), over));
        if (covered)
        {
            copy(map, found.x(), over, base, cells, marks);
            cut += pairs.getOver(map.get(found.x(), over), pairs.getOutside());
        }
        return new GroundColumn(cells,
                                marks,
                                found.left() - 2 * row,
                                found.right() - 2 * row,
                                bottom,
                                !rims.isClean(map, found),
                                map.get(found.x(), found.y()),
                                covered ? map.get(found.x(), over) : pairs.getOutside(),
                                cut);
    }

    /**
     * Find where to close a ground that has a small hole deep under its surface, a cell that shows the outside with
     * ground at both sides: the first row over it that the plain inside continues.
     * 
     * @param map The map.
     * @param found The surface.
     * @return The row from which all is plain, -1 for a ground without a hole, or that cannot be closed.
     */
    private int findHole(GroundMap map, GroundScan.Found found)
    {
        int y = found.y() - 2;
        while (y > found.end() && !(pairs.isOpen(map.get(found.x(), y))
                                    && map.get(found.x() - 1, y) != pairs.getOutside()
                                    && map.get(found.x() + 1, y) != pairs.getOutside()))
        {
            y--;
        }
        int closed = -1;
        for (int row = found.y() - 1; y > found.end() && closed < 0 && row > y; row--)
        {
            closed = pairs.getOver(pairs.getInside(), map.get(found.x(), row)) > 0.0 ? -1 : row - 1;
        }
        return closed;
    }

    /**
     * Count the cells under a surface that show the outside: a cave or a side.
     * 
     * @param map The map.
     * @param found The surface.
     * @return The cells.
     */
    private int countOpen(GroundMap map, GroundScan.Found found)
    {
        int count = 0;
        for (int y = Math.max(findHole(map, found), found.end()) + 1; y < found.y() - 1; y++)
        {
            count += pairs.isOpen(map.get(found.x(), y)) ? 1 : 0;
        }
        return count;
    }

    /**
     * Count the plain cells of the inside of a ground that hangs.
     * 
     * @param map The map.
     * @param found The surface.
     * @return The cells, 0 for a ground that does not hang.
     */
    private int countPlain(GroundMap map, GroundScan.Found found)
    {
        int count = 0;
        for (int y = found.end() + 1; y <= found.y(); y++)
        {
            count += pairs.isInside(map.get(found.x(), y)) ? 1 : 0;
        }
        return count;
    }

    /**
     * Cut the ground under a surface.
     * 
     * @param map The map.
     * @param found The surface.
     * @param bottom How the ground ends.
     * @param cells The cells of the column.
     * @param marks The marks of the column.
     */
    private void cutBody(GroundMap map, GroundScan.Found found, Bottom bottom, int[] cells, int[] marks)
    {
        final int base = getBase(found);
        for (int y = Math.max(base, found.end() + 1); y <= found.y(); y++)
        {
            copy(map, found.x(), y, base, cells, marks);
        }
        if (bottom == Bottom.FILLED && pairs.getInside() >= 0)
        {
            final int closed = findHole(map, found);
            for (int y = base; y <= Math.max(closed, found.end()); y++)
            {
                cells[y - base] = y == found.end() && y > closed ? map.get(found.x(), y) : pairs.getInside();
                marks[y - base] = 0;
            }
        }
    }

    /**
     * Get the row of the first cell of the column of a surface.
     * 
     * @param found The surface.
     * @return The row.
     */
    private static int getBase(GroundScan.Found found)
    {
        return Math.floorDiv(Math.min(found.left(), found.right()), 2) - 1 - GroundColumn.DOWN;
    }

    /**
     * Copy a cell of a map to a column.
     * 
     * @param map The map.
     * @param x The column of the map.
     * @param y The row of the map.
     * @param base The row of the first cell of the column.
     * @param cells The cells of the column.
     * @param marks The marks of the column.
     */
    private static void copy(GroundMap map, int x, int y, int base, int[] cells, int[] marks)
    {
        if (y - base >= 0 && y - base < cells.length)
        {
            cells[y - base] = map.get(x, y);
            marks[y - base] = map.getMarks(x, y);
        }
    }

    /**
     * Tell whether a column that goes down to the bottom of the map is the side of a filled ground.
     * 
     * @param map The map.
     * @param x The column.
     * @param way The way to the inside of the ground.
     * @return {@code true} if it is between the outside and the plain inside.
     */
    private boolean isSide(GroundMap map, int x, int way)
    {
        return map.isIn(x - way, 0)
               && map.isIn(x + way, 0)
               && map.get(x - way, 0) == pairs.getOutside()
               && pairs.isInside(map.get(x + way, 0));
    }

    /**
     * Get how the ground under a surface ends.
     * 
     * @param map The map.
     * @param found The surface.
     * @return How it ends.
     */
    private Bottom getBottom(GroundMap map, GroundScan.Found found)
    {
        final Bottom bottom;
        if (found.y() - found.end() > BODY)
        {
            bottom = Bottom.DEEP;
        }
        else if (found.end() < 0)
        {
            bottom = isSide(map, found.x(), 1) || isSide(map, found.x(), -1) ? Bottom.FILLED : Bottom.OPEN;
        }
        else if (map.get(found.x(), found.end()) == pairs.getOutside())
        {
            bottom = Bottom.HANGING;
        }
        else
        {
            bottom = Bottom.FILLED;
        }
        return bottom;
    }
}
