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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Finds the tiles of a ground that hold a part of an object, as the low side of a stump on a slope: the maps show them
 * with the object and nowhere else. They belong to it, so it is never drawn without them.
 */
final class GroundRoots
{
    /** The part of the places of a tile of a ground that are beside the object, for it to be a part of it. */
    private static final double ALWAYS = 0.9;
    /** The part of the places of the object that have this tile. */
    private static final double MOSTLY = 0.6;
    /** The times the maps show them together at least. */
    private static final int FEWEST = 4;
    /** The rows around a cell where a ground beside it is looked for. */
    private static final int ROWS = 2;

    /** How many times each surface is seen, in each shape of its ground: a tile may hold an object on two slopes. */
    private final Map<Base, Integer> surfaces = new HashMap<>();
    /** How many times each base is seen. */
    private final Map<Base, Integer> bases = new HashMap<>();
    /** How many times each surface is seen near each base. */
    private final Map<Base, Map<Root, Integer>> near = new HashMap<>();

    /**
     * Create the roots, none.
     */
    GroundRoots()
    {
        super();
    }

    /**
     * Learn a map.
     * 
     * @param things What stands on it.
     */
    void learn(GroundThings things)
    {
        final GroundMap map = things.getMap();
        for (int x = 0; x < map.getWidth(); x++)
        {
            for (final GroundScan.Found found : things.getSurfaces(x))
            {
                surfaces.merge(new Base(map.get(x, found.y()), found.y(), found.left(), found.right()),
                               Integer.valueOf(1),
                               Integer::sum);
            }
        }
        for (final GroundThings.Placed placed : things.getThings())
        {
            for (final Foot foot : placed.thing().feet())
            {
                learn(things,
                      new Base(placed.thing().getSole(foot), foot),
                      placed.x() + foot.x(),
                      placed.y() + foot.y());
            }
        }
    }

    /**
     * Learn a cell that stands on a surface.
     * 
     * @param things What stands on the map.
     * @param base The cell.
     * @param column Its column.
     * @param row The row of its surface.
     */
    private void learn(GroundThings things, Base base, int column, int row)
    {
        bases.merge(base, Integer.valueOf(1), Integer::sum);
        final Map<Root, Integer> roots = near.computeIfAbsent(base, key -> new HashMap<>());
        for (int way = -1; way <= 1; way++)
        {
            for (final GroundScan.Found found : things.getSurfaces(column + way))
            {
                final int up = found.y() - row;
                if (Math.abs(up) < ROWS)
                {
                    roots.merge(new Root(new Cell(way, up, things.getMap().get(column + way, found.y()), 0),
                                         new Foot(way, up, found.left() - 2 * row, found.right() - 2 * row)),
                                Integer.valueOf(1),
                                Integer::sum);
                }
            }
        }
    }

    /**
     * Give an object its roots.
     * 
     * @param thing The object, without them.
     * @return The object with them, on the columns of ground that hold them too.
     */
    GroundThing attach(GroundThing thing)
    {
        return attach(new GroundThings.Placed(thing, 0, 0, List.of()), cell -> true).thing();
    }

    /**
     * Give an object of a map the roots it has there.
     * 
     * @param map The map.
     * @param placed The object, without them.
     * @return The object with them.
     */
    GroundThings.Placed attach(GroundMap map, GroundThings.Placed placed)
    {
        return attach(placed, cell -> map.get(placed.x() + cell.x(), placed.y() + cell.y()) == cell.value());
    }

    /**
     * Give an object its roots.
     * 
     * @param placed The object, without them.
     * @param having Tells whether it has a root.
     * @return The object with them.
     */
    private GroundThings.Placed attach(GroundThings.Placed placed, Predicate<Cell> having)
    {
        final GroundThing thing = placed.thing();
        final List<Cell> cells = new ArrayList<>(thing.cells());
        final List<Foot> feet = new ArrayList<>(thing.feet());
        for (final Foot foot : thing.feet())
        {
            for (final Root root : getRoots(new Base(thing.getSole(foot), foot)))
            {
                final Cell cell = root.cell.move(foot.x(), foot.y());
                if (having.test(cell) && cells.stream().noneMatch(cell::isAt))
                {
                    cells.add(cell);
                    feet.add(root.foot.move(foot.x(), foot.y()));
                }
            }
        }
        return cells.size() == thing.cells().size() ? placed : create(placed, cells, feet.stream().distinct().toList());
    }

    /**
     * Create an object.
     * 
     * @param placed Where it is without its roots.
     * @param cells Its cells with them.
     * @param feet The columns of ground under them.
     * @return The object, its places from its leftmost column and its lowest surface.
     */
    private static GroundThings.Placed create(GroundThings.Placed placed, List<Cell> cells, List<Foot> feet)
    {
        final int x = cells.stream().mapToInt(Cell::x).min().orElse(0);
        final int y = feet.stream().mapToInt(Foot::y).min().orElse(0);
        final GroundThing thing = new GroundThing(cells.stream()
                                                       .map(cell -> cell.move(-x, -y))
                                                       .sorted(Comparator.comparingInt(Cell::y)
                                                                         .thenComparingInt(Cell::x))
                                                       .toList(),
                                                  feet.stream()
                                                      .map(foot -> foot.move(-x, -y))
                                                      .sorted(Comparator.comparingInt(Foot::x))
                                                      .toList());
        return new GroundThings.Placed(thing, placed.x() + x, placed.y() + y, List.of());
    }

    /**
     * Get the roots of a cell.
     * 
     * @param base The cell and its surface.
     * @return Its roots, from the surface under it.
     */
    private List<Root> getRoots(Base base)
    {
        final double uses = bases.getOrDefault(base, Integer.valueOf(0)).doubleValue();
        return near.getOrDefault(base, Map.of())
                   .entrySet()
                   .stream()
                   .filter(entry -> entry.getValue().intValue() >= Math.max(FEWEST, MOSTLY * uses))
                   .filter(entry -> entry.getValue().intValue() >= ALWAYS * countSurfaces(entry.getKey()))
                   .map(Map.Entry::getKey)
                   .toList();
    }

    /**
     * Count the places of the tile of a root, where its ground has the same shape.
     * 
     * @param root The root.
     * @return How many times it is seen.
     */
    private int countSurfaces(Root root)
    {
        return surfaces.get(new Base(root.cell.value(), root.foot)).intValue();
    }

    /**
     * A surface, and the value of its cell or of the one over it.
     * 
     * @param value The value.
     * @param left The height of the surface at the left, half tiles over the row that holds it.
     * @param right The height at the right.
     */
    private record Base(int value, int left, int right)
    {
        /**
         * Create the base.
         * 
         * @param value The value of the cell.
         * @param foot The surface.
         */
        Base(int value, Foot foot)
        {
            this(value, foot.y(), foot.left(), foot.right());
        }

        /**
         * Create the base.
         * 
         * @param value The value of the cell.
         * @param row The row of the surface.
         * @param left The height of the surface at the left, half tiles.
         * @param right The height at the right.
         */
        Base(int value, int row, int left, int right)
        {
            this(value, left - 2 * row, right - 2 * row);
        }
    }

    /**
     * A tile of a ground that holds a part of an object.
     * 
     * @param cell The tile, from the surface under the base.
     * @param foot Its surface.
     */
    private record Root(Cell cell, Foot foot)
    {
        // Data only.
    }
}
