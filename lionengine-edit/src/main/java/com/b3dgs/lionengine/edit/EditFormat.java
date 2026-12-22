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
package com.b3dgs.lionengine.edit;

import com.b3dgs.lionengine.Schema;

/**
 * A format a document can be opened in: its name, its schema or none, and its check (ADR-0332 decision 3, ADR-0344).
 *
 * <p>
 * The name is the text of the {@code format} member of the root of its files, such as {@code lionengine.particles}.
 * The schema is the one its reader reads through (ADR-0331), {@code null} for a format that has none, such as
 * {@code lionengine.strings}. The check is the engine's own reader of the format ({@link DocumentCheck}): a document
 * is opened only in a format with a check, so the editor never opens a file it cannot check. A front-end builds its
 * edit formats from the engine readers it knows, for example:
 * </p>
 *
 * <pre>
 * new EditFormat(ParticleLoader.FORMAT,
 *                ParticleLoader.getSchema(),
 *                (root, resources, key) -&gt; new ParticleLoader(resources).load(key));
 * </pre>
 *
 * <p>
 * Immutable and thread-safe when its check is.
 * </p>
 *
 * @param name The name of the format, the text of the {@code format} member of its files (never {@code null}).
 * @param schema The schema of the format, {@code null} if the format has none ({@link #hasSchema()}).
 * @param check The check of the format, its engine reader (never {@code null}).
 * @since 11.0.0
 */
public record EditFormat(String name, Schema schema, DocumentCheck check)
{
    /**
     * Creates a format.
     *
     * @param name The name of the format (never {@code null}).
     * @param schema The schema of the format, {@code null} if the format has none.
     * @param check The check of the format (never {@code null}).
     * @throws IllegalArgumentException If {@code name} or {@code check} is {@code null}.
     */
    public EditFormat
    {
        if (name == null || check == null)
        {
            throw new IllegalArgumentException("Name and check must not be null");
        }
    }

    /**
     * Tells whether the format has a schema.
     *
     * @return {@code true} if {@link #schema()} gives one.
     */
    public boolean hasSchema()
    {
        return schema != null;
    }
}
