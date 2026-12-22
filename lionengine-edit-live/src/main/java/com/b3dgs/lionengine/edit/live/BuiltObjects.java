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
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.JsonValues;

/**
 * The objects an {@link ObjectReloader} knows as built from one definition file, with the content each has: gives the
 * living ones the traits of the last change of the file (ADR-0349, ADR-0468). Runtime thread only.
 */
final class BuiltObjects
{
    /** Initial capacity of the objects. */
    private static final int INITIAL_CAPACITY = 8;

    /**
     * Finds the traits an object gets from a content: those that are new or whose parameters changed.
     *
     * @param before The content the object has.
     * @param after The content to give.
     * @return The registry ids of the traits, in the order of the file.
     * @throws DefinitionException If a content has no traits.
     */
    private static List<String> findChanged(JsonObject before, JsonObject after)
    {
        final JsonObject old = getTraits(before);
        final JsonObject traits = getTraits(after);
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
     * Returns the traits of a content.
     *
     * @param root The root of the content.
     * @return The traits, by registry id.
     * @throws DefinitionException If they are missing or not a JSON object.
     */
    private static JsonObject getTraits(JsonObject root)
    {
        final JsonValue traits = root.get(ObjectDefinition.TRAITS);
        if (traits == null)
        {
            throw new DefinitionException("Object definition without traits", root, null, ObjectDefinition.TRAITS);
        }
        return traits.asObject();
    }

    /** The trait factories of the world. */
    private final TraitFactoryRegistry registry;
    /** The world of the objects. */
    private final World world;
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
     * Creates an empty list, for a file not changed yet.
     *
     * @param registry The trait factories of the world.
     * @param world The world of the objects.
     */
    BuiltObjects(TraitFactoryRegistry registry, World world)
    {
        this.registry = registry;
        this.world = world;
    }

    /**
     * Tells whether the content the resources serve is known.
     *
     * @return {@code false} before the first object and after each change, until {@link #setServed(JsonObject)}.
     */
    boolean isServed()
    {
        return served != null;
    }

    /**
     * Sets the content the resources serve, which the objects added next are built from.
     *
     * @param root The root of the file.
     */
    void setServed(JsonObject root)
    {
        served = root;
    }

    /**
     * Returns the number of objects.
     *
     * @return The objects added and not removed.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Adds an object, built from the content served, then gives the content of the last change to the living objects
     * that have another one.
     *
     * @param objectId The ID of the object.
     * @throws DefinitionException If the content served or the one of the last change is not a valid definition.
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
        update();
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

    /**
     * Gives the content of a change to the living objects.
     *
     * @param root The root of the file changed, kept for the objects added later.
     * @throws DefinitionException If the object reader refuses it while there are objects; nothing changes then.
     */
    void change(JsonObject root)
    {
        final ObjectDefinition read = count == 0 ? null : ObjectDefinition.read(root, registry);
        served = null;
        current = root;
        definition = read;
        update();
    }

    /**
     * Gives the content of the last change to the living objects that have another one.
     *
     * @throws DefinitionException If a content is not a valid definition.
     */
    private void update()
    {
        JsonObject from = current;
        List<String> changed = List.of();
        for (int i = 0; current != null && i < count; i++)
        {
            if (contents[i] != current && world.isAlive(ids[i]))
            {
                if (contents[i] != from)
                {
                    from = contents[i];
                    changed = findChanged(from, current);
                }
                replace(i, changed);
            }
        }
    }

    /**
     * Replaces the traits of a living object by those of the last change.
     *
     * @param index The index of the object.
     * @param changed The registry ids of the traits.
     */
    private void replace(int index, List<String> changed)
    {
        if (definition == null)
        {
            definition = ObjectDefinition.read(current, registry);
        }
        for (int i = 0; i < changed.size(); i++)
        {
            definition.replaceTrait(ids[index], changed.get(i));
        }
        contents[index] = current;
    }
}
