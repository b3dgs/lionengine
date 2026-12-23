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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a water definition from its file (REQ-EDIT-002, REQ-DEF-001, REQ-DEF-002, ADR-0032, ADR-0357).
 *
 * <p>
 * A water is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}, one water per file. The members
 * {@code format}, {@code version} and {@code line} are required; every other one is optional and keeps its default when
 * missing. A file of these three alone is a still and clear water: no tide, no ripple, no tint and no surface line, so
 * a file gives the size of each effect it wants (ADR-0483). Lines are rows of pixels, Y down: level lines from the top
 * of the level for the rest line, lines of the frame for the others:
 * </p>
 *
 * <ul>
 * <li>{@code line}: a whole number of lines, at least {@code 0}, required: the level line of the surface at rest;</li>
 * <li>{@code band}: a whole number of lines, at least {@code 1}, default {@code 1}: the height of each band of the
 * water from the surface, the game naming their rows;</li>
 * <li>{@code tide}: {@code lines} (a whole number, at least {@code 0}, default {@code 0}) and {@code seconds} (above
 * {@code 0}, default {@code 6}): the surface is {@code line + round(lines * sin(2 * pi * time / seconds))};</li>
 * <li>{@code ripple}: {@code amplitude} (pixels, at least {@code 0}, default {@code 0}), {@code length} (lines, above
 * {@code 0}, default {@code 14}), {@code speed} (lines per second, default {@code 20}) and {@code strip} (lines, at
 * least {@code 1}, default {@code 2}): the sine wave that shifts the lines under the surface, {@code strip} lines in a
 * row sharing a shift, moved by whole lines;</li>
 * <li>{@code tint}: {@code color} (an opaque color {@code #RRGGBB}, default {@code #FFFFFF}) and {@code opacity} (in
 * {@code [0, 1]}, default {@code 0}): the color laid over what is drawn under the surface;</li>
 * <li>{@code surface}: {@code color} (default {@code #FFFFFF}) and {@code opacity} (default {@code 0}): the line of
 * one pixel that marks the surface;</li>
 * <li>{@code layer}: the render layer of the tint and of the surface line, after which the lines are shifted, default
 * {@code 0};</li>
 * <li>{@code comment}: documentation, at any level.</li>
 * </ul>
 *
 * <p>
 * Any other field is an error. Every error is a {@link DefinitionException} giving the key of the file, the line, the
 * column and the JSON path of the faulty value and the field ({@code ripple.length}): a value out of its range, an
 * unknown member, a value of the wrong kind. Threads: any thread; the loader keeps its resources only, holds no stream
 * once it returns and returns an immutable definition.
 * </p>
 *
 * @since 11.0.0
 */
public final class WaterLoader
{
    /** Format of a water file. */
    public static final String FORMAT = "lionengine.water";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a water file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return WaterSchema.SCHEMA;
    }

    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public WaterLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public WaterLoader(Resources resources, JsonReader reader)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads a definition from its file.
     *
     * @param key The resource key of the water file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is not valid: JSON, format, version, an unknown, wrongly typed or refused
     *             field.
     */
    public WaterDefinition load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return read(new Configuration(resources.readJson(key, reader).asObject()));
    }

    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind or refused by its parameter.
     */
    static WaterDefinition read(Configuration file)
    {
        final WaterDefinition definition = new WaterDefinition(file);
        file.checkAllRead();
        return definition;
    }
}
