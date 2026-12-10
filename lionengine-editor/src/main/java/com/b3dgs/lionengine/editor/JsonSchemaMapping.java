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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;

/**
 * Writes the JSON Schema (draft 2020-12) of a {@link Schema} (ADR-0331 decision 5, editor-command-line.md, "JSON
 * Schema mapping").
 *
 * <p>
 * An object of a schema is a JSON object of its parameters, its required members listed, no other member but
 * {@value Configuration#COMMENT}; each parameter is mapped by its type ({@link JsonSchemaTypes}), with its description,
 * default and the annotations of the engine; each group of alternatives is an entry of {@code allOf}
 * ({@link JsonSchemaAlternatives}). A map of registered objects maps each id of the trait registry to its schema, kept
 * once in {@code $defs}.
 * </p>
 *
 * <p>
 * Not thread-safe; reusable: each {@link #write(String, Schema)} gives a new document.
 * </p>
 */
final class JsonSchemaMapping
{
    /** Dialect of the written schemas. */
    static final String DIALECT = "https://json-schema.org/draft/2020-12/schema";
    /** Keyword of the dialect. */
    static final String SCHEMA = "$schema";
    /** Keyword of the definitions. */
    static final String DEFS = "$defs";
    /** Reference to a definition. */
    static final String DEFS_REF = "#/" + DEFS + '/';
    /** Keyword of a reference. */
    static final String REF = "$ref";
    /** Keyword of the title. */
    static final String TITLE = "title";
    /** Keyword of the description. */
    static final String DESCRIPTION = "description";
    /** Keyword of the type. */
    static final String TYPE = "type";
    /** Keyword of the members of an object. */
    static final String PROPERTIES = "properties";
    /** Keyword of the required members of an object. */
    static final String REQUIRED = "required";
    /** Keyword of the other members of an object. */
    static final String ADDITIONAL = "additionalProperties";
    /** Keyword of all the conditions. */
    static final String ALL_OF = "allOf";
    /** Keyword of any of the conditions. */
    static final String ANY_OF = "anyOf";
    /** Keyword of the negation. */
    static final String NOT = "not";
    /** Type of a JSON object. */
    static final String OBJECT = "object";
    /** Description of the comment member. */
    static final String COMMENT_DESCRIPTION = "A comment, any value, ignored by the engine.";

    /** The trait factories, whose schemas a map of registered objects gives. */
    private final TraitFactoryRegistry registered;
    /** The writer. */
    private final JsonWriter writer = new JsonWriter();
    /** The writer of the types. */
    private final JsonSchemaTypes types;
    /** Whether the document being written refers to the registered objects. */
    private boolean refersRegistered;

    /**
     * Creates a mapping.
     *
     * @param registered The trait factories, whose schemas a map of registered objects gives.
     */
    JsonSchemaMapping(TraitFactoryRegistry registered)
    {
        this.registered = registered;
        types = new JsonSchemaTypes(writer);
    }

    /**
     * Writes the JSON Schema of a schema.
     *
     * @param title The title: the format, or the registry id of a trait.
     * @param schema The schema of the root object.
     * @return The document, UTF-8, two-space layout, final line feed.
     */
    byte[] write(String title, Schema schema)
    {
        writer.reset();
        refersRegistered = false;
        writer.beginObject();
        writer.name(SCHEMA).value(DIALECT);
        writer.name(TITLE).value(title);
        writeObject(schema);
        if (refersRegistered)
        {
            writeDefinitions();
        }
        writer.endObject();
        return writer.toBytes();
    }

    /**
     * Writes the keywords of an object of a schema, in the object being written.
     *
     * @param schema The schema.
     */
    void writeObject(Schema schema)
    {
        final JsonSchemaAlternatives groups = new JsonSchemaAlternatives(writer, schema);
        writer.name(TYPE).value(OBJECT);
        writer.name(PROPERTIES).beginObject();
        boolean comment = false;
        final int count = schema.getCount();
        for (int i = 0; i < count; i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (Configuration.COMMENT.equals(parameter.getName()))
            {
                comment = true;
            }
            writer.name(parameter.getName());
            writeParameter(parameter);
        }
        if (!comment)
        {
            writeComment();
        }
        writer.endObject();
        writeRequired(schema, groups);
        writer.name(ADDITIONAL).value(false);
        groups.write();
    }

    /**
     * Writes the schema of a parameter, as a new object.
     *
     * @param parameter The parameter.
     */
    void writeParameter(Parameter<?> parameter)
    {
        writer.beginObject();
        if (!parameter.getDescription().isEmpty())
        {
            writer.name(DESCRIPTION).value(parameter.getDescription());
        }
        types.writeAnnotations(parameter);
        switch (parameter.getType())
        {
            case OBJECT -> writeNested(parameter);
            case LIST -> writeList(parameter);
            case MAP -> writeMap(parameter);
            case RANGE -> writeRange(parameter);
            case UNION -> writeUnion(parameter);
            default -> types.writeScalar(parameter);
        }
        writer.endObject();
    }

    /**
     * Writes the keywords of a nested object.
     *
     * @param parameter The object parameter.
     */
    private void writeNested(Parameter<?> parameter)
    {
        final Schema schema = parameter.getSchema();
        if (schema == null)
        {
            writer.name(TYPE).value(OBJECT);
        }
        else
        {
            writeObject(schema);
        }
    }

    /**
     * Writes the keywords of a list.
     *
     * @param parameter The list parameter.
     */
    private void writeList(Parameter<?> parameter)
    {
        writer.name(TYPE).value(JsonSchemaTypes.ARRAY);
        writer.name(JsonSchemaTypes.ITEMS);
        writeParameter(parameter.getElement());
        types.writeCounts(parameter);
    }

    /**
     * Writes the keywords of a map.
     *
     * @param parameter The map parameter.
     */
    private void writeMap(Parameter<?> parameter)
    {
        final Parameter<?> element = parameter.getElement();
        writer.name(TYPE).value(OBJECT);
        types.writePropertyNames(parameter.getKey());
        final boolean registeredValues = element.getType() == Parameter.Type.OBJECT && element.getSchema() == null;
        if (registeredValues || parameter.isCommentSkipped())
        {
            writer.name(PROPERTIES).beginObject();
            if (parameter.isCommentSkipped())
            {
                writeComment();
            }
            if (registeredValues)
            {
                writeRegisteredReferences();
            }
            writer.endObject();
        }
        writer.name(ADDITIONAL);
        if (registeredValues)
        {
            writer.value(false);
        }
        else
        {
            writeParameter(element);
        }
    }

    /**
     * Writes the keywords of a number or a range {@code [min, max]}.
     *
     * @param parameter The range parameter.
     */
    private void writeRange(Parameter<?> parameter)
    {
        final Parameter<?> element = parameter.getElement();
        writer.name(ANY_OF).beginArray();
        writeParameter(element);
        writer.beginObject();
        writer.name(TYPE).value(JsonSchemaTypes.ARRAY);
        writer.name(JsonSchemaTypes.ITEMS);
        writeParameter(element);
        writer.name(JsonSchemaTypes.MIN_ITEMS).value(2);
        writer.name(JsonSchemaTypes.MAX_ITEMS).value(2);
        writer.endObject();
        writer.endArray();
    }

    /**
     * Writes the keywords of a union.
     *
     * @param parameter The union parameter.
     */
    private void writeUnion(Parameter<?> parameter)
    {
        final List<Parameter<?>> forms = parameter.getForms();
        writer.name(ANY_OF).beginArray();
        final int count = forms.size();
        for (int i = 0; i < count; i++)
        {
            writeParameter(forms.get(i));
        }
        writer.endArray();
    }

    /**
     * Writes the required members of an object: the required parameters that are no member of a group of
     * alternatives, whose required members the group lists.
     *
     * @param schema The schema of the object.
     * @param groups The groups of alternatives of the schema.
     */
    private void writeRequired(Schema schema, JsonSchemaAlternatives groups)
    {
        boolean open = false;
        final int count = schema.getCount();
        for (int i = 0; i < count; i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (parameter.isRequired() && !groups.isMember(parameter.getName()))
            {
                if (!open)
                {
                    writer.name(REQUIRED).beginArray();
                    open = true;
                }
                writer.value(parameter.getName());
            }
        }
        if (open)
        {
            writer.endArray();
        }
    }

    /**
     * Writes the member {@value Configuration#COMMENT}: any value.
     */
    private void writeComment()
    {
        writer.name(Configuration.COMMENT).beginObject();
        writer.name(DESCRIPTION).value(COMMENT_DESCRIPTION);
        writer.endObject();
    }

    /**
     * Writes a reference to the definition of each registered trait id.
     */
    private void writeRegisteredReferences()
    {
        refersRegistered = true;
        final List<String> ids = registered.getIds();
        final int count = ids.size();
        for (int i = 0; i < count; i++)
        {
            final String id = ids.get(i);
            writer.name(id).beginObject();
            writer.name(REF).value(DEFS_REF + id);
            writer.endObject();
        }
    }

    /**
     * Writes the definition of each registered trait id: its schema, or any object for a factory without schema.
     */
    private void writeDefinitions()
    {
        writer.name(DEFS).beginObject();
        final List<String> ids = registered.getIds();
        final int count = ids.size();
        for (int i = 0; i < count; i++)
        {
            final String id = ids.get(i);
            final Schema schema = registered.getSchema(id);
            writer.name(id).beginObject();
            writer.name(TITLE).value(id);
            if (schema == null)
            {
                writer.name(TYPE).value(OBJECT);
            }
            else
            {
                writeObject(schema);
            }
            writer.endObject();
        }
        writer.endObject();
    }
}
