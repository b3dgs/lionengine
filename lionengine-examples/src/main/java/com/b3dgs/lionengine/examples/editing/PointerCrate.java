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
package com.b3dgs.lionengine.examples.editing;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.ObjectReloader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Movable;

/**
 * The crate of {@link PointerEdit}: a world with the movable trait, the crate built from its definition file.
 */
final class PointerCrate
{
    /** The world. */
    private final World world = new World();
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The registry of the traits. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
    /** The resources: the definition file. */
    private final Resources resources;
    /** The id of the crate. */
    private final long id;

    /**
     * Creates the world and the crate.
     */
    PointerCrate()
    {
        registry.register(LiveEditExample.MOVABLE, movables, Movable.FACTORY);
        final byte[] bytes = LiveEditExample.CRATE_FILE.getBytes(StandardCharsets.UTF_8);
        resources = PointerEdit.Files.resources(bytes);
        id = ObjectDefinition.read(new JsonReader().read(bytes, LiveEditExample.CRATE.path()), registry).create();
        world.flush();
    }

    /**
     * Returns the registry of the traits.
     *
     * @return The registry.
     */
    TraitFactoryRegistry getRegistry()
    {
        return registry;
    }

    /**
     * Returns the id of the crate.
     *
     * @return The id.
     */
    long getId()
    {
        return id;
    }

    /**
     * Flushes the world.
     */
    void flush()
    {
        world.flush();
    }

    /**
     * Returns the resources: the definition file.
     *
     * @return The resources, read only.
     */
    Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the edit format of the object definitions, checked by their engine reader.
     *
     * @return The format.
     */
    EditFormat format()
    {
        return new EditFormat(ObjectDefinition.FORMAT,
                              ObjectDefinition.getSchema(),
                              (root, files, key) -> ObjectDefinition.read(root, registry));
    }

    /**
     * Returns the reloader of the object definitions, told that the crate was built from its file.
     *
     * @param file The key of the file.
     * @return The reloader.
     */
    ObjectReloader reloader(ResourceKey file)
    {
        final ObjectReloader reloader = new ObjectReloader(resources, registry, world);
        reloader.add(file, id);
        return reloader;
    }

    /**
     * Returns the maximum speed of the crate.
     *
     * @return The speed, in m/s.
     */
    double getMaxSpeed()
    {
        return movables.get(id).getMaxSpeed();
    }
}
