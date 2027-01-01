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
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;

/**
 * Finds the whole grounds of a map, each from one end to the other.
 */
final class GroundParts
{
    /** The cells beside one. */
    private static final int AROUND = 4;

    /** What the maps of the tileset teach. */
    private final GroundSet set;
    /** The map. */
    private final GroundMap map;
    /** What stands on the map. */
    private final GroundStand stand;

    /**
     * Create the parts.
     * 
     * @param set What the maps of the tileset teach.
     * @param map The map.
     * @param stand What stands on it.
     */
    GroundParts(GroundSet set, GroundMap map, GroundStand stand)
    {
        super();
        this.set = set;
        this.map = map;
        this.stand = stand;
    }

    /**
     * Get the whole ground at a cell, with what stands on it and what hangs from it.
     * 
     * @param x The column.
     * @param y The row.
     * @return The ground, {@code null} for none.
     */
    GroundPart get(int x, int y)
    {
        final GroundScan.Found start = stand.getSurfaces(x).stream()
                                               .filter(found -> y <= found.y() + 1 && isUnder(found, y))
                                               .min(Comparator.comparingInt(GroundScan.Found::y))
                                               .orElse(null);
        GroundPart part = null;
        if (start != null)
        {
            final List<GroundScan.Found> chain = getWhole(start);
            final Map<List<Integer>, Cell> cells = new HashMap<>();
            chain.forEach(found -> addColumn(cells, found));
            addThings(cells, chain);
            addInside(cells);
            part = new GroundPart(set.pairs(), map, List.copyOf(cells.values()));
        }
        return part;
    }

    /**
     * Tell whether a row is in the ground under a surface.
     * 
     * @param found The surface.
     * @param row The row, not over the surface.
     * @return {@code true} if it is.
     */
    private boolean isUnder(GroundScan.Found found, int row)
    {
        return row > getBottom(found);
    }

    /**
     * Get the row under the ground of a surface: under its plain inside too, when it has one.
     * 
     * @param found The surface.
     * @return The row, -1 for the bottom of the map.
     */
    private int getBottom(GroundScan.Found found)
    {
        int y = found.end();
        while (y >= 0 && set.pairs().isInside(map.get(found.x(), y)))
        {
            y--;
        }
        return y;
    }

    /**
     * Get all the surfaces that continue one, on both sides.
     * 
     * @param start The surface.
     * @return The surfaces.
     */
    private List<GroundScan.Found> getWhole(GroundScan.Found start)
    {
        final List<GroundScan.Found> chain = new ArrayList<>();
        chain.add(start);
        for (int i = 0; i < chain.size(); i++)
        {
            final GroundScan.Found one = chain.get(i);
            chain.addAll(stand.getSurfaces(one.x() + 1)
                              .stream()
                              .filter(found -> found.left() == one.right() && !chain.contains(found))
                              .toList());
            chain.addAll(stand.getSurfaces(one.x() - 1)
                              .stream()
                              .filter(found -> found.right() == one.left() && !chain.contains(found))
                              .toList());
        }
        return chain;
    }

    /**
     * Add the cells of the ground under a surface.
     * 
     * @param cells The cells, added to.
     * @param found The surface.
     */
    private void addColumn(Map<List<Integer>, Cell> cells, GroundScan.Found found)
    {
        for (int y = getBottom(found) + 1; y <= found.y() + 1; y++)
        {
            add(cells, found.x(), y);
        }
    }

    /**
     * Add a cell of the map, unless it is empty.
     * 
     * @param cells The cells, added to.
     * @param x The column.
     * @param y The row.
     */
    private void add(Map<List<Integer>, Cell> cells, int x, int y)
    {
        if (map.isIn(x, y) && map.get(x, y) != set.pairs().getOutside())
        {
            cells.put(List.of(Integer.valueOf(x), Integer.valueOf(y)),
                      new Cell(x, y, map.get(x, y), map.getMarks(x, y)));
        }
    }

    /**
     * Add what stands on a ground, and what only touches it.
     * 
     * @param cells The cells of the ground, added to.
     * @param chain Its surfaces.
     */
    private void addThings(Map<List<Integer>, Cell> cells, List<GroundScan.Found> chain)
    {
        for (final GroundThings.Placed placed : stand.getThings())
        {
            final List<Cell> own = placed.thing().move(placed.x(), placed.y());
            final boolean touching;
            if (placed.thing().feet().isEmpty())
            {
                touching = own.stream().anyMatch(cell -> isBeside(cells, cell));
            }
            else
            {
                touching = placed.thing()
                                 .feet()
                                 .stream()
                                 .anyMatch(foot -> chain.stream()
                                                        .anyMatch(found -> found.x() == placed.x() + foot.x()
                                                                           && found.y() == placed.y() + foot.y()));
            }
            if (touching)
            {
                own.forEach(cell -> add(cells, cell.x(), cell.y()));
            }
        }
    }

    /**
     * Add the plain inside that a ground closes.
     * 
     * @param cells The cells of the ground, added to.
     */
    private void addInside(Map<List<Integer>, Cell> cells)
    {
        final Deque<Cell> left = new ArrayDeque<>(cells.values());
        while (!left.isEmpty())
        {
            final Cell cell = left.pop();
            for (int i = 0; i < AROUND; i++)
            {
                final int x = cell.x() + (i % 2 == 0 ? i - 1 : 0);
                final int y = cell.y() + (i % 2 == 0 ? 0 : i - 2);
                final List<Integer> place = List.of(Integer.valueOf(x), Integer.valueOf(y));
                if (map.isIn(x, y) && set.pairs().isInside(map.get(x, y)) && !cells.containsKey(place))
                {
                    add(cells, x, y);
                    left.push(cells.get(place));
                }
            }
        }
    }

    /**
     * Tell whether a cell touches others.
     * 
     * @param cells The others.
     * @param cell The cell.
     * @return {@code true} if it does.
     */
    private static boolean isBeside(Map<List<Integer>, Cell> cells, Cell cell)
    {
        final Integer x = Integer.valueOf(cell.x());
        final Integer y = Integer.valueOf(cell.y());
        return cells.containsKey(List.of(Integer.valueOf(cell.x() - 1), y))
               || cells.containsKey(List.of(Integer.valueOf(cell.x() + 1), y))
               || cells.containsKey(List.of(x, Integer.valueOf(cell.y() - 1)))
               || cells.containsKey(List.of(x, Integer.valueOf(cell.y() + 1)));
    }
}
