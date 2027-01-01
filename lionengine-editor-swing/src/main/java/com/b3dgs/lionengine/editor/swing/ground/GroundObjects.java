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
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Tells the objects that stand on a ground from the low grass between them, which joins them in the maps: a cell of the
 * row over the ground belongs to an object when the object is over it, or when the maps nearly always show it beside
 * such a cell.
 */
final class GroundObjects
{
    /** The part of the places of a cell beside another one, from which it belongs to the same object. */
    private static final double OWN = 0.6;
    /** The steps to the cells beside one, across then up. */
    private static final int[][] BESIDE =
    {
        {
            1, 0
        },
        {
            -1, 0
        },
        {
            0, 1
        },
        {
            0, -1
        }
    };

    /** The things of the maps. */
    private final List<GroundThings.Placed> things = new ArrayList<>();
    /** The number of places of each value in the row over a ground. */
    private final Map<Integer, Integer> uses = new HashMap<>();
    /** The number of places of each pair there, the left value first. */
    private final Map<List<Integer>, Integer> pairs = new HashMap<>();

    /**
     * Create the objects, none.
     */
    GroundObjects()
    {
        super();
    }

    /**
     * Learn the things of a map.
     * 
     * @param placed The things.
     */
    void learn(Collection<GroundThings.Placed> placed)
    {
        things.addAll(placed);
        for (final GroundThings.Placed one : placed)
        {
            final Map<Integer, Cell> low = getLow(one.thing());
            for (final Cell cell : low.values())
            {
                uses.merge(Integer.valueOf(cell.value()), Integer.valueOf(1), Integer::sum);
                final Cell next = low.get(Integer.valueOf(cell.x() + 1));
                if (next != null)
                {
                    pairs.merge(List.of(Integer.valueOf(cell.value()), Integer.valueOf(next.value())),
                                Integer.valueOf(1),
                                Integer::sum);
                }
            }
        }
    }

    /**
     * Get the cells of a thing directly over its ground.
     * 
     * @param thing The thing.
     * @return The cells by column.
     */
    private static Map<Integer, Cell> getLow(GroundThing thing)
    {
        final Map<Integer, Cell> low = new HashMap<>();
        for (final Cell cell : thing.cells())
        {
            if (thing.isLow(cell))
            {
                low.put(Integer.valueOf(cell.x()), cell);
            }
        }
        return low;
    }

    /**
     * Get the objects: the low things as they are, and the higher ones without the grass beside them.
     * 
     * @return Each object of the maps that touches no ground but under it, as many times as it is seen.
     */
    List<GroundThing> getObjects()
    {
        final List<GroundThing> objects = new ArrayList<>();
        for (final GroundThings.Placed placed : things)
        {
            final GroundThing thing = placed.thing();
            final Set<Cell> high = new HashSet<>(thing.cells());
            high.removeIf(thing::isLow);
            if (high.isEmpty() && placed.touching().isEmpty())
            {
                objects.add(thing);
            }
            while (!high.isEmpty())
            {
                final List<Cell> cells = take(high);
                cells.addAll(getBase(thing, cells));
                if (cells.stream().noneMatch(placed.touching()::contains))
                {
                    objects.add(create(thing, cells));
                }
            }
        }
        return objects;
    }

    /**
     * Take the cells that touch each other.
     * 
     * @param left The cells left, updated.
     * @return The cells of a group.
     */
    private static List<Cell> take(Set<Cell> left)
    {
        final Map<List<Integer>, Cell> places = new HashMap<>();
        left.forEach(cell -> places.put(List.of(Integer.valueOf(cell.x()), Integer.valueOf(cell.y())), cell));
        final List<Cell> group = new ArrayList<>();
        final Deque<Cell> next = new ArrayDeque<>();
        next.add(left.iterator().next());
        left.remove(next.peek());
        while (!next.isEmpty())
        {
            final Cell cell = next.pop();
            group.add(cell);
            for (final int[] step : BESIDE)
            {
                final Cell beside = places.get(List.of(Integer.valueOf(cell.x() + step[0]),
                                                       Integer.valueOf(cell.y() + step[1])));
                if (left.remove(beside))
                {
                    next.add(beside);
                }
            }
        }
        return group;
    }

    /**
     * Get the cells over the ground that belong to an object.
     * 
     * @param thing The thing that holds it.
     * @param high Its higher cells.
     * @return The cells under them, and those beside that are seen nowhere else.
     */
    private List<Cell> getBase(GroundThing thing, List<Cell> high)
    {
        final Map<Integer, Cell> low = getLow(thing);
        final Map<Integer, Cell> base = new HashMap<>();
        for (final Cell cell : high)
        {
            final Cell under = low.get(Integer.valueOf(cell.x()));
            if (under != null && under.y() == cell.y() - 1)
            {
                base.put(Integer.valueOf(cell.x()), under);
            }
        }
        for (final Cell under : List.copyOf(base.values()))
        {
            for (final int way : new int[]
            {
                -1, 1
            })
            {
                final Cell beside = low.get(Integer.valueOf(under.x() + way));
                if (beside != null && isOwn(beside, under, way))
                {
                    base.put(Integer.valueOf(beside.x()), beside);
                }
            }
        }
        return List.copyOf(base.values());
    }

    /**
     * Tell whether a cell belongs to the object of the one beside it.
     * 
     * @param cell The cell.
     * @param under The one of the object.
     * @param way 1 if the cell is at its right, -1 at its left.
     * @return {@code true} if it does.
     */
    private boolean isOwn(Cell cell, Cell under, int way)
    {
        final Integer one = Integer.valueOf(cell.value());
        final Integer other = Integer.valueOf(under.value());
        final int beside = pairs.getOrDefault(way > 0 ? List.of(other, one) : List.of(one, other), Integer.valueOf(0))
                                .intValue();
        return beside >= OWN * uses.get(one).intValue();
    }

    /**
     * Create an object.
     * 
     * @param thing The thing that holds it.
     * @param cells Its cells there.
     * @return The object, on its own feet.
     */
    static GroundThing create(GroundThing thing, List<Cell> cells)
    {
        final Set<List<Integer>> places = new HashSet<>();
        cells.forEach(cell -> places.add(List.of(Integer.valueOf(cell.x()), Integer.valueOf(cell.y()))));
        final List<Foot> feet = thing.feet()
                                     .stream()
                                     .filter(foot -> places.contains(List.of(Integer.valueOf(foot.x()),
                                                                             Integer.valueOf(foot.y() + 1))))
                                     .toList();
        final int x = cells.stream().mapToInt(Cell::x).min().orElse(0);
        final int y = feet.stream().mapToInt(Foot::y).min().orElse(0);
        return new GroundThing(thing.cells()
                                    .stream()
                                    .filter(cells::contains)
                                    .map(cell -> new Cell(cell.x() - x, cell.y() - y, cell.value(), cell.mark()))
                                    .toList(),
                               feet.stream()
                                   .map(foot -> new Foot(foot.x() - x,
                                                         foot.y() - y,
                                                         foot.left() - 2 * y,
                                                         foot.right() - 2 * y))
                                   .toList());
    }
}
