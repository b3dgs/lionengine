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
package com.b3dgs.lionengine.editor.view;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The parts of the model of a level a {@link LevelPreview} reads (ADR-0387): its objects in the order of the level, the
 * one of the builder of the engine, and the level of its objects of files only, which the view builds.
 */
final class LevelParts
{
    /**
     * Lists the objects of a level.
     *
     * @param level The level.
     * @return The objects of its object layers, from its bottom layer, each layer in its order; a new list.
     */
    static List<LevelObject> objects(Level level)
    {
        final List<LevelObject> objects = new ArrayList<>();
        final List<LevelLayer> layers = level.layers();
        final int count = layers.size();
        for (int i = 0; i < count; i++)
        {
            if (layers.get(i) instanceof final ObjectLayer layer)
            {
                objects.addAll(layer.objects());
            }
        }
        return objects;
    }

    /**
     * Returns the level of the objects of files of a level: what the view builds, an object of a registry id never
     * being created in the view.
     *
     * @param level The level.
     * @return Its object layers, each with its objects of files only and no shape, of the size of the level.
     */
    static Level files(Level level)
    {
        final List<LevelLayer> layers = level.layers();
        final int count = layers.size();
        final List<LevelLayer> kept = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            if (layers.get(i) instanceof final ObjectLayer layer)
            {
                kept.add(new ObjectLayer(layer.name(), files(layer.objects()), List.of()));
            }
        }
        return new Level(level.width(), level.height(), level.tileSize(), kept, null, null);
    }

    /**
     * Keeps the objects of files of a list.
     *
     * @param objects The objects of a layer.
     * @return Its objects of files, in their order.
     */
    private static List<LevelObject> files(List<LevelObject> objects)
    {
        final int count = objects.size();
        final List<LevelObject> files = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final LevelObject object = objects.get(i);
            if (object.file() != null)
            {
                files.add(object);
            }
        }
        return files;
    }

    /**
     * Private constructor.
     */
    private LevelParts()
    {
        throw new UnsupportedOperationException();
    }
}
