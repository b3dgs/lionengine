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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Tells a clean ground from one that carries something: the foot of a tree, a spike, a plant. The maps show how high
 * the pixels of each slope rise over the line where an actor stands; most of a slope has the same low rim, and what
 * rises over it is not ground. The maps of a cave, painted up to its ceiling, have no such rim: all of their grounds
 * are clean.
 */
final class GroundRims
{
    /** The pixels a clean floor rises at most over its line. */
    private static final int FLOOR = 10;
    /** Those of a slope, higher since its line crosses its tiles. */
    private static final int SLOPE = 18;
    /** How far over the usual rim of a floor another one is clean. */
    private static final int FLOOR_MORE = 2;
    /** How far over the one of a slope. */
    private static final int SLOPE_MORE = 3;
    /** The part of the columns of a slope a clean rim has at least. */
    private static final double SHARE = 0.03;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The highest clean rim of each slope, none for a slope without a rim. */
    private final Map<Integer, Integer> limits = new HashMap<>();

    /**
     * Measure the rims of maps.
     * 
     * @param pairs The pairs seen.
     * @param scans What the maps hold.
     */
    GroundRims(GroundPairs pairs, List<GroundScan> scans)
    {
        super();
        this.pairs = pairs;
        final Map<Integer, NavigableMap<Integer, Integer>> heights = new HashMap<>();
        for (final GroundScan scan : scans)
        {
            for (final GroundScan.Found found : scan.getFound())
            {
                heights.computeIfAbsent(Integer.valueOf(Math.abs(found.slope())), key -> new TreeMap<>())
                       .merge(Integer.valueOf(getHeight(scan.getMap(), found)), Integer.valueOf(1), Integer::sum);
            }
        }
        heights.forEach(this::learn);
    }

    /**
     * Learn the clean rim of a slope.
     * 
     * @param slope The half tiles a column goes up or down.
     * @param heights How many columns rise by each height, pixels.
     */
    private void learn(Integer slope, NavigableMap<Integer, Integer> heights)
    {
        final boolean floor = slope.intValue() == 0;
        final int total = heights.values().stream().mapToInt(Integer::intValue).sum();
        heights.headMap(Integer.valueOf(floor ? FLOOR : SLOPE), true)
               .entrySet()
               .stream()
               .max(Map.Entry.comparingByValue())
               .filter(rim -> rim.getValue().intValue() >= SHARE * total)
               .ifPresent(rim -> limits.put(slope,
                                            Integer.valueOf(rim.getKey().intValue()
                                                            + (floor ? FLOOR_MORE : SLOPE_MORE))));
    }

    /**
     * Tell whether a slope has a clean rim, so that what stands on it can be told from it.
     * 
     * @param slope The half tiles a column goes up from the left to the right.
     * @return {@code true} if it has.
     */
    boolean hasRim(int slope)
    {
        return limits.containsKey(Integer.valueOf(Math.abs(slope)));
    }

    /**
     * Tell whether nothing stands on a ground.
     * 
     * @param map The map.
     * @param found The surface.
     * @return {@code true} if its rim is clean, or if the maps have no clean rim for its slope.
     */
    boolean isClean(GroundMap map, GroundScan.Found found)
    {
        final Integer limit = limits.get(Integer.valueOf(Math.abs(found.slope())));
        return limit == null || getHeight(map, found) <= limit.intValue();
    }

    /**
     * Get how high the pixels of a surface and of the cell over it rise over the line where an actor stands.
     * 
     * @param map The map.
     * @param found The surface.
     * @return The height, pixels, below 0 for under the line.
     */
    private int getHeight(GroundMap map, GroundScan.Found found)
    {
        final int size = pairs.getTiles().getTileset().getGrid().cellWidth();
        int highest = Integer.MIN_VALUE;
        for (int x = 0; x < size; x++)
        {
            final int line = (found.left() * size + found.slope() * x) / 2;
            final int top = getTop(map, found, x);
            highest = Math.max(highest, top - line);
        }
        return highest;
    }

    /**
     * Get the highest pixel of a surface and of the cell over it.
     * 
     * @param map The map.
     * @param found The surface.
     * @param x The place in the column, pixels.
     * @return Its height in the map, pixels.
     */
    private int getTop(GroundMap map, GroundScan.Found found, int x)
    {
        final int size = pairs.getTiles().getTileset().getGrid().cellWidth();
        int y = 2 * size;
        while (y > 0
               && pairs.isOutside(map.get(found.x(), found.y() + (y - 1) / size), x, size - 1 - (y - 1) % size))
        {
            y--;
        }
        return found.y() * size + y;
    }
}
