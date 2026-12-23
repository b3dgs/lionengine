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
package com.b3dgs.lionengine.editor.view.level;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * An object or a shape of an object layer of a level, by its indexes, as the groups of a level document name it
 * (level-format.md "The level tab", ADR-0391): the selection of the level tab.
 *
 * @param layer The index of the object layer in the level, from the bottom.
 * @param shape {@code true} for a shape, {@code false} for an object.
 * @param index The index of the object or of the shape in its layer.
 * @since 11.0.0
 */
public record LevelItem(int layer, boolean shape, int index)
{
    /**
     * Returns the object layer of the item in a level.
     *
     * @param level The level, {@code null} for none.
     * @return The layer, {@code null} if the level has no object layer at the index of the item.
     */
    public ObjectLayer getLayer(Level level)
    {
        ObjectLayer found = null;
        if (level != null && layer < level.layers().size() && level.layers().get(layer) instanceof final ObjectLayer o)
        {
            found = o;
        }
        return found;
    }

    /**
     * Returns the object of the item in a level.
     *
     * @param level The level, {@code null} for none.
     * @return The object, {@code null} for a shape or an index the level does not hold.
     */
    public LevelObject getObject(Level level)
    {
        final ObjectLayer objects = getLayer(level);
        return shape || objects == null || index >= objects.objects().size() ? null : objects.objects().get(index);
    }

    /**
     * Returns the shape of the item in a level.
     *
     * @param level The level, {@code null} for none.
     * @return The shape, {@code null} for an object or an index the level does not hold.
     */
    public LevelShape getShape(Level level)
    {
        final ObjectLayer objects = getLayer(level);
        return !shape || objects == null || index >= objects.shapes().size() ? null : objects.shapes().get(index);
    }

    /**
     * Tells whether a level holds the item.
     *
     * @param level The level, {@code null} for none.
     * @return {@code true} if the level has its object or its shape.
     */
    public boolean isIn(Level level)
    {
        return getObject(level) != null || getShape(level) != null;
    }
}
