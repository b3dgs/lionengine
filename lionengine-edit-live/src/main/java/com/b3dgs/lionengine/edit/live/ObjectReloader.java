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

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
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
 * content seen before (the file of the game's resources the first time, then the content of the last reload), and, for
 * each trait whose parameters changed or that is new, calls {@link ObjectDefinition#replaceTrait(long, String)} on
 * each living object of the file: at the next flush of the world each such object gets a new trait instance
 * initialized from the new values, as at creation, in place of its own; its other traits are the same instances. A
 * trait removed from the file stays on the objects. An object no longer alive, or still pending, is skipped; the game
 * forgets an object with {@link #remove(ResourceKey, long)}.
 * </p>
 *
 * <p>
 * Runtime thread only, with the world and the {@link LiveEditor} it is registered on; a reload allocates (the file read
 * again), at the rate of the changes; {@link #add(ResourceKey, long)} allocates only when its table grows.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectReloader implements LiveReloader
{
    /** Initial capacity of the objects of a file. */
    private static final int INITIAL_CAPACITY = 8;

    /** The resources of the game, which serve the files as the game read them. */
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
     * @param resources The resources of the game, which serve the files as the game read them (never {@code null}).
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
     * Tells the reloader that an object was built from a definition file.
     *
     * @param key The key of the file (never {@code null}).
     * @param objectId The ID of the object, as {@link ObjectDefinition#create()} returned it.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public void add(ResourceKey key, long objectId)
    {
        checkKey(key);
        Built built = files.get(key);
        if (built == null)
        {
            built = new Built();
            files.put(key, built);
        }
        built.add(objectId);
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
     * Applies the traits whose parameters changed to the living objects of the file; a file without object is left
     * alone.
     *
     * @param document The document of the definition file, just changed (never {@code null}).
     * @throws DefinitionException If the object reader refuses the new content, or the file as the game read it.
     * @throws ResourceException If the file as the game read it cannot be read.
     */
    @Override
    public void reload(EditDocument document)
    {
        final Built built = files.get(document.getKey());
        if (built != null)
        {
            if (built.root == null)
            {
                built.root = read(document.getKey());
            }
            final JsonObject root = document.getRoot();
            final ObjectDefinition definition = ObjectDefinition.read(root, registry);
            final JsonObject before = built.root.get(ObjectDefinition.TRAITS).asObject();
            final JsonObject after = root.get(ObjectDefinition.TRAITS).asObject();
            for (int i = 0; i < after.size(); i++)
            {
                final String id = after.getKey(i);
                if (!before.has(id) || !JsonValues.same(before.get(id), after.getValue(i)))
                {
                    replace(built, definition, id);
                }
            }
            built.root = root;
        }
    }

    /**
     * Replaces a trait on the living objects of a file.
     *
     * @param built The objects of the file.
     * @param definition The new definition.
     * @param id The registry id of the trait.
     */
    private void replace(Built built, ObjectDefinition definition, String id)
    {
        for (int i = 0; i < built.count; i++)
        {
            final long objectId = built.ids[i];
            if (world.isAlive(objectId))
            {
                definition.replaceTrait(objectId, id);
            }
        }
    }

    /**
     * Reads a file as the game read it.
     *
     * @param key The key of the file.
     * @return Its root.
     * @throws DefinitionException If the file is not a JSON object.
     * @throws ResourceException If the file cannot be read.
     */
    private JsonObject read(ResourceKey key)
    {
        final JsonReader reader = new JsonReader();
        return reader.read(resources.readBytes(key, reader.getMaxDocumentSize()), key.path()).asObject();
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
     * The objects built from one file and the content they were last given.
     */
    private static final class Built
    {
        /** The IDs of the objects. */
        private long[] ids = new long[INITIAL_CAPACITY];
        /** The number of objects. */
        private int count;
        /** The root of the content last applied, {@code null} before the first reload. */
        private JsonObject root;

        /**
         * Creates an empty list.
         */
        Built()
        {
            super();
        }

        /**
         * Adds an object.
         *
         * @param objectId The ID of the object.
         */
        void add(long objectId)
        {
            if (count == ids.length)
            {
                ids = Arrays.copyOf(ids, count * 2);
            }
            ids[count] = objectId;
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
            }
            return index >= 0;
        }
    }
}
