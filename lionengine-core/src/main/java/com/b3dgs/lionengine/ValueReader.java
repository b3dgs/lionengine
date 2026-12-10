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
package com.b3dgs.lionengine;

/**
 * Converts a JSON value to the value of a {@link Parameter} of one type, with the errors of {@link Configuration}
 * (ADR-0331).
 *
 * @param <T> The value type.
 */
@FunctionalInterface
interface ValueReader<T>
{
    /**
     * Converts a value.
     *
     * @param configuration The configuration of the object holding the value, for the errors and nested objects.
     * @param value The value, a member or an element of a list member.
     * @param name The parameter name, for the errors.
     * @return The converted value (never {@code null}).
     * @throws DefinitionException If the value is not of the type.
     */
    T read(Configuration configuration, JsonValue value, String name);
}
