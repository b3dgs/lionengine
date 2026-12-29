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

import com.b3dgs.lionengine.Configuration;

/**
 * A rectangle read from a file of pages, in pixels of the logical frame.
 *
 * @param x The left edge.
 * @param y The top edge.
 * @param width The width (at least {@code 1}).
 * @param height The height (at least {@code 1}).
 */
record PageBox(int x, int y, int width, int height)
{
    /**
     * Reads a rectangle.
     *
     * @param entry The object, {@code null} for none.
     * @return The rectangle, {@code null} for none.
     */
    static PageBox read(Configuration entry)
    {
        PageBox box = null;
        if (entry != null)
        {
            box = new PageBox(BoxSchema.BOX_X.readInt(entry),
                              BoxSchema.BOX_Y.readInt(entry),
                              BoxSchema.BOX_WIDTH.readInt(entry),
                              BoxSchema.BOX_HEIGHT.readInt(entry));
        }
        return box;
    }
}
