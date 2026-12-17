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
package com.b3dgs.lionengine.composition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The builder of the objects of a level (REQ-EDIT-008, ADR-0333, ADR-0383, decisions 9, 12 and 13 of the level
 * format): creates in a world the objects of the object layers of a {@link Level}, as the game builds them, and gives
 * the reader of a level the check of their values ({@link #check(Resources, TraitFactoryRegistry, Registry)}).
 *
 * <p>
 * <b>Objects of a file.</b> Each object definition file the level names is read once per {@link #build(Level)}, over
 * the {@link TraitFactoryRegistry} of the game: an object without values is created from the definition of the file
 * alone, read once; an object with values from the file read with its values over it
 * ({@link ObjectDefinition#read(JsonValue, TraitFactoryRegistry, com.b3dgs.lionengine.JsonObject)}). Its
 * {@link Transformable} is placed at the position of the object, its center: the position of the file is replaced,
 * its size kept; an object whose file names no {@link Transformable} gets one at that position, added to the object,
 * never to the file.
 * </p>
 *
 * <p>
 * <b>Objects of a registry id.</b> The factory the game registered under the id in its {@link Registry} of
 * {@link LevelObjectKind}s reads the values of the object ({@link Registry#create(String, Configuration)}, every member
 * read) and returns the kind, which creates the object at the position of the object
 * ({@link LevelObjectKind#create(double, double)}).
 * </p>
 *
 * <p>
 * <b>Order and atomicity.</b> Every definition and every kind of the level is read before any object is created, so a
 * refused value creates nothing. The objects are then created in the order of the level (its layers from the bottom,
 * the objects of each layer in order), the world flushed, the {@link Transformable}s of the objects of files placed and
 * added, and the world flushed again when one was added: the objects are alive and complete when the build returns,
 * and the listeners of the world see each object of a file created with the traits of its file, then its
 * {@link Transformable} added when its file has none. A kind or the world failing before the first flush, or that
 * flush refused (a build during an update), removes the objects created before it, at the next flush. The returned
 * ids are the objects of the game: it removes them with the world or through these ids, for example to build the
 * level again after a change (the reloader of levels).
 * </p>
 *
 * <p>
 * The tile maps of the level come from {@link com.b3dgs.lionengine.level.LevelMaps}; the game hands them to its
 * {@link WorldScene} and its collision, and loads the references of the level (particles, backgrounds, music) itself.
 * Not thread-safe: used on the runtime thread with its world, outside an update and a flush (ADR-0018); the check is
 * used on the thread that reads the level.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelObjects
{
    /** Error start: a kind that created no object of the world. */
    static final String ERROR_NO_OBJECT = "The object kind created no object of the world: ";
    /** Error: a registry without the storage of the positions. */
    static final String ERROR_TRANSFORMABLE = "The trait registry registers no id of the Transformable trait";

    /**
     * Returns the check of the values of the objects of a level, to give to its reader
     * ({@link LevelReader#load(Resources, ResourceKey, com.b3dgs.lionengine.Schema, ValuesCheck)}), over the
     * registries the game builds its objects with (decision 9 of the level format).
     *
     * <p>
     * Creates nothing. An object of a file: its file read at each call and read again as an object definition with
     * the values of the object over it, a refused value located at its place in the level file, a file that is not
     * valid located in that file. An object of a registry id: an id that is not registered refused at the {@code id}
     * of the object; its values read through the parameters of the schema of its factory, a value refused at its place
     * and a member no parameter reads refused; a required value missing from an object without values located at the
     * object. The rules a factory checks in its own code beyond its schema, and the values of a factory registered
     * without a schema, are checked when the object is built.
     * </p>
     *
     * @param resources The resources of the object files of the levels (never {@code null}).
     * @param traits The trait factories the object files are read with (never {@code null}).
     * @param kinds The object kinds of the game, by registry id, with their schemas (never {@code null}); only their
     *            ids and schemas are used, no factory is called.
     * @return The check, which keeps the given registries.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static ValuesCheck check(Resources resources, TraitFactoryRegistry traits, Registry<?> kinds)
    {
        checkNotNull(resources, traits, kinds);
        return new LevelValues(resources, traits, kinds);
    }

    /**
     * Checks that arguments are given.
     *
     * @param resources The resources.
     * @param traits The trait factories.
     * @param kinds The object kinds.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static void checkNotNull(Resources resources, TraitFactoryRegistry traits, Registry<?> kinds)
    {
        if (resources == null || traits == null || kinds == null)
        {
            throw new IllegalArgumentException("Resources, trait factories and object kinds must not be null");
        }
    }

    /**
     * Lists the objects of a level, in the order of the level.
     *
     * @param level The level.
     * @return The objects of its object layers, from its bottom layer.
     */
    private static List<LevelObject> collect(Level level)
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

    /** The resources of the object files. */
    private final Resources resources;
    /** The trait factories of the object files. */
    private final TraitFactoryRegistry traits;
    /** The object kinds of the game. */
    private final Registry<? extends LevelObjectKind> kinds;
    /** The world of the objects. */
    private final World world;
    /** The positions of the objects of the world. */
    private final TraitStorage<Transformable> transformables;

    /**
     * Creates the builder of the objects of the levels of a game.
     *
     * @param resources The resources of the object files of the levels (never {@code null}).
     * @param traits The trait factories of the world, which registers an id of {@link Transformable} (never
     *            {@code null}).
     * @param kinds The object kinds of the game, by registry id (never {@code null}); empty when its levels place
     *            object files only.
     * @param world The world the objects are created in, the world of {@code traits} and of the kinds (never
     *            {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or {@code traits} registers no id of
     *             {@link Transformable}.
     */
    public LevelObjects(Resources resources,
                        TraitFactoryRegistry traits,
                        Registry<? extends LevelObjectKind> kinds,
                        World world)
    {
        super();

        checkNotNull(resources, traits, kinds);
        if (world == null)
        {
            throw new IllegalArgumentException("World must not be null");
        }
        transformables = traits.getStorage(Transformable.TYPE);
        if (transformables == null)
        {
            throw new IllegalArgumentException(ERROR_TRANSFORMABLE);
        }
        this.resources = resources;
        this.traits = traits;
        this.kinds = kinds;
        this.world = world;
    }

    /**
     * Creates the objects of a level in the world.
     *
     * <p>
     * Reads every definition and kind first, then creates the objects in the order of the level, flushes the world,
     * places the {@link Transformable} of each object of a file, adding one when its file has none, and flushes the
     * world again when one was added. A level without objects changes nothing.
     * </p>
     *
     * @param level The level, read by {@link LevelReader} (never {@code null}).
     * @return The IDs of the objects created, alive, one per object of the level in its order: the objects of its
     *         object layers from the bottom layer, each in the order of its layer. A new array.
     * @throws IllegalArgumentException If {@code level} is {@code null}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file is missing or cannot be read.
     * @throws DefinitionException If an object file is not valid, a value of an object is refused, or a registry id
     *             is not an object kind of the game; nothing is created.
     * @throws IllegalStateException If a factory returns {@code null}, a kind creates no object of the world, or as
     *             {@link World#flush()}: the world is updating or flushing, or failed.
     */
    public long[] build(Level level)
    {
        return build(level, 0.0, 0.0);
    }

    /**
     * Creates the objects of a level in the world, the level placed at an offset (REQ-SCENE-009, ADR-0443): as
     * {@link #build(Level)}, each object at its position in the level plus the offset, which the kinds of registry ids
     * receive as the position of the object.
     *
     * @param level The level, read by {@link LevelReader} (never {@code null}).
     * @param offsetX The horizontal offset of the level in the world, in meters (finite).
     * @param offsetY The vertical offset of the level in the world, in meters, Y up (finite).
     * @return The IDs of the objects created, alive, one per object of the level in its order. A new array.
     * @throws IllegalArgumentException If {@code level} is {@code null}, or an offset is not finite.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file is missing or cannot be read.
     * @throws DefinitionException If an object file is not valid, a value of an object is refused, or a registry id
     *             is not an object kind of the game; nothing is created.
     * @throws IllegalStateException If a factory returns {@code null}, a kind creates no object of the world, or as
     *             {@link World#flush()}: the world is updating or flushing, or failed.
     * @since 11.0.0
     */
    public long[] build(Level level, double offsetX, double offsetY)
    {
        if (level == null)
        {
            throw new IllegalArgumentException("Level must not be null");
        }
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY))
        {
            throw new IllegalArgumentException("Offset not finite: " + offsetX + ", " + offsetY);
        }
        final List<LevelObject> objects = collect(level);
        final int count = objects.size();
        final ObjectDefinition[] definitions = new ObjectDefinition[count];
        final LevelObjectKind[] made = new LevelObjectKind[count];
        prepare(objects, definitions, made);
        final long[] ids = new long[count];
        if (count > 0)
        {
            create(objects, definitions, made, ids, offsetX, offsetY);
            if (place(objects, definitions, ids, offsetX, offsetY))
            {
                world.flush();
            }
        }
        return ids;
    }

    /**
     * Reads the definition or the kind of each object, creating nothing.
     *
     * @param objects The objects, in the order of the level.
     * @param definitions The definitions of the objects of files, filled.
     * @param made The kinds of the objects of registry ids, filled.
     * @throws DefinitionException If a definition or the values of an object are refused, or an id is unknown.
     */
    private void prepare(List<LevelObject> objects, ObjectDefinition[] definitions, LevelObjectKind[] made)
    {
        final Map<ResourceKey, JsonValue> roots = new HashMap<>();
        final Map<ResourceKey, ObjectDefinition> plain = new HashMap<>();
        final int count = objects.size();
        for (int i = 0; i < count; i++)
        {
            final LevelObject object = objects.get(i);
            final ResourceKey file = object.file();
            if (file == null)
            {
                made[i] = readKind(object);
            }
            else if (object.values().size() == 0)
            {
                definitions[i] = plain.computeIfAbsent(file,
                                                       key -> ObjectDefinition.read(root(roots, key), traits));
            }
            else
            {
                definitions[i] = ObjectDefinition.read(root(roots, file), traits, object.values());
            }
        }
    }

    /**
     * Returns the root of an object file, read once per build.
     *
     * @param roots The roots read in this build, completed.
     * @param file The key of the file.
     * @return The root of the file.
     */
    private JsonValue root(Map<ResourceKey, JsonValue> roots, ResourceKey file)
    {
        return roots.computeIfAbsent(file, key -> LevelValues.readRoot(resources, key));
    }

    /**
     * Reads the kind of an object of a registry id through the factory of the id.
     *
     * @param object The object.
     * @return The kind.
     * @throws DefinitionException If the id is not registered, or its factory refuses the values.
     */
    private LevelObjectKind readKind(LevelObject object)
    {
        final String id = object.id();
        if (!LevelValues.isRegistered(kinds.getIds(), id))
        {
            throw new DefinitionException(LevelValues.ERROR_UNKNOWN_KIND + id, id, null);
        }
        return kinds.create(id, new Configuration(object.values()));
    }

    /**
     * Creates the objects, then flushes the world; on a failure, removes the objects created before it, at the next
     * flush.
     *
     * @param objects The objects, in the order of the level.
     * @param definitions The definitions of the objects of files.
     * @param made The kinds of the objects of registry ids.
     * @param ids The IDs of the objects created, filled.
     * @param offsetX The horizontal offset of the level, in meters.
     * @param offsetY The vertical offset of the level, in meters.
     * @throws IllegalStateException If a kind creates no object of the world, or as {@link World#create()} and
     *             {@link World#flush()}.
     */
    private void create(List<LevelObject> objects,
                        ObjectDefinition[] definitions,
                        LevelObjectKind[] made,
                        long[] ids,
                        double offsetX,
                        double offsetY)
    {
        int created = 0;
        boolean flushed = false;
        try
        {
            while (created < ids.length)
            {
                ids[created] = createObject(objects.get(created),
                                            definitions[created],
                                            made[created],
                                            offsetX,
                                            offsetY);
                created++;
            }
            world.flush();
            flushed = true;
        }
        finally
        {
            for (int i = created - 1; !flushed && i >= 0; i--)
            {
                world.remove(ids[i]);
            }
        }
    }

    /**
     * Creates an object, pending.
     *
     * @param object The object.
     * @param definition Its definition, {@code null} for an object of a registry id.
     * @param kind Its kind, {@code null} for an object of a file.
     * @param offsetX The horizontal offset of the level, in meters.
     * @param offsetY The vertical offset of the level, in meters.
     * @return The ID of the object created.
     * @throws IllegalStateException If the kind creates no object of the world, or as {@link World#create()}.
     */
    private long createObject(LevelObject object,
                              ObjectDefinition definition,
                              LevelObjectKind kind,
                              double offsetX,
                              double offsetY)
    {
        final long id;
        if (definition != null)
        {
            id = definition.create();
        }
        else
        {
            id = kind.create(object.x() + offsetX, object.y() + offsetY);
            if (!world.isPending(id) && !world.isAlive(id))
            {
                throw new IllegalStateException(ERROR_NO_OBJECT + object.id());
            }
        }
        return id;
    }

    /**
     * Places the objects of files at the positions of the level, after the flush that created them.
     *
     * @param objects The objects, in the order of the level.
     * @param definitions The definitions of the objects of files.
     * @param ids The IDs of the objects created.
     * @param offsetX The horizontal offset of the level, in meters.
     * @param offsetY The vertical offset of the level, in meters.
     * @return {@code true} if a {@link Transformable} was added, attached at the next flush.
     */
    private boolean place(List<LevelObject> objects,
                          ObjectDefinition[] definitions,
                          long[] ids,
                          double offsetX,
                          double offsetY)
    {
        boolean added = false;
        for (int i = 0; i < ids.length; i++)
        {
            final long id = ids[i];
            if (definitions[i] != null && world.isAlive(id))
            {
                final Transformable transformable;
                if (transformables.has(id))
                {
                    transformable = transformables.get(id);
                }
                else
                {
                    transformable = transformables.add(id);
                    added = true;
                }
                final LevelObject object = objects.get(i);
                final double x = object.x() + offsetX;
                final double y = object.y() + offsetY;
                transformable.setPosition(x, y);
                transformable.setPreviousPosition(x, y);
            }
        }
        return added;
    }
}
