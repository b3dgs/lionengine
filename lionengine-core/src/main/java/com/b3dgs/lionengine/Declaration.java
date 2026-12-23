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

import java.util.List;

/**
 * What a parameter is and the constraints of its value, declared once: filled by a {@link ParameterBuilder}, then kept
 * by the {@link Parameter} it ends with (ADR-0331, ADR-0339, ADR-0340, ADR-0481).
 *
 * <p>
 * Never changed once its builder ended: the parameter that keeps it is immutable. How an editor shows the parameter is
 * apart, in its {@link Presentation}, since the element of a list has none.
 * </p>
 *
 * @param <T> The value type.
 */
final class Declaration<T>
{
    /** The parameter name. */
    final String name;
    /** The type. */
    final Parameter.Type type;
    /** The value reader of the type; set after the creation for a map and a union. */
    ValueReader<T> reader;
    /** The values of a choice, empty for another type. */
    final List<String> choices;
    /** The schema of a nested object, {@code null} for another type. */
    final Schema schema;
    /** The element of a list or the value of a map, {@code null} for another type. */
    final Parameter<?> element;
    /** The key of a map, {@code null} for another type. */
    Parameter<String> key;
    /** The unit. */
    Unit unit = Unit.NONE;
    /** The minimum, {@code null} if none. */
    Number min;
    /** The maximum, {@code null} if none. */
    Number max;
    /** The step, {@code null} if none. */
    Number step;
    /** The minimum count of a list. */
    int minCount;
    /** The maximum count of a list, {@link Integer#MAX_VALUE} if none. */
    int maxCount = Integer.MAX_VALUE;
    /** The list member of the same object of the same count, {@code null} if none. */
    Parameter<?> sameCount;
    /** The number member of the same object this one is no less than, {@code null} if none. */
    Parameter<T> notBelow;
    /** Whether a color is opaque only. */
    boolean opaque;
    /** Whether the comment member of a map is a comment. */
    boolean commentSkipped;
    /** Whether the members of a nested object are named with their path in the errors. */
    boolean dotted;
    /** The length bounds of a text, in characters. */
    LengthRange length = LengthRange.ANY;
    /** The forms of a union, empty for another type. */
    List<Parameter<?>> forms = List.of();

    /**
     * Creates a declaration without constraint.
     *
     * @param name The parameter name.
     * @param type The type.
     * @param reader The value reader of the type, {@code null} when set afterwards.
     * @param choices The values of a choice, empty for another type.
     * @param schema The schema of a nested object, {@code null} for another type.
     * @param element The element of a list or the value of a map, {@code null} for another type.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    Declaration(String name,
                Parameter.Type type,
                ValueReader<T> reader,
                List<String> choices,
                Schema schema,
                Parameter<?> element)
    {
        if (name == null || name.isEmpty())
        {
            throw new IllegalArgumentException("Parameter name must not be null or empty");
        }
        this.name = name;
        this.type = type;
        this.reader = reader;
        this.choices = choices;
        this.schema = schema;
        this.element = element;
    }

    /**
     * Tells whether this is a registered object: an object without schema, started by
     * {@link Schema#registeredObject(String)}, whose schema the registry of its key gives.
     *
     * @return {@code true} for a registered object.
     */
    boolean isRegistered()
    {
        return type == Parameter.Type.OBJECT && schema == null;
    }
}
