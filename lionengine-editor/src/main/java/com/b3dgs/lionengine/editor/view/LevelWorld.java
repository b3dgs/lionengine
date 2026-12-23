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

import java.util.List;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.composition.level.LevelObjects;
import com.b3dgs.lionengine.debug.drawing.BodyOutlines;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.debug.drawing.WorldDrawing;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of a {@link LevelPreview} and the objects of its level (level-format.md, "Objects in a world" and "Level
 * view", ADR-0387): a world of its own, whose trait factory registry is a copy of the one of the editor
 * ({@link TraitFactoryRegistry#copy(World)}, ADR-0372), the objects of the files of the level built in it by the
 * builder of the engine ({@link LevelObjects}), and the debug drawing of their shapes ({@link CollisionBoxes},
 * {@link BodyOutlines}) over the storages of that world.
 *
 * <p>
 * An object of a registry id is never created: its factory is game code, so the builder is given a level of the
 * objects of files only and an empty registry of object kinds. No system of the world runs: the objects stand where
 * the builder places them. The world of the registry of the editor never holds an object.
 * </p>
 */
final class LevelWorld
{
    /**
     * Returns the storage of a trait type in the world of the view: the one the copy of the registry registered, else a
     * new one, so that the debug drawing has a storage of each type it draws.
     *
     * @param <T> The trait class.
     * @param world The world of the view.
     * @param traits The registry over the world.
     * @param type The trait type.
     * @return The storage of the type in the world.
     */
    private static <T> TraitStorage<T> getStorage(World world, TraitFactoryRegistry traits, TraitType<T> type)
    {
        final TraitStorage<T> storage = traits.getStorage(type);
        return storage == null ? world.register(type) : storage;
    }

    /** The world of the view. */
    private final World world;
    /** The copy of the registry of the editor, over the world. */
    private final TraitFactoryRegistry traits;
    /** Positions of the objects of the world. */
    private final TraitStorage<Transformable> transformables;
    /** The builder of the objects of files. */
    private final LevelObjects builder;
    /** Collision shapes of the objects of the world. */
    private final TraitStorage<Collidable> collidables;
    /** Rigid bodies of the objects of the world. */
    private final TraitStorage<RigidBody> bodies;
    /** Outlines of the collision shapes, {@code null} until the shapes are given. */
    private WorldDrawing boxes;
    /** Outlines of the rigid bodies, {@code null} until the shapes are given. */
    private WorldDrawing outlines;
    /** The objects of the level, in its order, {@link World#NO_OBJECT} for an object of a registry id. */
    private long[] ids = new long[0];

    /**
     * Creates the world of a view, with the trait ids, factories and trait types of a registry.
     *
     * @param source The trait factory registry of the editor, which registers an id of {@link Transformable}.
     * @param resources The resources of the level file, which serve the object files.
     * @throws IllegalArgumentException If the registry registers no id of {@link Transformable}.
     */
    LevelWorld(TraitFactoryRegistry source, Resources resources)
    {
        super();

        world = new World();
        traits = source.copy(world);
        builder = new LevelObjects(resources, traits, new Registry<>(), world);
        transformables = traits.getStorage(Transformable.TYPE);
        collidables = getStorage(world, traits, Collidable.TYPE);
        bodies = getStorage(world, traits, RigidBody.TYPE);
    }

    /**
     * Gives the shapes that draw the outlines, once, before the first frame.
     *
     * @param shapes The shapes of the view, which closes them.
     */
    void setShapes(Shapes shapes)
    {
        boxes = new CollisionBoxes(world, transformables, collidables, shapes);
        outlines = new BodyOutlines(world, transformables, bodies, shapes);
    }

    /**
     * Builds the objects of files of a level, beside the objects of the level shown.
     *
     * @param level The level.
     * @return The objects of the level, in its order, {@link World#NO_OBJECT} for an object of a registry id; alive.
     * @throws com.b3dgs.lionengine.DefinitionException If an object file or a value is refused; nothing is created.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file is missing or cannot be read; nothing
     *             is created.
     */
    long[] build(Level level)
    {
        final long[] built = builder.build(LevelParts.files(level));
        final List<LevelObject> objects = level.getObjects();
        final int count = objects.size();
        final long[] all = new long[count];
        int k = 0;
        for (int i = 0; i < count; i++)
        {
            if (objects.get(i).file() == null)
            {
                all[i] = World.NO_OBJECT;
            }
            else
            {
                all[i] = built[k];
                k++;
            }
        }
        return all;
    }

    /**
     * Shows the objects of another build: the objects shown removed, by one flush.
     *
     * @param next The objects built, from {@link #build(Level)}.
     */
    void replace(long[] next)
    {
        remove();
        ids = next;
    }

    /**
     * Returns the world.
     *
     * @return The world of the view.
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
     * Returns the objects shown.
     *
     * @return The objects of the level, in its order, {@link World#NO_OBJECT} for an object of a registry id; a new
     *         array.
     */
    long[] getObjects()
    {
        return ids.clone();
    }

    /**
     * Returns the horizontal position of an object shown, as the debug drawing interpolates it.
     *
     * @param object The index of the object in the order of the level, an object of a file.
     * @param alpha The presentation factor.
     * @return The position in meters.
     */
    double getX(int object, double alpha)
    {
        final Transformable position = transformables.get(ids[object]);
        return position.getX(alpha);
    }

    /**
     * Returns the vertical position of an object shown, as the debug drawing interpolates it.
     *
     * @param object The index of the object in the order of the level, an object of a file.
     * @param alpha The presentation factor.
     * @return The position in meters, Y up.
     */
    double getY(int object, double alpha)
    {
        final Transformable position = transformables.get(ids[object]);
        return position.getY(alpha);
    }

    /**
     * Draws the outlines of the collision shapes of the objects: their {@link Collidable}s, then their
     * {@link RigidBody}s.
     *
     * @param buffer The buffer of the frame.
     * @param frame The frame of the view.
     * @param alpha The presentation factor.
     */
    void drawShapes(CommandBuffer buffer, LevelFrame frame, double alpha)
    {
        final CameraView view = frame.getCameraView();
        boxes.draw(buffer, view, frame.getWidth(), frame.getHeight(), alpha);
        outlines.draw(buffer, view, frame.getWidth(), frame.getHeight(), alpha);
    }

    /**
     * Removes the objects shown; the world, its storages and its queries are dropped with the view.
     */
    void close()
    {
        remove();
        ids = new long[0];
    }

    /**
     * Removes the objects shown from the world, by one flush.
     */
    private void remove()
    {
        for (int i = 0; i < ids.length; i++)
        {
            if (ids[i] != World.NO_OBJECT)
            {
                world.remove(ids[i]);
            }
        }
        world.flush();
    }
}
