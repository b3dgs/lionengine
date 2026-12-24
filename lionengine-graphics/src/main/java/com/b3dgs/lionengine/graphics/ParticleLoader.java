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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a particle definition from its definition file (REQ-PART-004, REQ-DEF-001, ADR-0211, ADR-0032).
 *
 * <p>
 * A definition is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}, one definition per file.
 * Every member but {@code format} and {@code version} is optional and keeps the default of the
 * {@link ParticleDefinitionBuilder} when missing; each is read in the words of the builder method of the same name:
 * </p>
 *
 * <ul>
 * <li>{@code rate}: particles per second, a number, zero or positive;</li>
 * <li>{@code area}: an object of {@code shape} ({@code POINT}, {@code RECTANGLE} or {@code CIRCLE}), {@code width}
 * and {@code height} in meters, zero or positive;</li>
 * <li>{@code direction}: an object of {@code angle} and {@code spread} in degrees, the spread in {@code [0, 360]};</li>
 * <li>{@code speed} (zero or positive), {@code life} (positive): meters per second and seconds, each a number or a
 * range {@code [min, max]};</li>
 * <li>{@code gravity}: {@code [x, y]} in meters per second squared; {@code drag}: per second, zero or positive;</li>
 * <li>{@code ground}: what happens to a particle that meets the ground of its emitter, an object of {@code contact}
 * ({@code DIE} or {@code STAY}), {@code bounces} (a whole number, from {@code 0}), {@code restitution} and
 * {@code friction}, in {@code [0, 1]};</li>
 * <li>{@code size}: an object of {@code start} and {@code end}, each a number or a range in meters, zero or
 * positive;</li>
 * <li>{@code color}: an object of {@code start} and {@code end}, written {@code "#RRGGBB"};</li>
 * <li>{@code opacity}: an object of {@code start} and {@code end}, in {@code [0, 1]};</li>
 * <li>{@code easing}: the name of an {@link com.b3dgs.lionengine.Easing};</li>
 * <li>{@code rotation}: an object of {@code start} (degrees) and {@code spin} (degrees per second), each a number or a
 * range, and {@code aligned} (a boolean, the image turned where the particle goes);</li>
 * <li>{@code frames}: an object of {@code first} and {@code last} (whole numbers, from {@code 0}, in order) and
 * {@code choice} ({@code RANDOM} or {@code LIFE});</li>
 * <li>{@code blend}: the name of a {@link com.b3dgs.lionengine.render.BlendMode};</li>
 * <li>{@code comment}: documentation, at any level.</li>
 * </ul>
 *
 * <p>
 * A member missing from a group keeps its default too. Any other field is an error. Every error is a
 * {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of the faulty value
 * and the field; a value out of range (a negative size, an opacity above one) is refused by the parameter of its
 * member, which locates the error there. Threads: any thread; the loader keeps its resources only and returns an
 * immutable definition.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleLoader
{
    /** Format of a particle definition. */
    public static final String FORMAT = "lionengine.particles";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a particle definition file, the one its reader reads through.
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
        return ParticleSchema.SCHEMA;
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
    public ParticleLoader(Resources resources)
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
    public ParticleLoader(Resources resources, JsonReader reader)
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
     * @param key The resource key of the definition file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is not valid: JSON, format, version, or an unknown, wrongly typed or
     *             refused field.
     */
    public ParticleDefinition load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return ParticleDefinitionFile.read(resources.readJson(key, reader).asObject());
    }
}
