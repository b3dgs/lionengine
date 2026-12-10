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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a particle definition from its definition file, and reports the error of a broken file with its file, line,
 * column and field (REQ-PART-004, REQ-DEF-002, ADR-0211).
 *
 * <p>
 * A definition is a JSON file of format {@code lionengine.particles}, version 1, every other member being optional
 * and keeping the default of the definition builder when missing; for example {@code particles/sparks.json}, the
 * sparks of {@link ParticleExample} written as data:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.particles",
 *   "version": 1,
 *   "direction": {"angle": 90, "spread": 120},
 *   "speed": [3, 6],
 *   "life": [0.3, 0.6],
 *   "gravity": [0, -9.8],
 *   "size": {"start": 0.125, "end": 0.125},
 *   "color": {"start": "#FFE060", "end": "#C02000"},
 *   "opacity": {"start": 1, "end": 0},
 *   "blend": "ADDITIVE"
 * }
 * </pre>
 *
 * <p>
 * {@link ParticleLoader#load(Resources, ResourceKey)} reads it through {@link Resources} and returns the definition,
 * which a game gives to as many emitters as it needs. A mistake in the file is a {@link DefinitionException} naming
 * the file, the line, the column and the JSON path of the faulty value, and the field.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleLoaderExample
{
    /** Key of the sparks definition. */
    public static final ResourceKey SPARKS = new ResourceKey("particles/sparks.json");
    /** Key of a definition with a mistake. */
    public static final ResourceKey BROKEN = new ResourceKey("particles/broken.json");

    /**
     * Private constructor.
     */
    private ParticleLoaderExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads {@link #SPARKS} and tries {@link #BROKEN}.
     *
     * @param resources The resources holding the definitions.
     * @return The sparks definition, and the error of the broken one.
     */
    public static Result run(Resources resources)
    {
        // #region particle-load
        final ParticleDefinition sparks = ParticleLoader.load(resources, SPARKS);
        // #endregion particle-load
        DefinitionException error = null;
        try
        {
            ParticleLoader.load(resources, BROKEN);
        }
        catch (final DefinitionException exception)
        {
            error = exception;
        }
        return new Result(sparks, error);
    }

    /**
     * Result of the example.
     *
     * @param sparks The definition read from the sparks file.
     * @param error The error of the broken definition: its message gives the file, line, column, JSON path and field.
     * @since 11.0.0
     */
    public record Result(ParticleDefinition sparks, DefinitionException error)
    {
        // Value type of the example.
    }
}
