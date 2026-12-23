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
package com.b3dgs.lionengine.editor.inspector;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * What the inspector asks the {@link Schema}s of the documents: the kind of a parameter, the step and the form of its
 * values, the alternatives that choose it, the schema of a trait. Pure functions; the rows are built from the answers
 * by the {@link RowBuilder}, the values by {@link Values}.
 */
final class SchemaQueries
{
    /** Step of a real without step and without both bounds. */
    static final BigDecimal REAL_STEP = new BigDecimal("0.01");
    /** Number of steps of the range of a real with both bounds and without step. */
    private static final BigDecimal REAL_DIVISIONS = BigDecimal.valueOf(100L);

    /**
     * Tells whether a list of parameters holds a basic one.
     *
     * @param members The parameters.
     * @return {@code true} if one is basic.
     */
    static boolean hasBasic(List<Parameter<?>> members)
    {
        boolean basic = false;
        final int count = members.size();
        for (int i = 0; i < count && !basic; i++)
        {
            basic = members.get(i).isBasic();
        }
        return basic;
    }

    /**
     * Returns a number as a decimal.
     *
     * @param number The number, may be {@code null}.
     * @return The decimal, {@code null} for {@code null} or a real not finite.
     */
    static BigDecimal decimal(Number number)
    {
        final BigDecimal decimal;
        if (number instanceof Double || number instanceof Float)
        {
            final double real = number.doubleValue();
            decimal = Double.isFinite(real) ? BigDecimal.valueOf(real) : null;
        }
        else
        {
            decimal = number == null ? null : BigDecimal.valueOf(number.longValue());
        }
        return decimal;
    }

    /**
     * Returns the step of a number (desktop-editor.md, "Inspector model").
     *
     * @param number The parameter of the number.
     * @return The declared step, else {@code 1} for an integer, else {@code 1/100} of the range of a real with both
     *         bounds, else {@link #REAL_STEP}.
     */
    static BigDecimal stepOf(Parameter<?> number)
    {
        final BigDecimal declared = decimal(number.getStep());
        final BigDecimal min = decimal(number.getMin());
        final BigDecimal max = decimal(number.getMax());
        final BigDecimal step;
        if (declared != null)
        {
            step = declared;
        }
        else if (number.getType() != Parameter.Type.REAL)
        {
            step = BigDecimal.ONE;
        }
        else if (min != null && max != null && min.compareTo(max) < 0)
        {
            step = max.subtract(min).divide(REAL_DIVISIONS);
        }
        else
        {
            step = REAL_STEP;
        }
        return step;
    }

    /**
     * Returns the form of a value of a union: the form of its JSON kind (ADR-0340).
     *
     * @param union The union.
     * @param value The value written, {@code null} if not written.
     * @return The index of the form, of the default when not written, {@code -1} if none.
     */
    static int formOf(Parameter<?> union, JsonValue value)
    {
        int form = -1;
        if (value == null)
        {
            form = union.getDefault() == null ? -1 : union.formOf(union.getDefault());
        }
        else
        {
            final List<Parameter<?>> forms = union.getForms();
            for (int i = 0; i < forms.size() && form < 0; i++)
            {
                if (accepts(forms.get(i).getType(), value.getKind()))
                {
                    form = i;
                }
            }
        }
        return form;
    }

    /**
     * Tells whether a type is written as a JSON value of a kind.
     *
     * @param type The type.
     * @param kind The kind of the JSON value.
     * @return {@code true} if a value of the type may be of that kind.
     */
    static boolean accepts(Parameter.Type type, JsonValue.Kind kind)
    {
        return switch (type)
        {
            case INTEGER, LONG -> kind == JsonValue.Kind.LONG;
            case REAL -> kind == JsonValue.Kind.LONG || kind == JsonValue.Kind.DOUBLE;
            case BOOLEAN -> kind == JsonValue.Kind.BOOLEAN;
            case TEXT, CHOICE, RESOURCE_KEY, REGISTRY_ID, COLOR -> kind == JsonValue.Kind.STRING;
            case OBJECT, MAP -> kind == JsonValue.Kind.OBJECT;
            case LIST -> kind == JsonValue.Kind.ARRAY;
            case RANGE -> accepts(Parameter.Type.REAL, kind) || kind == JsonValue.Kind.ARRAY;
            default -> true;
        };
    }

    /**
     * Tells whether a parameter is a registered object, read through the schema of its key.
     *
     * @param parameter The parameter.
     * @return {@code true} for an object without schema.
     */
    static boolean isRegistered(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.OBJECT && parameter.getSchema() == null;
    }

    /**
     * Tells whether a parameter is a group, an object with a schema.
     *
     * @param parameter The parameter.
     * @return {@code true} for an object with a schema.
     */
    static boolean isGroup(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.OBJECT && parameter.getSchema() != null;
    }

    /**
     * Returns the path of a member of an object.
     *
     * @param holder The place of the object, {@code null} for the object of the file.
     * @param member The parameter of the member.
     * @return The path.
     */
    static FieldPath member(FieldPath holder, Parameter<?> member)
    {
        return holder == null ? new FieldPath("", member) : holder.member(member);
    }

    /**
     * Returns the group of alternatives of a schema holding a parameter.
     *
     * @param schema The schema.
     * @param parameter The parameter.
     * @return The group, {@code null} if the parameter is in none.
     */
    static Alternatives alternativesOf(Schema schema, Parameter<?> parameter)
    {
        Alternatives found = null;
        for (int i = 0; i < schema.getAlternativesCount() && found == null; i++)
        {
            final Alternatives group = schema.getAlternatives(i);
            for (int j = 0; j < group.getCount() && found == null; j++)
            {
                found = contains(group.getMembers(j), parameter) ? group : null;
            }
        }
        return found;
    }

    /**
     * Tells whether a list holds a parameter.
     *
     * @param members The parameters.
     * @param parameter The parameter, compared by identity.
     * @return {@code true} if held.
     */
    static boolean contains(List<Parameter<?>> members, Parameter<?> parameter)
    {
        boolean contains = false;
        final int count = members.size();
        for (int i = 0; i < count && !contains; i++)
        {
            contains = members.get(i) == parameter;
        }
        return contains;
    }

    /**
     * Returns the schema of a trait.
     *
     * @param registry The registry of the traits.
     * @param id The registry id of the trait.
     * @return The schema, {@code null} if the registry does not know the id or the trait has none.
     */
    static Schema schemaOf(EditorRegistry registry, String id)
    {
        return registry.getTraits().has(id) ? registry.getTraits().getSchema(id) : null;
    }

    /**
     * Tells whether a parameter is a member of the header of a file.
     *
     * @param parameter The parameter.
     * @return {@code true} for {@code format} and {@code version}.
     */
    static boolean isHeader(Parameter<?> parameter)
    {
        final String name = parameter.getName();
        return Configuration.FORMAT.equals(name) || Configuration.VERSION.equals(name);
    }

    /**
     * Tells whether a parameter is a map of registered objects, always shown by the {@code basic} filter.
     *
     * @param parameter The parameter.
     * @return {@code true} for a map whose values are registered objects.
     */
    static boolean isRegisteredMap(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.MAP && isRegistered(parameter.getElement());
    }

    /**
     * Tells whether the first member of a group of alternatives in a schema is a parameter.
     *
     * @param schema The schema.
     * @param group The group.
     * @param parameter The parameter.
     * @return {@code true} if no member of the group is declared before it.
     */
    static boolean isFirst(Schema schema, Alternatives group, Parameter<?> parameter)
    {
        Parameter<?> first = null;
        for (int i = 0; i < schema.getCount() && first == null; i++)
        {
            final Parameter<?> member = schema.get(i);
            first = alternativesOf(schema, member) == group ? member : null;
        }
        return first == parameter;
    }

    /**
     * Returns the alternative of a group written in an object.
     *
     * @param group The group.
     * @param holder The place of the object, {@code null} for the object of the file.
     * @param root The root of the document.
     * @return The index of the first alternative with a member written, {@code -1} if none.
     */
    static int writtenOf(Alternatives group, FieldPath holder, JsonObject root)
    {
        int written = -1;
        for (int i = 0; i < group.getCount() && written < 0; i++)
        {
            final List<Parameter<?>> members = group.getMembers(i);
            for (int j = 0; j < members.size() && written < 0; j++)
            {
                written = member(holder, members.get(j)).read(root) == null ? -1 : i;
            }
        }
        return written;
    }

    /**
     * Returns the kind of the row of a parameter.
     *
     * @param parameter The parameter.
     * @return The kind: the one of its type, {@link RowKind#GROUP} for an object with a schema,
     *         {@link RowKind#READ_ONLY} for a registered object outside a map.
     */
    static RowKind kindOf(Parameter<?> parameter)
    {
        return switch (parameter.getType())
        {
            case OBJECT -> isGroup(parameter) ? RowKind.GROUP : RowKind.READ_ONLY;
            case final Parameter.Type type -> RowKind.valueOf(type.name());
        };
    }

    /**
     * Tells whether a group of alternatives has a basic member.
     *
     * @param group The group.
     * @return {@code true} if one member of one alternative is basic.
     */
    static boolean isBasic(Alternatives group)
    {
        boolean basic = false;
        for (int i = 0; i < group.getCount() && !basic; i++)
        {
            basic = hasBasic(group.getMembers(i));
        }
        return basic;
    }

    /**
     * Tells whether a type is a single value, without rows below it.
     *
     * @param type The type.
     * @return {@code true} for a number, a boolean, a text of any kind and a color.
     */
    static boolean isSingle(Parameter.Type type)
    {
        return switch (type)
        {
            case OBJECT, LIST, MAP, RANGE, UNION, VALUE -> false;
            default -> true;
        };
    }

    /**
     * Returns the keys offered that a map does not write yet.
     *
     * @param keys The keys offered.
     * @param entries The entries written, {@code null} if none.
     * @return The keys not written, in their order; unmodifiable.
     */
    static List<String> unwritten(List<String> keys, JsonObject entries)
    {
        final List<String> free = new ArrayList<>(keys.size());
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            final String key = keys.get(i);
            if (entries == null || !entries.has(key))
            {
                free.add(key);
            }
        }
        return Collections.unmodifiableList(free);
    }

    /**
     * Private constructor.
     */
    private SchemaQueries()
    {
        throw new UnsupportedOperationException();
    }
}
