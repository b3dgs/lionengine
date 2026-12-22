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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JsonValues;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The live reloader of the object definition files ({@value ObjectDefinition#FORMAT}): applies the traits whose
 * parameters changed to the living objects the game built from a changed file (ADR-0335 decision 2, ADR-0349,
 * REQ-EDIT-004).
 *
 * <p>
 * The game tells which objects it built from which file ({@link #add(ResourceKey, long)}). When the document of such a
 * file changed, {@link #reload(EditDocument)} reads the new {@link ObjectDefinition} from the root of the document with
 * the trait factories of the game, compares the parameter object of each trait of the new file with the one of the
 * content each object has, and, for each trait whose parameters changed or that is new, calls
 * {@link ObjectDefinition#replaceTrait(long, String)} on the object: at the next flush of the world it gets a new trait
 * instance initialized from the new values, as at creation, in place of its own; its other traits are the same
 * instances. A trait removed from the file stays on the objects. The game forgets an object with
 * {@link #remove(ResourceKey, long)}.
 * </p>
 *
 * <p>
 * The content an object has is the one its file had in the resources of the reloader when it was added, then the one of
 * each change it got (ADR-0468). An object added after a change, built from resources that serve the file as it is, so
 * gets the earlier changes: at once when it is alive, or, while it is still pending, with the next object added or the
 * next change of the file. With {@link LiveEditor#getProvider()} first in the resources of the game and of the
 * reloader, it is built from the edited file and has nothing to get.
 * </p>
 *
 * <p>
 * Runtime thread only, with the world and the {@link LiveEditor} it is registered on; a reload allocates (the file read
 * again), at the rate of the changes; {@link #add(ResourceKey, long)} reads the file for its first object and for the
 * first one after a change, and otherwise allocates only when its table grows.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectReloader implements LiveReloader
{
    /** Initial capacity of the objects of a file. */
    private static final int INITIAL_CAPACITY = 8;

    /** The resources the game builds the objects from. */
    private final Resources resources;
    /** The trait factories of the world. */
    private final TraitFactoryRegistry registry;
    /** The world of the objects. */
    private final World world;
    /** The objects, by the key of their file. */
    private final Map<ResourceKey, Built> files = new HashMap<>();

    /**
     * Creates a reloader with no object.
     *
     * @param resources The resources the game builds the objects from (never {@code null}).
     * @param registry The trait factories of the world the objects live in (never {@code null}).
     * @param world The world of the objects, the one of the registry (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ObjectReloader(Resources resources, TraitFactoryRegistry registry, World world)
    {
        if (resources == null || registry == null || world == null)
        {
            throw new IllegalArgumentException("Resources, registry and world must not be null");
        }
        this.resources = resources;
        this.registry = registry;
        this.world = world;
    }

    /**
     * Tells the reloader that an object was built from a definition file, just now from the resources of the reloader;
     * an object alive gets the changes of the file those resources do not serve.
     *
     * @param key The key of the file (never {@code null}).
     * @param objectId The ID of the object, as {@link ObjectDefinition#create()} returned it.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws DefinitionException If the file is not a JSON object.
     * @throws ResourceException If the file cannot be read.
     */
    public void add(ResourceKey key, long objectId)
    {
        checkKey(key);
        final Built built = files.computeIfAbsent(key, file -> new Built());
        if (built.served == null)
        {
            built.served = resources.readJson(key, new JsonReader()).asObject();
        }
        built.add(objectId);
        update(built);
    }

    /**
     * Forgets an object.
     *
     * @param key The key of its file (never {@code null}).
     * @param objectId The ID of the object.
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public boolean remove(ResourceKey key, long objectId)
    {
        checkKey(key);
        final Built built = files.get(key);
        return built != null && built.remove(objectId);
    }

    /**
     * Returns the number of objects of a file.
     *
     * @param key The key of the file.
     * @return The number of objects added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        final Built built = files.get(key);
        return built == null ? 0 : built.count;
    }

    /**
     * Applies the traits whose parameters changed to the living objects of the file; a file without object is kept for
     * the objects added later.
     *
     * @param document The document of the definition file, just changed (never {@code null}).
     * @throws DefinitionException If the object reader refuses the new content; no object is changed then.
     */
    @Override
    public void reload(EditDocument document)
    {
        final Built built = files.computeIfAbsent(document.getKey(), file -> new Built());
        final JsonObject root = document.getRoot();
        final ObjectDefinition definition = built.count == 0 ? null : ObjectDefinition.read(root, registry);
        built.served = null;
        built.current = root;
        built.definition = definition;
        update(built);
    }

    /**
     * Gives the content of the last change to the living objects of a file that have another one.
     *
     * @param built The objects of the file.
     */
    private void update(Built built)
    {
        JsonObject from = built.current;
        List<String> changed = List.of();
        for (int i = 0; built.current != null && i < built.count; i++)
        {
            if (built.contents[i] != built.current && world.isAlive(built.ids[i]))
            {
                if (built.contents[i] != from)
                {
                    from = built.contents[i];
                    changed = findChanged(from, built.current);
                }
                replace(built, i, changed);
            }
        }
    }

    /**
     * Finds the traits an object gets from a content: those that are new or whose parameters changed.
     *
     * @param before The content the object has.
     * @param after The content to give.
     * @return The registry ids of the traits, in the order of the file.
     */
    private static List<String> findChanged(JsonObject before, JsonObject after)
    {
        final JsonObject old = before.get(ObjectDefinition.TRAITS).asObject();
        final JsonObject traits = after.get(ObjectDefinition.TRAITS).asObject();
        final List<String> changed = new ArrayList<>();
        for (int i = 0; i < traits.size(); i++)
        {
            final String id = traits.getKey(i);
            if (!old.has(id) || !JsonValues.same(old.get(id), traits.getValue(i)))
            {
                changed.add(id);
            }
        }
        return changed;
    }

    /**
     * Replaces the traits of a living object by those of the last change.
     *
     * @param built The objects of its file.
     * @param index The index of the object.
     * @param changed The registry ids of the traits.
     */
    private void replace(Built built, int index, List<String> changed)
    {
        if (built.definition == null)
        {
            built.definition = ObjectDefinition.read(built.current, registry);
        }
        for (int i = 0; i < changed.size(); i++)
        {
            built.definition.replaceTrait(built.ids[index], changed.get(i));
        }
        built.contents[index] = built.current;
    }

    /**
     * Checks a key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If {@code null}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Key must not be null");
        }
    }

    /**
     * The objects built from one file, with the content each has.
     */
    private static final class Built
    {
        /** The IDs of the objects. */
        private long[] ids = new long[INITIAL_CAPACITY];
        /** The root of the content each object has. */
        private JsonObject[] contents = new JsonObject[INITIAL_CAPACITY];
        /** The number of objects. */
        private int count;
        /** The root the resources serve, which an object added is built from, {@code null} until read again. */
        private JsonObject served;
        /** The root of the last change, {@code null} before the first one. */
        private JsonObject current;
        /** The definition of the last change, {@code null} until an object needs it. */
        private ObjectDefinition definition;

        /**
         * Creates an empty list.
         */
        Built()
        {
            super();
        }

        /**
         * Adds an object, built from the content served.
         *
         * @param objectId The ID of the object.
         */
        void add(long objectId)
        {
            if (count == ids.length)
            {
                ids = Arrays.copyOf(ids, count * 2);
                contents = Arrays.copyOf(contents, count * 2);
            }
            ids[count] = objectId;
            contents[count] = served;
            count++;
        }

        /**
         * Removes an object.
         *
         * @param objectId The ID of the object.
         * @return {@code true} if it was in the list.
         */
        boolean remove(long objectId)
        {
            int index = -1;
            for (int i = 0; index < 0 && i < count; i++)
            {
                if (ids[i] == objectId)
                {
                    index = i;
                }
            }
            if (index >= 0)
            {
                count--;
                System.arraycopy(ids, index + 1, ids, index, count - index);
                System.arraycopy(contents, index + 1, contents, index, count - index);
                contents[count] = null;
            }
            return index >= 0;
        }
    }
}
