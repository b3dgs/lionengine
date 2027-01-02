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

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.b3dgs.lionengine.editor.swing.ground.GroundColumn.Bottom;
import com.b3dgs.lionengine.editor.swing.ground.GroundFamilies.Family;

/**
 * A style of ground ready to draw: its columns and its slopes, with what it costs to put each of them on the right of
 * each other.
 */
final class GroundStyle
{
    /** What a column of another style costs. */
    private static final double OTHER = 1.2;
    /** What a slope of another style costs. */
    private static final double OTHER_SLOPE = 0.2;
    /** What a column as thin as the style is not costs more. */
    private static final double UNLIKE = 4.0;
    /** What two columns that do not follow each other in a map cost. */
    private static final double JUMP = 0.3;
    /** What the end of a ground beside the start of another one costs: a line has no gap. */
    private static final double GAP = 4.0;
    /** The part of the columns of a style that end it at most, for a style with ends of its own. */
    private static final double ENDED_SHARE = 0.3;
    /** The part of the slopes of the maps a slope takes at least to be drawn. */
    private static final double COMMON = 0.05;
    /** How many times the maps repeat a slope at least. */
    private static final int FEWEST = 12;
    /** What a column without the rim that its surface mostly has costs. */
    private static final double BARE = 6.0;
    /** What a column with a hole in its ground costs. */
    private static final double HOLE = 3.0;
    /** The rows under the surface where the context counts. */
    private static final int CONTEXT = 4;
    /** Two columns that cannot be side by side. */
    private static final double NEVER = Double.POSITIVE_INFINITY;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The learner. */
    private final GroundLearner learner;
    /** The columns. */
    private final GroundColumn[] columns;
    /** The indexes of the columns in the learner. */
    private final int[] indexes;
    /** What each column costs by itself. */
    private final double[] costs;
    /** The values of the surfaces of the style. */
    private final Set<Integer> surfaces = new HashSet<>();
    /** The slopes that follow each other in the maps, the left one first. */
    private final Set<List<Integer>> changes = new HashSet<>();
    /** How many times each slope meets a floor at an even height and at an odd one. */
    private final Map<Integer, int[]> ends = new HashMap<>();
    /** How many of the columns of each slope start at an even height and at an odd one. */
    private final Map<Integer, int[]> sides = new HashMap<>();
    /** {@code true} if it has floors. */
    private final boolean floors;
    /** {@code true} for a rope. */
    private final boolean rope;
    /** {@code true} if most of its columns are thin. */
    private final boolean thin;
    /** The slopes it draws, half tiles a column goes up from the left to the right. */
    private final NavigableSet<Integer> slopes = new TreeSet<>();
    /** {@code true} if most of its columns are filled down. */
    private final boolean filled;
    /** {@code true} if it has ends of its own, {@code false} if it is cut anywhere, as a rope. */
    private final boolean ended;
    /** What each pair costs: the left column first, not a number until it is asked. */
    private final double[][] joins;

    /**
     * Create the style.
     * 
     * @param pairs The pairs seen.
     * @param learner The columns of the maps.
     * @param family The columns of the style.
     */
    GroundStyle(GroundPairs pairs, GroundLearner learner, Family family)
    {
        super();
        this.pairs = pairs;
        this.learner = learner;
        final List<GroundColumn> all = learner.getColumns();
        final List<Integer> own = family.own();
        floors = family.floors();
        rope = family.rope();
        final double[] extra = measure(learner, family);
        indexes = IntStream.range(0, extra.length).filter(i -> extra[i] < NEVER).toArray();
        columns = Arrays.stream(indexes).mapToObj(all::get).toArray(GroundColumn[]::new);
        costs = new double[indexes.length];
        thin = 2 * own.stream().filter(index -> isThin(all.get(index))).count() > own.size();
        for (int i = 0; i < costs.length; i++)
        {
            costs[i] = extra[indexes[i]] + columns[i].cut();
            if (extra[indexes[i]] > OTHER_SLOPE && isThin(columns[i]) != thin)
            {
                costs[i] += UNLIKE;
            }
        }
        for (int i = 0; i < costs.length; i++)
        {
            final boolean bare = columns[i].over() == pairs.getOutside();
            costs[i] += bare && getRim(columns[i].surface()) != pairs.getOutside() ? BARE : 0.0;
            costs[i] += columns[i].hasHole(pairs.getOutside()) ? HOLE : 0.0;
        }
        joins = new double[indexes.length][];
        own.forEach(index -> surfaces.add(Integer.valueOf(all.get(index).surface())));
        filled = 2 * own.stream().filter(index -> isGrounded(all.get(index))).count() > own.size();
        ended = own.stream().filter(index -> isEnding(all.get(index))).count() < ENDED_SHARE * own.size();
        findSlopes();
    }

    /**
     * Tell whether a ground goes down to another one or to the bottom of its map.
     * 
     * @param column The column.
     * @return {@code true} if it does.
     */
    private static boolean isGrounded(GroundColumn column)
    {
        return column.bottom() == Bottom.FILLED || column.bottom() == Bottom.OPEN;
    }

    /**
     * Measure what the columns of a family cost: its own, those of its slopes, and those the maps put beside them.
     * 
     * @param learner The columns of the maps.
     * @param family The family.
     * @return The costs, {@link #NEVER} for a column left out.
     */
    private static double[] measure(GroundLearner learner, Family family)
    {
        final List<GroundColumn> all = learner.getColumns();
        final double[] extra = new double[all.size()];
        Arrays.fill(extra, NEVER);
        family.slopes().forEach(index -> extra[index.intValue()] = OTHER_SLOPE);
        family.own().forEach(index -> extra[index.intValue()] = 0.0);
        final double[] known = extra.clone();
        for (final Long follow : family.floors() ? learner.getFollows() : List.<Long>of())
        {
            final int left = (int) (follow.longValue() >>> Integer.SIZE);
            final int right = follow.intValue();
            if (known[left] < NEVER && all.get(left).slope() != 0
                || known[right] < NEVER && all.get(right).slope() != 0)
            {
                extra[left] = Math.min(extra[left], OTHER);
                extra[right] = Math.min(extra[right], OTHER);
            }
        }
        return extra;
    }

    /**
     * Find the slopes the style draws, those the maps repeat, how they follow each other and where they end.
     */
    private void findSlopes()
    {
        final Map<Integer, Integer> counts = new HashMap<>();
        final Map<Integer, GroundColumn> known = new HashMap<>();
        for (int i = 0; i < indexes.length; i++)
        {
            known.put(Integer.valueOf(indexes[i]), columns[i]);
        }
        for (final Long follow : learner.getFollows())
        {
            final int first = (int) (follow.longValue() >>> Integer.SIZE);
            final int second = follow.intValue();
            final GroundColumn left = known.get(Integer.valueOf(first));
            final GroundColumn right = known.get(Integer.valueOf(second));
            if (left != null && right != null)
            {
                learn(left, right, Math.min(learner.getUses(first), learner.getUses(second)), counts);
            }
        }
        final double total = counts.values().stream().mapToInt(Integer::intValue).sum();
        counts.forEach((slope, count) ->
        {
            if (count.intValue() >= Math.max(FEWEST, COMMON * total))
            {
                slopes.add(slope);
            }
        });
        for (final GroundColumn column : columns)
        {
            count(sides, column.slope(), column.left(), 1);
        }
    }

    /**
     * Learn from two columns that follow each other.
     * 
     * @param left The left one.
     * @param right The right one.
     * @param uses How many times they do.
     * @param counts How many times each slope goes on, changed.
     */
    private void learn(GroundColumn left, GroundColumn right, int uses, Map<Integer, Integer> counts)
    {
        changes.add(List.of(Integer.valueOf(left.slope()), Integer.valueOf(right.slope())));
        if (left.slope() == 0 || right.slope() == 0)
        {
            count(ends, left.slope(), left.right(), uses);
            count(ends, right.slope(), right.left(), uses);
        }
        else if (left.slope() == right.slope())
        {
            counts.merge(Integer.valueOf(left.slope()), Integer.valueOf(uses), Integer::sum);
        }
    }

    /**
     * Count a height where a slope is seen.
     * 
     * @param counts The counts by slope, even heights first, changed.
     * @param slope The slope.
     * @param height The height, half tiles.
     * @param uses How many times it is seen.
     */
    private static void count(Map<Integer, int[]> counts, int slope, int height, int uses)
    {
        counts.computeIfAbsent(Integer.valueOf(slope), key -> new int[2])[height & 1] += uses;
    }

    /**
     * Tell whether a line can end at a height: where its slope meets a floor in the maps, on a tile or in its middle,
     * else where its tiles start.
     * 
     * @param slope The slope, half tiles a column.
     * @param height The height, half tiles.
     * @return {@code true} if it can.
     */
    boolean isEnd(int slope, int height)
    {
        final Integer key = Integer.valueOf(slope);
        final int[] seen = slope == 0 ? sides.get(key) : ends.getOrDefault(key, sides.get(key));
        return seen != null && seen[height & 1] >= COMMON * (seen[0] + seen[1]);
    }

    /**
     * Tell whether the style draws a slope.
     * 
     * @param slope The half tiles a column goes up, from the left to the right.
     * @return {@code true} for a floor, unless the style has none, and for the slopes the maps repeat.
     */
    boolean hasSlope(int slope)
    {
        return slope == 0 ? floors : slopes.contains(Integer.valueOf(slope));
    }

    /**
     * Tell whether the style is a rope, which only meets itself.
     * 
     * @return {@code true} if it is, level or not.
     */
    boolean isRope()
    {
        return rope;
    }

    /**
     * Tell whether another style goes a way this one goes too.
     * 
     * @param other The other one.
     * @return {@code true} if they have a slope in common, or if both have floors.
     */
    boolean isMeeting(GroundStyle other)
    {
        return floors && other.floors || slopes.stream().anyMatch(other.slopes::contains);
    }

    /**
     * Tell whether a slope follows another one somewhere in the maps.
     * 
     * @param left The slope at the left, half tiles a column.
     * @param right The slope at the right.
     * @return {@code true} if it does, or if they are the same.
     */
    boolean isFollowed(int left, int right)
    {
        return left == right || changes.contains(List.of(Integer.valueOf(left), Integer.valueOf(right)));
    }

    /**
     * Tell whether a value is a surface of the style.
     * 
     * @param value The value.
     * @return {@code true} if it is.
     */
    boolean isOwn(int value)
    {
        return surfaces.contains(Integer.valueOf(value));
    }

    /**
     * Get the rim that the maps put most over a surface that nothing stands on.
     * 
     * @param surface The value of the surface.
     * @return The value of the cell over it, the one around the grounds if it has no rim.
     */
    int getRim(int surface)
    {
        final Map<Integer, Integer> uses = new HashMap<>();
        for (int i = 0; i < columns.length; i++)
        {
            if (columns[i].surface() == surface && !columns[i].decorated())
            {
                final Integer count = Integer.valueOf(learner.getUses(indexes[i]));
                uses.merge(Integer.valueOf(columns[i].over()), count, Integer::sum);
            }
        }
        return uses.entrySet()
                   .stream()
                   .max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                   .map(Map.Entry::getKey)
                   .orElse(Integer.valueOf(pairs.getOutside()))
                   .intValue();
    }

    /**
     * Tell whether the grounds of the style are filled down in the maps.
     * 
     * @return {@code true} if most of them are.
     */
    boolean isFilled()
    {
        return filled;
    }

    /**
     * Get the slopes the style draws.
     * 
     * @return The half tiles a column goes up from the left to the right, without the floors.
     */
    NavigableSet<Integer> getSlopes()
    {
        return slopes;
    }

    /**
     * Tell whether a column is thin, as a vine or a bridge.
     * 
     * @param column The column.
     * @return {@code true} if it is.
     */
    private boolean isThin(GroundColumn column)
    {
        return column.depth(pairs.getOutside()) <= GroundStyles.THIN;
    }

    /**
     * Get the number of columns.
     * 
     * @return The number of columns.
     */
    int size()
    {
        return columns.length;
    }

    /**
     * Get a column.
     * 
     * @param index Its index.
     * @return The column.
     */
    GroundColumn get(int index)
    {
        return columns[index];
    }

    /**
     * Get the columns.
     * 
     * @return The columns.
     */
    Stream<GroundColumn> stream()
    {
        return Arrays.stream(columns);
    }

    /**
     * Get what a column costs by itself.
     * 
     * @param index Its index.
     * @return The cost.
     */
    double getCost(int index)
    {
        return costs[index];
    }

    /**
     * Get what it costs to put a column on the right of another one of the same height there.
     * 
     * @param left The index of the left one.
     * @param right The index of the right one.
     * @return The cost, infinite where the heights do not meet.
     */
    double getJoin(int left, int right)
    {
        double[] join = joins[left];
        if (join == null)
        {
            join = new double[columns.length];
            Arrays.fill(join, Double.NaN);
            joins[left] = join;
        }
        if (Double.isNaN(join[right]))
        {
            join[right] = measure(left, right);
        }
        return join[right];
    }

    /**
     * Measure the cost of two columns side by side.
     * 
     * @param left The index of the left one.
     * @param right The index of the right one.
     * @return The cost.
     */
    private double measure(int left, int right)
    {
        final GroundColumn first = columns[left];
        final GroundColumn second = columns[right];
        final int shift = first.right() - second.left();
        final double cost;
        if ((shift & 1) != 0)
        {
            cost = NEVER;
        }
        else if (learner.isFollowing(indexes[left], indexes[right]))
        {
            cost = getGap(first, second);
        }
        else
        {
            cost = JUMP + getGap(first, second) + measure(first, second, shift / 2);
        }
        return cost;
    }

    /**
     * Get what the gap between two columns costs.
     * 
     * @param first The left one.
     * @param second The right one.
     * @return The cost, 0 unless the maps end a ground with the first one and start one with the second.
     */
    private double getGap(GroundColumn first, GroundColumn second)
    {
        return ended && isEnding(first) && pairs.getBeside(pairs.getOutside(), second.surface()) <= 0.0 ? GAP : 0.0;
    }

    /**
     * Tell whether the maps end a ground with a column.
     * 
     * @param column The column.
     * @return {@code true} if nothing is on the right of its surface somewhere.
     */
    private boolean isEnding(GroundColumn column)
    {
        return pairs.getBeside(column.surface(), pairs.getOutside()) <= 0.0;
    }

    /**
     * Measure the cost of the cells of two columns side by side.
     * 
     * @param first The left one.
     * @param second The right one.
     * @param shift The rows the right one is over the left one.
     * @return The cost.
     */
    private double measure(GroundColumn first, GroundColumn second, int shift)
    {
        final int outside = pairs.getOutside();
        double cost = 0.0;
        int here = -1;
        int there = -1;
        for (int y = Math.max(0, shift); y < Math.min(GroundColumn.ROWS, GroundColumn.ROWS + shift); y++)
        {
            final int value = first.cells()[y];
            final int beside = second.cells()[y - shift];
            if (value != outside || beside != outside)
            {
                cost += pairs.getBeside(value, beside);
                if (here >= 0 && y >= GroundColumn.DOWN - CONTEXT && y <= GroundColumn.DOWN + 2)
                {
                    cost += pairs.getSquare(here, there, value, beside);
                }
            }
            here = value;
            there = beside;
        }
        return cost;
    }
}
