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
package com.b3dgs.lionengine.ui;

/**
 * A source of rows {@code ROW0}, {@code ROW1}, ... whose number the test changes.
 */
final class Rows implements ListRows
{
    /** Text before the index of a row. */
    static final String PREFIX = "ROW";

    /** The number of rows. */
    private int count;

    /**
     * Creates a source.
     *
     * @param count The number of rows.
     */
    Rows(int count)
    {
        super();

        this.count = count;
    }

    /**
     * Sets the number of rows.
     *
     * @param count The number of rows.
     */
    void setCount(int count)
    {
        this.count = count;
    }

    @Override
    public int size()
    {
        return count;
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append(PREFIX).append(index);
    }
}
