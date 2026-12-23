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
 * parameter before the registration. A schema published without a registry is closed by its holder
 * ({@link #close()}).
 * </p>
 *
 * <p>
 * Members that exclude each other are grouped in {@link Alternatives}, of which an object has one
 * ({@link #alternatives(String)}); an object whose keys are data is a map ({@link ParameterBuilder#map(Parameter.Type,
 * String...)}), whose values may be registered objects ({@link #registeredObject(String)}) (ADR-0338). A member of
 * one of several forms told apart by the JSON kind of its value, such as a number or a text, is a union
 * ({@link #union(String, Parameter...)}, ADR-0340). A member whose value is any JSON value, whose content no parameter
 * constrains, is a free value ({@link #value(String)}, ADR-0346).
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
    /** Error start: a group name declared twice. */
    static final String ERROR_DUPLICATE_GROUP = "Alternatives declared twice: ";

    /** The parameters, in declaration order. */
    private final List<Parameter<?>> parameters = new ArrayList<>();
    /** The groups of alternatives, in declaration order. */
    private final List<Alternatives> groups = new ArrayList<>();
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
     * Declares the header of a format, the two members that every definition file of the engine starts with: the
     * required choice {@link Configuration#FORMAT}, whose one value is the format, and the required integer
     * {@link Configuration#VERSION}, from 1 to the highest version (ADR-0458). Declare it first in the schema of the
     * root of a file, and read it through the header returned.
     *
     * @param format The kind of the files, for example {@code game.armory} (never {@code null}).
     * @param maxVersion The highest version the reader of the format reads, from 1.
     * @return The header, which reads the two members.
     * @throws IllegalArgumentException If {@code format} is {@code null}, {@code maxVersion} is below 1, or a member
     *             of the header is already declared.
     * @throws IllegalStateException If the schema is closed.
     */
    public FormatHeader header(String format, int maxVersion)
    {
        if (format == null || maxVersion < 1)
        {
            throw new IllegalArgumentException("Invalid header: " + format + ' ' + maxVersion);
        }
        choice(Configuration.FORMAT, format).description("Kind of the file.").required();
        integer(Configuration.VERSION).description("Version of the file format.").min(1).max(maxVersion).required();
        return new FormatHeader(format, maxVersion);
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
        return new ParameterBuilder<>(this, name, Parameter.Type.REGISTRY_ID, ValueReaders::readRegistryId);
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
        return new ParameterBuilder<>(this, name, Parameter.Type.COLOR, ColorText::toColor);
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
        return new ParameterBuilder<>(this,
                                      name,
                                      Parameter.Type.OBJECT,
                                      Configuration::nested,
                                      List.of(),
                                      schema,
                                      null);
    }

    /**
     * Starts the declaration of a registered object, the value of a map keyed by registry ids
     * ({@link ParameterBuilder#map(Parameter.Type, String...)} with {@link Parameter.Type#REGISTRY_ID}): the parameter
     * object of its key, whose schema is the one the registry of the format gives for that id, such as the parameters
     * of each trait of an object definition (ADR-0338). The value read is the {@link Configuration} of the object,
     * checked by the registry that creates the instance of its key. Its {@link Parameter#getSchema()} is {@code null}.
     *
     * @param name The member name of the map, unique in this schema (never {@code null} or empty).
     * @return The builder of the value, to turn into a map keyed by registry ids before its end.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<Configuration> registeredObject(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.OBJECT, Configuration::nested);
    }

    /**
     * Starts the declaration of a union (ADR-0340): a member whose value is of one of several forms, told apart by the
     * JSON kind of the value (a number, a string, a boolean, an object, an array), such as a number or a text, or a
     * resource key or an object of a schema. Each form is declared with the builder of its type, with this name, and
     * ended by {@link ParameterBuilder#form()}. The value read is the value of the form present, as its form reads it;
     * {@link Parameter#formOf(Object)} tells which form it is. A value of no declared form is refused at the value,
     * naming the parameter and the JSON kinds of the forms. Like any declaration, a union may become a list or the
     * value of a map ({@link ParameterBuilder#map(Parameter.Type, String...)}).
     *
     * <pre>
     * static final Parameter&lt;Double&gt; NUMBER = SCHEMA.real("value").form();
     * static final Parameter&lt;String&gt; TEXT = SCHEMA.text("value").form();
     * static final Parameter&lt;Object&gt; VALUE = SCHEMA.union("value", NUMBER, TEXT).description("...").required();
     * </pre>
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @param forms The forms, two at least, each of the same name, ended by {@link ParameterBuilder#form()}, of
     *            distinct JSON kinds and value types (a color and an integer, both read as an {@link Integer}, exclude
     *            each other); none a union, a registered object or a free value ({@link #value(String)}), which
     *            has every JSON kind.
     * @return The builder of the union.
     * @throws IllegalArgumentException If the name is {@code null} or empty, there are fewer than two forms, a form is
     *             {@code null}, of another name, a member of this schema, a union, a registered object or a free
     *             value, or two forms are of the same JSON kind or value type.
     */
    public ParameterBuilder<Object> union(String name, Parameter<?>... forms)
    {
        final Declaration<Object> union = new Declaration<>(name,
                                                            Parameter.Type.UNION,
                                                            null,
                                                            List.of(),
                                                            null,
                                                            null);
        final List<Parameter<?>> checked = UnionForms.check(this, name, forms);
        union.forms = checked;
        union.reader = (configuration, value, member) -> UnionForms.read(checked, configuration, value, member);
        return new ParameterBuilder<>(this, union);
    }

    /**
     * Starts the declaration of a free JSON value (ADR-0346): a member whose value is any JSON value, an object, an
     * array, a number, a boolean, a text or {@code null}, with no constraint on its content, such as the {@code value}
     * of an operation of an edit journal. The value read is the {@link JsonValue} as written ({@link JsonNull} for a
     * written {@code null}); the member counts as read for {@link Configuration#checkAllRead()}, and the members of an
     * object or an array value are not checked: they are data of the value, read by the caller. A free value is
     * required, or optional without default ({@link ParameterBuilder#optional()}, its absence told by
     * {@link Parameter#isPresent(Configuration)} or a {@code null} read); it has no default value. Like any
     * declaration, it may become a list or the value of a map; it is not a form of a union.
     *
     * @param name The member name, unique in this schema (never {@code null} or empty).
     * @return The builder of the parameter.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public ParameterBuilder<JsonValue> value(String name)
    {
        return new ParameterBuilder<>(this, name, Parameter.Type.VALUE, (configuration, value, member) -> value);
    }

    /**
     * Starts the declaration of a group of alternatives: members of this schema that exclude each other, of which an
     * object has one (ADR-0338). Declare the members first, as parameters of this schema.
     *
     * @param name The group name, unique among the groups of this schema (never {@code null} or empty); it names the
     *            group in an editor and in the errors, not a member.
     * @return The group, to describe then end with {@link Alternatives#required()} or {@link Alternatives#optional()}.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    public Alternatives alternatives(String name)
    {
        return new Alternatives(this, name);
    }

    /**
     * Returns the number of groups of alternatives.
     *
     * @return The number of groups declared.
     */
    public int getAlternativesCount()
    {
        return groups.size();
    }

    /**
     * Returns a group of alternatives.
     *
     * @param index The index, in declaration order, in {@code [0, getAlternativesCount())}.
     * @return The group.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getAlternativesCount())}.
     */
    public Alternatives getAlternatives(int index)
    {
        return groups.get(index);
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
     * Adds a declared group of alternatives.
     *
     * @param group The group.
     * @throws IllegalStateException If the schema is closed.
     * @throws IllegalArgumentException If a group has the same name.
     */
    void add(Alternatives group)
    {
        final String name = group.getName();
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED + name);
        }
        final int count = groups.size();
        for (int i = 0; i < count; i++)
        {
            if (groups.get(i).getName().equals(name))
            {
                throw new IllegalArgumentException(ERROR_DUPLICATE_GROUP + name);
            }
        }
        groups.add(group);
    }

    /**
     * Tells whether a parameter is declared in this schema.
     *
     * @param parameter The parameter, may be {@code null}.
     * @return {@code true} if declared here.
     */
    boolean contains(Parameter<?> parameter)
    {
        boolean contains = false;
        final int count = parameters.size();
        for (int i = 0; !contains && i < count; i++)
        {
            contains = parameters.get(i) == parameter;
        }
        return contains;
    }

    /**
     * Tells whether a parameter is a member of a declared group of alternatives.
     *
     * @param parameter The parameter.
     * @return {@code true} if a member of a group.
     */
    boolean isGrouped(Parameter<?> parameter)
    {
        boolean grouped = false;
        final int count = groups.size();
        for (int i = 0; !grouped && i < count; i++)
        {
            grouped = groups.get(i).contains(parameter);
        }
        return grouped;
    }

    /**
     * Closes the schema and the schemas of its nested objects: no parameter and no group of alternatives may be
     * declared in them afterwards.
     *
     * <p>
     * A registry closes the schema it registers ({@link Registry#register(String, Schema, RegistryFactory)}); the
     * holder of a schema that it publishes without a registry, such as the schema of the root of a format a reader
     * reads through, closes it once every parameter is declared, so that no caller can declare one. Closing a closed
     * schema does nothing. Call it on the thread that declared the schema, before it is shared.
     * </p>
     *
     * @since 11.0.0
     */
    public void close()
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
