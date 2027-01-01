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

import java.util.NavigableMap;
import java.util.TreeMap;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.swing.GameToolPress;

/**
 * The line that the hand draws for a skyline: the last height over each column crossed.
 */
final class SkylineHand
{
    /** The map before it. */
    private final GroundMap map;
    /** The brush. */
    private final SkylineBrush brush;
    /** The heights by column. */
    private final NavigableMap<Integer, Integer> heights = new TreeMap<>();
    /** The last column crossed. */
    private int column;
    /** The height there. */
    private double height;
    /** What the line gives, {@code null} until it is asked. */
    private GroundMap after;
    /** {@code true} if it was asked to erase. */
    private boolean erased;

    /**
     * Start a line.
     * 
     * @param set What the maps teach, with a skyline.
     * @param map The map.
     * @param press The pointer.
     */
    SkylineHand(GroundSet set, GroundMap map, GameToolPress press)
    {
        super();
        this.map = map;
        brush = new SkylineBrush(set.pairs(), set.skyline(), map);
        column = (int) Math.floor(press.x());
        height = press.y();
        put(column, height);
    }

    /**
     * Continue the line.
     * 
     * @param press The pointer.
     */
    void follow(GameToolPress press)
    {
        final int to = (int) Math.floor(press.x());
        final int count = Math.abs(to - column);
        final int way = Integer.signum(to - column);
        for (int i = 1; i <= count; i++)
        {
            put(column + way * i, height + (press.y() - height) * i / count);
        }
        if (count == 0)
        {
            put(to, press.y());
        }
        column = to;
        height = press.y();
    }

    /**
     * Set the height over a column.
     * 
     * @param x The column.
     * @param y The height.
     */
    private void put(int x, double y)
    {
        if (x >= 0 && x < map.getWidth())
        {
            final Integer row = Integer.valueOf(Math.clamp(Math.round(y), 1, map.getHeight()));
            if (!row.equals(heights.put(Integer.valueOf(x), row)))
            {
                after = null;
            }
        }
    }

    /**
     * Get the map before the line.
     * 
     * @return The map.
     */
    GroundMap getBefore()
    {
        return map;
    }

    /**
     * Get what the line gives.
     * 
     * @param erasing {@code true} to erase the columns crossed.
     * @param seed The seed of the choice among columns as good.
     * @return The map with it.
     */
    GroundMap getAfter(boolean erasing, long seed)
    {
        if (after == null || erased != erasing)
        {
            erased = erasing;
            after = draw(erasing, seed);
        }
        return after;
    }

    /**
     * Draw the line.
     * 
     * @param erasing {@code true} to erase the columns crossed.
     * @param seed The seed of the choice among columns as good.
     * @return The map with it.
     */
    GroundMap draw(boolean erasing, long seed)
    {
        GroundMap drawn = map;
        if (!heights.isEmpty())
        {
            final int first = heights.firstKey().intValue();
            final int[] tops = new int[heights.lastKey().intValue() - first + 1];
            for (int i = 0; i < tops.length; i++)
            {
                tops[i] = erasing ? 0 : heights.floorEntry(Integer.valueOf(first + i)).getValue().intValue();
            }
            drawn = brush.draw(first, tops, seed);
        }
        return drawn;
    }

    /**
     * Draw the line itself.
     * 
     * @param pen The pen, its color set.
     */
    void draw(LevelPen pen)
    {
        heights.forEach((x, y) -> pen.line(x.intValue(), y.intValue(), x.intValue() + 1.0, y.intValue()));
    }
}
