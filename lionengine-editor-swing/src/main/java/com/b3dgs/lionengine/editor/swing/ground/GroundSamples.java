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
    private static final int FLOOR = 16;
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
                  .filter(thing -> stands.stream().anyMatch(stand -> stand.isPlaceable(thing)))
                  .toList();
    }
}
