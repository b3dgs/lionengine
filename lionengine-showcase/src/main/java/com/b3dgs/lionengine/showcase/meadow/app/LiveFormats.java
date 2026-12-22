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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.util.List;

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.WaterLoader;

/**
 * The edit formats of the files the in-game editor of Fox Hop opens ({@link LiveFiles}).
 */
final class LiveFormats
{
    /**
     * Creates the edit formats of the files: the particle files, the background file, the water file and the object
     * definition files, each checked by the engine reader of its format.
     *
     * @param registry The trait factories of the definition files.
     * @return The formats.
     */
    static List<EditFormat> create(TraitFactoryRegistry registry)
    {
        return List.of(new EditFormat(ParticleLoader.FORMAT,
                                      ParticleLoader.getSchema(),
                                      (root, files, key) -> new ParticleLoader(files).load(key)),
                       new EditFormat(BackgroundLoader.FORMAT,
                                      BackgroundLoader.getSchema(),
                                      (root, files, key) -> new BackgroundLoader(files).load(key)),
                       new EditFormat(WaterLoader.FORMAT,
                                      WaterLoader.getSchema(),
                                      (root, files, key) -> new WaterLoader(files).load(key)),
                       new EditFormat(ObjectDefinition.FORMAT,
                                      ObjectDefinition.getSchema(),
                                      (root, files, key) -> ObjectDefinition.read(root, registry)));
    }

    /**
     * Private constructor.
     */
    private LiveFormats()
    {
        throw new UnsupportedOperationException();
    }
}
