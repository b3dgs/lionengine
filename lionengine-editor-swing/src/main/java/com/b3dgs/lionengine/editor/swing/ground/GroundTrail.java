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
 * Turns a drag of the mouse into a line the style can draw: a floor, or one of its slopes from an end to the other. The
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
     * Describe the slopes of a style.
     * 
     * @param style The style.
     * @return Their names with the sides they go up to, for a person.
     */
    static String describe(GroundStyle style)
    {
        final List<String> names = new ArrayList<>();
        for (final int slope : new int[]
        {
            GENTLE, EVEN, GroundScan.STEEP
        })
        {
            if (style.hasSlope(slope) || style.hasSlope(-slope))
            {
                names.add(getName(slope) + getSides(style, slope));
            }
        }
        final String floors = style.hasSlope(0) ? "floors" : "";
        if (names.isEmpty())
        {
            return floors + " only";
        }
        return (floors.isEmpty() ? "slopes " : "floors, slopes ") + String.join(", ", names);
    }

    /**
     * Get the sides a slope of a style goes up to.
     * 
     * @param style The style.
     * @param slope The half tiles a column goes up.
     * @return The side for a person, empty for both.
     */
    private static String getSides(GroundStyle style, int slope)
    {
        final String sides;
        if (!style.hasSlope(-slope))
        {
            sides = " (up to the right)";
        }
        else if (!style.hasSlope(slope))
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

    /** The style. */
    private final GroundStyle style;
    /** The brush, which knows the grounds of the map. */
    private final GroundBrush brush;
    /** The size of the map in columns. */
    private final int width;
    /** The height of the map, half tiles. */
    private final int height;

    /**
     * Create the trail.
     * 
     * @param style The style.
     * @param brush The brush over the map.
     * @param map The map.
     */
    GroundTrail(GroundStyle style, GroundBrush brush, GroundMap map)
    {
        super();
        this.style = style;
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
     *         start, {@code null} if no slope of the style goes there.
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
            for (final Integer slope : getSlopes())
            {
                final double rise = way * slope.intValue() / (double) HALVES;
                final double columns = (across + up * rise) / (1.0 + rise * rise);
                final double away = Math.hypot(columns - across, columns * rise - up);
                final GroundStroke stroke = away < nearest ? cut(x, y, way * columns, slope.intValue()) : null;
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
     * Get the slopes the style draws.
     * 
     * @return The half tiles a column goes up, a floor first.
     */
    private List<Integer> getSlopes()
    {
        final List<Integer> slopes = new ArrayList<>();
        if (style.hasSlope(0))
        {
            slopes.add(Integer.valueOf(0));
        }
        slopes.addAll(style.getSlopes());
        return slopes;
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
