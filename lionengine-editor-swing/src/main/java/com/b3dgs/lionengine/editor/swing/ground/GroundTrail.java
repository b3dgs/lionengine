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
import java.util.stream.IntStream;

/**
 * Turns a drag of the mouse into a line a ground can draw: a floor, or one of its slopes from an end to the other. The
 * maps of the game hold three of them: two columns for a tile up (2x y), a column for a tile (x y) and a column for
 * two tiles, the slide (x 2y).
 */
final class GroundTrail
{
    /** How far from a slope the pointer can be near the start, tiles. */
    private static final double NEAR = 0.8;
    /** How far it can be further away, for each tile of length. */
    private static final double SPREAD = 0.13;
    /** Half tiles in a tile. */
    private static final int HALVES = 2;
    /** The half tiles a column of the gentlest slope goes up. */
    private static final int GENTLE = 1;
    /** Those of the slope as wide as high. */
    private static final int EVEN = 2;

    /**
     * Describe the slopes of a ground.
     * 
     * @param styles Its styles.
     * @return Their names with the sides they go up to, for a person.
     */
    static String describe(List<GroundStyle> styles)
    {
        final List<String> names = new ArrayList<>();
        for (final int slope : new int[]
        {
            GENTLE, EVEN, GroundScan.STEEP
        })
        {
            if (hasSlope(styles, slope) || hasSlope(styles, -slope))
            {
                names.add(getName(slope) + getSides(styles, slope));
            }
        }
        final String floors = hasSlope(styles, 0) ? "floors" : "";
        if (names.isEmpty())
        {
            return floors + " only";
        }
        return (floors.isEmpty() ? "slopes " : "floors, slopes ") + String.join(", ", names);
    }

    /**
     * Tell whether a ground has a slope.
     * 
     * @param styles Its styles.
     * @param slope The half tiles a column goes up.
     * @return {@code true} if one of them has.
     */
    private static boolean hasSlope(List<GroundStyle> styles, int slope)
    {
        return styles.stream().anyMatch(style -> style.hasSlope(slope));
    }

    /**
     * Get the sides a slope of a ground goes up to.
     * 
     * @param styles Its styles.
     * @param slope The half tiles a column goes up.
     * @return The side for a person, empty for both.
     */
    private static String getSides(List<GroundStyle> styles, int slope)
    {
        final String sides;
        if (!hasSlope(styles, -slope))
        {
            sides = " (up to the right)";
        }
        else if (!hasSlope(styles, slope))
        {
            sides = " (up to the left)";
        }
        else
        {
            sides = "";
        }
        return sides;
    }

    /**
     * Get the name of a slope.
     * 
     * @param slope The half tiles a column goes up.
     * @return Its columns and its rows.
     */
    private static String getName(int slope)
    {
        return switch (slope)
        {
            case GENTLE -> "2x y";
            case EVEN -> "x y";
            default -> "x 2y";
        };
    }

    /** The styles of the ground. */
    private final List<GroundStyle> styles;
    /** The brush, which knows the grounds of the map. */
    private final GroundBrush brush;
    /** The size of the map in columns. */
    private final int width;
    /** The height of the map, half tiles. */
    private final int height;

    /**
     * Create the trail.
     * 
     * @param styles The styles of the ground.
     * @param brush The brush over the map.
     * @param map The map.
     */
    GroundTrail(List<GroundStyle> styles, GroundBrush brush, GroundMap map)
    {
        super();
        this.styles = styles;
        this.brush = brush;
        width = map.getWidth();
        height = map.getHeight() * HALVES;
    }

    /**
     * Get the line of a drag.
     * 
     * @param x The side of a column where it starts.
     * @param y The height where it starts, half tiles.
     * @param toX The pointer, columns.
     * @param toY The pointer, tiles.
     * @return The line with the slope of the style nearest to the drag, one of no width while the pointer is at the
     *         start, {@code null} if no slope of the ground goes there.
     */
    GroundStroke find(int x, int y, double toX, double toY)
    {
        final int way = toX < x ? -1 : 1;
        final double across = Math.abs(toX - x);
        final double up = toY - y / (double) HALVES;
        final double length = Math.hypot(across, up);
        GroundStroke best = new GroundStroke(x, y, x, y);
        if (length >= NEAR)
        {
            best = null;
            double nearest = NEAR + SPREAD * length;
            for (final int slope : getSlopes())
            {
                final double rise = way * slope / (double) HALVES;
                final double columns = (across + up * rise) / (1.0 + rise * rise);
                final double away = Math.hypot(columns - across, columns * rise - up);
                final GroundStroke stroke = away < nearest ? cut(x, y, way * columns, slope) : null;
                if (stroke != null)
                {
                    nearest = away;
                    best = stroke;
                }
            }
        }
        return best;
    }

    /**
     * Tell whether a place is in the map.
     * 
     * @param x The side of a column.
     * @param y The height.
     * @return {@code true} if in the map.
     */
    private boolean isIn(int x, int y)
    {
        return x >= 0 && x <= width && y >= 0 && y <= height;
    }

    /**
     * Get the slopes the ground has.
     * 
     * @return The half tiles a column goes up, a floor first.
     */
    private int[] getSlopes()
    {
        final IntStream floor = IntStream.of(0).filter(slope -> hasSlope(styles, slope));
        return IntStream.concat(floor,
                                styles.stream()
                                      .flatMap(style -> style.getSlopes().stream())
                                      .mapToInt(Integer::intValue))
                        .toArray();
    }

    /**
     * Get the style that draws a line.
     * 
     * @param styles The styles of a ground.
     * @param stroke The line.
     * @return The one that has its slope, the first one for none.
     */
    static GroundStyle getStyle(List<GroundStyle> styles, GroundStroke stroke)
    {
        return styles.stream().filter(style -> style.hasSlope(stroke.slope())).findFirst().orElse(styles.getFirst());
    }

    /**
     * Cut a line where it can end: where the maps end this slope, in the map, on a ground if there is one beside. A
     * line that starts in the open moves by half a tile when its slope needs it.
     * 
     * @param x The side of a column where it starts.
     * @param start The height where it starts.
     * @param columns The columns wanted, negative to the left.
     * @param slope The half tiles a column goes up, from the left to the right.
     * @return The line, {@code null} if it ends nowhere.
     */
    private GroundStroke cut(int x, int start, double columns, int slope)
    {
        final GroundStyle style = getStyle(styles, new GroundStroke(x, start, x + 1, start + slope));
        final int y = brush.isGround(x, start) || style.isEnd(slope, start) ? start : start - 1;
        GroundStroke best = null;
        double nearest = Double.POSITIVE_INFINITY;
        final int wanted = (int) Math.rint(columns);
        for (int i = wanted - 1; i <= wanted + 1; i++)
        {
            final int toX = x + i;
            final int toY = y + i * slope;
            if (i * columns > 0.0 && isIn(toX, toY) && style.isEnd(slope, toY))
            {
                final double away = Math.abs(i - columns) - (slope != 0 && brush.isGround(toX, toY) ? 1.0 : 0.0);
                if (away < nearest)
                {
                    nearest = away;
                    best = new GroundStroke(x, y, toX, toY);
                }
            }
        }
        return best;
    }
}
