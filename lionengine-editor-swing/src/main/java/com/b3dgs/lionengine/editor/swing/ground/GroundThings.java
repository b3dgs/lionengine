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
import java.util.List;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * What stands on the grounds of a map: the groups of cells that touch each other and belong to no ground.
 */
final class GroundThings
{
    /** The steps to the cells beside one, across. */
    private static final int[] ACROSS =
    {
        1, -1, 0, 0
    };
    /** The same steps, up. */
    private static final int[] UP =
    {
        0, 0, 1, -1
    };

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The map. */
    private final GroundMap map;
    /** The surfaces by column. */
    private final List<List<GroundScan.Found>> surfaces = new ArrayList<>();
    /** The cells of the grounds. */
    private final boolean[] ground;
    /** The things. */
    private final List<Placed> things = new ArrayList<>();

    /**
     * Find the things of a map.
     * 
     * @param pairs The pairs seen.
     * @param rims The clean rims: without one, a ground cannot be told from what stands on it, and nothing is found.
     * @param scan What the map holds.
     */
    GroundThings(GroundPairs pairs, GroundRims rims, GroundScan scan)
    {
        super();
        this.pairs = pairs;
        map = scan.getMap();
        ground = new boolean[map.getWidth() * map.getHeight()];
        for (int x = 0; x < map.getWidth(); x++)
        {
            surfaces.add(new ArrayList<>());
        }
        for (final GroundScan.Found found : scan.getFound())
        {
            surfaces.get(found.x()).add(found);
            final int top = found.y() + (rims.hasRim(found.slope()) && !rims.isClean(map, found) ? 0 : 1);
            for (int y = found.end() + 1; y <= top && y < map.getHeight(); y++)
            {
                ground[y * map.getWidth() + found.x()] = true;
            }
        }
        final boolean[] seen = ground.clone();
        for (int i = 0; i < seen.length; i++)
        {
            if (!seen[i] && pairs.isBody(map.get(i % map.getWidth(), i / map.getWidth())))
            {
                find(seen, i);
            }
        }
    }

    /**
     * Get the things found.
     * 
     * @return The things with their places.
     */
    List<Placed> getThings()
    {
        return things;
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
     * Get the surfaces of a column.
     * 
     * @param x The column.
     * @return Its surfaces, none outside the map.
     */
    List<GroundScan.Found> getSurfaces(int x)
    {
        return x < 0 || x >= surfaces.size() ? List.of() : surfaces.get(x);
    }

    /**
     * Find the thing of a cell.
     * 
     * @param seen The cells already taken, updated.
     * @param start The index of the cell.
     */
    private void find(boolean[] seen, int start)
    {
        final int width = map.getWidth();
        final List<int[]> cells = new ArrayList<>();
        final Deque<int[]> left = new ArrayDeque<>();
        seen[start] = true;
        left.add(new int[]
        {
            start % width, start / width
        });
        while (!left.isEmpty())
        {
            final int[] cell = left.pop();
            cells.add(cell);
            for (int i = 0; i < ACROSS.length; i++)
            {
                final int x = cell[0] + ACROSS[i];
                final int y = cell[1] + UP[i];
                if (map.isIn(x, y) && !seen[y * width + x] && pairs.isBody(map.get(x, y)))
                {
                    seen[y * width + x] = true;
                    left.push(new int[]
                    {
                        x, y
                    });
                }
            }
        }
        things.add(place(cells));
    }

    /**
     * Get the thing made of cells.
     * 
     * @param cells The cells in the map.
     * @return The thing and its place.
     */
    private Placed place(List<int[]> cells)
    {
        final int x = cells.stream().mapToInt(cell -> cell[0]).min().orElse(0);
        final List<GroundScan.Found> under = new ArrayList<>();
        final List<int[]> touching = new ArrayList<>();
        for (final int[] cell : cells)
        {
            under.addAll(surfaces.get(cell[0]).stream().filter(found -> found.y() == cell[1] - 1).toList());
            if (!isFree(cell[0], cell[1]))
            {
                touching.add(cell);
            }
        }
        final int y = under.stream()
                           .mapToInt(GroundScan.Found::y)
                           .min()
                           .orElse(cells.stream().mapToInt(cell -> cell[1]).min().orElse(0));
        final List<Foot> feet = under.stream()
                                     .sorted(Comparator.comparingInt(GroundScan.Found::x))
                                     .map(found -> new Foot(found.x() - x,
                                                            found.y() - y,
                                                            found.left() - 2 * y,
                                                            found.right() - 2 * y))
                                     .toList();
        return new Placed(new GroundThing(getCells(cells, x, y), feet), x, y, getCells(touching, x, y));
    }

    /**
     * Get cells of the map as those of a thing.
     * 
     * @param cells The cells in the map.
     * @param x The leftmost column of the thing.
     * @param y The row of the lowest surface under it.
     * @return The cells, from the lowest row and the left.
     */
    private List<Cell> getCells(List<int[]> cells, int x, int y)
    {
        return cells.stream()
                    .sorted(Comparator.comparingInt((int[] cell) -> cell[1]).thenComparing(cell -> cell[0]))
                    .map(cell -> new Cell(cell[0] - x,
                                          cell[1] - y,
                                          map.get(cell[0], cell[1]),
                                          map.getMarks(cell[0], cell[1])))
                    .toList();
    }

    /**
     * Tell whether a cell of a thing touches no ground but under it, nor the sides of the map.
     * 
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it does not.
     */
    private boolean isFree(int x, int y)
    {
        final int width = map.getWidth();
        boolean free = x > 0 && x < width - 1 && y < map.getHeight() - 1;
        for (int i = 0; i < ACROSS.length && free; i++)
        {
            final int column = x + ACROSS[i];
            final int row = y + UP[i];
            final boolean beside = map.isIn(column, row) && ground[row * width + column]
                                   && map.get(column, row) != pairs.getOutside();
            free = !beside || UP[i] < 0 || UP[i] == 0 && isRim(column, row);
        }
        return free;
    }

    /**
     * Tell whether a cell is directly over a surface.
     * 
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is.
     */
    private boolean isRim(int x, int y)
    {
        return surfaces.get(x).stream().anyMatch(found -> found.y() == y - 1 || found.y() == y && found.slope() != 0);
    }

    /**
     * A thing in a map.
     * 
     * @param thing The thing.
     * @param x Its leftmost column.
     * @param y The row of the lowest surface under it.
     * @param touching Its cells that touch a ground elsewhere than under it, or a side of the map.
     */
    record Placed(GroundThing thing, int x, int y, List<Cell> touching)
    {
        // Data only.
    }
}
