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

import com.b3dgs.lionengine.JsonWriter;

/**
 * A tool of the agent server and the JSON Schema of its arguments (editor-agents.md, "The tools", ADR-0415), as
 * {@code tools/list} gives it.
 *
 * @param name The name of the tool.
 * @param description What it does.
 * @param parameters Its arguments.
 */
record ToolDefinition(String name, String description, List<Parameter> parameters)
{
    /** Member of the type of a JSON Schema. */
    private static final String TYPE = "type";
    /** Member of the description of a JSON Schema. */
    private static final String MEMBER_DESCRIPTION = "description";
    /** Type of an object. */
    private static final String OBJECT = "object";

    /**
     * Writes the tool as {@code tools/list} gives it: name, description and input schema.
     *
     * @param writer The writer, at a value.
     */
    void write(JsonWriter writer)
    {
        writer.beginObject().name("name").value(name).name(MEMBER_DESCRIPTION).value(description);
        writer.name("inputSchema").beginObject().name(TYPE).value(OBJECT).name("properties").beginObject();
        for (final Parameter parameter : parameters)
        {
            writer.name(parameter.name()).beginObject().name(TYPE).value(parameter.type());
            if (parameter.items() != null)
            {
                writer.name("items").beginObject().name(TYPE).value(parameter.items()).endObject();
            }
            writer.name(MEMBER_DESCRIPTION).value(parameter.description()).endObject();
        }
        writer.endObject().name("required").beginArray();
        for (final Parameter parameter : parameters)
        {
            if (parameter.required())
            {
                writer.value(parameter.name());
            }
        }
        writer.endArray().name("additionalProperties").value(false).endObject().endObject();
    }

    /**
     * An argument of a tool.
     *
     * @param name The name.
     * @param type The JSON Schema type: {@code string}, {@code integer}, {@code object}, {@code array}.
     * @param items The type of the elements of an array, {@code null} for another type.
     * @param description What it is.
     * @param required {@code true} if it must be given.
     */
    record Parameter(String name, String type, String items, String description, boolean required)
    {
        /**
         * Creates a text argument.
         *
         * @param name The name.
         * @param description What it is.
         * @param required {@code true} if it must be given.
         * @return The argument.
         */
        static Parameter text(String name, String description, boolean required)
        {
            return new Parameter(name, "string", null, description, required);
        }

        /**
         * Creates a count argument.
         *
         * @param name The name.
         * @param description What it is.
         * @param required {@code true} if it must be given.
         * @return The argument.
         */
        static Parameter count(String name, String description, boolean required)
        {
            return new Parameter(name, "integer", null, description, required);
        }

        /**
         * Creates an object argument.
         *
         * @param name The name.
         * @param description What it is.
         * @return The argument, optional.
         */
        static Parameter object(String name, String description)
        {
            return new Parameter(name, OBJECT, null, description, false);
        }

        /**
         * Creates an argument of an array of objects.
         *
         * @param name The name.
         * @param description What it is.
         * @return The argument, required.
         */
        static Parameter objects(String name, String description)
        {
            return new Parameter(name, "array", OBJECT, description, true);
        }
    }
}
