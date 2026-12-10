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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Writes the groups of alternatives of a schema (ADR-0338) as conditions of JSON Schema (editor-command-line.md,
 * "JSON Schema mapping").
 *
 * <p>
 * Each group is an entry of {@code allOf}, titled by its name, that holds one entry of {@code anyOf} per alternative:
 * one of its members is present, its required members are present, and no member of another alternative of the group
 * is present. An optional group has one more entry: no member of the group is present. A member of an alternative is
 * not in the {@code required} list of the object, its alternative listing it.
 * </p>
 */
final class JsonSchemaAlternatives
{
    /** Title of the entry of an optional group in which no alternative is present. */
    static final String NONE = "none";

    /** The writer. */
    private final JsonWriter writer;
    /** The schema. */
    private final Schema schema;
    /** The names of the members of the groups. */
    private final Set<String> members = new HashSet<>();

    /**
     * Creates the writer of the groups of a schema.
     *
     * @param writer The writer of the document.
     * @param schema The schema.
     */
    JsonSchemaAlternatives(JsonWriter writer, Schema schema)
    {
        this.writer = writer;
        this.schema = schema;
        final int count = schema.getAlternativesCount();
        for (int i = 0; i < count; i++)
        {
            members.addAll(names(schema.getAlternatives(i), -1, false));
        }
    }

    /**
     * Tells whether a parameter is a member of a group of alternatives.
     *
     * @param name The parameter name.
     * @return {@code true} if a group lists it.
     */
    boolean isMember(String name)
    {
        return members.contains(name);
    }

    /**
     * Writes the groups, nothing if the schema has none.
     */
    void write()
    {
        final int count = schema.getAlternativesCount();
        if (count > 0)
        {
            writer.name(JsonSchemaMapping.ALL_OF).beginArray();
            for (int i = 0; i < count; i++)
            {
                writeGroup(schema.getAlternatives(i));
            }
            writer.endArray();
        }
    }

    /**
     * Writes a group.
     *
     * @param group The group.
     */
    private void writeGroup(Alternatives group)
    {
        writer.beginObject();
        writer.name(JsonSchemaMapping.TITLE).value(group.getName());
        writer.name(JsonSchemaMapping.DESCRIPTION).value(group.getDescription());
        writer.name(JsonSchemaMapping.ANY_OF).beginArray();
        final int count = group.getCount();
        for (int i = 0; i < count; i++)
        {
            writeAlternative(group, i);
        }
        if (!group.isRequired())
        {
            writer.beginObject();
            writer.name(JsonSchemaMapping.TITLE).value(NONE);
            writeNoneOf(names(group, -1, false));
            writer.endObject();
        }
        writer.endArray();
        writer.endObject();
    }

    /**
     * Writes an alternative.
     *
     * @param group The group.
     * @param index The index of the alternative.
     */
    private void writeAlternative(Alternatives group, int index)
    {
        writer.beginObject();
        writer.name(JsonSchemaMapping.TITLE).value(group.getAlternative(index));
        writer.name(JsonSchemaMapping.ANY_OF);
        writePresence(names(group, index, true));
        final List<Parameter<?>> parameters = group.getMembers(index);
        final List<String> required = new ArrayList<>();
        final int count = parameters.size();
        for (int i = 0; i < count; i++)
        {
            if (parameters.get(i).isRequired())
            {
                required.add(parameters.get(i).getName());
            }
        }
        if (!required.isEmpty())
        {
            writer.name(JsonSchemaMapping.REQUIRED);
            writeNames(required);
        }
        final List<String> others = names(group, index, false);
        if (!others.isEmpty())
        {
            writeNoneOf(others);
        }
        writer.endObject();
    }

    /**
     * Writes the condition that none of some members is present.
     *
     * @param names The member names.
     */
    private void writeNoneOf(List<String> names)
    {
        writer.name(JsonSchemaMapping.NOT).beginObject();
        writer.name(JsonSchemaMapping.ANY_OF);
        writePresence(names);
        writer.endObject();
    }

    /**
     * Writes an array of conditions, one per member: the member is present.
     *
     * @param names The member names.
     */
    private void writePresence(List<String> names)
    {
        writer.beginArray();
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            writer.beginObject();
            writer.name(JsonSchemaMapping.REQUIRED).beginArray().value(names.get(i)).endArray();
            writer.endObject();
        }
        writer.endArray();
    }

    /**
     * Writes an array of names.
     *
     * @param names The names.
     */
    private void writeNames(List<String> names)
    {
        writer.beginArray();
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            writer.value(names.get(i));
        }
        writer.endArray();
    }

    /**
     * Returns the names of the members of an alternative, or of the other alternatives of a group.
     *
     * @param group The group.
     * @param index The index of the alternative, {@code -1} for none.
     * @param same {@code true} for the members of the alternative, {@code false} for those of the others.
     * @return The names, in declaration order, in a new list.
     */
    private static List<String> names(Alternatives group, int index, boolean same)
    {
        final List<String> names = new ArrayList<>();
        final int count = group.getCount();
        for (int i = 0; i < count; i++)
        {
            final boolean selected = i == index;
            if (selected == same)
            {
                final List<Parameter<?>> parameters = group.getMembers(i);
                final int size = parameters.size();
                for (int j = 0; j < size; j++)
                {
                    names.add(parameters.get(j).getName());
                }
            }
        }
        return names;
    }
}
