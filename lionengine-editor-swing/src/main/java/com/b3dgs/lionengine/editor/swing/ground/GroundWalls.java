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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The sides of the filled grounds: the rows of cells seen in the maps between the outside and the plain inside of a
 * ground, chosen one under the other as the columns of a line are.
 */
final class GroundWalls
{
    /** The cells of a side at most. */
    private static final int WIDTH = 4;
    /** What two rows that do not follow each other in a map cost. */
    private static final double JUMP = 0.3;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The rows of the sides at the left of a ground, then of those at its right. */
    private final List<List<Row>> sides = List.of(new ArrayList<>(), new ArrayList<>());

    /**
     * Learn the sides.
     * 
     * @param pairs The pairs seen.
     * @param maps The maps.
     */
    GroundWalls(GroundPairs pairs, List<GroundMap> maps)
    {
        super();
        this.pairs = pairs;
        for (final GroundMap map : maps)
        {
            learn(map, 1);
            learn(map, -1);
        }
    }

    /**
     * Get the rows of a side.
     * 
     * @param way 1 for the left side of a ground, -1 for its right one.
     * @return The rows.
     */
    private List<Row> getSide(int way)
    {
        return sides.get(way > 0 ? 0 : 1);
    }

    /**
     * Learn the sides of a map.
     * 
     * @param map The map.
     * @param way The way to the inside of the ground.
     */
    private void learn(GroundMap map, int way)
    {
        for (int x = 0; x < map.getWidth(); x++)
        {
            Row before = null;
            for (int y = map.getHeight() - 1; y >= 0; y--)
            {
                final int[] cells = read(map, x, y, way);
                Row row = null;
                if (cells != null)
                {
                    final int from = x;
                    final int line = y;
                    row = new Row(cells,
                                  IntStream.range(0, WIDTH).map(i -> map.getMarks(from + i * way, line)).toArray(),
                                  before != null);
                    getSide(way).add(row);
                }
                before = row;
            }
        }
    }

    /**
     * Read the side of a ground.
     * 
     * @param map The map.
     * @param x The first column of the ground.
     * @param y The row.
     * @param way The way to the inside of the ground.
     * @return The cells from the outside, all plain after the side, {@code null} if there is no side here.
     */
    private int[] read(GroundMap map, int x, int y, int way)
    {
        int[] cells = null;
        if (map.isIn(x - way, y) && map.get(x - way, y) == pairs.getOutside())
        {
            int width = 0;
            while (width < WIDTH && map.isIn(x + width * way, y) && pairs.isBody(map.get(x + width * way, y)))
            {
                width++;
            }
            if (width > 0 && map.isIn(x + width * way, y) && pairs.isInside(map.get(x + width * way, y)))
            {
                cells = new int[WIDTH];
                Arrays.fill(cells, map.get(x + width * way, y));
                for (int i = 0; i < width; i++)
                {
                    cells[i] = map.get(x + i * way, y);
                }
            }
        }
        return cells;
    }

    /**
     * Put sides where the plain inside of a ground touches the outside.
     * 
     * @param map The map changed.
     * @param from The first column.
     * @param to The column after the last one.
     */
    void close(GroundMap map, int from, int to)
    {
        for (int x = from; x < to; x++)
        {
            for (int way = 1; way >= -1 && !getSide(way).isEmpty(); way -= 2)
            {
                closeColumn(map, x, way);
            }
        }
    }

    /**
     * Put the sides of a column.
     * 
     * @param map The map changed.
     * @param x The column.
     * @param way The way to the inside of the ground.
     */
    private void closeColumn(GroundMap map, int x, int way)
    {
        int top = map.getHeight() - 1;
        while (top >= 0)
        {
            int low = top;
            while (low >= 0 && isOpen(map, x, low, way))
            {
                low--;
            }
            if (low < top)
            {
                write(map, new Run(x, top, low + 1, way));
            }
            top = Math.min(low, top - 1);
        }
    }

    /**
     * Tell whether a cell is the plain inside of a ground beside the outside.
     * 
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @param way The way to the inside of the ground.
     * @return {@code true} if it is, with room for a side.
     */
    private boolean isOpen(GroundMap map, int x, int y, int way)
    {
        boolean open = map.isIn(x - way, y) && map.get(x - way, y) == pairs.getOutside();
        for (int i = 0; i < WIDTH && open; i++)
        {
            open = map.isIn(x + i * way, y) && pairs.isInside(map.get(x + i * way, y));
        }
        return open;
    }

    /**
     * Write the best side of some rows.
     * 
     * @param map The map changed.
     * @param run The rows.
     */
    private void write(GroundMap map, Run run)
    {
        final List<Row> rows = getSide(run.way);
        final int height = run.top - run.low + 1;
        final int[][] from = new int[height][rows.size()];
        double[] costs = new double[rows.size()];
        for (int i = 0; i < costs.length; i++)
        {
            costs[i] = touch(map, run, run.top + 1, rows.get(i));
        }
        for (int step = 1; step < height; step++)
        {
            costs = advance(rows, costs, from[step]);
        }
        int best = 0;
        for (int i = 0; i < costs.length; i++)
        {
            costs[i] += run.low > 0 ? touch(map, run, run.low - 1, rows.get(i)) : 0.0;
            best = costs[i] < costs[best] ? i : best;
        }
        for (int step = height - 1; step >= 0; step--)
        {
            for (int i = 0; i < WIDTH; i++)
            {
                map.set(run.x + i * run.way, run.top - step, rows.get(best).cells[i], rows.get(best).marks[i]);
            }
            best = from[step][best];
        }
    }

    /**
     * Add a row under each chain.
     * 
     * @param rows The rows.
     * @param costs The cost of the best chain that ends by each row.
     * @param from The row before each one in its best chain, filled.
     * @return The costs with one more row.
     */
    private double[] advance(List<Row> rows, double[] costs, int[] from)
    {
        final Map<Row, Integer> firsts = new HashMap<>();
        for (int i = 0; i < costs.length; i++)
        {
            final Integer known = firsts.get(rows.get(i));
            if (known == null || costs[i] < costs[known.intValue()])
            {
                firsts.put(rows.get(i), Integer.valueOf(i));
            }
        }
        final double[] next = new double[costs.length];
        for (int i = 0; i < next.length; i++)
        {
            next[i] = Double.POSITIVE_INFINITY;
            for (final Integer first : firsts.values())
            {
                final double cost = costs[first.intValue()] + JUMP + join(rows.get(i), rows.get(first.intValue()));
                if (cost < next[i])
                {
                    next[i] = cost;
                    from[i] = first.intValue();
                }
            }
            if (i > 0 && rows.get(i).following && costs[i - 1] < next[i])
            {
                next[i] = costs[i - 1];
                from[i] = i - 1;
            }
        }
        return next;
    }

    /**
     * Get the cost of two rows one over the other.
     * 
     * @param low The lower one.
     * @param high The upper one.
     * @return The cost.
     */
    private double join(Row low, Row high)
    {
        double cost = 0.0;
        for (int i = 0; i < WIDTH; i++)
        {
            cost += pairs.getOver(low.cells[i], high.cells[i]);
        }
        return cost;
    }

    /**
     * Get the cost of a row beside a row of the map.
     * 
     * @param map The map.
     * @param run The rows written.
     * @param y The row of the map, over or under them.
     * @param row The row.
     * @return The cost.
     */
    private double touch(GroundMap map, Run run, int y, Row row)
    {
        double cost = 0.0;
        for (int i = 0; i < WIDTH && y < map.getHeight(); i++)
        {
            final int value = map.get(run.x + i * run.way, y);
            cost += y > run.top ? pairs.getOver(row.cells[i], value) : pairs.getOver(value, row.cells[i]);
        }
        return cost;
    }

    /**
     * A row of a side.
     * 
     * @param cells The cells, from the outside.
     * @param marks Their marks.
     * @param following {@code true} if it is under the row before it in its map.
     */
    private record Row(int[] cells, int[] marks, boolean following)
    {
        @Override
        public boolean equals(Object object)
        {
            return object instanceof final Row other && Arrays.equals(cells, other.cells);
        }

        @Override
        public int hashCode()
        {
            return Arrays.hashCode(cells);
        }

        @Override
        public String toString()
        {
            return Arrays.toString(cells);
        }
    }

    /**
     * Rows of the map where a side is missing.
     * 
     * @param x The first column of the ground.
     * @param top The highest row.
     * @param low The lowest one.
     * @param way The way to the inside of the ground.
     */
    private record Run(int x, int top, int low, int way)
    {
        // Data only.
    }
}
