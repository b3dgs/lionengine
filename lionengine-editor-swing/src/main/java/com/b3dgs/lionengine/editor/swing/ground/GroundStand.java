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
import java.util.Set;
import java.util.stream.IntStream;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Puts things on the grounds of a map and takes them away: a thing stands only on surfaces of the shape of those it was
 * seen on, and only where everything around it fits it.
 */
final class GroundStand
{
    /** The columns of ground beside a thing that may change to fit it. */
    private static final int BESIDE = 3;
    /** The rows a place may be from the pointer. */
    private static final int NEAR_ROWS = 4;
    /** The columns a place may be from the pointer. */
    private static final int NEAR_COLUMNS = 2;
    /** The places tried to know whether a thing fits somewhere. */
    private static final int TRIES = 12;
    /** One place in this number has to take it. */
    private static final int ENOUGH = 4;

    /** What the maps of the tileset teach. */
    private final GroundSet set;
    /** The map. */
    private final GroundMap map;
    /** The surfaces of the map by column. */
    private final Map<Integer, List<GroundScan.Found>> surfaces = new HashMap<>();
    /** The things of the map. */
    private final GroundThings things;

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
        things = new GroundThings(set.pairs(), set.rims(), scan);
    }

    /**
     * Get the things of the map.
     * 
     * @return The things.
     */
    List<GroundThings.Placed> getThings()
    {
        return things.getThings();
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
        return things.getThings()
                     .stream()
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
     * Put a thing at a place.
     * 
     * @param thing The thing.
     * @param x The column of its left side.
     * @param y The row of its lowest surface.
     * @return The map with the thing, {@code null} if it does not stand there.
     */
    GroundMap place(GroundThing thing, int x, int y)
    {
        final Map<GroundScan.Found, Integer> feet = new HashMap<>();
        for (final Foot foot : thing.feet())
        {
            final int left = 2 * y + foot.left();
            final int right = 2 * y + foot.right();
            getSurfaces(x + foot.x()).stream()
                    .filter(found -> found.y() == y + foot.y() && found.left() == left && found.right() == right)
                    .findFirst()
                    .ifPresent(found -> feet.put(found, Integer.valueOf(thing.getSole(foot))));
        }
        GroundMap best = null;
        if (feet.size() == thing.feet().size() && isFree(thing, x, y, feet.keySet()))
        {
            final List<Cell> cells = thing.move(x, y);
            best = map.copy();
            int fewest = put(cells, best) + countUnder(cells, feet.keySet());
            for (final GroundMap dressed : fewest == 0 ? List.<GroundMap>of() : dress(map, feet))
            {
                final int bad = put(cells, dressed);
                best = bad < fewest ? dressed : best;
                fewest = Math.min(fewest, bad);
            }
            best = fewest > 0 ? null : best;
        }
        return best;
    }

    /**
     * Put the cells of a thing in a map.
     * 
     * @param cells The cells.
     * @param to The map, updated.
     * @return The seams around the thing that do not fit, 0 if it is right.
     */
    private int put(List<Cell> cells, GroundMap to)
    {
        cells.forEach(cell -> to.set(cell.x(), cell.y(), cell.value(), cell.mark()));
        return set.pairs().countSeams(cells, to);
    }

    /**
     * Count the cells of a thing that do not fit the surfaces under them, as they are.
     * 
     * @param cells The cells.
     * @param feet The surfaces.
     * @return The cells that do not fit.
     */
    private int countUnder(List<Cell> cells, Set<GroundScan.Found> feet)
    {
        int bad = 0;
        for (final GroundScan.Found foot : feet)
        {
            for (final Cell cell : cells)
            {
                final boolean sole = cell.x() == foot.x() && cell.y() == foot.y() + 1;
                bad += sole && !set.pairs().isFitting(map.get(foot.x(), foot.y()), cell.value(), true) ? 1 : 0;
            }
        }
        return bad;
    }

    /**
     * Draw the grounds of surfaces again with other tops, in every style that has them.
     * 
     * @param from The map.
     * @param feet The surfaces, each with the value wanted over it.
     * @return The maps, empty if the surfaces are not those of one ground.
     */
    private List<GroundMap> dress(GroundMap from, Map<GroundScan.Found, Integer> feet)
    {
        final List<GroundMap> maps = new ArrayList<>();
        final List<GroundScan.Found> chain = getChain(feet.keySet());
        if (!chain.isEmpty())
        {
            final int[] heights = new int[chain.size() + 1];
            final int[] tops = new int[chain.size()];
            heights[0] = chain.getFirst().left();
            for (int i = 0; i < tops.length; i++)
            {
                final GroundScan.Found one = chain.get(i);
                final Integer wanted = feet.get(one);
                heights[i + 1] = one.right();
                tops[i] = wanted == null ? getTop(one) : wanted.intValue();
            }
            final GroundBrush brush = new GroundBrush(set.pairs(), set.walls(), set.rims(), from);
            for (final GroundStyle style : set.getStyles())
            {
                final boolean own = chain.stream().anyMatch(one -> style.isOwn(map.get(one.x(), one.y())));
                final GroundMap dressed = own ? brush.dress(style, heights, chain.getFirst().x(), tops)
                                              : null;
                if (dressed != null)
                {
                    maps.add(dressed);
                }
            }
        }
        return maps;
    }

    /**
     * Get the top to keep over a surface.
     * 
     * @param one The surface.
     * @return Its top, {@link GroundTarget#CLEAN} if nothing stands on it.
     */
    private int getTop(GroundScan.Found one)
    {
        return set.rims().isClean(map, one) ? GroundTarget.CLEAN : map.get(one.x(), one.y() + 1);
    }

    /**
     * Get the surfaces that continue each other around some of them.
     * 
     * @param feet The surfaces.
     * @return The surfaces from a few columns before the first one to a few after the last one, empty if they do not
     *         continue each other.
     */
    private List<GroundScan.Found> getChain(Set<GroundScan.Found> feet)
    {
        final List<GroundScan.Found> sorted = new ArrayList<>(feet);
        sorted.sort(Comparator.comparingInt(GroundScan.Found::x));
        final List<GroundScan.Found> chain = new ArrayList<>();
        chain.add(sorted.getFirst());
        follow(chain, feet, sorted.getLast().x() + BESIDE, 1);
        final boolean whole = chain.containsAll(feet);
        Collections.reverse(chain);
        follow(chain, feet, sorted.getFirst().x() - BESIDE, -1);
        Collections.reverse(chain);
        return whole ? chain : List.of();
    }

    /**
     * Follow a ground.
     * 
     * @param chain The surfaces, added to.
     * @param feet The surfaces to go through, when there is a choice.
     * @param end The last column.
     * @param way 1 to the right, -1 to the left.
     */
    private void follow(List<GroundScan.Found> chain, Set<GroundScan.Found> feet, int end, int way)
    {
        GroundScan.Found last = chain.getLast();
        while (last != null && last.x() != end)
        {
            final int height = way > 0 ? last.right() : last.left();
            last = getSurfaces(last.x() + way).stream()
                           .filter(found -> (way > 0 ? found.left() : found.right()) == height)
                           .max(Comparator.comparing(feet::contains))
                           .orElse(null);
            if (last != null)
            {
                chain.add(last);
            }
        }
    }

    /**
     * Tell whether a place is free for a thing: its cells are empty, or are the clean tops of the surfaces under it.
     * 
     * @param thing The thing.
     * @param x The column of its left side.
     * @param y The row of its lowest surface.
     * @param feet The surfaces under it.
     * @return {@code true} if it is.
     */
    private boolean isFree(GroundThing thing, int x, int y, Set<GroundScan.Found> feet)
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
     * Tell whether a cell is just over a surface.
     * 
     * @param cell The cell.
     * @param feet The surfaces.
     * @return {@code true} if it is.
     */
    private static boolean isOver(GroundThing.Cell cell, Set<GroundScan.Found> feet)
    {
        return feet.stream().anyMatch(foot -> foot.x() == cell.x() && foot.y() == cell.y() - 1);
    }

    /**
     * Take a thing away: the grounds under it get clean tops again.
     * 
     * @param placed The thing.
     * @return The map without it.
     */
    GroundMap remove(GroundThings.Placed placed)
    {
        final GroundMap cleared = map.copy();
        placed.thing()
              .move(placed.x(), placed.y())
              .forEach(cell -> cleared.set(cell.x(), cell.y(), set.pairs().getOutside(), 0));
        final Map<GroundScan.Found, Integer> feet = new HashMap<>();
        for (final Foot foot : placed.thing().feet())
        {
            surfaces.get(Integer.valueOf(placed.x() + foot.x()))
                    .stream()
                    .filter(found -> found.y() == placed.y() + foot.y())
                    .forEach(found -> feet.put(found, Integer.valueOf(GroundTarget.CLEAN)));
        }
        final List<GroundMap> dressed = dress(cleared, feet);
        return dressed.isEmpty() ? cleared : dressed.getFirst();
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
}
