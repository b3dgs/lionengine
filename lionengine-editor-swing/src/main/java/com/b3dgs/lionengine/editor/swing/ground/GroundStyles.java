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
import java.util.stream.IntStream;

/**
 * Sorts the columns of a tileset into styles of ground: the surfaces that follow each other more often than chance make
 * one style, and a thin ground, as a vine or a bridge, never joins a thick one.
 */
final class GroundStyles
{
    /** The rows of a thin ground at most. */
    static final int THIN = 2;
    /** How much more than chance two styles must follow each other to be one: the lower, the larger the styles. */
    private static final double RESOLUTION = 0.2;

    /** The columns. */
    private final GroundLearner learner;
    /** The style of each surface. */
    private final Map<Integer, Integer> styles = new HashMap<>();
    /** How often two styles follow each other, in both orders. */
    private final Map<Integer, Map<Integer, Double>> links = new HashMap<>();
    /** How often each style follows another one. */
    private final Map<Integer, Double> degrees = new HashMap<>();
    /** The sum of them. */
    private double total;

    /**
     * Sort the columns.
     * 
     * @param learner The columns.
     * @param outside The value around the grounds.
     */
    GroundStyles(GroundLearner learner, int outside)
    {
        super();
        this.learner = learner;
        final Map<Integer, Boolean> thin = findThin(outside);
        for (final Long pair : learner.getFollows())
        {
            final int first = (int) (pair.longValue() >>> Integer.SIZE);
            final int second = pair.intValue();
            final GroundColumn left = learner.getColumns().get(first);
            final GroundColumn right = learner.getColumns().get(second);
            if (thin.get(left.surface()).equals(thin.get(right.surface())))
            {
                link(left.surface(), right.surface(), Math.min(learner.getUses(first), learner.getUses(second)));
            }
        }
        boolean joined = true;
        while (joined)
        {
            joined = join();
        }
    }

    /**
     * Find the thin surfaces.
     * 
     * @param outside The value around the grounds.
     * @return Whether each surface is thin, its style set to itself.
     */
    private Map<Integer, Boolean> findThin(int outside)
    {
        final Map<Integer, List<Integer>> depths = new HashMap<>();
        for (int i = 0; i < learner.getColumns().size(); i++)
        {
            final GroundColumn column = learner.getColumns().get(i);
            final List<Integer> depth = depths.computeIfAbsent(column.surface(), key -> new ArrayList<>());
            IntStream.range(0, learner.getUses(i)).forEach(use -> depth.add(column.depth(outside)));
        }
        final Map<Integer, Boolean> thin = new HashMap<>();
        depths.forEach((surface, depth) ->
        {
            depth.sort(Comparator.naturalOrder());
            thin.put(surface, depth.get(depth.size() / 2).intValue() <= THIN);
            styles.put(surface, surface);
            links.put(surface, new HashMap<>());
            degrees.put(surface, 0.0);
        });
        return thin;
    }

    /**
     * Link two surfaces.
     * 
     * @param first The first one.
     * @param second The second one.
     * @param weight How often they follow each other.
     */
    private void link(int first, int second, double weight)
    {
        degrees.merge(first, weight, Double::sum);
        degrees.merge(second, weight, Double::sum);
        total += 2.0 * weight;
        if (first != second)
        {
            links.get(first).merge(second, weight, Double::sum);
            links.get(second).merge(first, weight, Double::sum);
        }
    }

    /**
     * Join the two styles that follow each other the most, compared to chance.
     * 
     * @return {@code true} if two were joined.
     */
    private boolean join()
    {
        int first = -1;
        int second = -1;
        double best = 0.0;
        for (final Map.Entry<Integer, Map<Integer, Double>> entry : links.entrySet())
        {
            for (final Map.Entry<Integer, Double> link : entry.getValue().entrySet())
            {
                final double chance = 2.0 * degrees.get(entry.getKey()) * degrees.get(link.getKey()) / total;
                final double gain = link.getValue() - RESOLUTION * chance;
                if (gain > best)
                {
                    best = gain;
                    first = entry.getKey();
                    second = link.getKey();
                }
            }
        }
        if (first >= 0)
        {
            merge(first, second);
        }
        return first >= 0;
    }

    /**
     * Join two styles.
     * 
     * @param kept The one kept.
     * @param gone The one that disappears.
     */
    private void merge(Integer kept, Integer gone)
    {
        degrees.merge(kept, degrees.remove(gone), Double::sum);
        for (final Map.Entry<Integer, Double> link : links.remove(gone).entrySet())
        {
            final Map<Integer, Double> other = links.get(link.getKey());
            other.remove(gone);
            if (!link.getKey().equals(kept))
            {
                other.merge(kept, link.getValue(), Double::sum);
                links.get(kept).merge(link.getKey(), link.getValue(), Double::sum);
            }
        }
        styles.replaceAll((surface, style) -> style.equals(gone) ? kept : style);
    }

    /**
     * Get the style of each surface.
     * 
     * @return The styles by surface, a style being named by one of its surfaces.
     */
    Map<Integer, Integer> getStyles()
    {
        return styles;
    }
}
