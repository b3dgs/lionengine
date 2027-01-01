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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.editor.swing.GroundSurface;

/**
 * What a map holds: the surfaces where an actor stands, the bodies of ground under them, and the small things, as
 * plants, that stand alone or on a ground.
 */
final class GroundScan
{
    /** The rows a small thing has at most. */
    private static final int SMALL_ROWS = 11;
    /** The columns it has at most. */
    private static final int SMALL_COLUMNS = 18;
    /** The rows of the deepest body followed. */
    private static final int DEEPEST = 40;
    /** The rows from the surface of a ground that hangs to its border, with a plain inside between them. */
    private static final int THICK = 12;
    /** The cells around one, and itself, in a row and in a column. */
    private static final int AROUND = 3;

    /** The half tiles a column of a slide goes up. */
    static final int STEEP = 4;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The map. */
    private final GroundMap map;
    /** The cells of the bodies. */
    private final boolean[] body;
    /** The surfaces. */
    private final List<Found> found = new ArrayList<>();
    /** The small thing of each of its cells. */
    private final Map<Integer, List<Integer>> small = new HashMap<>();

    /**
     * Scan a map.
     * 
     * @param pairs The pairs seen.
     * @param map The map.
     */
    GroundScan(GroundPairs pairs, GroundMap map)
    {
        super();
        this.pairs = pairs;
        this.map = map;
        body = new boolean[map.getWidth() * map.getHeight()];
        for (int x = 0; x < map.getWidth(); x++)
        {
            find(x);
        }
        joinTops();
        findSmall();
    }

    /**
     * Get the map.
     * 
     * @return The map.
     */
    GroundMap getMap()
    {
        return map;
    }

    /**
     * Get the surfaces.
     * 
     * @return The surfaces by column, the highest first.
     */
    List<Found> getFound()
    {
        return found;
    }

    /**
     * Tell whether a cell is part of the body of a ground.
     * 
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is.
     */
    boolean isBody(int x, int y)
    {
        return body[y * map.getWidth() + x];
    }

    /**
     * Tell whether a cell is part of a small thing.
     * 
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is.
     */
    boolean isSmall(int x, int y)
    {
        return small.containsKey(Integer.valueOf(y * map.getWidth() + x));
    }

    /**
     * Take the small thing of a cell away from a map.
     * 
     * @param target The map changed, of the same size.
     * @param x The column.
     * @param y The row.
     */
    void removeSmall(GroundMap target, int x, int y)
    {
        for (final Integer cell : small.getOrDefault(Integer.valueOf(y * map.getWidth() + x), List.of()))
        {
            target.set(cell.intValue() % map.getWidth(), cell.intValue() / map.getWidth(), pairs.getOutside(), 0);
        }
    }

    /**
     * Find the surfaces of a column of a map.
     * 
     * @param x The column.
     */
    private void find(int x)
    {
        int left = Integer.MIN_VALUE;
        int right = Integer.MIN_VALUE;
        for (int y = map.getHeight() - 1; y >= 0; y--)
        {
            final int value = map.get(x, y);
            final GroundSurface surface = pairs.getTiles().getSurface(value, map.getMarks(x, y));
            if (surface != null && !pairs.getTiles().isInside(value, map.get(x, y + 1)))
            {
                final int first = (int) Math.rint(2.0 * (y + surface.left()));
                final int last = (int) Math.rint(2.0 * (y + surface.right()));
                if (first != left || last != right)
                {
                    left = first;
                    right = last;
                    found.add(new Found(x, y, first, last, findEnd(x, y)));
                }
            }
        }
    }

    /**
     * Find where a ground with a plain inside ends, if it hangs: its border under the inside is part of it.
     * 
     * @param x The column.
     * @param top The row of the surface.
     * @param inside The row of the first plain cell under it.
     * @return The first row under the border, the one of the plain cell if the ground goes further down.
     */
    private int findBorder(int x, int top, int inside)
    {
        int y = inside;
        while (y >= 0 && top - y <= THICK && map.get(x, y) != pairs.getOutside())
        {
            y--;
        }
        return y >= 0 && map.get(x, y) == pairs.getOutside() && pairs.isBody(map.get(x, y + 1)) ? y : inside;
    }

    /**
     * Find where the body under a surface ends.
     * 
     * @param x The column.
     * @param top The row of the surface.
     * @return The first row under it, -1 for under the map.
     */
    private int findEnd(int x, int top)
    {
        int y = top;
        while (y >= 0 && top - y <= DEEPEST && pairs.isBody(map.get(x, y)))
        {
            y--;
        }
        if (y >= 0 && pairs.isInside(map.get(x, y)))
        {
            y = findBorder(x, top, y);
        }
        for (int i = y + 1; i <= top; i++)
        {
            body[i * map.getWidth() + x] = true;
        }
        if (top + 1 < map.getHeight() && pairs.isBody(map.get(x, top + 1)))
        {
            body[(top + 1) * map.getWidth() + x] = true;
        }
        return y;
    }

    /**
     * Join each slide to the floor at its top: the tiles hold no collision in the last column, whose floor is as high
     * as the slide would be at its other side. This column is then the last one of the slide.
     */
    private void joinTops()
    {
        for (int i = 0; i < found.size(); i++)
        {
            final Found floor = found.get(i);
            final boolean flat = floor.left == floor.right;
            if (flat && isTop(floor, -1))
            {
                found.set(i, new Found(floor.x, floor.y, floor.left - STEEP, floor.right, floor.end));
            }
            else if (flat && isTop(floor, 1))
            {
                found.set(i, new Found(floor.x, floor.y, floor.left, floor.right - STEEP, floor.end));
            }
        }
    }

    /**
     * Tell whether a slide ends under a floor.
     * 
     * @param floor The floor.
     * @param side -1 for a slide at its left, 1 at its right.
     * @return {@code true} if it does, and if nothing else continues the slide nor the floor there.
     */
    private boolean isTop(Found floor, int side)
    {
        final int top = floor.left - STEEP;
        boolean slide = false;
        boolean continued = false;
        for (final Found one : found)
        {
            final int near = side < 0 ? one.right : one.left;
            if (one.x == floor.x + side)
            {
                slide |= near == top && (one.right - one.left) * -side == STEEP;
                continued |= near == floor.left;
            }
            final int inner = side < 0 ? one.left : one.right;
            continued |= one.x == floor.x && inner == top;
        }
        return slide && !continued;
    }

    /**
     * Find the small things: groups of cells that touch, out of the bodies.
     */
    private void findSmall()
    {
        final boolean[] seen = body.clone();
        for (int i = 0; i < body.length; i++)
        {
            if (!seen[i] && pairs.isBody(map.get(i % map.getWidth(), i / map.getWidth())))
            {
                final List<Integer> group = group(seen, i);
                if (isSmall(group))
                {
                    group.forEach(cell -> small.put(cell, group));
                }
            }
        }
    }

    /**
     * Get the cells that touch a cell.
     * 
     * @param seen The cells already taken, added to.
     * @param start The first cell.
     * @return The cells.
     */
    private List<Integer> group(boolean[] seen, int start)
    {
        final List<Integer> group = new ArrayList<>();
        final Deque<Integer> left = new ArrayDeque<>();
        final int width = map.getWidth();
        left.add(Integer.valueOf(start));
        seen[start] = true;
        while (!left.isEmpty())
        {
            final Integer cell = left.pop();
            group.add(cell);
            for (int i = 0; i < AROUND * AROUND; i++)
            {
                final int x = cell.intValue() % width + i % AROUND - 1;
                final int y = cell.intValue() / width + i / AROUND - 1;
                if (map.isIn(x, y) && !seen[y * width + x] && pairs.isBody(map.get(x, y)))
                {
                    seen[y * width + x] = true;
                    left.push(Integer.valueOf(y * width + x));
                }
            }
        }
        return group;
    }

    /**
     * Tell whether a group of cells is a small thing.
     * 
     * @param group The cells.
     * @return {@code true} if it is, and does not come from the top of the map.
     */
    private boolean isSmall(List<Integer> group)
    {
        final int width = map.getWidth();
        final int low = group.stream().mapToInt(cell -> cell.intValue() / width).min().orElse(0);
        final int high = group.stream().mapToInt(cell -> cell.intValue() / width).max().orElse(0);
        final int left = group.stream().mapToInt(cell -> cell.intValue() % width).min().orElse(0);
        final int right = group.stream().mapToInt(cell -> cell.intValue() % width).max().orElse(0);
        return high - low < SMALL_ROWS && right - left < SMALL_COLUMNS && high < map.getHeight() - 1;
    }

    /**
     * A surface found in a map.
     * 
     * @param x The column.
     * @param y The row of its cell.
     * @param left Its height at the left, half tiles from the bottom of the map.
     * @param right Its height at the right.
     * @param end The first row under its body.
     */
    record Found(int x, int y, int left, int right, int end)
    {
        /**
         * Get how the surface goes.
         * 
         * @return The half tiles it goes up from left to right, below 0 for down.
         */
        int slope()
        {
            return right - left;
        }
    }
}
