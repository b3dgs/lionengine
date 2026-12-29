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

import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The schema of a rectangle in a file of pages, and the names of its members.
 */
final class BoxSchema
{
    /** Name of a left edge. */
    static final String X = "x";
    /** Name of a top edge. */
    static final String Y = "y";
    /** Name of a width. */
    static final String WIDTH = "width";
    /** Name of a height. */
    static final String HEIGHT = "height";

    /** A rectangle. */
    static final Schema BOX = new Schema();
    /** The left edge of a rectangle. */
    static final Parameter<Integer> BOX_X = BOX.integer(X)
                                               .description("Left edge, from the left of the frame.")
                                               .unit(Unit.PIXELS)
                                               .required();
    /** The top edge of a rectangle. */
    static final Parameter<Integer> BOX_Y = BOX.integer(Y)
                                               .description("Top edge, from the top of the frame.")
                                               .unit(Unit.PIXELS)
                                               .required();
    /** The width of a rectangle. */
    static final Parameter<Integer> BOX_WIDTH = BOX.integer(WIDTH)
                                                   .description("Width.")
                                                   .unit(Unit.PIXELS)
                                                   .min(1)
                                                   .required();
    /** The height of a rectangle. */
    static final Parameter<Integer> BOX_HEIGHT = BOX.integer(HEIGHT)
                                                    .description("Height.")
                                                    .unit(Unit.PIXELS)
                                                    .min(1)
                                                    .required();

    /**
     * Private constructor.
     */
    private BoxSchema()
    {
        throw new UnsupportedOperationException();
    }
}
