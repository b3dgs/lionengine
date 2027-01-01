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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;

/**
 * The things that the maps of a tileset show whole, each once: what touches a ground elsewhere than under it, what is
 * cut, and what is only several others side by side is left out. Of those that look the same, the most used is kept.
 */
final class GroundPrefabs
{
    /** The most columns of a thing. */
    private static final int WIDEST = 24;
    /** The most rows of a thing. */
    private static final int HIGHEST = 24;
    /** The highest row of a thing whose foot may have a flat top, as the base of a statue. */
    private static final int HIGH = 3;
    /** The part of a side drawn up to its end, from which it is cut. */
    private static final double CUT = 0.6;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** What the maps hold. */
    private final GroundObjects objects;

    /**
     * Create the prefabs, none.
     * 
     * @param pairs The pairs seen.
     */
    GroundPrefabs(GroundPairs pairs)
    {
        super();
        this.pairs = pairs;
        objects = new GroundObjects();
    }

    /**
     * Learn the things of a map.
     * 
     * @param things The things.
     */
    void learn(GroundThings things)
    {
        objects.learn(things.getThings());
    }

    /**
     * Get the things.
     * 
     * @return The things, those of a kind beside each other, the largest first.
     */
    List<GroundThing> getThings()
    {
        final Map<GroundThing, Integer> seen = new HashMap<>();
        for (final GroundThing thing : objects.getObjects())
        {
            final boolean small = thing.width() <= WIDEST && thing.high() - Math.min(0, thing.low()) <= HIGHEST;
            if (small && !thing.feet().isEmpty() && !isCut(thing))
            {
                seen.merge(thing, Integer.valueOf(1), Integer::sum);
            }
        }
        final List<GroundThing> all = new ArrayList<>(seen.keySet());
        all.sort(Comparator.comparingInt((GroundThing thing) -> thing.cells().size())
                           .thenComparing(thing -> -seen.get(thing).intValue())
                           .thenComparing(GroundThing::toString));
        final GroundParting parting = new GroundParting(pairs);
        final Map<GroundThing, Integer> kept = new LinkedHashMap<>();
        for (final GroundThing thing : all)
        {
            for (final GroundThing part : parting.split(thing, kept.keySet()))
            {
                if (part.equals(thing) || !isCut(part))
                {
                    keep(kept, parting, part, seen.get(thing).intValue());
                }
            }
        }
        return kept.keySet().stream().sorted(Comparator.comparingInt(thing -> -thing.cells().size())).toList();
    }

    /**
     * Keep a thing, or the most used of it and of the one that looks like it.
     * 
     * @param kept The things kept and how many times each is seen, updated.
     * @param parting Compares them.
     * @param thing The thing.
     * @param count How many times it is seen.
     */
    private static void keep(Map<GroundThing, Integer> kept, GroundParting parting, GroundThing thing, int count)
    {
        final GroundThing alike = kept.keySet()
                                      .stream()
                                      .filter(other -> parting.isAlike(other, thing))
                                      .findFirst()
                                      .orElse(null);
        final int before = alike == null ? 0 : kept.get(alike).intValue();
        if (alike == null)
        {
            kept.put(thing, Integer.valueOf(count));
        }
        else if (count > before)
        {
            kept.remove(alike);
            kept.put(thing, Integer.valueOf(count + before));
        }
        else
        {
            kept.put(alike, Integer.valueOf(count + before));
        }
    }

    /**
     * Tell whether a thing stops short: a side of one of its cells is drawn up to its end, with nothing beside it.
     * The sides over the ground are left out, as the ground goes on there.
     * 
     * @param thing The thing.
     * @return {@code true} if it does.
     */
    private boolean isCut(GroundThing thing)
    {
        final Set<Long> cells = new HashSet<>();
        thing.cells().forEach(cell -> cells.add(key(cell.x(), cell.y())));
        boolean cut = false;
        for (final Cell cell : thing.cells())
        {
            final boolean low = thing.feet().stream().anyMatch(foot -> cell.y() <= foot.y() + 1);
            final boolean topped = low && thing.high() > HIGH || cells.contains(key(cell.x(), cell.y() + 1));
            final boolean left = low || cells.contains(key(cell.x() - 1, cell.y()));
            final boolean right = low || cells.contains(key(cell.x() + 1, cell.y()));
            cut |= isCut(cell, topped, left, right);
        }
        return cut;
    }

    /**
     * Tell whether a cell stops short at one of its sides that nothing continues.
     * 
     * @param cell The cell.
     * @param top {@code true} if its top is continued.
     * @param left {@code true} if its left side is.
     * @param right {@code true} if its right side is.
     * @return {@code true} if it does.
     */
    private boolean isCut(Cell cell, boolean top, boolean left, boolean right)
    {
        final boolean high = !top && isCut(cell, 0, 0, 1, 0);
        final boolean first = !left && isCut(cell, 0, 0, 0, 1);
        final boolean last = !right && isCut(cell, 1, 0, 0, 1);
        return high || first || last;
    }

    /**
     * Tell whether a side of a cell is drawn up to its end.
     * 
     * @param cell The cell.
     * @param x The first pixel of the side, 1 for the last column.
     * @param y Its row.
     * @param right The step to the next pixel, across.
     * @param down The same step, down.
     * @return {@code true} if it is.
     */
    private boolean isCut(Cell cell, int x, int y, int right, int down)
    {
        final int size = pairs.getTiles().getTileset().getGrid().cellWidth();
        int drawn = 0;
        for (int i = 0; i < size; i++)
        {
            drawn += pairs.isOutside(cell.value(), x * (size - 1) + right * i, y + down * i) ? 0 : 1;
        }
        return drawn >= CUT * size;
    }

    /**
     * Get the key of a cell.
     * 
     * @param x The column.
     * @param y The row.
     * @return The key.
     */
    private static Long key(int x, int y)
    {
        return Long.valueOf(((long) x << Integer.SIZE) + y);
    }
}
