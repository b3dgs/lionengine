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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import com.b3dgs.lionengine.editor.swing.ground.GroundColumn.Bottom;
import com.b3dgs.lionengine.editor.swing.ground.GroundSolver.Placed;
import com.b3dgs.lionengine.editor.swing.ground.GroundTarget.Kept;

/**
 * Draws and erases lines of ground in a map: what was there in the columns of the line goes, the new ground joins the
 * ones beside it at the same height, whose last columns change if the link needs it, and a ground erased gets new ends.
 */
final class GroundBrush
{
    /** The steepest column of a ground replaced, half tiles. */
    private static final int STEEP = 2;
    /** The rows between two grounds of a column. */
    private static final int APART = 3;
    /** The columns of a ground beside the line that may change. */
    private static final int LINK = 3;
    /** How far over the line an old ground is replaced, half tiles. */
    private static final int OVER = 8;
    /** How far under it. */
    private static final int UNDER = 12;
    /** How near the line a ground is erased, half tiles. */
    private static final int NEAR = 4;
    /** The columns of the floor that closes a slope at most. */
    private static final int CAP = 3;
    /** What each of them costs. */
    private static final double CAPPED = 0.3;
    /** The columns beside a wall where the ground may go on. */
    private static final int JOINED = 2;

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The sides of the filled grounds. */
    private final GroundWalls walls;
    /** The clean rims. */
    private final GroundRims rims;
    /** The map before the stroke. */
    private final GroundMap before;
    /** What it holds. */
    private final GroundScan scan;

    /**
     * Create the brush.
     * 
     * @param pairs The pairs seen.
     * @param walls The sides of the filled grounds.
     * @param rims The clean rims.
     * @param before The map.
     */
    GroundBrush(GroundPairs pairs, GroundWalls walls, GroundRims rims, GroundMap before)
    {
        super();
        this.walls = walls;
        this.rims = rims;
        this.pairs = pairs;
        this.before = before;
        scan = new GroundScan(pairs, before);
    }

    /**
     * Draw a line: one slope of the style from an end to the other.
     * 
     * @param style The style.
     * @param stroke The line.
     * @param options How to draw it.
     * @return The map with the line, as before if the style has no such slope or if nothing fits.
     */
    GroundMap draw(GroundStyle style, GroundStroke stroke, GroundOptions options)
    {
        GroundMap map = null;
        if (stroke.width() > 0 && style.hasSlope(stroke.slope()))
        {
            final int[] line = stroke.heights();
            final List<Integer> former = follow(style, stroke.left() - 1, line[0], -1);
            final List<Integer> after = follow(style, stroke.left() + stroke.width(), line[line.length - 1], 1);
            final boolean from = former.size() < 2
                                 || style.isFollowed(former.get(0) - former.get(1), stroke.slope());
            final boolean to = after.size() < 2 || style.isFollowed(stroke.slope(), after.get(1) - after.get(0));
            if (from && to)
            {
                final GroundAttempt alone = new GroundAttempt(stroke.left(),
                                                              IntStream.of(line).boxed().toList(),
                                                              Kept.NONE);
                final GroundAttempt linked = draw(style, link(stroke.left(), line, former, after), options);
                final GroundAttempt drawn = linked.map() == null ? draw(style, alone, options) : linked;
                map = stroke.slope() == 0 ? drawn.map() : close(style, drawn, options).map();
            }
        }
        return map == null ? before.copy() : map;
    }

    /**
     * Close the free ends of a slope with a short floor where the maps never end a slope in the open.
     * 
     * @param style The style.
     * @param drawn The line drawn without them.
     * @param options How to draw it.
     * @return The best of the lines with and without them.
     */
    private GroundAttempt close(GroundStyle style, GroundAttempt drawn, GroundOptions options)
    {
        GroundAttempt best = drawn;
        for (int side = 0; side < 2 && drawn.map() != null; side++)
        {
            final boolean left = side == 0;
            final boolean free = (left ? drawn.kept().left() : drawn.kept().right()) == 0;
            final GroundAttempt start = best;
            for (int count = 1; free && count <= CAP && isFree(start, left, count); count++)
            {
                final GroundAttempt closed = draw(style, start.cap(left, count), options);
                best = closed.cost() + CAPPED * count < best.cost() ? closed : best;
            }
        }
        return best;
    }

    /**
     * Tell whether a floor can be added at an end of a line: in the map, and where no ground is near.
     * 
     * @param line The line.
     * @param left {@code true} for the left end.
     * @param count The columns of the floor.
     * @return {@code true} if it can.
     */
    private boolean isFree(GroundAttempt line, boolean left, int count)
    {
        final int x = left ? line.x() - count : line.x() + line.heights().size() - 2 + count;
        final int height = (left ? line.heights().getFirst() : line.heights().getLast()).intValue();
        return before.isIn(x, 0)
               && scan.getFound()
                      .stream()
                      .noneMatch(found -> found.x() == x
                                          && found.left() >= height - UNDER
                                          && found.left() <= height + OVER);
    }

    /**
     * Get what makes a drag a line of a ground over this map.
     * 
     * @param styles The styles of the ground, one for each way it goes.
     * @return The trail.
     */
    GroundTrail getTrail(List<GroundStyle> styles)
    {
        return new GroundTrail(styles, this, before);
    }

    /**
     * Draw a line with the columns it is linked to.
     * 
     * @param style The style.
     * @param linked The heights with those of these columns.
     * @param options How to draw it.
     * @return The line with its map, without one if nothing fits.
     */
    private GroundAttempt draw(GroundStyle style, GroundAttempt linked, GroundOptions options)
    {
        final GroundMap map = before.copy();
        final int first = linked.x();
        final int[] all = linked.heights().stream().mapToInt(Integer::intValue).toArray();
        final boolean[] filled = new boolean[all.length - 1];
        final GroundTarget target = getTarget(linked, all, filled, options);
        for (int i = 0; i < filled.length; i++)
        {
            final boolean old = target.isKept(i);
            final int low = Math.min(all[i], all[i + 1]) - (old ? 0 : UNDER);
            final int high = Math.max(all[i], all[i + 1]) + (old ? 0 : OVER);
            filled[i] = clear(map, style, first + i, old, height -> height >= low && height <= high)
                        || options.filled() && !old;
        }
        even(target);
        GroundSolver solver = new GroundSolver(style, pairs, target, map, before);
        Placed[] placed = solver.solve();
        if (fill(target, placed))
        {
            solver = new GroundSolver(style, pairs, target, map, before);
            placed = solver.solve();
        }
        if (placed != null)
        {
            write(map, target, placed, style);
            IntStream.range(0, filled.length).forEach(i -> restore(map, first + i, target.isKept(i)));
        }
        return linked.with(placed == null ? null : map, solver.getCost());
    }

    /**
     * Get the line to draw: the columns already clean stay clean.
     * 
     * @param linked The line with the columns it is linked to.
     * @param all Its heights.
     * @param filled The columns to fill, set later.
     * @param options How to draw it.
     * @return The line.
     */
    private GroundTarget getTarget(GroundAttempt linked, int[] all, boolean[] filled, GroundOptions options)
    {
        final GroundTarget target = new GroundTarget(linked.x(), all, linked.kept(), filled, options.seed());
        for (int i = 0; i < filled.length; i++)
        {
            if (target.isKept(i) && isClean(linked.x() + i, all[i], all[i + 1]))
            {
                target.tops()[i] = GroundTarget.CLEAN;
            }
        }
        return target;
    }

    /**
     * Fill the whole line when most of it takes the place of a filled ground, whose holes are not grounds that hang.
     * 
     * @param target The line, filled.
     */
    private static void even(GroundTarget target)
    {
        int count = 0;
        final int last = target.width() - target.kept().right();
        for (int i = target.kept().left(); i < last; i++)
        {
            count += target.filled()[i] ? 1 : 0;
        }
        if (2 * count >= last - target.kept().left())
        {
            Arrays.fill(target.filled(), target.kept().left(), last, count > 0);
        }
    }

    /**
     * Fill the whole line when a part of it has to be: its slope may exist for filled grounds only.
     * 
     * @param target The line, filled.
     * @param placed The columns chosen, {@code null} for none.
     * @return {@code true} if the line changed.
     */
    private static boolean fill(GroundTarget target, Placed[] placed)
    {
        boolean filling = false;
        for (int i = 0; placed != null && i < placed.length; i++)
        {
            filling |= placed[i].column().bottom() == Bottom.FILLED && !target.filled()[i];
        }
        for (int i = target.kept().left(); filling && i < target.width() - target.kept().right(); i++)
        {
            target.filled()[i] = true;
        }
        return filling;
    }

    /**
     * Get the style of a ground that a line erases.
     * 
     * @param styles The styles of the ground.
     * @param stroke The line.
     * @return The one the map has nearest to the start of the line, the first one for none.
     */
    GroundStyle getStyle(List<GroundStyle> styles, GroundStroke stroke)
    {
        return scan.getFound()
                   .stream()
                   .filter(found -> styles.stream().anyMatch(style -> style.isOwn(before.get(found.x(), found.y()))))
                   .min(Comparator.comparingInt(found -> Math.abs(found.x() - stroke.fromX())
                                                         + Math.abs(found.left() - stroke.fromY())))
                   .flatMap(found -> styles.stream()
                                           .filter(style -> style.isOwn(before.get(found.x(), found.y())))
                                           .findFirst())
                   .orElse(styles.getFirst());
    }

    /**
     * Erase the ground near a line.
     * 
     * @param style The style of the new ends.
     * @param stroke The line.
     * @param seed The seed of the choice among grounds as good.
     * @return The map without this ground.
     */
    GroundMap erase(GroundStyle style, GroundStroke stroke, long seed)
    {
        GroundMap map = before.copy();
        final int[] line = stroke.heights();
        final int left = stroke.left();
        final int right = left + stroke.width();
        for (int x = left; x < right; x++)
        {
            final int low = Math.min(line[x - left], line[x - left + 1]) - NEAR;
            final int high = Math.max(line[x - left], line[x - left + 1]) + NEAR;
            clear(map, style, x, false, height -> height >= low && height <= high);
        }
        if (stroke.width() > 0)
        {
            for (final GroundScan.Found found : scan.getFound())
            {
                if (found.x() == left - 1 && Math.abs(found.right() - line[0]) <= NEAR)
                {
                    final List<Integer> heights = follow(style, left - 1, found.right(), -1).reversed();
                    map = end(map, style, heights, left - heights.size() + 1, seed);
                }
                else if (found.x() == right && Math.abs(found.left() - line[line.length - 1]) <= NEAR)
                {
                    map = end(map, style, follow(style, right, found.left(), 1), right, seed);
                }
            }
        }
        return map;
    }

    /**
     * Give a new end to a ground cut.
     * 
     * @param cut The map without the ground.
     * @param style The style.
     * @param heights The heights of its last columns, from the left.
     * @param first The first of these columns.
     * @param seed The seed of the choice among grounds as good.
     * @return The map with the end, as cut if the style has none that fits.
     */
    private GroundMap end(GroundMap cut, GroundStyle style, List<Integer> heights, int first, long seed)
    {
        final int[] tops = new int[heights.size() - 1];
        Arrays.fill(tops, GroundTarget.ANY);
        final GroundMap map = tops.length == 0
                                               ? null
                                               : again(cut,
                                                       style,
                                                       heights.stream().mapToInt(Integer::intValue).toArray(),
                                                       first,
                                                       seed,
                                                       tops);
        return map == null ? cut : map;
    }

    /**
     * Draw grounds that exist again.
     * 
     * @param base The map.
     * @param style The style.
     * @param heights Their heights, from the left.
     * @param first Their first column.
     * @param seed The seed of the choice among grounds as good.
     * @param tops The tops wanted.
     * @return The map, {@code null} if the style has no such ground.
     */
    private GroundMap again(GroundMap base, GroundStyle style, int[] heights, int first, long seed, int[] tops)
    {
        final GroundMap map = base.copy();
        final boolean[] filled = new boolean[tops.length];
        for (int i = 0; i < tops.length; i++)
        {
            final int low = Math.min(heights[i], heights[i + 1]);
            final int high = Math.max(heights[i], heights[i + 1]);
            filled[i] = clear(map, style, first + i, true, height -> height >= low && height <= high);
        }
        final GroundTarget target = new GroundTarget(first, heights, new Kept(tops.length, 0), filled, seed, tops);
        final Placed[] placed = new GroundSolver(style, pairs, target, map, before).solve();
        write(map, target, placed, style);
        return placed == null ? null : map;
    }

    /**
     * Find the height of the ground nearest to a side of a column.
     * 
     * @param x The side.
     * @param y The height, half tiles.
     * @param near How far the ground can be, half tiles.
     * @return The height of the ground, the one given without a ground near.
     */
    int findHeight(int x, int y, int near)
    {
        int height = y;
        int best = near + 1;
        for (final GroundScan.Found found : scan.getFound())
        {
            if (found.x() == x || found.x() == x - 1)
            {
                final int one = found.x() == x ? found.left() : found.right();
                if (Math.abs(one - y) < best)
                {
                    best = Math.abs(one - y);
                    height = one;
                }
            }
        }
        return height;
    }

    /**
     * Tell whether a ground has a side at a height.
     * 
     * @param x The side.
     * @param y The height, half tiles.
     * @return {@code true} if it has.
     */
    boolean isGround(int x, int y)
    {
        return scan.getFound()
                   .stream()
                   .anyMatch(found -> found.x() == x && found.left() == y || found.x() == x - 1 && found.right() == y);
    }

    /**
     * Link a line to the grounds beside it.
     * 
     * @param x The first column of the line.
     * @param line The heights of the line.
     * @param former The heights of the ground at its left, from the line.
     * @param after The heights of the ground at its right, from the line.
     * @return The line with the heights of these grounds.
     */
    private static GroundAttempt link(int x, int[] line, List<Integer> former, List<Integer> after)
    {
        final List<Integer> heights = new ArrayList<>(former.reversed());
        for (int i = 1; i < line.length; i++)
        {
            heights.add(Integer.valueOf(line[i]));
        }
        heights.addAll(after.subList(1, after.size()));
        return new GroundAttempt(x - former.size() + 1, heights, new Kept(former.size() - 1, after.size() - 1));
    }

    /**
     * Follow the surface of a ground from a side.
     * 
     * @param style The style of the line.
     * @param start The first column.
     * @param height The height of its side.
     * @param way 1 for to the right, -1 for to the left.
     * @return The heights of the sides along the way, the first one included, for {@value #LINK} columns at most.
     */
    private List<Integer> follow(GroundStyle style, int start, int height, int way)
    {
        final List<Integer> heights = new ArrayList<>();
        heights.add(Integer.valueOf(height));
        boolean going = true;
        for (int i = 0; i < LINK && going; i++)
        {
            going = false;
            final int last = heights.getLast().intValue();
            for (final GroundScan.Found found : scan.getFound())
            {
                final int near = way > 0 ? found.left() : found.right();
                if (!going && found.x() == start + i * way && near == last && isLike(style, found))
                {
                    heights.add(Integer.valueOf(way > 0 ? found.right() : found.left()));
                    going = true;
                }
            }
        }
        return heights;
    }

    /**
     * Take the grounds of a column away, but those too steep to be walked, as a trunk: the line is drawn over them.
     * 
     * @param map The map changed.
     * @param style The style of the line: a rope replaces ropes only.
     * @param x The column.
     * @param kept {@code true} to keep what grows on them.
     * @param concerned Tells whether a surface is taken, by its height.
     * @return {@code true} if a ground taken was filled.
     */
    private boolean clear(GroundMap map, GroundStyle style, int x, boolean kept, IntPredicate concerned)
    {
        boolean filled = false;
        for (final GroundScan.Found found : scan.getFound())
        {
            final boolean near = found.x() == x
                                 && concerned.test(Math.min(found.left(), found.right()))
                                 && concerned.test(Math.max(found.left(), found.right()));
            if (near && isLike(style, found) && (kept || !isTrunk(found)))
            {
                clear(map, found, kept);
                filled |= isFilled(x, found.end());
            }
        }
        return filled;
    }

    /**
     * Tell whether a line of a style can take the place of a ground.
     * 
     * @param style The style.
     * @param found The surface of the ground.
     * @return {@code true} if it can: a rope only meets itself.
     */
    private boolean isLike(GroundStyle style, GroundScan.Found found)
    {
        return !style.isRope() || style.isOwn(before.get(found.x(), found.y()));
    }

    /**
     * Tell whether a surface belongs to a trunk: a body with a side too steep to be walked.
     * 
     * @param surface The surface.
     * @return {@code true} if it does.
     */
    private boolean isTrunk(GroundScan.Found surface)
    {
        return scan.getFound()
                   .stream()
                   .filter(found -> found.x() == surface.x() && found.end() == surface.end())
                   .anyMatch(found -> Math.abs(found.left() - found.right()) > STEEP);
    }

    /**
     * Tell whether a ground is filled down to the next one: the plain tiles behind a trunk end in the open.
     * 
     * @param x The column.
     * @param end The row under its body.
     * @return {@code true} if it is.
     */
    private boolean isFilled(int x, int end)
    {
        int y = end;
        while (y >= 0 && pairs.isInside(before.get(x, y)))
        {
            y--;
        }
        return y < end && (y < 0 || before.get(x, y) != pairs.getOutside());
    }

    /**
     * Take a ground away.
     * 
     * @param map The map changed.
     * @param found The surface of the ground.
     * @param kept {@code true} to keep what grows on it.
     */
    private void clear(GroundMap map, GroundScan.Found found, boolean kept)
    {
        final int x = found.x();
        final int end = findEnd(found, kept);
        for (int y = found.y(); y > end; y--)
        {
            map.set(x, y, pairs.getOutside(), 0);
        }
        if (before.isIn(x, found.y() + 1) && pairs.isBody(before.get(x, found.y() + 1)))
        {
            map.set(x, found.y() + 1, pairs.getOutside(), 0);
        }
        for (int y = found.y() + 1; !kept && y <= found.y() + 2; y++)
        {
            scan.removeSmall(map, x, y);
        }
    }

    /**
     * Give back what stood deep under a ground taken away, when the new one ends less deep: a cliff, a trunk.
     * 
     * @param map The map changed.
     * @param x The column.
     * @param kept {@code true} for a ground that was there already.
     */
    private void restore(GroundMap map, int x, boolean kept)
    {
        for (final GroundScan.Found found : scan.getFound())
        {
            if (found.x() == x)
            {
                final int end = findEnd(found, kept);
                int low = end + 1;
                while (low < found.y() && map.get(x, low) == pairs.getOutside())
                {
                    low++;
                }
                for (int y = end + 1; low - end > APART + 1 && y < low; y++)
                {
                    map.set(x, y, before.get(x, y), before.getMarks(x, y));
                }
            }
        }
    }

    /**
     * Find where a ground taken away ends: before the ground under it, even when its body touches it, as a trunk or a
     * cliff that stands on it does. The columns beside it tell where this ground is.
     * 
     * @param taken The surface taken.
     * @param kept {@code true} if one side is enough, {@code false} to need both.
     * @return The row under the last one taken.
     */
    private int findEnd(GroundScan.Found taken, boolean kept)
    {
        int left = -1;
        int right = -1;
        for (final GroundScan.Found found : scan.getFound())
        {
            if (found.y() < taken.y() - APART && found.y() > taken.end())
            {
                left = found.x() == taken.x() - 1 ? Math.max(left, found.y()) : left;
                right = found.x() == taken.x() + 1 ? Math.max(right, found.y()) : right;
            }
        }
        final int end = kept || left >= 0 && right >= 0 ? Math.max(left, right) : -1;
        return Math.max(taken.end(), end);
    }

    /**
     * Write the columns chosen.
     * 
     * @param map The map changed.
     * @param target The line.
     * @param placed The columns, {@code null} for none.
     * @param style The style: a ground is written over the others, a rope goes behind them.
     */
    private void write(GroundMap map, GroundTarget target, Placed[] placed, GroundStyle style)
    {
        for (int i = 0; placed != null && i < placed.length; i++)
        {
            final int x = target.x() + i;
            final int end = write(map, x, placed[i], style.hasSlope(0));
            if (placed[i].column().decorated() && target.tops()[i] == GroundTarget.CLEAN)
            {
                strip(map, style, x, placed[i]);
            }
            if (placed[i].column().bottom() == Bottom.FILLED && pairs.getInside() >= 0)
            {
                fill(map, x, end);
            }
        }
        for (int i = 0; placed != null && i < placed.length; i++)
        {
            open(map, target.x() + i, placed[i]);
        }
        walls.close(map, target.x(), target.x() + target.width());
    }

    /**
     * Tell whether a ground that exists has nothing on it.
     * 
     * @param x The column.
     * @param left Its height at the left.
     * @param right Its height at the right.
     * @return {@code true} if it is there and clean.
     */
    private boolean isClean(int x, int left, int right)
    {
        return scan.getFound()
                   .stream()
                   .anyMatch(found -> found.x() == x && found.left() == left && found.right() == right
                                      && rims.isClean(before, found));
    }

    /**
     * Tell whether the ground goes on beside a cell where it ended before.
     * 
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it does, at one of the two columns of each side.
     */
    private boolean isJoined(GroundMap map, int x, int y)
    {
        return IntStream.rangeClosed(-JOINED, JOINED)
                        .anyMatch(i -> before.get(x + i, y) == pairs.getOutside()
                                       && map.get(x + i, y) != pairs.getOutside());
    }

    /**
     * Take away what stands on a column drawn, when the surface is clean without it: it gets its usual rim.
     * 
     * @param map The map, updated.
     * @param style The style.
     * @param x The column.
     * @param placed What was drawn.
     */
    private void strip(GroundMap map, GroundStyle style, int x, Placed placed)
    {
        final int over = placed.column().over();
        final int y = placed.row() + 1;
        for (int row = y; row <= y + 1 && over != pairs.getOutside(); row++)
        {
            if (map.get(x, row) == over && pairs.isFitting(map.get(x, row - 1), pairs.getOutside(), true))
            {
                map.set(x, row, row == y ? style.getRim(placed.column().surface()) : pairs.getOutside(), 0);
            }
        }
    }

    /**
     * Take away the sides of a filled ground that the ground drawn now continues.
     * 
     * @param map The map, updated.
     * @param x The column.
     * @param placed What was drawn there.
     */
    private void open(GroundMap map, int x, Placed placed)
    {
        final boolean filled = placed.column().bottom() == Bottom.FILLED && pairs.getInside() >= 0;
        for (int y = placed.row() - 1; filled && y >= 0; y--)
        {
            if (isJoined(map, x, y) && map.get(x, y) == before.get(x, y) && pairs.isOpen(map.get(x, y))
                && map.get(x, y) != pairs.getOutside())
            {
                map.set(x, y, pairs.getInside(), 0);
            }
        }
    }

    /**
     * Write a column down to the ground under it.
     * 
     * @param map The map changed.
     * @param x The column of the map.
     * @param placed The column written.
     * @param over {@code true} to write over the grounds.
     * @return The row under the last one written.
     */
    private int write(GroundMap map, int x, Placed placed, boolean over)
    {
        final int base = placed.row() - GroundColumn.DOWN;
        int y = base + GroundColumn.ROWS - 1;
        while (y >= 0 && y >= base && !isOnGround(map, x, y, placed.row()))
        {
            final int value = placed.column().cells()[y - base];
            final boolean free = map.isIn(x, y) && map.get(x, y) == pairs.getOutside();
            final boolean behind = !over || y > placed.row() + 2;
            if (value != pairs.getOutside() && (free || !behind && !pairs.isInside(value)))
            {
                map.set(x, y, value, placed.column().marks()[y - base]);
            }
            y--;
        }
        return y;
    }

    /**
     * Fill a column down to the next ground.
     * 
     * @param map The map changed.
     * @param x The column of the map.
     * @param from The first row filled.
     */
    private void fill(GroundMap map, int x, int from)
    {
        for (int y = from; y >= 0 && map.get(x, y) == pairs.getOutside(); y--)
        {
            map.set(x, y, pairs.getInside(), 0);
        }
    }

    /**
     * Tell whether a column written down meets a ground that stays.
     * 
     * @param map The map changed.
     * @param x The column.
     * @param y The row.
     * @param row The row of the surface written.
     * @return {@code true} if the column ends over it.
     */
    private boolean isOnGround(GroundMap map, int x, int y, int row)
    {
        boolean met = false;
        for (final GroundScan.Found found : scan.getFound())
        {
            met |= found.x() == x && found.y() == y && y < row - APART && map.get(x, y) == before.get(x, y);
        }
        return met;
    }
}
