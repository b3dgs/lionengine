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
import java.util.List;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;
import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Foot;

/**
 * Grounds drawn with each style, every slope between two floors, to know what stands on the grounds of the brush.
 */
final class GroundSamples
{
    /** The columns of a map. */
    private static final int WIDTH = 120;
    /** Its rows. */
    private static final int HEIGHT = 40;
    /** The columns around the ground. */
    private static final int SIDE = 2;
    /** The columns of a floor. */
    private static final int FLOOR = 26;
    /** The columns of a slope. */
    private static final int SLOPE = 8;
    /** The lowest height of a ground, half tiles. */
    private static final int LOW = 14;
    /** The highest one. */
    private static final int HIGH = 56;

    /** What the maps teach. */
    private final GroundSet set;
    /** What stands on each map. */
    private final List<GroundStand> stands = new ArrayList<>();

    /**
     * Draw the samples.
     * 
     * @param set What the maps teach.
     */
    GroundSamples(GroundSet set)
    {
        super();
        this.set = set;
        if (!set.things().isEmpty())
        {
            set.getStyles().forEach(style -> stands.add(new GroundStand(set, draw(style))));
        }
    }

    /**
     * Draw the ground of a style.
     * 
     * @param style The style.
     * @return The map.
     */
    private GroundMap draw(GroundStyle style)
    {
        GroundMap map = new GroundMap(WIDTH, HEIGHT, set.pairs().getOutside());
        final GroundOptions options = new GroundOptions(style.isFilled(), 1);
        int x = SIDE;
        int y = HEIGHT;
        for (final int slope : getLine(style))
        {
            final int width = slope == 0 ? FLOOR : Math.max(1, SLOPE / Math.abs(slope));
            if (y + slope * width < LOW || y + slope * width > HIGH)
            {
                y = slope < 0 ? HIGH : LOW;
                x += SIDE;
            }
            if (x + width < WIDTH)
            {
                final int start = style.isEnd(slope, y) ? y : y - 1;
                y = start + slope * width;
                map = new GroundBrush(set.pairs(), set.walls(), set.rims(), map).draw(style,
                                                                                      new GroundStroke(x,
                                                                                                       start,
                                                                                                       x + width,
                                                                                                       y),
                                                                                      options);
                x += width;
            }
        }
        return map;
    }

    /**
     * Get the slopes of a style, each between two floors when it has any.
     * 
     * @param style The style.
     * @return The slopes, half tiles for each column.
     */
    private static List<Integer> getLine(GroundStyle style)
    {
        final Integer floor = Integer.valueOf(0);
        final List<Integer> line = new ArrayList<>();
        if (style.hasSlope(0))
        {
            line.add(floor);
        }
        for (final Integer slope : style.getSlopes())
        {
            line.add(slope);
            if (style.hasSlope(0))
            {
                line.add(floor);
            }
        }
        return line;
    }

    /**
     * Get the things that stand on the grounds of the brush.
     * 
     * @return The things, in the order of the set.
     */
    List<GroundThing> getPlaceable()
    {
        return set.things()
                  .stream()
                  .filter(thing -> isMet(thing, 0) && isMet(thing, 1))
                  .filter(thing -> stands.stream().anyMatch(stand -> stand.isPlaceable(thing)))
                  .toList();
    }

    /**
     * Tell whether a clean ground goes on beside a thing: nothing does beside a piece of a larger one.
     * 
     * @param thing The thing.
     * @param side 0 for its left side, 1 for its right one.
     * @return {@code true} if the maps show a column without anything on it that fits its side.
     */
    private boolean isMet(GroundThing thing, int side)
    {
        final Foot foot = side == 0 ? thing.feet().getFirst() : thing.feet().getLast();
        final List<Cell> cells = thing.cells()
                                      .stream()
                                      .filter(cell -> cell.x() == foot.x() && cell.y() <= foot.y() + 1)
                                      .toList();
        return set.getStyles()
                  .stream()
                  .flatMap(GroundStyle::stream)
                  .filter(column -> !column.decorated())
                  .anyMatch(column -> cells.stream().allMatch(cell -> isFitting(column, cell, foot, side)));
    }

    /**
     * Tell whether a column of ground fits a cell beside it.
     * 
     * @param column The column.
     * @param cell The cell.
     * @param foot The surface at this cell.
     * @param side 0 for a column at the left of the cell, 1 for one at its right.
     * @return {@code true} if it does.
     */
    private boolean isFitting(GroundColumn column, Cell cell, Foot foot, int side)
    {
        final int shift = side == 0 ? foot.left() - column.right() : foot.right() - column.left();
        final int value = column.cells()[GroundColumn.DOWN + cell.y() - Math.floorDiv(shift, 2)];
        return Math.floorMod(shift, 2) == 0
               && set.pairs().isFitting(side == 0 ? value : cell.value(), side == 0 ? cell.value() : value, false);
    }
}
