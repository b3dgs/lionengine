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
package com.b3dgs.lionengine.ui.file;

import com.b3dgs.lionengine.ui.ListRows;

/**
 * The rows of a list in a draft, numbered from one.
 */
final class DraftRows implements ListRows
{
    /** Number of rows, so that a list of a usual height scrolls. */
    static final int COUNT = 20;
    /** Start of a row. */
    private static final String ROW = "Row ";

    /**
     * Creates the rows.
     *
     * @return The rows.
     */
    static ListRows create()
    {
        return new DraftRows();
    }

    /**
     * Creates the rows.
     */
    private DraftRows()
    {
        super();
    }

    @Override
    public int size()
    {
        return COUNT;
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append(ROW).append(index + 1);
    }
}
