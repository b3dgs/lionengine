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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Puts things on the grounds of a map and takes them away: a thing stands on any ground whose surfaces have the shape
 * of those it was seen on, but at its ends, whose borders it would hide, and never on a rope.
 */
final class GroundStand
{
    /** The rows a place may be from the pointer. */
    private static final int NEAR_ROWS = 4;
    /** The columns a place may be from the pointer. */
    private static final int NEAR_COLUMNS = 2;
    /** The places tried to know whether a thing fits somewhere. */
    private static final int TRIES = 12;
    /** One place in this number has to take it. */
    private static final int ENOUGH = 4;
    /** What a rim costs that is not the one its surface mostly has. */
    private static final double UNUSUAL = 1.0;

    /** What the maps of the tileset teach. */
    private final GroundSet set;
    /** The map. */
    private final GroundMap map;
    /** The surfaces of the map by column. */
    private final Map<Integer, List<GroundScan.Found>> surfaces = new HashMap<>();
    /** The things of the map. */
    private final List<GroundThings.Placed> things;

    /**
     * Create the stand.
     * 
     * @param set What the maps of the tileset teach.
     * @param map The map.
     */
    GroundStand(GroundSet set, GroundMap map)
    {
        super();
        this.set = set;
        this.map = map;
        final GroundScan scan = new GroundScan(set.pairs(), map);
        for (final GroundScan.Found found : scan.getFound())
        {
            surfaces.computeIfAbsent(Integer.valueOf(found.x()), key -> new ArrayList<>()).add(found);
        }
        things = new GroundThings(set.pairs(), set.rims(), scan).getThings()
                                                                .stream()
                                                                .map(placed -> set.roots().attach(map, placed))
                                                                .toList();
    }

    /**
     * Get the things of the map.
     * 
     * @return The things.
     */
    List<GroundThings.Placed> getThings()
    {
        return things;
    }

    /**
     * Get the thing at a cell.
     * 
     * @param x The column.
     * @param y The row.
     * @return The thing that stands on a ground there, {@code null} for none.
     */
    GroundThings.Placed find(int x, int y)
    {
        return things.stream()
                     .filter(placed -> !placed.thing().feet().isEmpty())
                     .filter(placed -> placed.thing()
                                             .cells()
                                             .stream()
                                             .anyMatch(cell -> cell.x() == x - placed.x()
                                                               && cell.y() == y - placed.y()))
                     .findFirst()
                     .orElse(null);
    }

    /**
     * Get the surfaces of a column.
     * 
     * @param x The column.
     * @return Its surfaces.
     */
    List<GroundScan.Found> getSurfaces(int x)
    {
        return surfaces.getOrDefault(Integer.valueOf(x), List.of());
    }

    /**
     * Put a thing at the place nearest to another one.
     * 
     * @param thing The thing.
     * @param x The column of its left.
     * @param y The row its rows start from.
     * @return Where it stands, {@code null} if it fits nowhere near.
     */
    Spot put(GroundThing thing, int x, int y)
    {
        return getPlaces(thing).stream()
                               .filter(place -> Math.abs(place.x() - x) <= NEAR_COLUMNS
                                                && Math.abs(place.y() - y) <= NEAR_ROWS)
                               .sorted(Comparator.comparingInt(place -> Math.abs(place.x() - x)
                                                                        + Math.abs(place.y() - y)))
                               .map(place -> new Spot(thing.move(place.x(), place.y()),
                                                      place(thing, place.x(), place.y())))
                               .filter(Spot::isFitting)
                               .findFirst()
                               .orElse(null);
    }

    /**
     * Tell whether a thing finds its place easily: a few of the places of its shape are tried, as the grounds under
     * them look the same.
     * 
     * @param thing The thing.
     * @return {@code true} if it fits at enough of them.
     */
    boolean isPlaceable(GroundThing thing)
    {
        final List<Place> places = getPlaces(thing);
        final int step = Math.ceilDiv(Math.max(1, places.size()), TRIES);
        final long fitting = IntStream.range(0, places.size())
                                      .filter(i -> i % step == 0)
                                      .mapToObj(places::get)
                                      .filter(place -> place(thing, place.x(), place.y()) != null)
                                      .count();
        return fitting > 0 && fitting * step * ENOUGH >= places.size();
    }

    /**
     * Get the places where the first foot of a thing finds its surface.
     * 
     * @param thing The thing.
     * @return The places of its left and of its lowest foot.
     */
    private List<Place> getPlaces(GroundThing thing)
    {
        final Foot foot = thing.feet().getFirst();
        final int low = foot.left() - 2 * foot.y();
        final int high = foot.right() - 2 * foot.y();
        return surfaces.values()
                       .stream()
                       .flatMap(List::stream)
                       .filter(found -> found.left() - 2 * found.y() == low && found.right() - 2 * found.y() == high)
                       .map(found -> new Place(found.x() - foot.x(), found.y() - foot.y()))
                       .toList();
    }

    /**
     * Put a thing at a place. The ground stays as it is: only its clean rim makes room for the cells of the thing.
     * 
     * @param thing The thing.
     * @param x The column of its left side.
     * @param y The row of its lowest surface.
     * @return The map with the thing, {@code null} if it does not stand there.
     */
    GroundMap place(GroundThing thing, int x, int y)
    {
        final List<GroundScan.Found> feet = new ArrayList<>();
        for (final Foot foot : thing.feet())
        {
            final Foot there = foot.move(x, y);
            getSurfaces(there.x()).stream()
                                  .filter(found -> found.y() == there.y()
                                                   && found.left() == there.left()
                                                   && found.right() == there.right())
                                  .findFirst()
                                  .ifPresent(feet::add);
        }
        GroundMap placed = null;
        if (feet.size() == thing.feet().size() && isFree(thing, x, y, feet))
        {
            final List<Cell> cells = thing.move(x, y);
            placed = map.copy();
            for (final Cell cell : cells)
            {
                placed.set(cell.x(), cell.y(), cell.value(), cell.mark());
            }
            final boolean whole = isGoingOn(feet) && feet.stream().noneMatch(this::isRope);
            placed = whole || isSeen(cells, feet, placed) ? placed : null;
        }
        return placed;
    }

    /**
     * Tell whether the ground goes on at both sides of some of its surfaces: its ends have a border of their own.
     * 
     * @param feet The surfaces.
     * @return {@code true} if it does.
     */
    private boolean isGoingOn(List<GroundScan.Found> feet)
    {
        final GroundScan.Found first = Collections.min(feet, Comparator.comparingInt(GroundScan.Found::x));
        final GroundScan.Found last = Collections.max(feet, Comparator.comparingInt(GroundScan.Found::x));
        return getSurfaces(first.x() - 1).stream().anyMatch(found -> found.right() == first.left())
               && getSurfaces(last.x() + 1).stream().anyMatch(found -> found.left() == last.right());
    }

    /**
     * Tell whether a surface is the one of a rope, too thin to carry anything.
     * 
     * @param found The surface.
     * @return {@code true} if it is.
     */
    private boolean isRope(GroundScan.Found found)
    {
        return set.getStyles()
                  .stream()
                  .anyMatch(style -> style.isRope() && style.isOwn(map.get(found.x(), found.y())));
    }

    /**
     * Tell whether the maps show a thing with all that is around it at its place.
     * 
     * @param cells Its cells.
     * @param feet The surfaces under it.
     * @param placed The map with it.
     * @return {@code true} if each of its seams fits.
     */
    private boolean isSeen(List<Cell> cells, List<GroundScan.Found> feet, GroundMap placed)
    {
        return set.pairs().countSeams(cells, placed) == 0
               && feet.stream()
                      .allMatch(foot -> set.pairs()
                                           .isFitting(placed.get(foot.x(), foot.y()),
                                                      placed.get(foot.x(), foot.y() + 1),
                                                      true));
    }

    /**
     * Tell whether a place is free for a thing: its cells are empty, or are the surfaces under it or their clean tops.
     * 
     * @param thing The thing.
     * @param x The column of its left side.
     * @param y The row of its lowest surface.
     * @param feet The surfaces under it.
     * @return {@code true} if it is.
     */
    private boolean isFree(GroundThing thing, int x, int y, List<GroundScan.Found> feet)
    {
        return feet.stream().allMatch(foot -> set.rims().isClean(map, foot))
               && thing.move(x, y)
                       .stream()
                       .allMatch(cell -> map.isIn(cell.x(), cell.y()) && (isEmpty(cell) || isOver(cell, feet)));
    }

    /**
     * Tell whether the map is empty where a cell goes.
     * 
     * @param cell The cell, in the map.
     * @return {@code true} if it is.
     */
    private boolean isEmpty(GroundThing.Cell cell)
    {
        return map.get(cell.x(), cell.y()) == set.pairs().getOutside();
    }

    /**
     * Tell whether a cell is a surface or just over it.
     * 
     * @param cell The cell.
     * @param feet The surfaces.
     * @return {@code true} if it is.
     */
    private static boolean isOver(GroundThing.Cell cell, List<GroundScan.Found> feet)
    {
        return feet.stream()
                   .filter(foot -> foot.x() == cell.x())
                   .anyMatch(foot -> foot.y() == cell.y() || foot.y() == cell.y() - 1);
    }

    /**
     * Take a thing away: the ground under it gets a clean rim again, and a clean tile where it held a part of the
     * thing.
     * 
     * @param placed The thing.
     * @return The map without it.
     */
    GroundMap remove(GroundThings.Placed placed)
    {
        final GroundMap cleared = map.copy();
        final List<Cell> cells = placed.thing().move(placed.x(), placed.y());
        cells.forEach(cell -> cleared.set(cell.x(), cell.y(), set.pairs().getOutside(), 0));
        final List<Foot> feet = new ArrayList<>();
        placed.thing().feet().forEach(foot -> feet.add(foot.move(placed.x(), placed.y())));
        while (!feet.isEmpty())
        {
            clean(cleared, feet.removeFirst(), feet);
        }
        return cleared;
    }

    /**
     * Give a surface its clean rim, or a clean surface where there is none any more.
     * 
     * @param cleared The map, updated.
     * @param foot The surface.
     * @param next The surfaces at its right, cleaned later.
     */
    private void clean(GroundMap cleared, Foot foot, List<Foot> next)
    {
        final int surface = cleared.get(foot.x(), foot.y());
        final boolean last = next.stream().noneMatch(other -> other.x() == foot.x() + 1);
        final List<Clean> all = set.getStyles()
                                   .stream()
                                   .flatMap(style -> style.stream()
                                                          .filter(one -> !one.decorated() && isShaped(one, foot))
                                                          .map(one -> new Clean(one, style.getRim(one.surface()))))
                                   .toList();
        final List<Clean> same = all.stream().filter(one -> one.column.surface() == surface).toList();
        (same.isEmpty() ? all : same).stream()
                                     .min(Comparator.comparingDouble(one -> measure(cleared, foot, one, last)))
                                     .ifPresent(one -> write(cleared, foot, one.column));
    }

    /**
     * Write the rim of a column, and its surface where there is another one.
     * 
     * @param cleared The map, updated.
     * @param foot The place.
     * @param column The column.
     */
    private static void write(GroundMap cleared, Foot foot, GroundColumn column)
    {
        for (int i = cleared.get(foot.x(), foot.y()) == column.surface() ? 1 : 0; i <= 1; i++)
        {
            final int row = getRow(column, foot) + i;
            cleared.set(foot.x(), foot.y() + i, column.cells()[row], column.marks()[row]);
        }
    }

    /**
     * Get the row of a column that goes where a surface is.
     * 
     * @param column The column.
     * @param foot The surface.
     * @return The row, from the lowest of the column.
     */
    private static int getRow(GroundColumn column, Foot foot)
    {
        return GroundColumn.DOWN + foot.y() - Math.floorDiv(foot.left() - column.left(), 2);
    }

    /**
     * Tell whether the surface of a column has the shape of another one.
     * 
     * @param column The column.
     * @param foot The other one.
     * @return {@code true} if it goes up as much and lies as high in its cell.
     */
    private static boolean isShaped(GroundColumn column, Foot foot)
    {
        return column.slope() == foot.right() - foot.left()
               && Math.floorMod(foot.left() - column.left(), 2) == 0
               && column.cells()[getRow(column, foot)] == column.surface();
    }

    /**
     * Measure how badly the surface of a column and its rim fit a place.
     * 
     * @param cleared The map.
     * @param foot The place.
     * @param clean The column.
     * @param last {@code true} if what is at the right of the place stays.
     * @return The cost of its seams, 0 if the maps show them all.
     */
    private double measure(GroundMap cleared, Foot foot, Clean clean, boolean last)
    {
        final GroundPairs pairs = set.pairs();
        final GroundColumn column = clean.column;
        double cost = pairs.getOver(cleared.get(foot.x(), foot.y() - 1), column.surface())
                      + (clean.rim == column.over() ? 0.0 : UNUSUAL);
        for (int i = 0; i <= 1; i++)
        {
            final int value = column.cells()[getRow(column, foot) + i];
            cost += pairs.getBeside(cleared.get(foot.x() - 1, foot.y() + i), value)
                    + (last ? pairs.getBeside(value, cleared.get(foot.x() + 1, foot.y() + i)) : 0.0);
        }
        return cost;
    }

    /**
     * A place of a thing.
     * 
     * @param x The column of its left.
     * @param y The row its rows start from.
     */
    private record Place(int x, int y)
    {
        // Data only.
    }

    /**
     * A column with nothing on it.
     * 
     * @param column The column.
     * @param rim The cell its surface mostly has over it.
     */
    private record Clean(GroundColumn column, int rim)
    {
        // Data only.
    }
}
