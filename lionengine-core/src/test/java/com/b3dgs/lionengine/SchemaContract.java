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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of the schemas of the factories of a registry: the completeness test (ADR-0331 decision 6, ADR-0045,
 * REQ-EDIT-002).
 *
 * <p>
 * Published in the {@code core} test JAR: each module that registers factories binds it on its own registry by giving
 * its ids, the schema of each id and the creation of an instance from a parameter object, as its registry does it (the
 * factory, then {@link Configuration#checkAllRead()}). For each id, the suite builds a parameter object from the schema
 * and checks that:
 * </p>
 *
 * <ol>
 * <li>the factory reads every declared parameter: each optional parameter is written with its default, each required
 * one with a valid value, and the creation must not fail, so a parameter declared but not read fails
 * ({@link Configuration#checkAllRead()});</li>
 * <li>every value the factory reads is declared: the names the factory asks for, present or not, are observed on the
 * configuration and its nested objects, so a value read by name outside the schema fails (a creation that fails fails
 * this check too);</li>
 * <li>every range holds its default, and the values of a choice hold its default.</li>
 * </ol>
 *
 * <p>
 * <b>Values written.</b> An optional parameter is written with its default; one without default ({@code null}), or a
 * real number whose default is not finite, is written with a value made from its type, as a required one: a number
 * takes its minimum, else its maximum, else {@code 0}; a boolean {@code false}; a text {@value #TEXT}; a choice its first
 * value; a resource key {@value #RESOURCE_KEY}; a registry id {@value #REGISTRY_ID}; a color {@value #COLOR}; a nested
 * object is built from its schema by the same rules; a list holds one element made by the same rules (none when the
 * element is an object of a schema being built, which ends a recursive schema). A factory that checks more than its
 * schema says, such as a resource that must exist, gets its values from {@link #getValues(String)}.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class SchemaContract
{
    /** Text written for a text parameter. */
    public static final String TEXT = "text";
    /** Resource key written for a resource key parameter. */
    public static final String RESOURCE_KEY = "contract/resource.json";
    /** Registry id written for a registry id parameter. */
    public static final String REGISTRY_ID = "contract:value";
    /** Color written for a color parameter: opaque black. */
    public static final String COLOR = "#FF000000";

    /** Source of the parameter objects built by the suite. */
    private static final String SOURCE = "contract/parameters.json";
    /** Source of the values given by the binding. */
    private static final String VALUES = "contract/values.json";

    /**
     * Tells whether a schema declares a name.
     *
     * @param schema The schema, {@code null} for an object the suite did not build from a schema.
     * @param name The name.
     * @return {@code true} if declared.
     */
    private static boolean isDeclared(Schema schema, String name)
    {
        boolean declared = false;
        final int count = schema == null ? 0 : schema.getCount();
        for (int i = 0; !declared && i < count; i++)
        {
            declared = schema.get(i).getName().equals(name);
        }
        return declared;
    }

    /**
     * Tells whether a default can be written as it is.
     *
     * @param value The default.
     * @return {@code true} if not {@code null} and, for a real number, finite.
     */
    private static boolean isWritable(Object value)
    {
        return value != null && !(value instanceof final Double real && !Double.isFinite(real.doubleValue()));
    }

    /**
     * Writes the members of an object made from a schema.
     *
     * @param writer The writer, in the object.
     * @param schema The schema.
     * @param path The schemas being written, the last one being this one.
     */
    private static void writeMembers(JsonWriter writer, Schema schema, List<Schema> path)
    {
        final int count = schema.getCount();
        for (int i = 0; i < count; i++)
        {
            writeMember(writer, schema.get(i), path);
        }
    }

    /**
     * Writes a member: its default, or a value made from its type; an optional object of a schema being written is
     * left out.
     *
     * @param writer The writer, in the object.
     * @param parameter The parameter of the member.
     * @param path The schemas being written.
     */
    private static void writeMember(JsonWriter writer, Parameter<?> parameter, List<Schema> path)
    {
        final Object value = parameter.getDefault();
        if (!parameter.isRequired() && isWritable(value))
        {
            writer.name(parameter.getName());
            writeValue(writer, parameter, value);
        }
        else if (parameter.isRequired()
                 || parameter.getType() != Parameter.Type.OBJECT
                 || !isRecursive(parameter, path))
        {
            writer.name(parameter.getName());
            writeMade(writer, parameter, path);
        }
    }

    /**
     * Writes an object made from a schema.
     *
     * @param writer The writer.
     * @param schema The schema.
     * @param path The schemas being written, outside this one.
     */
    private static void writeObject(JsonWriter writer, Schema schema, List<Schema> path)
    {
        writer.beginObject();
        path.add(schema);
        writeMembers(writer, schema, path);
        path.remove(path.size() - 1);
        writer.endObject();
    }

    /**
     * Tells whether a parameter is an object, or a list of objects, of a schema being written.
     *
     * @param parameter The parameter.
     * @param path The schemas being written.
     * @return {@code true} if writing it would not end.
     */
    private static boolean isRecursive(Parameter<?> parameter, List<Schema> path)
    {
        Parameter<?> item = parameter;
        while (item.getElement() != null)
        {
            item = item.getElement();
        }
        boolean recursive = false;
        for (int i = 0; !recursive && i < path.size(); i++)
        {
            recursive = path.get(i) == item.getSchema();
        }
        return recursive;
    }

    /**
     * Writes a value made from the type of a parameter.
     *
     * @param writer The writer.
     * @param parameter The parameter.
     * @param path The schemas being written.
     */
    private static void writeMade(JsonWriter writer, Parameter<?> parameter, List<Schema> path)
    {
        switch (parameter.getType())
        {
            case INTEGER, LONG -> writer.value(bound(parameter).longValue());
            case REAL -> writer.value(bound(parameter).doubleValue());
            case BOOLEAN -> writer.value(false);
            case CHOICE -> writer.value(parameter.getChoices().get(0));
            case RESOURCE_KEY -> writer.value(RESOURCE_KEY);
            case REGISTRY_ID -> writer.value(REGISTRY_ID);
            case COLOR -> writer.value(COLOR);
            case OBJECT -> writeObject(writer, parameter.getSchema(), path);
            case LIST -> writeMadeList(writer, parameter.getElement(), path);
            default -> writer.value(TEXT);
        }
    }

    /**
     * Writes a list made from the type of its element: one element, none if the element is recursive.
     *
     * @param writer The writer.
     * @param element The element.
     * @param path The schemas being written.
     */
    private static void writeMadeList(JsonWriter writer, Parameter<?> element, List<Schema> path)
    {
        writer.beginArray();
        if (!isRecursive(element, path))
        {
            writeMade(writer, element, path);
        }
        writer.endArray();
    }

    /**
     * Returns the value made for a number: its minimum, else its maximum, else {@code 0}.
     *
     * @param parameter The parameter.
     * @return The number.
     */
    private static Number bound(Parameter<?> parameter)
    {
        Number bound = parameter.getMin();
        if (bound == null)
        {
            bound = parameter.getMax();
        }
        if (bound == null)
        {
            bound = Integer.valueOf(0);
        }
        return bound;
    }

    /**
     * Writes a default.
     *
     * @param writer The writer.
     * @param parameter The parameter.
     * @param value The default, not {@code null}.
     */
    private static void writeValue(JsonWriter writer, Parameter<?> parameter, Object value)
    {
        switch (parameter.getType())
        {
            case INTEGER, LONG -> writer.value(((Number) value).longValue());
            case REAL -> writer.value(((Number) value).doubleValue());
            case BOOLEAN -> writer.value(((Boolean) value).booleanValue());
            case COLOR -> writer.value(String.format("#%08X", value));
            case LIST -> writeList(writer, parameter.getElement(), (List<?>) value);
            default -> writer.value((String) value);
        }
    }

    /**
     * Writes a list default.
     *
     * @param writer The writer.
     * @param element The element of the list.
     * @param values The elements.
     */
    private static void writeList(JsonWriter writer, Parameter<?> element, List<?> values)
    {
        writer.beginArray();
        for (final Object value : values)
        {
            writeValue(writer, element, value);
        }
        writer.endArray();
    }

    /**
     * Copies a value given by the binding.
     *
     * @param writer The writer.
     * @param value The value.
     */
    private static void copy(JsonWriter writer, JsonValue value)
    {
        switch (value.getKind())
        {
            case OBJECT -> copyObject(writer, value.asObject());
            case ARRAY -> copyArray(writer, value.asArray());
            case STRING -> writer.value(value.asString());
            case LONG -> writer.value(value.asLong());
            case DOUBLE -> writer.value(value.asDouble());
            case BOOLEAN -> writer.value(value.asBoolean());
            default -> writer.nullValue();
        }
    }

    /**
     * Copies an object given by the binding.
     *
     * @param writer The writer.
     * @param object The object.
     */
    private static void copyObject(JsonWriter writer, JsonObject object)
    {
        writer.beginObject();
        for (int i = 0; i < object.size(); i++)
        {
            writer.name(object.getKey(i));
            copy(writer, object.getValue(i));
        }
        writer.endObject();
    }

    /**
     * Copies an array given by the binding.
     *
     * @param writer The writer.
     * @param array The array.
     */
    private static void copyArray(JsonWriter writer, JsonArray array)
    {
        writer.beginArray();
        for (int i = 0; i < array.size(); i++)
        {
            copy(writer, array.get(i));
        }
        writer.endArray();
    }

    /**
     * Maps each object of a parameter object built by the suite to the schema of its members.
     *
     * @param object The object.
     * @param schema The schema of its members.
     * @param schemas The map receiving the objects.
     */
    private static void map(JsonObject object, Schema schema, Map<JsonObject, Schema> schemas)
    {
        schemas.put(object, schema);
        final int count = schema.getCount();
        for (int i = 0; i < count; i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final JsonValue value = object.get(parameter.getName());
            if (value != null)
            {
                mapValue(value, parameter, schemas);
            }
        }
    }

    /**
     * Maps the objects of a value to their schemas.
     *
     * @param value The value.
     * @param parameter The parameter of the value.
     * @param schemas The map receiving the objects.
     */
    private static void mapValue(JsonValue value, Parameter<?> parameter, Map<JsonObject, Schema> schemas)
    {
        if (parameter.getType() == Parameter.Type.OBJECT && value.getKind() == JsonValue.Kind.OBJECT)
        {
            map(value.asObject(), parameter.getSchema(), schemas);
        }
        else if (parameter.getType() == Parameter.Type.LIST && value.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonArray array = value.asArray();
            for (int i = 0; i < array.size(); i++)
            {
                mapValue(array.get(i), parameter.getElement(), schemas);
            }
        }
    }

    /**
     * Tells whether the range or the values of a parameter hold a value.
     *
     * @param parameter The parameter.
     * @param value The value, not {@code null}.
     * @return {@code true} if the value is in the range, or one of the values of a choice.
     */
    private static boolean holds(Parameter<?> parameter, Object value)
    {
        final Number min = parameter.getMin();
        final Number max = parameter.getMax();
        final boolean holds;
        switch (parameter.getType())
        {
            case REAL -> holds = !(min != null && ((Number) value).doubleValue() < min.doubleValue())
                                 && !(max != null && ((Number) value).doubleValue() > max.doubleValue());
            case INTEGER, LONG -> holds = !(min != null && ((Number) value).longValue() < min.longValue())
                                          && !(max != null && ((Number) value).longValue() > max.longValue());
            case CHOICE -> holds = parameter.getChoices().contains(value);
            case LIST -> holds = holdsAll(parameter.getElement(), (List<?>) value);
            default -> holds = true;
        }
        return holds;
    }

    /**
     * Tells whether the range or the values of an element hold each element of a list.
     *
     * @param element The element.
     * @param values The elements.
     * @return {@code true} if each element holds.
     */
    private static boolean holdsAll(Parameter<?> element, List<?> values)
    {
        boolean holds = true;
        for (int i = 0; holds && i < values.size(); i++)
        {
            holds = holds(element, values.get(i));
        }
        return holds;
    }

    /**
     * Checks that the range or the values of each parameter of a schema hold its default, nested schemas included.
     *
     * @param id The registry id, for the messages.
     * @param schema The schema.
     * @param visited The schemas checked, each once.
     */
    private static void checkDefaults(String id, Schema schema, Map<Schema, Schema> visited)
    {
        if (visited.put(schema, schema) == null)
        {
            for (int i = 0; i < schema.getCount(); i++)
            {
                checkDefault(id, schema.get(i), visited);
            }
        }
    }

    /**
     * Checks that the range or the values of a parameter hold its default, its nested schema included.
     *
     * @param id The registry id, for the messages.
     * @param parameter The parameter.
     * @param visited The schemas checked, each once.
     */
    private static void checkDefault(String id, Parameter<?> parameter, Map<Schema, Schema> visited)
    {
        final Object value = parameter.getDefault();
        if (value != null)
        {
            assertTrue(holds(parameter, value),
                       () -> id + ": the range or the values of " + parameter.getName() + " do not hold its default "
                             + value);
        }
        if (parameter.getSchema() != null)
        {
            checkDefaults(id, parameter.getSchema(), visited);
        }
        if (parameter.getElement() != null)
        {
            checkDefault(id, parameter.getElement(), visited);
        }
    }

    /**
     * Creates the suite.
     */
    protected SchemaContract()
    {
        super();
    }

    /**
     * Returns the ids to check: every id of the registry.
     *
     * @return The registered ids, at least one.
     */
    protected abstract List<String> getIds();

    /**
     * Returns the schema of an id, as the registry gives it.
     *
     * @param id A registered id.
     * @return The schema registered with its factory, {@code null} if none (refused by the suite).
     */
    protected abstract Schema getSchema(String id);

    /**
     * Creates an instance of an id as the registry does: calls the factory with the parameters, then checks that it
     * read every member ({@link Configuration#checkAllRead()}).
     *
     * @param id A registered id.
     * @param parameters The parameter object, never used before.
     * @throws DefinitionException If a parameter is missing, invalid or not read.
     */
    protected abstract void create(String id, Configuration parameters);

    /**
     * Returns the values of the parameters of an id that replace those the suite writes: for a factory that checks more
     * than its schema says. A JSON {@code null} leaves the member out, and the check that it is read with it.
     *
     * @param id A registered id.
     * @return An object of values by parameter name, as JSON text; {@code {}} by default.
     */
    protected String getValues(String id)
    {
        return "{}";
    }

    /**
     * Each id has a schema, and the values given for it name declared parameters.
     */
    @Test
    void testSchemas()
    {
        final List<String> ids = getIds();
        assertFalse(ids.isEmpty(), "No registered id");
        for (final String id : ids)
        {
            final Schema schema = getSchema(id);
            assertNotNull(schema, () -> id + ": registered without a schema");
            final JsonObject values = values(id);
            for (int i = 0; i < values.size(); i++)
            {
                final String name = values.getKey(i);
                assertTrue(isDeclared(schema, name), () -> id + ": a value is given for " + name + ", not declared");
            }
        }
    }

    /**
     * Check 1: the factory reads every declared parameter, written with its default or a valid value.
     */
    @Test
    void testParametersRead()
    {
        for (final String id : getIds())
        {
            final Configuration parameters = new Configuration(build(id));

            assertDoesNotThrow(() -> create(id, parameters), () -> id + ": not created from its schema");
        }
    }

    /**
     * Check 2: every value the factory reads is declared.
     */
    @Test
    void testReadsDeclared()
    {
        for (final String id : getIds())
        {
            final JsonObject object = build(id);
            final Map<JsonObject, Schema> schemas = new IdentityHashMap<>();
            map(object, getSchema(id), schemas);
            final List<String> undeclared = new ArrayList<>();
            final Configuration parameters = new Configuration(object);
            parameters.observe((owner, name) ->
            {
                if (!isDeclared(schemas.get(owner), name))
                {
                    undeclared.add(owner.getPath() + '.' + name);
                }
            });

            create(id, parameters);

            assertEquals(List.of(), undeclared, () -> id + ": values read but not declared");
        }
    }

    /**
     * Check 3: every range, and the values of every choice, hold the default.
     */
    @Test
    void testRangesHoldDefaults()
    {
        for (final String id : getIds())
        {
            checkDefaults(id, getSchema(id), new IdentityHashMap<>());
        }
    }

    /**
     * Returns the values given by the binding for an id.
     *
     * @param id The id.
     * @return The values.
     */
    private JsonObject values(String id)
    {
        return new JsonReader().read(getValues(id), VALUES).asObject();
    }

    /**
     * Builds the parameter object of an id.
     *
     * @param id The id.
     * @return The parameter object, parsed.
     */
    private JsonObject build(String id)
    {
        final Schema schema = getSchema(id);
        assertNotNull(schema, () -> id + ": registered without a schema");
        final JsonObject values = values(id);
        final List<Schema> path = new ArrayList<>();
        path.add(schema);
        final JsonWriter writer = new JsonWriter();
        writer.beginObject();
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final JsonValue value = values.get(parameter.getName());
            if (value == null)
            {
                writeMember(writer, parameter, path);
            }
            else if (!value.isNull())
            {
                writer.name(parameter.getName());
                copy(writer, value);
            }
        }
        writer.endObject();
        return new JsonReader().read(writer.toBytes(), SOURCE).asObject();
    }
}
