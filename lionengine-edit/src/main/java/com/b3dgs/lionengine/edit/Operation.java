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
package com.b3dgs.lionengine.edit;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * One operation of JSON Patch (RFC 6902) on an edit document: {@code add}, {@code remove}, {@code replace},
 * {@code move}, {@code copy} or {@code test} (ADR-0332 decision 2, REQ-EDIT-007).
 *
 * <p>
 * An operation is itself a JSON object with the members of RFC 6902: {@code op}, {@code path}, {@code from} (for
 * {@code move} and {@code copy}) and {@code value} (for {@code add}, {@code replace} and {@code test}), for example
 * {@code {"op": "replace", "path": "/drag", "value": 6}}. The paths are {@link JsonPointer}s. {@link #read(JsonValue)}
 * ignores the other members, as RFC 6902 section 4 requires; {@link #write(JsonWriter)} writes only those of the
 * operation, in the order above.
 * </p>
 *
 * <p>
 * A value is any JSON value; the factories that take a {@code long}, a {@code double}, a {@code boolean} or a
 * {@code String} make it with {@link JsonValues}. A value keeps its kind: an integer stays an integer and a
 * {@code double} stays a real number, even {@code 1.0}, so that a parameter declared as an integer is never written
 * as a real number.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class Operation
{
    /** Member: the operation name. */
    public static final String OP = "op";
    /** Member: the pointer of the target. */
    public static final String PATH = "path";
    /** Member: the pointer of the source of {@code move} and {@code copy}. */
    public static final String FROM = "from";
    /** Member: the value of {@code add}, {@code replace} and {@code test}. */
    public static final String VALUE = "value";

    /** Error start: an operation name that RFC 6902 does not define. */
    private static final String ERROR_OP = "Unknown operation ";
    /** Error: a required member is missing. */
    private static final String ERROR_MISSING = "Missing value";
    /** Kinds, cached. */
    private static final Kind[] KINDS = Kind.values();

    /**
     * Creates an {@code add} operation: sets a member of an object or inserts an element in an array.
     *
     * @param path The pointer of the target: its parent must exist.
     * @param value The value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null} or the path is not a valid pointer.
     */
    public static Operation add(String path, JsonValue value)
    {
        return create(Kind.ADD, path, null, value);
    }

    /**
     * Creates an {@code add} operation at a pointer.
     *
     * @param path The pointer of the target: its parent must exist (never {@code null}).
     * @param value The value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static Operation add(JsonPointer path, JsonValue value)
    {
        return create(Kind.ADD, path, null, value);
    }

    /**
     * Creates an {@code add} operation with an integer.
     *
     * @param path The pointer of the target: its parent must exist.
     * @param value The integer.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation add(String path, long value)
    {
        return add(path, JsonValues.of(value));
    }

    /**
     * Creates an {@code add} operation with a real number.
     *
     * @param path The pointer of the target: its parent must exist.
     * @param value The real number, finite; written as a real number even when integral.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer, or the value is not finite.
     */
    public static Operation add(String path, double value)
    {
        return add(path, JsonValues.of(value));
    }

    /**
     * Creates an {@code add} operation with a boolean.
     *
     * @param path The pointer of the target: its parent must exist.
     * @param value The boolean.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation add(String path, boolean value)
    {
        return add(path, JsonValues.of(value));
    }

    /**
     * Creates an {@code add} operation with a string.
     *
     * @param path The pointer of the target: its parent must exist.
     * @param value The string (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}, the path is not a valid pointer, or the string
     *             is refused by {@link JsonWriter#value(String)}.
     */
    public static Operation add(String path, String value)
    {
        return add(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code remove} operation: removes a member or an element that exists.
     *
     * @param path The pointer of the value to remove.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation remove(String path)
    {
        return create(Kind.REMOVE, path, null, null);
    }

    /**
     * Creates a {@code remove} operation at a pointer.
     *
     * @param path The pointer of the value to remove (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null}.
     */
    public static Operation remove(JsonPointer path)
    {
        return create(Kind.REMOVE, path, null, null);
    }

    /**
     * Creates a {@code replace} operation: replaces a member or an element that exists.
     *
     * @param path The pointer of the value to replace.
     * @param value The new value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null} or the path is not a valid pointer.
     */
    public static Operation replace(String path, JsonValue value)
    {
        return create(Kind.REPLACE, path, null, value);
    }

    /**
     * Creates a {@code replace} operation at a pointer.
     *
     * @param path The pointer of the value to replace (never {@code null}).
     * @param value The new value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static Operation replace(JsonPointer path, JsonValue value)
    {
        return create(Kind.REPLACE, path, null, value);
    }

    /**
     * Creates a {@code replace} operation with an integer.
     *
     * @param path The pointer of the value to replace.
     * @param value The integer.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation replace(String path, long value)
    {
        return replace(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code replace} operation with a real number.
     *
     * @param path The pointer of the value to replace.
     * @param value The real number, finite; written as a real number even when integral.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer, or the value is not finite.
     */
    public static Operation replace(String path, double value)
    {
        return replace(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code replace} operation with a boolean.
     *
     * @param path The pointer of the value to replace.
     * @param value The boolean.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation replace(String path, boolean value)
    {
        return replace(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code replace} operation with a string.
     *
     * @param path The pointer of the value to replace.
     * @param value The string (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}, the path is not a valid pointer, or the string
     *             is refused by {@link JsonWriter#value(String)}.
     */
    public static Operation replace(String path, String value)
    {
        return replace(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code move} operation: removes the value at {@code from} and adds it at {@code path}.
     *
     * @param from The pointer of the value to move: it must exist and must not be a proper prefix of {@code path}.
     * @param path The pointer of the target: its parent must exist after the removal.
     * @return The operation.
     * @throws IllegalArgumentException If a pointer is {@code null} or not valid.
     */
    public static Operation move(String from, String path)
    {
        return create(Kind.MOVE, path, from, null);
    }

    /**
     * Creates a {@code move} operation between two pointers.
     *
     * @param from The pointer of the value to move: it must exist and must not be a proper prefix of {@code path}
     *            (never {@code null}).
     * @param path The pointer of the target: its parent must exist after the removal (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If a pointer is {@code null}.
     */
    public static Operation move(JsonPointer from, JsonPointer path)
    {
        return create(Kind.MOVE, path, from, null);
    }

    /**
     * Creates a {@code copy} operation: adds a copy of the value at {@code from} at {@code path}.
     *
     * @param from The pointer of the value to copy: it must exist.
     * @param path The pointer of the target: its parent must exist.
     * @return The operation.
     * @throws IllegalArgumentException If a pointer is {@code null} or not valid.
     */
    public static Operation copy(String from, String path)
    {
        return create(Kind.COPY, path, from, null);
    }

    /**
     * Creates a {@code copy} operation between two pointers.
     *
     * @param from The pointer of the value to copy: it must exist (never {@code null}).
     * @param path The pointer of the target: its parent must exist (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If a pointer is {@code null}.
     */
    public static Operation copy(JsonPointer from, JsonPointer path)
    {
        return create(Kind.COPY, path, from, null);
    }

    /**
     * Creates a {@code test} operation: checks that the value at {@code path} equals the given value.
     *
     * @param path The pointer of the value to check: it must exist.
     * @param value The expected value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null} or the path is not a valid pointer.
     */
    public static Operation test(String path, JsonValue value)
    {
        return create(Kind.TEST, path, null, value);
    }

    /**
     * Creates a {@code test} operation at a pointer.
     *
     * @param path The pointer of the value to check: it must exist (never {@code null}).
     * @param value The expected value (never {@code null}; the JSON literal {@code null} is a value).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static Operation test(JsonPointer path, JsonValue value)
    {
        return create(Kind.TEST, path, null, value);
    }

    /**
     * Creates a {@code test} operation with an integer, equal to a real number of the same value.
     *
     * @param path The pointer of the value to check: it must exist.
     * @param value The expected integer.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation test(String path, long value)
    {
        return test(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code test} operation with a real number, equal to an integer of the same value.
     *
     * @param path The pointer of the value to check: it must exist.
     * @param value The expected real number, finite.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer, or the value is not finite.
     */
    public static Operation test(String path, double value)
    {
        return test(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code test} operation with a boolean.
     *
     * @param path The pointer of the value to check: it must exist.
     * @param value The expected boolean.
     * @return The operation.
     * @throws IllegalArgumentException If the path is {@code null} or not a valid pointer.
     */
    public static Operation test(String path, boolean value)
    {
        return test(path, JsonValues.of(value));
    }

    /**
     * Creates a {@code test} operation with a string.
     *
     * @param path The pointer of the value to check: it must exist.
     * @param value The expected string (never {@code null}).
     * @return The operation.
     * @throws IllegalArgumentException If an argument is {@code null}, the path is not a valid pointer, or the string
     *             is refused by {@link JsonWriter#value(String)}.
     */
    public static Operation test(String path, String value)
    {
        return test(path, JsonValues.of(value));
    }

    /**
     * Creates an operation from parsed pointers, for the groups a document records and the inverses it computes.
     *
     * @param kind The kind.
     * @param path The pointer of the target.
     * @param from The pointer of the source of {@code move} and {@code copy}, {@code null} for another kind.
     * @param value The value of {@code add}, {@code replace} and {@code test}, {@code null} for another kind.
     * @return The operation.
     */
    static Operation of(Kind kind, JsonPointer path, JsonPointer from, JsonValue value)
    {
        return new Operation(kind, path, from, value);
    }

    /**
     * Reads an operation from its JSON object. Members that the operation does not use are ignored (RFC 6902
     * section 4).
     *
     * @param value The JSON object of the operation (never {@code null}).
     * @return The operation; its value, if any, is the {@code value} member read.
     * @throws IllegalArgumentException If {@code value} is {@code null}.
     * @throws DefinitionException If the value is not an object, {@code op} is missing or not one of the six
     *             operations, or a member the operation needs is missing, of the wrong type or not a valid pointer;
     *             located at the faulty member, or at the object for a missing one, and naming the member.
     */
    public static Operation read(JsonValue value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException("Operation value must not be null");
        }
        final JsonObject object = value.asObject();
        final Configuration members = new Configuration(object);
        final String name = members.getString(OP);
        final Kind kind = findKind(name);
        if (kind == null)
        {
            throw members.createError(OP, ERROR_OP + name);
        }
        return new Operation(kind,
                             readPointer(members, PATH),
                             readFrom(kind, members),
                             readValue(kind, members, object));
    }

    /**
     * Reads the {@code from} pointer of an operation that has one.
     *
     * @param kind The kind of the operation.
     * @param members The members of the operation.
     * @return The pointer, {@code null} unless {@code move} or {@code copy}.
     * @throws DefinitionException If the member is missing, not a text or not a valid pointer.
     */
    private static JsonPointer readFrom(Kind kind, Configuration members)
    {
        JsonPointer source = null;
        if (kind.hasFrom())
        {
            source = readPointer(members, FROM);
        }
        return source;
    }

    /**
     * Reads the value of an operation that has one.
     *
     * @param kind The kind of the operation.
     * @param members The members of the operation.
     * @param object The JSON object of the operation.
     * @return The value, {@code null} unless {@code add}, {@code replace} or {@code test}.
     * @throws DefinitionException If the value is missing.
     */
    private static JsonValue readValue(Kind kind, Configuration members, JsonObject object)
    {
        JsonValue operand = null;
        if (kind.hasValue())
        {
            operand = object.get(VALUE);
            if (operand == null)
            {
                throw members.createError(VALUE, ERROR_MISSING);
            }
        }
        return operand;
    }

    /**
     * Creates an operation.
     *
     * @param kind The kind.
     * @param path The text of the target pointer.
     * @param from The text of the source pointer, {@code null} unless {@code move} or {@code copy}.
     * @param value The value, {@code null} unless {@code add}, {@code replace} or {@code test}.
     * @return The operation.
     * @throws IllegalArgumentException If a pointer is {@code null} or not valid, or a needed value is {@code null}.
     */
    private static Operation create(Kind kind, String path, String from, JsonValue value)
    {
        JsonPointer source = null;
        if (kind.hasFrom())
        {
            source = JsonPointer.parse(from);
        }
        return create(kind, JsonPointer.parse(path), source, value);
    }

    /**
     * Creates an operation at a pointer.
     *
     * @param kind The kind.
     * @param path The target pointer.
     * @param from The source pointer, {@code null} unless {@code move} or {@code copy}.
     * @param value The value, {@code null} unless {@code add}, {@code replace} or {@code test}.
     * @return The operation.
     * @throws IllegalArgumentException If a needed pointer or value is {@code null}.
     */
    private static Operation create(Kind kind, JsonPointer path, JsonPointer from, JsonValue value)
    {
        if (path == null || kind.hasFrom() && from == null)
        {
            throw new IllegalArgumentException("Pointer must not be null");
        }
        if (kind.hasValue() && value == null)
        {
            throw new IllegalArgumentException("Value must not be null");
        }
        return new Operation(kind, path, from, value);
    }

    /**
     * Finds the kind of an operation name.
     *
     * @param name The name, such as {@code add}.
     * @return The kind, {@code null} if no operation has this name.
     */
    private static Kind findKind(String name)
    {
        Kind found = null;
        for (int i = 0; found == null && i < KINDS.length; i++)
        {
            if (KINDS[i].getName().equals(name))
            {
                found = KINDS[i];
            }
        }
        return found;
    }

    /**
     * Reads a pointer member.
     *
     * @param members The members of the operation.
     * @param name The member name.
     * @return The pointer.
     * @throws DefinitionException If the member is missing, not a string or not a valid pointer.
     */
    private static JsonPointer readPointer(Configuration members, String name)
    {
        final String text = members.getString(name);
        final String error = JsonPointer.validate(text);
        if (error != null)
        {
            throw members.createError(name, error);
        }
        return JsonPointer.parse(text);
    }

    /** Kind of the operation. */
    private final Kind kind;
    /** Pointer of the target. */
    private final JsonPointer target;
    /** Pointer of the source of {@code move} and {@code copy}, {@code null} otherwise. */
    private final JsonPointer source;
    /** Value of {@code add}, {@code replace} and {@code test}, {@code null} otherwise. */
    private final JsonValue operand;

    /**
     * Creates an operation.
     *
     * @param kind The kind.
     * @param path The pointer of the target.
     * @param from The pointer of the source, {@code null} unless {@code move} or {@code copy}.
     * @param value The value, {@code null} unless {@code add}, {@code replace} or {@code test}.
     */
    private Operation(Kind kind, JsonPointer path, JsonPointer from, JsonValue value)
    {
        this.kind = kind;
        target = path;
        source = from;
        operand = value;
    }

    /**
     * Returns the kind of the operation.
     *
     * @return The kind (never {@code null}).
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the pointer of the target.
     *
     * @return The {@code path} pointer (never {@code null}).
     */
    public JsonPointer getPath()
    {
        return target;
    }

    /**
     * Returns the pointer of the source of {@code move} and {@code copy}.
     *
     * @return The {@code from} pointer, {@code null} for the other kinds.
     */
    public JsonPointer getFrom()
    {
        return source;
    }

    /**
     * Returns the value of {@code add}, {@code replace} and {@code test}.
     *
     * @return The value, immutable, {@code null} for the other kinds.
     */
    public JsonValue getValue()
    {
        return operand;
    }

    /**
     * Writes the operation as its JSON object: {@code op}, {@code path}, then {@code from} or {@code value} when the
     * operation has one.
     *
     * @param writer The writer, ready for a value: at the root, after a name or inside an array (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code writer} is {@code null}.
     * @throws IllegalStateException If the writer refuses the object, as {@link JsonWriter} documents.
     */
    public void write(JsonWriter writer)
    {
        if (writer == null)
        {
            throw new IllegalArgumentException("Writer must not be null");
        }
        writer.beginObject().name(OP).value(kind.getName()).name(PATH).value(target.getText());
        if (source != null)
        {
            writer.name(FROM).value(source.getText());
        }
        if (operand != null)
        {
            writer.name(VALUE).value(operand);
        }
        writer.endObject();
    }

    /**
     * Kind of an operation, with its name in JSON.
     *
     * @since 11.0.0
     */
    public enum Kind
    {
        /** {@code add}: sets a member or inserts an element. */
        ADD("add", false, true),
        /** {@code remove}: removes a member or an element. */
        REMOVE("remove", false, false),
        /** {@code replace}: replaces a member or an element. */
        REPLACE("replace", false, true),
        /** {@code move}: removes a value and adds it elsewhere. */
        MOVE("move", true, false),
        /** {@code copy}: adds a copy of a value elsewhere. */
        COPY("copy", true, false),
        /** {@code test}: checks that a value equals the given one. */
        TEST("test", false, true);

        /** Name in JSON. */
        private final String name;
        /** Whether the operation has a {@code from} member. */
        private final boolean from;
        /** Whether the operation has a {@code value} member. */
        private final boolean value;

        /**
         * Creates a kind.
         *
         * @param name The name in JSON.
         * @param from Whether the operation has a {@code from} member.
         * @param value Whether the operation has a {@code value} member.
         */
        Kind(String name, boolean from, boolean value)
        {
            this.name = name;
            this.from = from;
            this.value = value;
        }

        /**
         * Returns the name of the operation in JSON.
         *
         * @return The name, such as {@code add}.
         */
        public String getName()
        {
            return name;
        }

        /**
         * Tells whether the operation has a {@code from} member.
         *
         * @return {@code true} for {@code move} and {@code copy}.
         */
        boolean hasFrom()
        {
            return from;
        }

        /**
         * Tells whether the operation has a {@code value} member.
         *
         * @return {@code true} for {@code add}, {@code replace} and {@code test}.
         */
        boolean hasValue()
        {
            return value;
        }
    }
}
