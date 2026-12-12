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

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.debug.BodyOutlines;
import com.b3dgs.lionengine.debug.CollisionBoxes;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of an {@link ObjectPreview} and its one object (object-editors.md decisions 2 to 6, ADR-0373): a world of
 * its own, whose trait factory registry is a copy of the one of the editor ({@link TraitFactoryRegistry#copy(World)}),
 * the object created in it from the definition of the document, a {@link Transformable} at the origin added to the
 * object when the file names none, and the debug drawing of its shapes ({@link CollisionBoxes}, {@link BodyOutlines})
 * over the storages of that world ({@link TraitFactoryRegistry#getStorage(TraitType)}). No system of the world runs:
 * the object stands where it is created. The world of the registry of the editor never holds an object.
 */
final class ObjectContent
{
    /** Objects of the world: the object, and the next one while it replaces it. */
    private static final int OBJECTS = 2;
    /** Traits of each type in the first pool of the world, which grows when needed. */
    private static final int POOL = 2;

    /**
     * Returns the storage of a trait type in the world of the preview: the one the copy of the registry registered,
     * else a new one, so that the debug drawing has a storage of each type it draws.
     *
     * @param <T> The trait class.
     * @param world The world of the preview.
     * @param traits The registry over the world.
     * @param type The trait type.
     * @return The storage of the type in the world.
     */
    private static <T> TraitStorage<T> getStorage(World world, TraitFactoryRegistry traits, TraitType<T> type)
    {
        final TraitStorage<T> storage = traits.getStorage(type);
        return storage == null ? world.register(type) : storage;
    }

    /** The world of the preview. */
    private final World world;
    /** The copy of the registry of the editor, over the world. */
    private final TraitFactoryRegistry traits;
    /** Positions of the objects of the world. */
    private final TraitStorage<Transformable> transformables;
    /** Outlines of the collision shapes. */
    private final CollisionBoxes boxes;
    /** Outlines of the rigid bodies. */
    private final BodyOutlines outlines;
    /** The object, {@link World#NO_OBJECT} before the first creation and after the close. */
    private long object = World.NO_OBJECT;

    /**
     * Creates the world of a preview, with the trait ids, factories and trait types of a registry.
     *
     * @param source The trait factory registry of the editor.
     */
    ObjectContent(TraitFactoryRegistry source)
    {
        super();

        world = new World(new WorldConfig(OBJECTS, POOL));
        traits = source.copy(world);
        transformables = getStorage(world, traits, Transformable.TYPE);
        final TraitStorage<Collidable> collidables = getStorage(world, traits, Collidable.TYPE);
        final TraitStorage<RigidBody> bodies = getStorage(world, traits, RigidBody.TYPE);
        boxes = new CollisionBoxes(world, transformables, collidables);
        outlines = new BodyOutlines(world, transformables, bodies);
    }

    /**
     * Reads the definition of a document over the registry of the world.
     *
     * @param document The document of an object definition file.
     * @return The definition, bound to the world.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader refuses the document.
     */
    ObjectDefinition read(EditDocument document)
    {
        return ObjectDefinition.read(document.getRoot(), traits);
    }

    /**
     * Creates the object from a definition, in place of the previous one, removed: both changes applied by one flush
     * of the world, then a {@link Transformable} at the origin added when the definition gives none.
     *
     * @param definition The definition, read by {@link #read(EditDocument)}.
     */
    void create(ObjectDefinition definition)
    {
        if (object != World.NO_OBJECT)
        {
            world.remove(object);
        }
        object = definition.create();
        world.flush();
        if (!transformables.has(object))
        {
            transformables.add(object);
            world.flush();
        }
    }

    /**
     * Returns the world.
     *
     * @return The world of the preview.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Returns the registry over the world.
     *
     * @return The copy of the registry of the editor.
     */
    TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Returns the object.
     *
     * @return Its ID, alive.
     */
    long getObject()
    {
        return object;
    }

    /**
     * Returns the horizontal position of the object, as the debug drawing interpolates it.
     *
     * @param alpha The presentation factor.
     * @return The position in meters.
     */
    double getX(double alpha)
    {
        final Transformable position = transformables.get(object);
        return position.getPreviousX() + (position.getX() - position.getPreviousX()) * alpha;
    }

    /**
     * Returns the vertical position of the object, as the debug drawing interpolates it.
     *
     * @param alpha The presentation factor.
     * @return The position in meters, Y up.
     */
    double getY(double alpha)
    {
        final Transformable position = transformables.get(object);
        return position.getPreviousY() + (position.getY() - position.getPreviousY()) * alpha;
    }

    /**
     * Draws the outlines of the collision shapes of the object: its {@link Collidable}, then its {@link RigidBody}.
     *
     * @param buffer The buffer of the frame.
     * @param shapes The shapes of the preview.
     * @param view The view of the camera of the preview.
     * @param alpha The presentation factor.
     */
    void drawShapes(CommandBuffer buffer, Shapes shapes, ViewTransform view, double alpha)
    {
        boxes.draw(buffer, shapes, view, alpha);
        outlines.draw(buffer, shapes, view, alpha);
    }

    /**
     * Removes the object from the world; the world, its storages and its queries are dropped with the preview.
     */
    void close()
    {
        world.remove(object);
        world.flush();
        object = World.NO_OBJECT;
    }
}
