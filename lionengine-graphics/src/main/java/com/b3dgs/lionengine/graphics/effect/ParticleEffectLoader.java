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
package com.b3dgs.lionengine.graphics.effect;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a particle effect from its definition file, with the particle files it names (REQ-PART-015, REQ-DEF-001).
 *
 * <p>
 * An effect is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}, whose required member
 * {@code parts} is a list of at least one object, one emitter each, in the order they are updated and drawn:
 * </p>
 *
 * <ul>
 * <li>{@code particles}, required: the key of a particle file ({@value ParticleLoader#FORMAT});</li>
 * <li>{@code sheet}: the id of the sprite sheet of the particles, the key of its file; squares of their color without
 * it. The sheet is not loaded: the game loads those of {@link ParticleEffectDefinition#getSheets()};</li>
 * <li>{@code capacity}: the most particles of the part alive at once, over every play of the effect, {@code 64} by
 * default;</li>
 * <li>{@code burst}: the particles thrown at once at the end of the delay, {@code 0} by default;</li>
 * <li>{@code delay} and {@code duration}, in seconds, {@code 0} by default: the time before the first particles, then
 * the time the rate of the particle file is emitted for; or {@code endless}, {@code true} to emit until the game stops
 * the effect;</li>
 * <li>{@code offset}: {@code [x, y]}, the place of the emitter from the place of the effect, in meters, Y up;</li>
 * <li>{@code layer}: added to the layer of the effect, {@code 0} by default.</li>
 * </ul>
 *
 * <p>
 * Any other member but {@code comment} is an error, and so is a part that throws nothing, or that has both a duration
 * and no end. Every error is a {@link DefinitionException} giving the key of the file, the line, the column and the
 * JSON path of the faulty value. Threads: any thread; the loader keeps its resources only and returns an immutable
 * definition.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleEffectLoader
{
    /** Format of a particle effect file. */
    public static final String FORMAT = "lionengine.particle-effect";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a particle effect file, the one its reader reads through.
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
        return ParticleEffectSchema.SCHEMA;
    }

    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the effects and the particle files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public ParticleEffectLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the effects and the particle files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ParticleEffectLoader(Resources resources, JsonReader reader)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads an effect from its file.
     *
     * @param key The resource key of the effect file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file or a particle file it names is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file or a particle file it names is not valid: JSON, format, version, or an
     *             unknown, wrongly typed or refused field.
     */
    public ParticleEffectDefinition load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        final Configuration file = new Configuration(resources.readJson(key, reader).asObject());
        return ParticleEffectFile.read(file, new ParticleLoader(resources, reader)::load);
    }
}
