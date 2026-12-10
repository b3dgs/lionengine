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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;

/**
 * What the editor knows of a project, filled by the {@link EditorExtension}s of its launcher (ADR-0334 decision 5):
 * the formats of the data files, each with the engine's reader that checks a file of it and, when the format publishes
 * it, its {@link Schema}; and the trait factories that the object definition files name.
 *
 * <p>
 * A format is identified by the {@code format} member of the header of its files
 * ({@link com.b3dgs.lionengine.Configuration#FORMAT}, for example {@code lionengine.items}). Its name starts with a
 * lower-case letter and holds only lower-case letters, digits, {@code .}, {@code _} and {@code -}, so that it names the
 * file of its JSON Schema. The trait factories are registered in {@link #getTraits()}, over the storages of
 * {@link #getWorld()}, with the same code as in the game: {@code registry.getTraits().register("game:health",
 * registry.getWorld().register(Health.TYPE), Health.FACTORY)}. Their schemas are exported and the object definition
 * files are read through them.
 * </p>
 *
 * <p>
 * Not thread-safe: filled, then used, on the thread that launches the editor.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditorRegistry
{
    /** Object capacity of the world of the trait storages: validation creates no object. */
    private static final int OBJECT_CAPACITY = 1;
    /** Trait capacity of each storage of the world. */
    private static final int TRAIT_CAPACITY = 1;
    /** Seed of the world, unused: validation creates no object. */
    private static final long SEED = 0L;

    /**
     * Tells whether a format name is valid.
     *
     * @param format The format name, may be {@code null}.
     * @return {@code true} if it starts with a lower-case letter and holds only lower-case letters, digits, {@code .},
     *         {@code _} and {@code -}.
     */
    static boolean isValidFormat(String format)
    {
        boolean valid = format != null && !format.isEmpty() && isLower(format.charAt(0));
        if (valid)
        {
            final int length = format.length();
            for (int i = 1; i < length && valid; i++)
            {
                valid = isFormatChar(format.charAt(i));
            }
        }
        return valid;
    }

    /**
     * Tells whether a character is a lower-case ASCII letter.
     *
     * @param c The character.
     * @return {@code true} for {@code a} to {@code z}.
     */
    private static boolean isLower(char c)
    {
        return c >= 'a' && c <= 'z';
    }

    /**
     * Tells whether a character may follow the first one of a format name.
     *
     * @param c The character.
     * @return {@code true} for a lower-case letter, a digit, {@code .}, {@code _} or {@code -}.
     */
    private static boolean isFormatChar(char c)
    {
        final boolean digit = c >= '0' && c <= '9';
        final boolean punctuation = c == '.' || c == '_' || c == '-';
        return isLower(c) || digit || punctuation;
    }

    /** The world of the trait storages. */
    private final World world = new World(new WorldConfig(OBJECT_CAPACITY, TRAIT_CAPACITY, SEED));
    /** The trait factories. */
    private final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
    /** The formats, in registration order. */
    private final List<String> formatList = new ArrayList<>();
    /** The view of the formats. */
    private final List<String> formats = Collections.unmodifiableList(formatList);
    /** The reader of each format. */
    private final Map<String, FormatReader> readers = new HashMap<>();
    /** The schema of each format that publishes one. */
    private final Map<String, Schema> schemas = new HashMap<>();

    /**
     * Creates an empty registry, with an empty world and trait factory registry.
     */
    public EditorRegistry()
    {
        super();
    }

    /**
     * Registers a format whose schema is not published: its files are checked by its reader, and the {@code schema}
     * command writes no JSON Schema of it.
     *
     * @param format The format name, the {@code format} member of its files (see the class comment).
     * @param reader The reader that checks a file of the format (never {@code null}).
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the reader is
     *             {@code null}.
     */
    public void addFormat(String format, FormatReader reader)
    {
        add(format, reader);
    }

    /**
     * Registers a format and its schema: its files are checked by its reader, and the {@code schema} command writes
     * the JSON Schema of the schema.
     *
     * @param format The format name, the {@code format} member of its files (see the class comment).
     * @param schema The schema of the root of its files (never {@code null}).
     * @param reader The reader that checks a file of the format (never {@code null}).
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the schema or the
     *             reader is {@code null}.
     */
    public void addFormat(String format, Schema schema, FormatReader reader)
    {
        if (schema == null)
        {
            throw new IllegalArgumentException("Schema must not be null: " + format);
        }
        add(format, reader);
        schemas.put(format, schema);
    }

    /**
     * Returns the registered formats.
     *
     * @return The format names, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<String> getFormats()
    {
        return formats;
    }

    /**
     * Returns the reader of a format.
     *
     * @param format The format name.
     * @return The reader, {@code null} if the format is not registered.
     */
    public FormatReader getReader(String format)
    {
        return readers.get(format);
    }

    /**
     * Returns the schema of a format.
     *
     * @param format The format name.
     * @return The schema, {@code null} if the format is not registered or publishes no schema.
     */
    public Schema getSchema(String format)
    {
        return schemas.get(format);
    }

    /**
     * Returns the world whose storages the trait factories fill.
     *
     * @return The world, created empty with this registry; it never creates an object.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the trait factories that the object definition files name.
     *
     * @return The trait factory registry over {@link #getWorld()}.
     */
    public TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Registers a format and its reader.
     *
     * @param format The format name.
     * @param reader The reader.
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the reader is
     *             {@code null}.
     */
    private void add(String format, FormatReader reader)
    {
        if (!isValidFormat(format))
        {
            throw new IllegalArgumentException("Invalid format name: " + format);
        }
        if (reader == null)
        {
            throw new IllegalArgumentException("Format reader must not be null: " + format);
        }
        if (readers.containsKey(format))
        {
            throw new IllegalArgumentException("Format already registered: " + format);
        }
        formatList.add(format);
        readers.put(format, reader);
    }
}
