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
package com.b3dgs.lionengine.editor;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An object of a Tiled map or an entity of an LDtk level, as the loader of the engine gives it, for an importer
 * (level-format.md, "Import of Tiled and LDtk"): a {@link com.b3dgs.lionengine.tilemap.TiledObject} or a
 * {@link com.b3dgs.lionengine.tilemap.LdtkEntity}.
 *
 * <p>
 * Units: cells of the source map, from its bottom-left corner, Y up; a point has a size of {@code 0}.
 * </p>
 *
 * @param type The Tiled type or the LDtk entity identifier, empty if none.
 * @param name The Tiled name, empty if none (an LDtk entity has none).
 * @param x The left edge, in cells.
 * @param y The bottom edge, in cells, Y up.
 * @param width The width, in cells, zero or positive.
 * @param height The height, in cells, zero or positive.
 * @param properties The custom properties or the fields that are not arrays, their values as text, in their order.
 * @param arrays The array fields of an LDtk entity, the text of each element in order; empty for a Tiled object.
 * @param references The names of the fields that name another entity of the level (an LDtk {@code EntityRef}).
 */
record SourceObject(String type,
                    String name,
                    double x,
                    double y,
                    double width,
                    double height,
                    Map<String, String> properties,
                    Map<String, List<String>> arrays,
                    Set<String> references)
{
    /**
     * Returns the center of the object on X.
     *
     * @return The center, in cells.
     */
    double centerX()
    {
        return x + width / 2.0;
    }

    /**
     * Returns the center of the object on Y.
     *
     * @return The center, in cells, Y up.
     */
    double centerY()
    {
        return y + height / 2.0;
    }

    /**
     * Tells whether the object has an area.
     *
     * @return {@code true} if its width and its height are positive, {@code false} for a point.
     */
    boolean hasArea()
    {
        return width > 0.0 && height > 0.0;
    }
}
