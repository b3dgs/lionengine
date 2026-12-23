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
package com.b3dgs.lionengine.composition.level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The values of an object of a registry id read through the schema of the factory of the id, creating nothing
 * (decision 9 of the level format, ADR-0383): each parameter reads its value, which it checks, so that a value of the
 * wrong type or out of its range is refused at its place, and the caller then refuses a member no parameter read.
 *
 * <p>
 * The present alternative of each group is read, the members of the others skipped; the members of a nested object,
 * of the objects of a list and of the values of a map, and the object form of a union, are read by the same rules. The
 * members of a registered object, whose schema only its registry knows, are left unread.
 * </p>
 */
final class KindValues
{
    /**
     * Reads the values of a schema.
     *
     * @param schema The schema of the factory.
     * @param values The values, whose members the parameters read.
     * @throws DefinitionException If a value is missing, of the wrong type or refused by its parameter, or members of
     *             two alternatives of a group are given.
     */
    static void read(Schema schema, Configuration values)
    {
        final Set<Parameter<?>> skipped = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int group = 0; group < schema.getAlternativesCount(); group++)
        {
            skip(schema.getAlternatives(group), values, skipped);
        }
        for (int index = 0; index < schema.getCount(); index++)
        {
            final Parameter<?> parameter = schema.get(index);
            if (!skipped.contains(parameter))
            {
                readNested(parameter, parameter.read(values));
            }
        }
    }

    /**
     * Reads the group of alternatives and lists the members of the alternatives that are not present.
     *
     * @param group The group.
     * @param values The values.
     * @param skipped The parameters not to read, completed.
     * @throws DefinitionException If members of two alternatives are given, or a required group has none.
     */
    private static void skip(Alternatives group, Configuration values, Set<Parameter<?>> skipped)
    {
        final int present = group.read(values);
        for (int alternative = 0; alternative < group.getCount(); alternative++)
        {
            if (alternative != present)
            {
                skipped.addAll(group.getMembers(alternative));
            }
        }
    }

    /**
     * Reads the members of the objects held by a value.
     *
     * @param parameter The parameter of the value.
     * @param value The value it read, {@code null} when absent.
     * @throws DefinitionException If a member of an object is refused.
     */
    private static void readNested(Parameter<?> parameter, Object value)
    {
        final Parameter<?> element = parameter.getElement();
        if (parameter.getType() == Parameter.Type.UNION && parameter.formOf(value) >= 0)
        {
            readNested(parameter.getForms().get(parameter.formOf(value)), value);
        }
        else if (value instanceof final Configuration object && parameter.getSchema() != null)
        {
            read(parameter.getSchema(), object);
        }
        else if (element != null && value instanceof final Map<?, ?> map)
        {
            readElements(element, new ArrayList<>(map.values()));
        }
        else if (element != null && value instanceof final List<?> list)
        {
            readElements(element, list);
        }
    }

    /**
     * Reads the members of the objects of the elements of a list or of the values of a map.
     *
     * @param element The parameter of an element.
     * @param elements The elements read.
     * @throws DefinitionException If a member of an object is refused.
     */
    private static void readElements(Parameter<?> element, List<?> elements)
    {
        for (int index = 0; index < elements.size(); index++)
        {
            readNested(element, elements.get(index));
        }
    }

    /**
     * Private constructor.
     */
    private KindValues()
    {
        throw new UnsupportedOperationException();
    }
}
