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

import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * An entry, a checkpoint or an exit of a level selected in the level tab (REQ-EDIT-015, ADR-0436), by its kind, its
 * layer and its index in the list of its kind.
 *
 * @param kind The kind: {@link LevelTool#ENTRY}, {@link LevelTool#CHECKPOINT} or {@link LevelTool#EXIT}.
 * @param layer The index of its object layer.
 * @param index Its index in the list of its kind of the layer.
 * @since 11.0.0
 */
public record PlaceItem(LevelTool kind, int layer, int index)
{
    /**
     * Returns the object layer of the item in a level.
     *
     * @param level The level, may be {@code null}.
     * @return The layer, {@code null} if the level has no such object layer.
     */
    public ObjectLayer getLayer(Level level)
    {
        ObjectLayer found = null;
        if (level != null && layer >= 0 && layer < level.layers().size()
            && level.layers().get(layer) instanceof final ObjectLayer objects)
        {
            found = objects;
        }
        return found;
    }

    /**
     * Returns the entry of the item in a level.
     *
     * @param level The level, may be {@code null}.
     * @return The entry, {@code null} if the item is not an entry of the level.
     */
    public LevelEntry getEntry(Level level)
    {
        final ObjectLayer objects = getLayer(level);
        return kind == LevelTool.ENTRY && objects != null ? get(objects.entries()) : null;
    }

    /**
     * Returns the checkpoint of the item in a level.
     *
     * @param level The level, may be {@code null}.
     * @return The checkpoint, {@code null} if the item is not a checkpoint of the level.
     */
    public LevelCheckpoint getCheckpoint(Level level)
    {
        final ObjectLayer objects = getLayer(level);
        return kind == LevelTool.CHECKPOINT && objects != null ? get(objects.checkpoints()) : null;
    }

    /**
     * Returns the exit of the item in a level.
     *
     * @param level The level, may be {@code null}.
     * @return The exit, {@code null} if the item is not an exit of the level.
     */
    public LevelExit getExit(Level level)
    {
        final ObjectLayer objects = getLayer(level);
        return kind == LevelTool.EXIT && objects != null ? get(objects.exits()) : null;
    }

    /**
     * Tells whether the item is still in a level.
     *
     * @param level The level, may be {@code null}.
     * @return {@code true} if the level has an element of its kind at its place.
     */
    public boolean exists(Level level)
    {
        return getEntry(level) != null || getCheckpoint(level) != null || getExit(level) != null;
    }

    /**
     * Returns the area that outlines the item in a level: the area of a checkpoint or an exit, a square of half a tile
     * centered on the point of an entry.
     *
     * @param level The level, may be {@code null}.
     * @return The area, in meters; {@code null} if the level has no such element.
     */
    public LevelArea getArea(Level level)
    {
        LevelArea area = null;
        final LevelEntry entry = getEntry(level);
        final LevelCheckpoint checkpoint = getCheckpoint(level);
        final LevelExit exit = getExit(level);
        if (entry != null)
        {
            final double half = level.tileSize() / 2.0;
            area = new LevelArea(entry.x() - half / 2.0, entry.y() - half / 2.0, half, half);
        }
        else if (checkpoint != null)
        {
            area = checkpoint.area();
        }
        else if (exit != null)
        {
            area = exit.area();
        }
        return area;
    }

    /**
     * Returns the element of the item in a list.
     *
     * @param <T> The type of the elements.
     * @param list The list of its kind.
     * @return The element, {@code null} outside the list.
     */
    private <T> T get(List<T> list)
    {
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }
}
