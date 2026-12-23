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
package com.b3dgs.lionengine.editor;

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * The arguments of a call of a tool of the agent server (editor-agents.md, "The tools", ADR-0415), checked against the
 * arguments of its {@link ToolDefinition}: an unknown, missing or mistyped argument is refused with
 * {@link InvalidParamsException}.
 */
final class ToolArguments
{
    /** Prefix of the refusal of an argument. */
    private static final String ARGUMENT = "Argument ";
    /** Separator of a message. */
    private static final String COLON = ": ";
    /** No argument. */
    private static final JsonObject NONE = new JsonReader().read("{}", "arguments").asObject();

    /** The arguments given. */
    private final JsonObject arguments;

    /**
     * Checks the arguments of a call.
     *
     * @param tool The tool.
     * @param arguments The arguments given, {@code null} for none.
     * @throws InvalidParamsException If an argument is unknown or a required one is missing.
     */
    ToolArguments(ToolDefinition tool, JsonValue arguments) throws InvalidParamsException
    {
        if (arguments != null && arguments.getKind() != JsonValue.Kind.OBJECT)
        {
            throw new InvalidParamsException("Arguments not an object");
        }
        this.arguments = arguments == null ? NONE : arguments.asObject();
        final List<ToolDefinition.Parameter> parameters = tool.parameters();
        for (int i = 0; i < this.arguments.size(); i++)
        {
            final String name = this.arguments.getKey(i);
            if (parameters.stream().noneMatch(parameter -> parameter.name().equals(name)))
            {
                throw new InvalidParamsException("Unknown argument of " + tool.name() + COLON + name);
            }
        }
        for (final ToolDefinition.Parameter parameter : parameters)
        {
            if (parameter.required() && !this.arguments.has(parameter.name()))
            {
                throw new InvalidParamsException("Missing argument of " + tool.name() + COLON + parameter.name());
            }
        }
    }

    /**
     * Returns a text argument.
     *
     * @param name The name.
     * @return The text, {@code null} if not given.
     * @throws InvalidParamsException If it is not a text.
     */
    String text(String name) throws InvalidParamsException
    {
        final JsonValue value = arguments.get(name);
        String text = null;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.STRING)
            {
                throw new InvalidParamsException(ARGUMENT + name + " not a string");
            }
            text = value.asString();
        }
        return text;
    }

    /**
     * Returns a count argument.
     *
     * @param name The name.
     * @param min The smallest count.
     * @param max The largest count.
     * @param missing The count when not given.
     * @return The count.
     * @throws InvalidParamsException If it is not an integer in [min, max].
     */
    int count(String name, int min, int max, int missing) throws InvalidParamsException
    {
        final JsonValue value = arguments.get(name);
        int count = missing;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.LONG || value.asLong() < min || value.asLong() > max)
            {
                throw new InvalidParamsException(ARGUMENT + name + " not an integer in [" + min + ", " + max + "]");
            }
            count = value.asInt();
        }
        return count;
    }

    /**
     * Returns an array argument.
     *
     * @param name The name.
     * @return The array, {@code null} if not given.
     * @throws InvalidParamsException If it is not an array.
     */
    JsonArray array(String name) throws InvalidParamsException
    {
        final JsonValue value = arguments.get(name);
        JsonArray array = null;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.ARRAY)
            {
                throw new InvalidParamsException(ARGUMENT + name + " not an array");
            }
            array = value.asArray();
        }
        return array;
    }

    /**
     * Returns an object argument.
     *
     * @param name The name.
     * @return The object, {@code null} if not given.
     * @throws InvalidParamsException If it is not an object.
     */
    JsonObject object(String name) throws InvalidParamsException
    {
        final JsonValue value = arguments.get(name);
        JsonObject object = null;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.OBJECT)
            {
                throw new InvalidParamsException(ARGUMENT + name + " not an object");
            }
            object = value.asObject();
        }
        return object;
    }
}
