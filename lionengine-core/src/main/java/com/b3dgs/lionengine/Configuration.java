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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Typed, read-only view of one JSON object of a definition file (ADR-0020, ADR-0032, REQ-DEF-002, REQ-DEF-003).
 *
 * <p>
 * Getters read a member by name and type, each with and without a default. A missing required member, a value of
 * the wrong type or an integer outside the {@code int} range throws a {@link DefinitionException} located at the
 * value (or at the object for a missing member) and naming the parameter and, when the configuration is used by a
 * {@link Registry}, the registry id. Factory-specific checks, such as a range, throw the error built by
 * {@link #createError(String, String)}. A factory that declares a {@link Schema} reads each member through its
 * {@link Parameter} instead, which checks the type, the range and the list of values with the same errors (ADR-0331).
 * </p>
 *
 * <p>
 * Strict fields: the configuration remembers which members were read. {@link #checkAllRead()}, called by the
 * registry after the factory returns, or by a loader when it has read a file, fails on the first member that was not
 * read, except {@link #COMMENT}. Objects obtained with {@link #getObject(String)}, and the objects of a list or a map
 * read through a {@link Parameter}, are checked with their parent. Every member of a map is an entry, a member named
 * {@link #COMMENT} included: its keys are data (ADR-0338), unless the map declares its comment
 * ({@link ParameterBuilder#skipComment()}, ADR-0339).
 * </p>
 *
 * <p>
 * An error names the member alone, or with its path ({@code size.start}) inside a nested object declared with
 * {@link ParameterBuilder#dottedNames()} (ADR-0339).
 * </p>
 *
 * <p>
 * Engine definition files start with {@link #FORMAT} and {@link #VERSION}: a format with a schema declares and reads
 * them through its {@link FormatHeader}, a format without one checks them with {@link #checkFormat(String, int)}.
 * </p>
 *
 * <p>
 * One configuration serves one creation or one loader. Not thread-safe: it records the members read.
 * </p>
 *
 * @since 11.0.0
 */
public final class Configuration
{
    /** Member that documents a definition and is never reported as unread. */
    public static final String COMMENT = "comment";
    /** Member naming the kind of an engine definition file, for example {@code lionengine.sheet}. */
    public static final String FORMAT = "format";
    /** Member giving the version of an engine definition file, an {@code int} from 1. */
    public static final String VERSION = "version";

    /** Error: a required member is missing. */
    static final String ERROR_MISSING = "Missing value";
    /** Error: a member was not read. */
    static final String ERROR_UNREAD = "Unknown field";
    /** Error start: the format is not the expected one. */
    static final String ERROR_FORMAT = "Unknown format ";
    /** Error start: the version is not supported. */
    static final String ERROR_VERSION = "Unsupported version ";

    /** End of the version error. */
    private static final String SUPPORTED = ", supported from 1 to ";
    /** End of the format error. */
    private static final String EXPECTED = ", expected ";

    /** Object read by this configuration. */
    private final JsonObject object;
    /** Whether each member, by index, was read. */
    private final boolean[] read;
    /** Configuration of each object member obtained, by index, {@code null} if none. */
    private final Configuration[] children;
    /** Index of each member by its value, by identity, {@code null} until an object is looked for by its value. */
    private Map<JsonValue, Integer> memberIndexes;
    /** Configurations of the objects of lists read through a parameter, by identity, {@code null} until the first. */
    private Map<JsonValue, Configuration> elements;
    /** The values of {@link #elements}, in the order they were read, {@code null} until the first one. */
    private List<Configuration> elementOrder;
    /** Observer of the names asked for, {@code null} if none (the completeness suite only). */
    private ReadObserver observer;
    /** Registry id named in errors, {@code null} if none. */
    private String id;
    /** Prefix of the member names in errors, such as {@code size.}, {@code null} if none (ADR-0339). */
    private String prefix;
    /** Whether a registry has used this configuration for a creation. */
    private boolean bound;

    /**
     * Creates a configuration of an object.
     *
     * @param object The object to read (never {@code null}).
     * @throws IllegalArgumentException If {@code object} is {@code null}.
     */
    public Configuration(JsonObject object)
    {
        this(object, null);
    }

    /**
     * Creates a configuration of an object for a registry id.
     *
     * @param object The object to read.
     * @param id The registry id named in errors, {@code null} if none.
     * @throws IllegalArgumentException If {@code object} is {@code null}.
     */
    private Configuration(JsonObject object, String id)
    {
        if (object == null)
        {
            throw new IllegalArgumentException("Object must not be null");
        }
        this.object = object;
        this.id = id;
        read = new boolean[object.size()];
        children = new Configuration[object.size()];
    }

    /**
     * Returns a required {@code int} member.
     *
     * @param name The member name.
     * @return The value.
     * @throws DefinitionException If the member is missing, not an integer or outside the {@code int} range.
     */
    public int getInt(String name)
    {
        return toInt(required(name), name);
    }

    /**
     * Returns an optional {@code int} member.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing.
     * @return The value, or the default.
     * @throws DefinitionException If the member is not an integer or is outside the {@code int} range.
     */
    public int getInt(String name, int defaultValue)
    {
        final JsonValue value = optional(name);
        int result = defaultValue;
        if (value != null)
        {
            result = toInt(value, name);
        }
        return result;
    }

    /**
     * Returns a required {@code long} member.
     *
     * @param name The member name.
     * @return The value.
     * @throws DefinitionException If the member is missing or not an integer.
     */
    public long getLong(String name)
    {
        return toLong(required(name), name);
    }

    /**
     * Returns an optional {@code long} member.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing.
     * @return The value, or the default.
     * @throws DefinitionException If the member is not an integer.
     */
    public long getLong(String name, long defaultValue)
    {
        final JsonValue value = optional(name);
        long result = defaultValue;
        if (value != null)
        {
            result = toLong(value, name);
        }
        return result;
    }

    /**
     * Returns a required {@code double} member; an integer is converted.
     *
     * @param name The member name.
     * @return The value.
     * @throws DefinitionException If the member is missing or not a number.
     */
    public double getDouble(String name)
    {
        return toDouble(required(name), name);
    }

    /**
     * Returns an optional {@code double} member; an integer is converted.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing.
     * @return The value, or the default.
     * @throws DefinitionException If the member is not a number.
     */
    public double getDouble(String name, double defaultValue)
    {
        final JsonValue value = optional(name);
        double result = defaultValue;
        if (value != null)
        {
            result = toDouble(value, name);
        }
        return result;
    }

    /**
     * Returns a required {@code boolean} member.
     *
     * @param name The member name.
     * @return The value.
     * @throws DefinitionException If the member is missing or not a boolean.
     */
    public boolean getBoolean(String name)
    {
        return toBoolean(required(name), name);
    }

    /**
     * Returns an optional {@code boolean} member.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing.
     * @return The value, or the default.
     * @throws DefinitionException If the member is not a boolean.
     */
    public boolean getBoolean(String name, boolean defaultValue)
    {
        final JsonValue value = optional(name);
        boolean result = defaultValue;
        if (value != null)
        {
            result = toBoolean(value, name);
        }
        return result;
    }

    /**
     * Returns a required string member.
     *
     * @param name The member name.
     * @return The value (never {@code null}).
     * @throws DefinitionException If the member is missing or not a string.
     */
    public String getString(String name)
    {
        return toText(required(name), name);
    }

    /**
     * Returns an optional string member.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing, may be {@code null}.
     * @return The value, or the default.
     * @throws DefinitionException If the member is not a string.
     */
    public String getString(String name, String defaultValue)
    {
        final JsonValue value = optional(name);
        String result = defaultValue;
        if (value != null)
        {
            result = toText(value, name);
        }
        return result;
    }

    /**
     * Returns a required object member, as a configuration checked with this one by {@link #checkAllRead()}.
     *
     * @param name The member name.
     * @return The configuration of the object, the same instance on each call (never {@code null}).
     * @throws DefinitionException If the member is missing or not an object.
     */
    public Configuration getObject(String name)
    {
        return child(requiredIndex(name), name);
    }

    /**
     * Returns an optional object member, as a configuration checked with this one by {@link #checkAllRead()}.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing, may be {@code null}.
     * @return The configuration of the object, the same instance on each call, or the default.
     * @throws DefinitionException If the member is not an object.
     */
    public Configuration getObject(String name, Configuration defaultValue)
    {
        final int index = readIndex(name);
        Configuration result = defaultValue;
        if (index >= 0)
        {
            result = child(index, name);
        }
        return result;
    }

    /**
     * Returns a required array member. Its elements are read with the {@link JsonValue} accessors; an object element
     * is checked by a configuration of its own.
     *
     * @param name The member name.
     * @return The array (never {@code null}).
     * @throws DefinitionException If the member is missing or not an array.
     */
    public JsonArray getArray(String name)
    {
        return toArray(required(name), name);
    }

    /**
     * Returns an optional array member.
     *
     * @param name The member name.
     * @param defaultValue The value returned when the member is missing, may be {@code null}.
     * @return The array, or the default.
     * @throws DefinitionException If the member is not an array.
     */
    public JsonArray getArray(String name, JsonArray defaultValue)
    {
        final JsonValue value = optional(name);
        JsonArray result = defaultValue;
        if (value != null)
        {
            result = toArray(value, name);
        }
        return result;
    }

    /**
     * Checks the header of an engine definition file: {@link #FORMAT} must be the expected kind and {@link #VERSION}
     * an integer from 1 to the newest version the caller supports.
     *
     * @param format The expected kind, for example {@code lionengine.sheet} (never {@code null}).
     * @param maxVersion The newest version the caller supports, from 1.
     * @return The version of the file, in {@code [1, maxVersion]}.
     * @throws IllegalArgumentException If {@code format} is {@code null} or {@code maxVersion} is below 1.
     * @throws DefinitionException If a member is missing, of the wrong type, of another kind, or of an unsupported
     *             version.
     */
    public int checkFormat(String format, int maxVersion)
    {
        if (format == null || maxVersion < 1)
        {
            throw new IllegalArgumentException("Invalid format check: " + format + ' ' + maxVersion);
        }
        final String actual = getString(FORMAT);
        if (!format.equals(actual))
        {
            throw createError(FORMAT, ERROR_FORMAT + actual + EXPECTED + format);
        }
        final int version = getInt(VERSION);
        if (version < 1 || version > maxVersion)
        {
            throw createError(VERSION, ERROR_VERSION + version + SUPPORTED + maxVersion);
        }
        return version;
    }

    /**
     * Checks that every member was read, except {@link #COMMENT}, here and in the objects obtained with
     * {@link #getObject(String)} or read in a list through a {@link Parameter}.
     *
     * @throws DefinitionException On the first member not read, located at its value: the members of this object in
     *             document order, then those of the objects it holds, then those of the objects of its lists, each
     *             object checked whole before the next.
     */
    public void checkAllRead()
    {
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            final String name = object.getKey(i);
            if (!read[i] && !COMMENT.equals(name))
            {
                throw new DefinitionException(ERROR_UNREAD, object.getValue(i), id, qualify(name));
            }
        }
        for (int i = 0; i < count; i++)
        {
            if (children[i] != null)
            {
                children[i].checkAllRead();
            }
        }
        if (elementOrder != null)
        {
            final int size = elementOrder.size();
            for (int i = 0; i < size; i++)
            {
                elementOrder.get(i).checkAllRead();
            }
        }
    }

    /**
     * Creates an error about a parameter, for a check of the factory or the loader itself.
     *
     * @param name The parameter name.
     * @param message The error description.
     * @return The error, located at the member value, or at the object if the member is missing, and naming the
     *         parameter and the registry id; to throw.
     */
    public DefinitionException createError(String name, String message)
    {
        JsonValue location = object.get(name);
        if (location == null)
        {
            location = object;
        }
        return new DefinitionException(message, location, id, qualify(name));
    }

    /**
     * Creates an error about a value of a parameter: a member, or an element of a list.
     *
     * @param value The faulty value (never {@code null}).
     * @param name The parameter name.
     * @param message The error description.
     * @return The error, located at the value and naming the parameter and the registry id; to throw.
     */
    DefinitionException createError(JsonValue value, String name, String message)
    {
        return new DefinitionException(message, value, id, qualify(name));
    }

    /**
     * Names the members of this object, in its errors, with the name of the object holding them and a dot, such as
     * {@code size.start}: the object is the value of a nested object parameter declared with
     * {@link ParameterBuilder#dottedNames()} (ADR-0339).
     *
     * @param parent The configuration of the object holding this one.
     * @param name The name of the member of this object in its parent.
     */
    void prefixMembers(Configuration parent, String name)
    {
        prefix = parent.qualify(name) + '.';
    }

    /**
     * Returns the object read by this configuration.
     *
     * @return The object.
     */
    JsonObject getJson()
    {
        return object;
    }

    /**
     * Sets the observer of the names asked for, inherited by the objects obtained afterwards.
     *
     * @param readObserver The observer, {@code null} for none.
     */
    void observe(ReadObserver readObserver)
    {
        observer = readObserver;
    }

    /**
     * Finds a member for a parameter and marks it as read.
     *
     * @param name The member name.
     * @param mandatory {@code true} if a missing member is an error.
     * @return The value, {@code null} if missing and not mandatory.
     * @throws DefinitionException If the member is missing and mandatory.
     */
    JsonValue member(String name, boolean mandatory)
    {
        final JsonValue value;
        if (mandatory)
        {
            value = required(name);
        }
        else
        {
            value = optional(name);
        }
        return value;
    }

    /**
     * Returns a member by index and marks it as read, for an entry of a map: its key is data, not a declared name, so
     * the observer is not notified.
     *
     * @param index The member index, in {@code [0, size)}.
     * @return The value.
     */
    JsonValue entry(int index)
    {
        read[index] = true;
        return object.getValue(index);
    }

    /**
     * Returns the configuration of an object value: a member of this object, the same instance as
     * {@link #getObject(String)}, or an element of a list member, checked with this configuration by
     * {@link #checkAllRead()}.
     *
     * @param value The value, a member or an element of a member of this object.
     * @param name The parameter name, for the errors.
     * @return The configuration of the object, the same instance for the same value.
     * @throws DefinitionException If the value is not an object.
     */
    Configuration nested(JsonValue value, String name)
    {
        if (memberIndexes == null)
        {
            memberIndexes = indexMembers();
        }
        final Integer index = memberIndexes.get(value);
        final Configuration result;
        if (index != null)
        {
            result = child(index.intValue(), name);
        }
        else
        {
            result = element(value, name);
        }
        return result;
    }

    /**
     * Marks this configuration as used by one registry creation, named in later errors.
     *
     * @param registryId The registry id.
     * @throws IllegalStateException If a registry already used this configuration.
     */
    void bind(String registryId)
    {
        if (bound)
        {
            throw new IllegalStateException("Configuration already used for " + id);
        }
        bound = true;
        id = registryId;
    }

    /**
     * Reads a required member and marks it as read.
     *
     * @param name The member name.
     * @return The value.
     * @throws DefinitionException If the member is missing.
     */
    private JsonValue required(String name)
    {
        return object.getValue(requiredIndex(name));
    }

    /**
     * Reads an optional member and marks it as read.
     *
     * @param name The member name.
     * @return The value, {@code null} if missing.
     */
    private JsonValue optional(String name)
    {
        final int index = readIndex(name);
        JsonValue value = null;
        if (index >= 0)
        {
            value = object.getValue(index);
        }
        return value;
    }

    /**
     * Finds a required member and marks it as read.
     *
     * @param name The member name.
     * @return The member index, in {@code [0, size)}.
     * @throws DefinitionException If the member is missing.
     */
    private int requiredIndex(String name)
    {
        final int index = readIndex(name);
        if (index < 0)
        {
            throw new DefinitionException(ERROR_MISSING, object, id, qualify(name));
        }
        return index;
    }

    /**
     * Finds a member and marks it as read.
     *
     * @param name The member name.
     * @return The member index, {@code -1} if missing.
     */
    private int readIndex(String name)
    {
        if (observer != null)
        {
            observer.notifyRead(object, name);
        }
        final int index = object.indexOf(name);
        if (index >= 0)
        {
            read[index] = true;
        }
        return index;
    }

    /**
     * Indexes the members by their value, by identity, so that a list or a map of many objects is read without a scan
     * for each of them (ADR-0458).
     *
     * @return The index of each member, the first one for a value held twice.
     */
    private Map<JsonValue, Integer> indexMembers()
    {
        final int count = object.size();
        final Map<JsonValue, Integer> indexes = new IdentityHashMap<>(count);
        for (int i = 0; i < count; i++)
        {
            indexes.putIfAbsent(object.getValue(i), Integer.valueOf(i));
        }
        return indexes;
    }

    /**
     * Returns the configuration of an object member, created on the first call.
     *
     * @param index The member index, in {@code [0, size)}.
     * @param name The member name.
     * @return The configuration of the object.
     * @throws DefinitionException If the member is not an object.
     */
    private Configuration child(int index, String name)
    {
        if (children[index] == null)
        {
            final JsonValue value = object.getValue(index);
            children[index] = create(value, name);
        }
        return children[index];
    }

    /**
     * Returns the configuration of an object element of a list member, created on the first call.
     *
     * @param value The element.
     * @param name The parameter name, for the errors.
     * @return The configuration of the element.
     * @throws DefinitionException If the element is not an object.
     */
    private Configuration element(JsonValue value, String name)
    {
        if (elements == null)
        {
            elements = new IdentityHashMap<>();
            elementOrder = new ArrayList<>();
        }
        Configuration result = elements.get(value);
        if (result == null)
        {
            result = create(value, name);
            elements.put(value, result);
            elementOrder.add(result);
        }
        return result;
    }

    /**
     * Creates the configuration of an object value, for the same registry id and observer.
     *
     * @param value The value.
     * @param name The parameter name, for the errors.
     * @return The configuration.
     * @throws DefinitionException If the value is not an object.
     */
    private Configuration create(JsonValue value, String name)
    {
        check(value, name, value.getKind() == JsonValue.Kind.OBJECT, JsonValue.Kind.OBJECT);
        final Configuration configuration = new Configuration(value.asObject(), id);
        configuration.observer = observer;
        return configuration;
    }

    /**
     * Converts a value to an {@code int}.
     *
     * @param value The value.
     * @param name The member name.
     * @return The integer.
     * @throws DefinitionException If the value is not an integer or is outside the {@code int} range.
     */
    int toInt(JsonValue value, String name)
    {
        final long integer = toLong(value, name);
        if (integer < Integer.MIN_VALUE || integer > Integer.MAX_VALUE)
        {
            throw new DefinitionException(JsonNumber.ERROR_INT_RANGE, value, id, qualify(name));
        }
        return (int) integer;
    }

    /**
     * Converts a value to a {@code long}.
     *
     * @param value The value.
     * @param name The member name.
     * @return The integer.
     * @throws DefinitionException If the value is not an integer.
     */
    long toLong(JsonValue value, String name)
    {
        check(value, name, value.getKind() == JsonValue.Kind.LONG, JsonValue.Kind.LONG);
        return value.asLong();
    }

    /**
     * Converts a value to a {@code double}.
     *
     * @param value The value.
     * @param name The member name.
     * @return The number.
     * @throws DefinitionException If the value is not a number.
     */
    double toDouble(JsonValue value, String name)
    {
        final JsonValue.Kind kind = value.getKind();
        if (kind != JsonValue.Kind.LONG && kind != JsonValue.Kind.DOUBLE)
        {
            throw new DefinitionException(value.typeMessage(JsonValue.NUMBER), value, id, qualify(name));
        }
        return value.asDouble();
    }

    /**
     * Converts a value to a {@code boolean}.
     *
     * @param value The value.
     * @param name The member name.
     * @return The boolean.
     * @throws DefinitionException If the value is not a boolean.
     */
    boolean toBoolean(JsonValue value, String name)
    {
        check(value, name, value.getKind() == JsonValue.Kind.BOOLEAN, JsonValue.Kind.BOOLEAN);
        return value.asBoolean();
    }

    /**
     * Converts a value to a string.
     *
     * @param value The value.
     * @param name The member name.
     * @return The string.
     * @throws DefinitionException If the value is not a string.
     */
    String toText(JsonValue value, String name)
    {
        check(value, name, value.getKind() == JsonValue.Kind.STRING, JsonValue.Kind.STRING);
        return value.asString();
    }

    /**
     * Converts a value to an array.
     *
     * @param value The value.
     * @param name The member name.
     * @return The array.
     * @throws DefinitionException If the value is not an array.
     */
    JsonArray toArray(JsonValue value, String name)
    {
        check(value, name, value.getKind() == JsonValue.Kind.ARRAY, JsonValue.Kind.ARRAY);
        return value.asArray();
    }

    /**
     * Checks the kind of a value.
     *
     * @param value The value.
     * @param name The member name.
     * @param valid {@code true} if the value has the expected kind.
     * @param expected The expected kind, for the message.
     * @throws DefinitionException If the value does not have the expected kind.
     */
    private void check(JsonValue value, String name, boolean valid, JsonValue.Kind expected)
    {
        if (!valid)
        {
            throw new DefinitionException(value.typeMessage(expected), value, id, qualify(name));
        }
    }

    /**
     * Returns the name of a member as the errors give it: with the prefix of this object, if any.
     *
     * @param name The member name.
     * @return The name, prefixed if the members of this object are named with their path.
     */
    private String qualify(String name)
    {
        final String qualified;
        if (prefix == null)
        {
            qualified = name;
        }
        else
        {
            qualified = prefix + name;
        }
        return qualified;
    }
}
