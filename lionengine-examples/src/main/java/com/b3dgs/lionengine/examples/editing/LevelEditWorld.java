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

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.composition.LevelObjectKind;
import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link LevelEditExample}: the standard traits with the factories the crate file names, the builder of
 * the objects of a level and the check of their values (ADR-0383). It has no system: the objects stay where the level
 * places them.
 */
final class LevelEditWorld
{
    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The trait factories of the object files. */
    private final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
    /** The builder of the objects of a level. */
    private final LevelObjects builder;
    /** The check of the values of the objects of a level. */
    private final ValuesCheck check;

    /**
     * Creates the world and its trait factories.
     *
     * @param resources The resources of the object files.
     */
    LevelEditWorld(Resources resources)
    {
        super();

        traits.register("lionengine:transformable", transformables, Transformable.FACTORY);
        traits.register("lionengine:movable", world.register(Movable.TYPE), Movable.FACTORY);
        traits.register("lionengine:gravity", world.register(Gravity.TYPE), Gravity.FACTORY);
        traits.register("lionengine:collidable", world.register(Collidable.TYPE), Collidable.FACTORY);
        final Registry<LevelObjectKind> kinds = new Registry<>();
        builder = new LevelObjects(resources, traits, kinds, world);
        check = LevelObjects.check(resources, traits, kinds);
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Loads a level, the values of its objects checked.
     *
     * @param resources The resources of the game.
     * @param key The key of the level file.
     * @return The level.
     */
    Level load(Resources resources, ResourceKey key)
    {
        return new LevelLoader(resources).withCheck(check).load(key);
    }

    /**
     * Creates the edit format of the level files: checked by the level reader with the check of the values.
     *
     * @return The edit format.
     */
    EditFormat createFormat()
    {
        return new EditFormat(LevelReader.FORMAT,
                              LevelReader.getSchema(),
                              (root, resources, key) -> LevelReader.read(root, null, check));
    }

    /**
     * Creates the objects of a level.
     *
     * @param level The level.
     * @return The IDs of its objects, alive, in its order.
     */
    long[] build(Level level)
    {
        return builder.build(level);
    }

    /**
     * Creates an object that is not part of the level, alive.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @return Its ID.
     */
    long create(double x, double y)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        world.flush();
        return id;
    }

    /**
     * Returns the horizontal position of an object.
     *
     * @param id The ID of the object.
     * @return Its position, in meters.
     */
    double getX(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the vertical position of an object.
     *
     * @param id The ID of the object.
     * @return Its position, in meters, Y up.
     */
    double getY(long id)
    {
        return transformables.get(id).getY();
    }
}
