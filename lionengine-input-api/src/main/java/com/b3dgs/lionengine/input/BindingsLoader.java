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
package com.b3dgs.lionengine.input;

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads bindings from their definition file through the resources (REQ-IN-001, REQ-DEF-001, ADR-0032, ADR-0096,
 * ADR-0163).
 *
 * <p>
 * The file is opened by its key, read whole up to the document limit of the JSON reader
 * ({@link JsonReader#DEFAULT_MAX_DOCUMENT_SIZE} by default), parsed, then checked by
 * {@link Bindings#read(com.b3dgs.lionengine.JsonValue, List)}, whose format it takes: a larger file, invalid JSON and
 * every refusal of the file are a {@link DefinitionException} giving the key of the file, the line, the column and the
 * JSON path. The same loader works on every platform, with the providers of the game.
 * </p>
 *
 * <p>
 * The loader keeps no state between loads. It may run on any thread: the resources and the reader are thread-safe and
 * the bindings it returns are immutable.
 * </p>
 *
 * @since 11.0.0
 */
public final class BindingsLoader
{
    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /** The resources of the definition files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the definition files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public BindingsLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the definition files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public BindingsLoader(Resources resources, JsonReader reader)
    {
        super();

        checkNotNull(resources, "Resources");
        checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads bindings from their definition file.
     *
     * @param key The resource key of the definition file (never {@code null}).
     * @param actions The actions the game declares, each required in the file (never {@code null}).
     * @return The bindings.
     * @throws IllegalArgumentException If an argument is {@code null}, or two actions share an id or a name.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is larger than the document limit of the reader, is not valid JSON, or
     *             is not a valid bindings file of version 1 for these actions.
     */
    public Bindings load(ResourceKey key, List<Action> actions)
    {
        checkNotNull(key, "Key");
        checkNotNull(actions, "Actions");
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        return Bindings.read(reader.read(bytes, key.path()), actions);
    }
}
