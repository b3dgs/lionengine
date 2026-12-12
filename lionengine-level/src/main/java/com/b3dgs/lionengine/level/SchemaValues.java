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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The reading of the values of a schema the caller gives, such as the level properties: every parameter read through
 * its declaration, so that each value is checked by its parameter and {@link Configuration#checkAllRead()} then refuses
 * a member no parameter reads.
 *
 * <p>
 * A group of alternatives is read first, then the members of its present alternative only. The members of a nested
 * object, of the objects of a list or a map and of an object form of a union are read by the same rules. A registered
 * object, whose schema only its registry knows, is not read: its members are refused as not read.
 * </p>
 */
final class SchemaValues
{
    /**
     * Reads every parameter of a schema.
     *
     * @param schema The schema (never {@code null}).
     * @param configuration The configuration of the object of its values (never {@code null}).
     * @throws DefinitionException If a value is missing, of the wrong type or refused by its parameter, or members of
     *             two alternatives of a group are present.
     */
    static void read(Schema schema, Configuration configuration)
    {
        final List<Parameter<?>> absent = new ArrayList<>();
        final int groups = schema.getAlternativesCount();
        for (int i = 0; i < groups; i++)
        {
            final Alternatives group = schema.getAlternatives(i);
            final int present = group.read(configuration);
            final int count = group.getCount();
            for (int j = 0; j < count; j++)
            {
                if (j != present)
                {
                    absent.addAll(group.getMembers(j));
                }
            }
        }
        final int count = schema.getCount();
        for (int i = 0; i < count; i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (!contains(absent, parameter))
            {
                visit(parameter, parameter.read(configuration));
            }
        }
    }

    /**
     * Reads the members of the objects of a value read.
     *
     * @param parameter The parameter of the value.
     * @param value The value read, {@code null} if absent.
     * @throws DefinitionException If a member of an object of the value is refused.
     */
    private static void visit(Parameter<?> parameter, Object value)
    {
        if (parameter.getType() == Parameter.Type.UNION)
        {
            final int form = parameter.formOf(value);
            if (form >= 0)
            {
                visit(parameter.getForms().get(form), value);
            }
        }
        else if (value instanceof final Configuration object && parameter.getSchema() != null)
        {
            read(parameter.getSchema(), object);
        }
        else if (value instanceof final List<?> list && parameter.getElement() != null)
        {
            visitAll(parameter.getElement(), list);
        }
        else if (value instanceof final Map<?, ?> map && parameter.getElement() != null)
        {
            visitAll(parameter.getElement(), map.values());
        }
    }

    /**
     * Reads the members of the objects of the elements of a list or the values of a map.
     *
     * @param element The parameter of each element.
     * @param values The elements.
     * @throws DefinitionException If a member of an object of an element is refused.
     */
    private static void visitAll(Parameter<?> element, Collection<?> values)
    {
        for (final Object value : values)
        {
            visit(element, value);
        }
    }

    /**
     * Tells whether a parameter is in a list, by identity.
     *
     * @param parameters The parameters.
     * @param parameter The parameter.
     * @return {@code true} if listed.
     */
    private static boolean contains(List<Parameter<?>> parameters, Parameter<?> parameter)
    {
        boolean found = false;
        final int count = parameters.size();
        for (int i = 0; !found && i < count; i++)
        {
            found = parameters.get(i) == parameter;
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private SchemaValues()
    {
        throw new UnsupportedOperationException();
    }
}
