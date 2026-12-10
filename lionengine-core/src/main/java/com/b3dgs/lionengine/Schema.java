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

import java.util.ArrayList;
import java.util.List;

/**
 * The parameters of a factory of a definition file, or of a format, declared once (ADR-0331, REQ-EDIT-002).
 *
 * <p>
 * A factory declares each parameter it reads once, as data, usually as static constants of its class, and reads each
 * value through its {@link Parameter}: the same declaration gives the name, the type, the default, the range, the unit
 * and the description, so that an editor, its checks and the JSON Schema of a format are built from it and cannot
 * disagree with the engine. No reflection, annotation processing or class scanning (ADR-0020): a schema works under
 * R8 and DEX like the factory.
 * </p>
 *
 * <pre>
 * static final Schema SCHEMA = new Schema();
 * static final Parameter&lt;Double&gt; SPEED = SCHEMA.real("speed")
 *                                           .description("Maximum speed.")
 *                                           .unit(Unit.METERS_PER_SECOND)
 *                                           .min(0.0)
 *                                           .defaultValue(2.0);
 * ...
 * final double speed = SPEED.readDouble(parameters);
 * </pre>
 *
 * <p>
 * Each method named after a type starts the declaration of a parameter of that type; its
 * {@link ParameterBuilder#defaultValue(Object)} or {@link ParameterBuilder#required()} adds it to this schema, in
 * declaration order. Parameter names are unique in a schema. A schema is registered with its factory
 * ({@link Registry#register(String, Schema, RegistryFactory)}, or the schema a factory interface of another module
 * gives): registering closes it, with the schemas of its nested objects, and a later declaration fails. Declare every
 * parameter before the registration.
 * </p>
 *
 * <p>
 * Built at startup, never per frame: a parameter object per declared field. Once closed, a schema and its parameters
 * never change: any thread may read them, a loading worker included. Declared on one thread, usually during the
 * initialization of the class that holds the constants, which publishes them to every thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Schema
{
    /** Error start: a parameter declared after the registration of the schema. */
    static final String ERROR_CLOSED = "Schema already registered, cannot declare ";
    /** Error start: a parameter name declared twice. */
    static final String ERROR_DUPLICATE = "Parameter declared twice: ";

    /** The parameters, in declaration order. */
    private final List<Parameter<?>> parameters = new ArrayList<>();
    /** Whether a registry has registered the schema. */
    private boolean closed;

    /**
     * Creates a schema without parameters.
     */
    public Schema()
    {
        super();
    }

    /**
     * Starts the declaration of an {@code int} parameter: a JSON integer in the {@code int} range.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Integer> integer(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.INTEGER, Configuration::toInt);
    }

    /**
     * Starts the declaration of a {@code long} parameter: a JSON integer.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Long> longInteger(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.LONG, Configuration::toLong);
    }

    /**
     * Starts the declaration of a {@code double} parameter: a JSON number, an integer being converted.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Double> real(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.REAL, Configuration::toDouble);
    }

    /**
     * Starts the declaration of a {@code boolean} parameter.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Boolean> bool(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.BOOLEAN, Configuration::toBoolean);
    }

    /**
     * Starts the declaration of a text parameter: any JSON string.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<String> text(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.TEXT, Configuration::toText);
    }

    /**
     * Starts the declaration of a parameter whose value is one of a list of texts, such as the name of an enum
     * constant in lower case.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @param values The accepted values, at least one, none {@code null} or repeated.
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty, or the values are {@code null}, empty,
     *             contain {@code null} or a value twice.
     */
    public ParameterBuilder<String> choice(String name, String... values)
    {
        return new ParameterBuilder<>(this,
                                      name,
                                      Parameter.Type.CHOICE,
                                      Configuration::toText,
                                      ParameterBuilder.choices(values),
                                      null,
                                      null);
    }

    /**
     * Starts the declaration of a resource key parameter: a JSON string naming a resource, resolved by the caller
     * through {@code resources}, which checks the key.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<String> resourceKey(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.RESOURCE_KEY, Configuration::toText);
    }

    /**
     * Starts the declaration of a registry id parameter: a JSON string of the form {@code namespace:name}, each part
     * matching {@code [a-z][a-z0-9_-]*} (REQ-DEF-003).
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<String> registryId(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.REGISTRY_ID, Parameter::toRegistryId);
    }

    /**
     * Starts the declaration of a color parameter: a JSON string {@code #RRGGBB} (opaque) or {@code #AARRGGBB}, read
     * packed {@code 0xAARRGGBB} (ADR-0032).
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Integer> color(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.COLOR, Parameter::toColor);
    }

    /**
     * Starts the declaration of a nested object parameter, whose members are the parameters of another schema. The
     * value read is the {@link Configuration} of the object, checked with its parent by
     * {@link Configuration#checkAllRead()}: read its members through the parameters of the other schema.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @param schema The schema of the members of the object (never {@code null}).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty, or the schema is {@code null}.
     */
    public ParameterBuilder<Configuration> object(String name, Schema schema)
    {
        if (schema == null)
        {
            throw new IllegalArgumentException("Schema of object " + name + " must not be null");
        }
        return new ParameterBuilder<>(this, name, Parameter.Type.OBJECT, Configuration::nested, null, schema, null);
    }

    /**
     * Returns the number of parameters.
     *
     * @return The number of parameters declared.
     */
    public int getCount()
    {
        return parameters.size();
    }

    /**
     * Returns a parameter.
     *
     * <p>
     * The parameters of a schema have different value types: the wildcard is the declared type of each, whose
     * description ({@link Parameter#getType()} and the other getters) needs no type argument.
     * </p>
     *
     * @param index The index, in declaration order, in {@code [0, getCount())}.
     * @return The parameter.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    @SuppressWarnings("java:S1452")
    public Parameter<?> get(int index)
    {
        return parameters.get(index);
    }

    /**
     * Adds a declared parameter.
     *
     * @param parameter The parameter.
     * @throws IllegalStateException If the schema is closed.
     * @throws IllegalArgumentException If a parameter has the same name.
     */
    void add(Parameter<?> parameter)
    {
        final String name = parameter.getName();
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED + name);
        }
        final int count = parameters.size();
        for (int i = 0; i < count; i++)
        {
            if (parameters.get(i).getName().equals(name))
            {
                throw new IllegalArgumentException(ERROR_DUPLICATE + name);
            }
        }
        parameters.add(parameter);
    }

    /**
     * Closes the schema and the schemas of its nested objects: no parameter may be declared afterwards.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            final int count = parameters.size();
            for (int i = 0; i < count; i++)
            {
                parameters.get(i).close();
            }
        }
    }

    /**
     * Tells whether the schema is closed.
     *
     * @return {@code true} once registered.
     */
    boolean isClosed()
    {
        return closed;
    }
}
