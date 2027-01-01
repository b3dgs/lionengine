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

/**
 * A whole column of a map.
 * 
 * @param values Its values, from the bottom.
 * @param marks Its marks.
 * @param top The row over its highest cell drawn, 0 for an empty one.
 * @param bottom The row of its lowest cell drawn: 0 for one that goes out of the map.
 */
record SkylineColumn(int[] values, int[] marks, int top, int bottom)
{
    /** The rows a picture needs to be known again. */
    private static final int LOOK = 2;

    /**
     * Create a column.
     * 
     * @param pairs The pairs, which know the value of what is empty.
     * @param values The values.
     * @param marks The marks.
     * @return The column.
     */
    static SkylineColumn of(GroundPairs pairs, int[] values, int[] marks)
    {
        int top = 0;
        int bottom = values.length;
        for (int y = 0; y < values.length; y++)
        {
            if (values[y] != pairs.getOutside())
            {
                top = y + 1;
                bottom = Math.min(bottom, y);
            }
        }
        return new SkylineColumn(values, marks, top, bottom);
    }

    /**
     * Read a column of a map.
     * 
     * @param pairs The pairs.
     * @param map The map.
     * @param x The column.
     * @param high The rows wanted.
     * @return The column.
     */
    static SkylineColumn of(GroundPairs pairs, GroundMap map, int x, int high)
    {
        final int[] values = new int[high];
        final int[] marks = new int[high];
        for (int y = 0; y < high; y++)
        {
            values[y] = map.isIn(x, y) ? map.get(x, y) : pairs.getOutside();
            marks[y] = map.isIn(x, y) ? map.getMarks(x, y) : 0;
        }
        return of(pairs, values, marks);
    }

    /**
     * Tell whether another column has the same values.
     * 
     * @param other The column.
     * @return {@code true} if it does.
     */
    boolean isSame(SkylineColumn other)
    {
        return Arrays.equals(values, other.values);
    }

    /**
     * Tell whether the column shows the same picture as another one, drawn lower in the map.
     * 
     * @param other The other column.
     * @return {@code true} if it does.
     */
    boolean isLower(SkylineColumn other)
    {
        final int down = other.top - top;
        boolean same = bottom == 0 && top >= LOOK && down >= 0;
        for (int y = 0; y < top && same; y++)
        {
            same = values[y] == other.values[y + down];
        }
        return same;
    }

    /**
     * Tell whether the column may be drawn higher or lower: one that goes out of the map at the bottom only goes
     * down, another one stays whole.
     * 
     * @param up The rows up.
     * @param height The rows of the map.
     * @return {@code true} if it may.
     */
    boolean isMovable(int up, int height)
    {
        final boolean whole = bottom > 0 ? bottom + up >= 0 : up <= 0 && top + up > 0;
        return top == 0 ? up == 0 : whole && top + up <= height;
    }

    /**
     * Get the value at a row of the map.
     * 
     * @param row The row.
     * @param up The rows the column is moved up.
     * @return The value, the one of the empty top out of the column.
     */
    int getValue(int row, int up)
    {
        return row - up < 0 || row - up >= values.length ? values[values.length - 1] : values[row - up];
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final SkylineColumn other && isSame(other) && Arrays.equals(marks, other.marks);
    }

    @Override
    public int hashCode()
    {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString()
    {
        return Arrays.toString(values);
    }
}
