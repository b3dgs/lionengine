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
package com.b3dgs.lionengine.ecs;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * Factory of a trait type for object definition files: reads the parameter object of its registry id once, when a
 * definition is read, into an initializer of the pooled instances (REQ-RT-007, REQ-DEF-002, ADR-0020, ADR-0032,
 * ADR-0117, ADR-0132).
 *
 * <p>
 * Registered with its id and the {@link TraitStorage} of its type in a {@link TraitFactoryRegistry}. Called by
 * {@link ObjectDefinition#read(com.b3dgs.lionengine.JsonValue, TraitFactoryRegistry)} for each trait of the file that
 * names its id, with the parameter object of that trait. The factory reads every parameter it supports by name and
 * type, with the defaults of its trait, checks their ranges with {@link Configuration#createError(String, String)}, and
 * returns an initializer holding the values read. The registry then fails on any member the factory did not read,
 * except {@link Configuration#COMMENT}: a typo is an error, never ignored.
 * </p>
 *
 * <p>
 * Parameter names are the trait field names in lower camel case, in the units of the trait (ADR-0032). The
 * configuration is valid during the call only: the initializer must copy the values, not keep the configuration.
 * Called on the thread that reads the definition; it must not change the world.
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
@FunctionalInterface
public interface TraitFactory<T>
{
    /**
     * Reads the parameters of the trait.
     *
     * @param parameters The parameter object of the trait in the definition file (never {@code null}); valid during
     *            the call only.
     * @return The initializer of the instances of objects created from the definition (never {@code null}).
     * @throws DefinitionException If a parameter is missing, of the wrong type or invalid.
     */
    TraitInitializer<T> read(Configuration parameters);
}
