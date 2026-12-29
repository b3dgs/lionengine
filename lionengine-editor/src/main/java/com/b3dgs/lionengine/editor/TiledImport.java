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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * Reads a Tiled map for an import with the loader of the engine, {@link TiledMapLoader#loadLayers(SheetGroup,
 * ResourceKey)} (level-format.md, "Import of Tiled and LDtk"): what it refuses stays refused, with its message
 * (polygons, polylines, texts and rotations among them).
 */
final class TiledImport
{
    /**
     * Reads a map.
     *
     * @param resources The resources of the map.
     * @param key The key of the map, a {@code .tmj} file.
     * @param group The sheet group receiving the sheets of its tilesets.
     * @return The tile map and the name of each tile layer, and the objects of the object layers.
     * @throws com.b3dgs.lionengine.DefinitionException If the loader refuses the map.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, a tileset or an image is missing.
     */
    static SourceLevel read(Resources resources, ResourceKey key, SheetGroup group)
    {
        final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, key);
        final List<TiledObject> objects = loaded.objects();
        final int count = objects.size();
        final List<SourceObject> read = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final TiledObject object = objects.get(i);
            read.add(new SourceObject(object.type(),
                                      object.name(),
                                      object.x(),
                                      object.y(),
                                      object.width(),
                                      object.height(),
                                      object.properties(),
                                      Map.of(),
                                      Set.of()));
        }
        return new SourceLevel(loaded.layers().getNames(),
                               loaded.layers().getMaps(),
                               loaded.views().isEmpty() ? null : loaded.views().get(0).getLayout(),
                               loaded.heights(),
                               Collections.unmodifiableList(read));
    }

    /**
     * Private constructor.
     */
    private TiledImport()
    {
        throw new UnsupportedOperationException();
    }
}
