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
 * Parts what stands side by side on a ground, such as a tree and the rock beside it, and tells which things are the
 * same one drawn again: with a cell missing, or a row higher.
 */
final class GroundParting
{
    /** The part of the pixels of two cells that may differ when they look the same. */
    private static final double OTHER = 0.05;
    /** The part of the cells of two things that look the same when the things do. */
    private static final double ALIKE = 0.85;
    /** The things from which a row more or less is the same thing. */
    private static final int TALL = 6;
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

    /** The pairs seen. */
    private final GroundPairs pairs;

    /**
     * Create the parting.
     * 
     * @param pairs The pairs seen.
     */
    GroundParting(GroundPairs pairs)
    {
        super();
        this.pairs = pairs;
    }

    /**
     * Part a thing from the smaller ones it holds.
     * 
     * @param thing The thing.
     * @param others The things it may hold: those as large, as the same drawing on another slope, are left out.
     * @return What is left of it, each part on its own feet: the thing alone if it holds none, nothing if it is made of
     *         others.
     */
    List<GroundThing> split(GroundThing thing, Collection<GroundThing> others)
    {
        final Map<Place, Cell> left = new HashMap<>();
        thing.cells().forEach(cell -> left.put(new Place(cell.x(), cell.y()), cell));
        final List<GroundThing> smaller = others.stream()
                                                .filter(other -> other.cells().size() < thing.cells().size())
                                                .toList();
        for (final GroundThing other : smaller.reversed())
        {
            final Cell first = other.cells().getFirst();
            for (final Cell cell : thing.cells())
            {
                if (cell.value() == first.value())
                {
                    take(thing, left, other.move(cell.x() - first.x(), cell.y() - first.y()));
                }
            }
        }
        final List<GroundThing> parts;
        if (isMade(thing, others))
        {
            parts = List.of();
        }
        else if (left.size() == thing.cells().size())
        {
            parts = List.of(thing);
        }
        else
        {
            parts = getParts(thing, new HashMap<>(left));
        }
        return parts;
    }

    /**
     * Tell whether a thing is only several others side by side, whatever joins them over the ground.
     * 
     * @param thing The thing.
     * @param others The smaller ones.
     * @return {@code true} if it is.
     */
    private static boolean isMade(GroundThing thing, Collection<GroundThing> others)
    {
        final Set<Cell> left = new HashSet<>(thing.cells());
        left.removeIf(thing::isLow);
        final Set<Cell> high = Set.copyOf(left);
        for (final GroundThing other : others)
        {
            final Cell last = other.cells().getLast();
            high.stream()
                .filter(cell -> cell.value() == last.value() && !other.isLow(last))
                .map(cell -> getHigh(thing, other.move(cell.x() - last.x(), cell.y() - last.y())))
                .filter(moved -> moved.size() < high.size() && high.containsAll(moved))
                .forEach(moved -> moved.forEach(left::remove));
        }
        return !high.isEmpty() && left.isEmpty();
    }

    /**
     * Get the cells over the low row of a thing.
     * 
     * @param thing The thing.
     * @param cells The cells.
     * @return Those over it.
     */
    private static List<Cell> getHigh(GroundThing thing, List<Cell> cells)
    {
        return cells.stream().filter(cell -> !thing.isLow(cell)).toList();
    }

    /**
     * Take a thing out of another one, unless it is joined to what is left.
     * 
     * @param thing The thing.
     * @param left What is left of it, updated.
     * @param taken The cells of the one to take.
     */
    private void take(GroundThing thing, Map<Place, Cell> left, List<Cell> taken)
    {
        if (taken.stream().allMatch(cell -> cell.equals(left.get(new Place(cell.x(), cell.y())))))
        {
            final Map<Place, Cell> rest = new HashMap<>(left);
            taken.forEach(cell -> rest.remove(new Place(cell.x(), cell.y())));
            final boolean joined = taken.stream()
                                        .filter(cell -> !thing.isLow(cell))
                                        .anyMatch(cell -> isJoined(cell, rest));
            final boolean flat = thing.cells().stream().allMatch(thing::isLow);
            final boolean grass = !flat && taken.stream().allMatch(thing::isLow);
            if (!joined
                && !grass
                && getGroups(new HashMap<>(rest)).stream().allMatch(group -> isStanding(thing, group, flat)))
            {
                left.keySet().retainAll(rest.keySet());
            }
        }
    }

    /**
     * Tell whether cells of a thing may stand alone.
     * 
     * @param thing The thing.
     * @param cells The cells.
     * @param flat {@code true} if the thing is only low cells, {@code false} if low cells alone are what is left of it.
     * @return {@code true} if they may.
     */
    private static boolean isStanding(GroundThing thing, List<Cell> cells, boolean flat)
    {
        return !getFeet(thing, cells).isEmpty() && (flat || !cells.stream().allMatch(thing::isLow));
    }

    /**
     * Tell whether the drawing of a cell goes on in one of other cells.
     * 
     * @param cell The cell.
     * @param others The other cells.
     * @return {@code true} if it does.
     */
    private boolean isJoined(Cell cell, Map<Place, Cell> others)
    {
        boolean joined = false;
        for (final int[] step : BESIDE)
        {
            final Cell other = others.get(new Place(cell.x() + step[0], cell.y() + step[1]));
            joined |= other != null && isJoined(cell, other, step);
        }
        return joined;
    }

    /**
     * Tell whether the drawing of a cell goes on in the one beside it.
     * 
     * @param cell The cell.
     * @param other The other cell.
     * @param step The step to it, across then up.
     * @return {@code true} if it does.
     */
    private boolean isJoined(Cell cell, Cell other, int[] step)
    {
        final int last = getSize() - 1;
        boolean joined = false;
        for (int i = 0; i <= last; i++)
        {
            final int x = step[0] == 0 ? i : Math.max(0, step[0]) * last;
            final int y = step[1] == 0 ? i : Math.max(0, -step[1]) * last;
            final int besideX = step[0] == 0 ? i : last - x;
            final int besideY = step[1] == 0 ? i : last - y;
            joined |= !pairs.isOutside(cell.value(), x, y) && !pairs.isOutside(other.value(), besideX, besideY);
        }
        return joined;
    }

    /**
     * Get the cells that touch each other.
     * 
     * @param left The cells, emptied.
     * @return The groups.
     */
    private static List<List<Cell>> getGroups(Map<Place, Cell> left)
    {
        final List<List<Cell>> groups = new ArrayList<>();
        while (!left.isEmpty())
        {
            groups.add(getGroup(left, left.keySet().iterator().next()));
        }
        return groups;
    }

    /**
     * Get the cells that touch each other from one of them.
     * 
     * @param left The cells, those of the group are removed.
     * @param start The place of the first one.
     * @return The group.
     */
    private static List<Cell> getGroup(Map<Place, Cell> left, Place start)
    {
        final List<Cell> group = new ArrayList<>();
        final Deque<Cell> next = new ArrayDeque<>();
        next.add(left.remove(start));
        while (!next.isEmpty())
        {
            final Cell cell = next.pop();
            group.add(cell);
            for (final int[] step : BESIDE)
            {
                final Cell beside = left.remove(new Place(cell.x() + step[0], cell.y() + step[1]));
                if (beside != null)
                {
                    next.add(beside);
                }
            }
        }
        return group;
    }

    /**
     * Get the feet of a thing under some of its cells.
     * 
     * @param thing The thing.
     * @param cells The cells.
     * @return The feet.
     */
    private static List<Foot> getFeet(GroundThing thing, List<Cell> cells)
    {
        return thing.feet()
                    .stream()
                    .filter(foot -> cells.stream().anyMatch(cell -> cell.x() == foot.x() && cell.y() == foot.y() + 1))
                    .toList();
    }

    /**
     * Get the things made of what is left of one.
     * 
     * @param thing The thing.
     * @param left The cells, emptied.
     * @return The things.
     */
    private static List<GroundThing> getParts(GroundThing thing, Map<Place, Cell> left)
    {
        final List<GroundThing> parts = new ArrayList<>();
        for (final List<Cell> group : getGroups(left))
        {
            parts.add(GroundObjects.create(thing, group));
        }
        return parts;
    }

    /**
     * Tell whether two things are the same one, on the same kind of ground.
     * 
     * @param one The thing.
     * @param other The other one.
     * @return {@code true} if they are.
     */
    boolean isAlike(GroundThing one, GroundThing other)
    {
        boolean alike = false;
        if (one.describeGround().equals(other.describeGround()))
        {
            final int rows = Math.min(one.high(), other.high()) >= TALL ? 1 : 0;
            for (int up = -rows; up <= rows; up++)
            {
                alike |= isAlike(one, other, up);
            }
        }
        return alike;
    }

    /**
     * Tell whether two things are the same one, the tops compared with one of them moved. Each cell may be at its
     * place or at the one moved.
     * 
     * @param one The thing.
     * @param other The other one.
     * @param up The rows the second one is moved up.
     * @return {@code true} if they are.
     */
    private boolean isAlike(GroundThing one, GroundThing other, int up)
    {
        final Map<Place, Cell> cells = new HashMap<>();
        one.cells().forEach(cell -> cells.put(new Place(cell.x(), cell.y()), cell));
        final long same = other.cells()
                               .stream()
                               .filter(cell -> isSame(cell, cells.get(new Place(cell.x(), cell.y())))
                                               || isSame(cell, cells.get(new Place(cell.x(), cell.y() + up))))
                               .count();
        return same >= ALIKE * Math.max(one.cells().size(), other.cells().size());
    }

    /**
     * Tell whether two cells look the same.
     * 
     * @param one The cell.
     * @param other The other one, {@code null} for none.
     * @return {@code true} if they do.
     */
    private boolean isSame(Cell one, Cell other)
    {
        boolean same = other != null;
        if (same && one.value() != other.value())
        {
            final int size = getSize();
            int differ = 0;
            for (int i = 0; i < size * size; i++)
            {
                differ += getPixel(one, i) == getPixel(other, i) ? 0 : 1;
            }
            same = differ <= OTHER * size * size;
        }
        return same;
    }

    /**
     * Get a pixel of a cell.
     * 
     * @param cell The cell.
     * @param index The index of the pixel, by rows.
     * @return Its color, 0 for none.
     */
    private int getPixel(Cell cell, int index)
    {
        final int x = index % getSize();
        final int y = index / getSize();
        return pairs.isOutside(cell.value(), x, y) ? 0 : pairs.getTiles().pixel(cell.value(), x, y);
    }

    /**
     * Get the size of a cell.
     * 
     * @return Its pixels across.
     */
    private int getSize()
    {
        return pairs.getTiles().getTileset().getGrid().cellWidth();
    }

    /**
     * The place of a cell.
     * 
     * @param x The column.
     * @param y The row.
     */
    private record Place(int x, int y)
    {
        // Data only.
    }
}
