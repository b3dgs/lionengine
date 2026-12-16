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

import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.Operation;

/**
 * The rules of the scope of a player shared by files and levels (ADR-0335 decision 5): which pointers of a schema a
 * player may change, and the refusal of an operation out of scope.
 *
 * <p>
 * A pointer reaches a {@code player-editable} parameter when its tokens name, from the schema given, parameters down
 * to one flagged {@code player-editable} (the whole parameter and anything below it), going through the nested schema
 * of each parameter met on the way; a pointer that ends above such a parameter is allowed only if the value it adds,
 * replaces or removes holds only members that reach {@code player-editable} parameters. A {@code test} changes
 * nothing and is always allowed; a {@code move} or a {@code copy} never is.
 * </p>
 */
final class ScopeRules
{
    /** Start of the message of a refusal. */
    static final String NOT_ALLOWED = "Not allowed for a player: ";

    /**
     * Tells whether a pointer, from a token, reaches only {@code player-editable} parameters of a schema.
     *
     * @param schema The schema of the object the tokens start in.
     * @param tokens The tokens of the pointer.
     * @param from The index of the first token in that object.
     * @param value The value added, replaced or removed at the pointer, {@code null} if unknown.
     * @return {@code true} if allowed.
     */
    static boolean reaches(Schema schema, List<String> tokens, int from, JsonValue value)
    {
        final boolean allowed;
        if (from == tokens.size())
        {
            allowed = members(schema, value);
        }
        else
        {
            final Parameter<?> parameter = find(schema, tokens.get(from));
            allowed = parameter != null && below(parameter, tokens, from + 1, value);
        }
        return allowed;
    }

    /**
     * Tells whether a pointer, below a parameter, reaches only {@code player-editable} parameters: the parameter
     * itself when flagged, else the members of its nested schema, or of the nested schema of the element of its list
     * below the index of an element.
     *
     * @param parameter The parameter of the member the tokens are below.
     * @param tokens The tokens of the pointer.
     * @param from The index of the first token below the member.
     * @param value The value added, replaced or removed at the pointer, {@code null} if unknown.
     * @return {@code true} if allowed.
     */
    private static boolean below(Parameter<?> parameter, List<String> tokens, int from, JsonValue value)
    {
        final boolean allowed;
        if (parameter.isPlayerEditable())
        {
            allowed = true;
        }
        else if (parameter.getElement() != null)
        {
            allowed = from < tokens.size() && below(parameter.getElement(), tokens, from + 1, value);
        }
        else if (parameter.getSchema() != null)
        {
            allowed = reaches(parameter.getSchema(), tokens, from, value);
        }
        else
        {
            allowed = false;
        }
        return allowed;
    }

    /**
     * Tells whether an {@code add}, a {@code replace} or a {@code remove} reaches only {@code player-editable}
     * parameters of a schema: the value it adds, the value it removes, and for a {@code replace} or an {@code add}
     * over a present value both.
     *
     * @param schema The schema of the object the tokens start in.
     * @param tokens The tokens of the pointer.
     * @param from The index of the first token in that object.
     * @param operation The operation.
     * @param current The value at the pointer before the operation, {@code null} if absent.
     * @return {@code true} if allowed.
     */
    static boolean reaches(Schema schema, List<String> tokens, int from, Operation operation, JsonValue current)
    {
        final Operation.Kind kind = operation.getKind();
        boolean allowed = true;
        if (kind != Operation.Kind.REMOVE)
        {
            allowed = reaches(schema, tokens, from, operation.getValue());
        }
        if (allowed && (kind != Operation.Kind.ADD || current != null))
        {
            allowed = reaches(schema, tokens, from, current);
        }
        return allowed;
    }

    /**
     * Creates the refusal of an operation.
     *
     * @param operation The operation out of scope.
     * @return The exception naming the operation and its path.
     */
    static IllegalArgumentException refuse(Operation operation)
    {
        return new IllegalArgumentException(NOT_ALLOWED
                                            + operation.getKind().name().toLowerCase(Locale.ROOT)
                                            + ' '
                                            + operation.getPath().getText());
    }

    /**
     * Tells whether an operation changes nothing.
     *
     * @param operation The operation.
     * @return {@code true} for a {@code test}.
     */
    static boolean isTest(Operation operation)
    {
        return operation.getKind() == Operation.Kind.TEST;
    }

    /**
     * Tells whether an operation adds, replaces or removes a value at its path.
     *
     * @param operation The operation.
     * @return {@code true} for an {@code add}, a {@code replace} or a {@code remove}.
     */
    static boolean isChange(Operation operation)
    {
        final Operation.Kind kind = operation.getKind();
        return kind == Operation.Kind.ADD || kind == Operation.Kind.REPLACE || kind == Operation.Kind.REMOVE;
    }

    /**
     * Tells whether every member of an object reaches a {@code player-editable} parameter.
     *
     * @param schema The schema of the object.
     * @param value The object, {@code null} if unknown.
     * @return {@code true} if the value is an object whose members all reach such a parameter.
     */
    private static boolean members(Schema schema, JsonValue value)
    {
        boolean allowed = value != null && value.getKind() == JsonValue.Kind.OBJECT;
        if (allowed)
        {
            final JsonObject object = value.asObject();
            for (int i = 0; i < object.size() && allowed; i++)
            {
                allowed = reaches(schema, List.of(object.getKey(i)), 0, object.getValue(i));
            }
        }
        return allowed;
    }

    /**
     * Finds a parameter of a schema by its name.
     *
     * @param schema The schema.
     * @param name The name.
     * @return The parameter, {@code null} if none.
     */
    private static Parameter<?> find(Schema schema, String name)
    {
        Parameter<?> found = null;
        for (int i = 0; i < schema.getCount() && found == null; i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (parameter.getName().equals(name))
            {
                found = parameter;
            }
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private ScopeRules()
    {
        throw new UnsupportedOperationException();
    }
}
