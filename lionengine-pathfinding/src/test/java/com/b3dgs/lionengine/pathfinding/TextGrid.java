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
package com.b3dgs.lionengine.pathfinding;

/**
 * A grid written as text for the tests: one string per row, the first string being row {@code 0}; {@code #} is a wall,
 * every other character is passable.
 */
final class TextGrid implements PathGrid
{
    /** Rows. */
    private final String[] rows;

    /**
     * Creates the grid.
     *
     * @param rows The rows, of the same length, none empty.
     */
    TextGrid(String... rows)
    {
        super();

        this.rows = rows.clone();
    }

    @Override
    public int getWidth()
    {
        return rows[0].length();
    }

    @Override
    public int getHeight()
    {
        return rows.length;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return rows[y].charAt(x) != '#';
    }
}
