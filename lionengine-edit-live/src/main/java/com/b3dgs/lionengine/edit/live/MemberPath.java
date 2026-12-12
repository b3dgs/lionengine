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
package com.b3dgs.lionengine.edit.live;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.Operation;

/**
 * The place of a row of the inspector in a document, read and written through the rule of a field of {@code edit}
 * ({@link FieldPath}, ADR-0360): the members and items from the object of the file or of a trait down to one value,
 * each with the parameter that describes it (ADR-0354, nested parameters of 2026-12-11, ADR-0356).
 *
 * <p>
 * The names, pointers, values read and operations written are those of {@link FieldPath}: a {@code replace} of the
 * pointer when the value is written, otherwise the {@code add} of the first level not written. Built once with its
 * page; a read allocates nothing, a write allocates its operation.
 * </p>
 */
final class MemberPath
{
    /**
     * Escapes a token of a JSON pointer.
     *
     * @param token The token.
     * @return The token with {@code ~} and {@code /} escaped.
     */
    static String escape(String token)
    {
        return FieldPath.escape(token);
    }

    /**
     * Tells whether a type is a number.
     *
     * @param type The type.
     * @return {@code true} for an integer, a long or a real.
     */
    static boolean isNumber(Parameter.Type type)
    {
        return FieldPath.isNumber(type);
    }

    /** The rule of the field. */
    private final FieldPath field;

    /**
     * Creates the path of a member of the object of the file or of a trait.
     *
     * @param prefix The pointer of the object ({@code ""} for the root of the file).
     * @param parameter The parameter of the member.
     */
    MemberPath(String prefix, Parameter<?> parameter)
    {
        this(new FieldPath(prefix, parameter));
    }

    /**
     * Creates a path.
     *
     * @param field The rule of the field.
     */
    private MemberPath(FieldPath field)
    {
        this.field = field;
    }

    /**
     * Returns the path of a member of the group of this path.
     *
     * @param member The parameter of the member, in the schema of the group.
     * @return The path one level down.
     */
    MemberPath member(Parameter<?> member)
    {
        return new MemberPath(field.member(member));
    }

    /**
     * Returns the path of an item of the range or of the list of fixed count of this path.
     *
     * @param index The index of the item.
     * @return The path one level down, named {@code min} or {@code max} in a range, its index in a list.
     */
    MemberPath item(int index)
    {
        return new MemberPath(field.item(index));
    }

    /**
     * Returns the path of an element of the list of groups of this path, the names of its rows starting from its
     * members (ADR-0356).
     *
     * @param index The index of the element.
     * @return The path one level down, with an empty name.
     */
    MemberPath element(int index)
    {
        return new MemberPath(field.element(index));
    }

    /**
     * Returns the rule of the field.
     *
     * @return The rule.
     */
    FieldPath getField()
    {
        return field;
    }

    /**
     * Returns the parameter of the value of the path.
     *
     * @return The parameter, an element for an item.
     */
    Parameter<?> getParameter()
    {
        return field.getParameter();
    }

    /**
     * Returns the name of the row.
     *
     * @return The names of the levels joined by {@code .}.
     */
    String getName()
    {
        return field.getName();
    }

    /**
     * Returns the pointer of the value.
     *
     * @return The pointer.
     */
    String getPointer()
    {
        return field.getPointer();
    }

    /**
     * Returns the default of the value: the default of the member, or the item of the default of its range or list.
     *
     * @return The default, {@code null} if none.
     */
    Object getDefault()
    {
        return field.getDefault();
    }

    /**
     * Returns the value written in the document. Allocates nothing.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @return The value, the number of a range written as one number, {@code null} if not written.
     */
    JsonValue read(JsonObject parent)
    {
        return field.read(parent);
    }

    /**
     * Returns the operation that writes a new value.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @param value The value: a {@link Long}, a {@link Double}, a {@link Boolean} or a {@link String}.
     * @return The operation.
     */
    Operation write(JsonObject parent, Object value)
    {
        return field.write(parent, value);
    }
}
