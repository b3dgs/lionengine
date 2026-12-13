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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The check of the values of the objects of a level over the registries of a game, given to the reader of a level
 * ({@link LevelObjects#check(Resources, TraitFactoryRegistry, Registry)}, decision 9 of the level format, ADR-0383):
 * creates nothing.
 *
 * <p>
 * An object of a file: the file read at each call, then read again as an object definition with the values of the
 * object over its own ({@link ObjectDefinition#read(JsonValue, TraitFactoryRegistry, JsonObject)}), so a refused value
 * is located in the level. An object of a registry id: the id must be registered, its values are read through the
 * schema of its factory and a member no parameter reads is refused; a factory registered without a schema has its
 * values read by the factory itself when the object is built.
 * </p>
 */
final class LevelValues implements ValuesCheck
{
    /** The member of a level object that names its registry id. */
    static final String MEMBER_ID = "id";
    /** The member of a level object that holds its values. */
    static final String MEMBER_VALUES = "values";
    /** Error start: a registry id that is not an object kind of the game. */
    static final String ERROR_UNKNOWN_KIND = "Unknown object kind: ";
    /** Error start: an object without values whose kind requires one. */
    static final String ERROR_MISSING = "Missing value of the object kind: ";

    /**
     * Reads the root of a definition file.
     *
     * @param resources The resources of the file.
     * @param key The key of the file.
     * @return The root value, located in the file.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not valid JSON or past a limit of the reader.
     */
    static JsonValue readRoot(Resources resources, ResourceKey key)
    {
        final JsonReader reader = new JsonReader();
        return reader.read(resources.readBytes(key, reader.getMaxDocumentSize()), key.path());
    }

    /**
     * Tells whether an id is registered.
     *
     * @param ids The registered ids.
     * @param id The id.
     * @return {@code true} if registered.
     */
    static boolean isRegistered(List<String> ids, String id)
    {
        boolean found = false;
        final int count = ids.size();
        for (int i = 0; !found && i < count; i++)
        {
            found = ids.get(i).equals(id);
        }
        return found;
    }

    /** The resources of the object files. */
    private final Resources resources;
    /** The trait factories of the object files. */
    private final TraitFactoryRegistry traits;
    /** The object kinds of the game. */
    private final Registry<?> kinds;

    /**
     * Creates the check.
     *
     * @param resources The resources of the object files.
     * @param traits The trait factories of the object files.
     * @param kinds The object kinds of the game.
     */
    LevelValues(Resources resources, TraitFactoryRegistry traits, Registry<?> kinds)
    {
        super();

        this.resources = resources;
        this.traits = traits;
        this.kinds = kinds;
    }

    @Override
    public void check(LevelObject object, JsonObject source)
    {
        if (object.file() != null)
        {
            ObjectDefinition.read(readRoot(resources, object.file()), traits, object.values());
        }
        else
        {
            checkKind(object, source);
        }
    }

    /**
     * Checks an object of a registry id.
     *
     * @param object The object.
     * @param source The object in the level file.
     * @throws DefinitionException If the id is not registered, or a value is refused.
     */
    private void checkKind(LevelObject object, JsonObject source)
    {
        final String id = object.id();
        if (!isRegistered(kinds.getIds(), id))
        {
            throw new DefinitionException(ERROR_UNKNOWN_KIND + id, source.get(MEMBER_ID), id, null);
        }
        final Schema schema = kinds.getSchema(id);
        if (schema != null)
        {
            final Configuration values = new Configuration(object.values());
            try
            {
                KindValues.read(schema, values);
            }
            catch (final DefinitionException exception)
            {
                throw locate(exception, source, id);
            }
            values.checkAllRead();
        }
    }

    /**
     * Locates the error of the values of an object at the object when it has no values, so that a required value it
     * lacks is named at the object in the level file.
     *
     * @param exception The error of the values.
     * @param source The object in the level file.
     * @param id The registry id of the object.
     * @return The error to throw: {@code exception} when the object has values, located in them; otherwise an error
     *         located at the object, caused by {@code exception}.
     */
    private static DefinitionException locate(DefinitionException exception, JsonObject source, String id)
    {
        DefinitionException error = exception;
        if (source.get(MEMBER_VALUES) == null)
        {
            error = new DefinitionException(ERROR_MISSING + exception.getParameter(),
                                            source,
                                            id,
                                            exception.getParameter());
            error.initCause(exception);
        }
        return error;
    }
}
