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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a skeleton definition from its definition file (REQ-SKEL-007, REQ-DEF-001, ADR-0032, ADR-0501).
 *
 * <p>
 * A definition is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}, one skeleton per file:
 * </p>
 *
 * <ul>
 * <li>{@code sheet}: the id of the sprite sheet of the attachments that name none, usually the key of its definition
 * file;</li>
 * <li>{@code bones}, required, at least one, a parent before its children: each a {@code name}, a {@code parent}, a
 * place {@code x} and {@code y} in pixels and a {@code rotation} in degrees, in the words of {@link SkeletonBone};</li>
 * <li>{@code slots}, in drawing order, the first behind: each a {@code name}, a {@code bone}, its {@code attachments}
 * by name, at least one, and {@code empty}, {@code true} for a slot that shows nothing at first; an attachment is a
 * {@code frame} of a {@code sheet} with its {@code pivotX} and {@code pivotY} ({@link SkeletonPicture});</li>
 * <li>{@code animations}, by name: each a {@code duration} in seconds, a {@code loop} ({@code once}, {@code loop} or
 * {@code ping-pong}) and its {@code bones}: by name of a bone, the list of its keys in time order; a key is a
 * {@code time} in seconds, a {@code rotation} in degrees, a move {@code x} and {@code y} in pixels, a {@code scaleX}
 * and a {@code scaleY}, all added to the bone at rest, then an {@code easing} and a {@code turn} to the next key
 * ({@link SkeletonAnimationBuilder});</li>
 * <li>{@code comment}: documentation, at any level.</li>
 * </ul>
 *
 * <p>
 * Any other field is an error. Every error is a {@link DefinitionException} giving the key of the file, the line, the
 * column and the JSON path of the faulty value and the field. The sheets are not read: the game loads those of
 * {@link SkeletonDefinition#getSheets()}, with a {@link SheetLoader} for example, and the frames are checked against
 * them when a figure is created. Threads: any thread; the loader keeps its resources only and returns an immutable
 * definition.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonLoader
{
    /** Format of a skeleton definition. */
    public static final String FORMAT = "lionengine.skeleton";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a skeleton definition file, the one its reader reads through.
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
        return SkeletonSchema.SCHEMA;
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
    public SkeletonLoader(Resources resources)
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
    public SkeletonLoader(Resources resources, JsonReader reader)
    {
        super();

        this.resources = Checks.notNull(resources, "Resources");
        this.reader = Checks.notNull(reader, "Reader");
    }

    /**
     * Loads a definition from its file.
     *
     * @param key The resource key of the definition file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is not valid: JSON, format, version, or an unknown, wrongly typed or
     *             refused field.
     */
    public SkeletonDefinition load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return SkeletonFile.read(new Configuration(resources.readJson(key, reader).asObject()));
    }
}
