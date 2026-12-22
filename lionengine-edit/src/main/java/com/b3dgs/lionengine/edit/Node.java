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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Value of the private tree of an edit document: an object with its members in order, an array, or a scalar
 * (ADR-0332 decision 1).
 *
 * <p>
 * Objects and arrays are changed in place by the operations; a scalar is immutable, so a copy of a tree shares its
 * scalars, kept as they were read. Numbers keep their kind: an integer stays a {@code long}, any other number a
 * {@code double}.
 * </p>
 */
final class Node
{
    /** Largest {@code double} below which an integral {@code double} fits a {@code long}: 2 to the power 63. */
    private static final double LONG_LIMIT = 0x1p63;
    /** Least size of the line of a value in the canonical text: its indentation, one character and the line feed. */
    private static final int LINE_SIZE = 4;

    /**
     * Creates the tree of a value.
     *
     * @param value The value (never {@code null}).
     * @return The tree, a new node.
     */
    static Node of(JsonValue value)
    {
        return switch (value.getKind())
        {
            case OBJECT -> ofObject(value.asObject());
            case ARRAY -> ofArray(value.asArray());
            default -> new Node(value.getKind(), value);
        };
    }

    /**
     * Creates the tree of an object.
     *
     * @param object The object.
     * @return The tree.
     */
    private static Node ofObject(JsonObject object)
    {
        final Node node = new Node(JsonValue.Kind.OBJECT, null);
        final int size = object.size();
        for (int i = 0; i < size; i++)
        {
            node.keys.add(object.getKey(i));
            node.values.add(of(object.getValue(i)));
        }
        return node;
    }

    /**
     * Creates the tree of an array.
     *
     * @param array The array.
     * @return The tree.
     */
    private static Node ofArray(JsonArray array)
    {
        final Node node = new Node(JsonValue.Kind.ARRAY, null);
        final int size = array.size();
        for (int i = 0; i < size; i++)
        {
            node.values.add(of(array.get(i)));
        }
        return node;
    }

    /**
     * Tells whether two numbers are equal by value, whatever their kind: {@code 1} equals {@code 1.0} and {@code 0.0}
     * equals {@code -0.0} (RFC 6902 section 4.6).
     *
     * @param a The first number.
     * @param b The second number.
     * @return {@code true} if the numbers are equal.
     */
    private static boolean sameNumber(Node a, Node b)
    {
        final boolean same;
        if (a.kind == JsonValue.Kind.LONG && b.kind == JsonValue.Kind.LONG)
        {
            same = a.scalar.asLong() == b.scalar.asLong();
        }
        else if (a.kind == JsonValue.Kind.DOUBLE && b.kind == JsonValue.Kind.DOUBLE)
        {
            final double first = a.scalar.asDouble();
            final double second = b.scalar.asDouble();
            same = Double.compare(first, second) == 0 || isZero(first) && isZero(second);
        }
        else if (a.kind == JsonValue.Kind.LONG)
        {
            same = isInteger(b.scalar.asDouble(), a.scalar.asLong());
        }
        else
        {
            same = isInteger(a.scalar.asDouble(), b.scalar.asLong());
        }
        return same;
    }

    /**
     * Tells whether a real number is zero.
     *
     * @param real The number.
     * @return {@code true} for {@code 0.0} and {@code -0.0}.
     */
    private static boolean isZero(double real)
    {
        return Double.compare(Math.abs(real), 0.0) == 0;
    }

    /**
     * Tells whether a real number equals an integer exactly.
     *
     * @param real The real number.
     * @param integer The integer.
     * @return {@code true} if the real number is integral, within the {@code long} range and equal to the integer.
     */
    private static boolean isInteger(double real, long integer)
    {
        final boolean inRange = real >= -LONG_LIMIT && real < LONG_LIMIT;
        return inRange && Double.compare(Math.floor(real), real) == 0 && (long) real == integer;
    }

    /** Kind of the value. */
    private final JsonValue.Kind kind;
    /** The scalar as read, {@code null} for an object or an array. */
    private final JsonValue scalar;
    /** Member names of an object, in order, empty and immutable for another kind. */
    private final List<String> keys;
    /** Member values of an object or elements of an array, in order, empty and immutable for a scalar. */
    private final List<Node> values;

    /**
     * Creates a node.
     *
     * @param kind The kind.
     * @param scalar The scalar, {@code null} for an object or an array.
     */
    private Node(JsonValue.Kind kind, JsonValue scalar)
    {
        this.kind = kind;
        this.scalar = scalar;
        keys = kind == JsonValue.Kind.OBJECT ? new ArrayList<>() : List.of();
        values = kind == JsonValue.Kind.OBJECT || kind == JsonValue.Kind.ARRAY ? new ArrayList<>() : List.of();
    }

    /**
     * Tells whether this node is an array.
     *
     * @return {@code true} for an array.
     */
    boolean isArray()
    {
        return kind == JsonValue.Kind.ARRAY;
    }

    /**
     * Tells whether this node is an object or an array.
     *
     * @return {@code true} for an object or an array.
     */
    boolean isContainer()
    {
        return kind == JsonValue.Kind.OBJECT || kind == JsonValue.Kind.ARRAY;
    }

    /**
     * Returns the number of members or elements of a container.
     *
     * @return The number of members or elements.
     */
    int size()
    {
        return values.size();
    }

    /**
     * Returns a member value or an element.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The value.
     */
    Node get(int index)
    {
        return values.get(index);
    }

    /**
     * Returns a member name of an object.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The member name.
     */
    String getKey(int index)
    {
        return keys.get(index);
    }

    /**
     * Finds the child named by a token.
     *
     * @param token The token: a member name for an object, an index for an array.
     * @return The index of the child, {@code -1} if there is none (a scalar has none).
     */
    int find(String token)
    {
        int found = -1;
        if (kind == JsonValue.Kind.OBJECT)
        {
            final int size = keys.size();
            for (int i = 0; found < 0 && i < size; i++)
            {
                if (keys.get(i).equals(token))
                {
                    found = i;
                }
            }
        }
        else if (kind == JsonValue.Kind.ARRAY)
        {
            final int index = JsonPointer.toIndex(token);
            if (index < values.size())
            {
                found = index;
            }
        }
        return found;
    }

    /**
     * Replaces a member value or an element, in place.
     *
     * @param index The index, in {@code [0, size())}.
     * @param value The new value.
     */
    void set(int index, Node value)
    {
        values.set(index, value);
    }

    /**
     * Sets a member of an object: the value of an existing member is replaced in place, a new member is appended.
     *
     * @param key The member name.
     * @param value The value.
     */
    void put(String key, Node value)
    {
        final int index = find(key);
        if (index < 0)
        {
            keys.add(key);
            values.add(value);
        }
        else
        {
            values.set(index, value);
        }
    }

    /**
     * Inserts an element in an array.
     *
     * @param index The index, in {@code [0, size()]}.
     * @param value The element.
     */
    void insert(int index, Node value)
    {
        values.add(index, value);
    }

    /**
     * Removes a member or an element.
     *
     * @param index The index, in {@code [0, size())}.
     */
    void remove(int index)
    {
        if (kind == JsonValue.Kind.OBJECT)
        {
            keys.remove(index);
        }
        values.remove(index);
    }

    /**
     * Copies the tree of this node; scalars are shared, being immutable.
     *
     * @return The copy.
     */
    Node copy()
    {
        Node copy = this;
        if (isContainer())
        {
            copy = new Node(kind, null);
            if (kind == JsonValue.Kind.OBJECT)
            {
                copy.keys.addAll(keys);
            }
            final int size = values.size();
            for (int i = 0; i < size; i++)
            {
                copy.values.add(values.get(i).copy());
            }
        }
        return copy;
    }

    /**
     * Tells whether this value equals another as RFC 6902 section 4.6 compares them: the same kind, the same members
     * whatever their order, the same elements in order, the same text, numbers equal by value.
     *
     * @param other The other value.
     * @return {@code true} if the values are equal.
     */
    boolean sameAs(Node other)
    {
        final boolean same;
        if (isNumber() && other.isNumber())
        {
            same = sameNumber(this, other);
        }
        else if (kind != other.kind)
        {
            same = false;
        }
        else
        {
            same = sameContent(other);
        }
        return same;
    }

    /**
     * Writes this value.
     *
     * @param writer The writer, ready for a value.
     */
    void write(JsonWriter writer)
    {
        switch (kind)
        {
            case OBJECT -> writeObject(writer);
            case ARRAY -> writeArray(writer);
            default -> writer.value(scalar);
        }
    }

    /**
     * Returns the least size of the canonical text of this value inside a container: each value has its own line,
     * indented, so the size of a tree is bounded by the size of its text (ADR-0468).
     *
     * @return The size, in characters, at most the one of the text the {@link JsonWriter} writes.
     */
    long getTextSize()
    {
        long size = LINE_SIZE;
        if (kind == JsonValue.Kind.STRING)
        {
            size += scalar.asString().length();
        }
        final int count = values.size();
        for (int i = 0; i < count; i++)
        {
            size += values.get(i).getTextSize();
            if (kind == JsonValue.Kind.OBJECT)
            {
                size += keys.get(i).length();
            }
        }
        return size;
    }

    /**
     * Tells whether this node is a number.
     *
     * @return {@code true} for an integer or a real number.
     */
    private boolean isNumber()
    {
        return kind == JsonValue.Kind.LONG || kind == JsonValue.Kind.DOUBLE;
    }

    /**
     * Compares the content of a value of the same kind, not a number.
     *
     * @param other The other value, of the same kind.
     * @return {@code true} if the contents are equal.
     */
    private boolean sameContent(Node other)
    {
        return switch (kind)
        {
            case OBJECT -> sameMembers(other);
            case ARRAY -> sameElements(other);
            case STRING -> scalar.asString().equals(other.scalar.asString());
            case BOOLEAN -> scalar.asBoolean() == other.scalar.asBoolean();
            default -> true;
        };
    }

    /**
     * Compares the members of two objects, whatever their order.
     *
     * @param other The other object.
     * @return {@code true} if both have the same names with equal values.
     */
    private boolean sameMembers(Node other)
    {
        final int size = keys.size();
        boolean same = size == other.keys.size();
        for (int i = 0; same && i < size; i++)
        {
            final int index = other.find(keys.get(i));
            same = index >= 0 && values.get(i).sameAs(other.values.get(index));
        }
        return same;
    }

    /**
     * Compares the elements of two arrays, in order.
     *
     * @param other The other array.
     * @return {@code true} if both have the same number of elements, equal one by one.
     */
    private boolean sameElements(Node other)
    {
        final int size = values.size();
        boolean same = size == other.values.size();
        for (int i = 0; same && i < size; i++)
        {
            same = values.get(i).sameAs(other.values.get(i));
        }
        return same;
    }

    /**
     * Writes this object, its members in order.
     *
     * @param writer The writer.
     */
    private void writeObject(JsonWriter writer)
    {
        writer.beginObject();
        final int size = keys.size();
        for (int i = 0; i < size; i++)
        {
            writer.name(keys.get(i));
            values.get(i).write(writer);
        }
        writer.endObject();
    }

    /**
     * Writes this array, its elements in order.
     *
     * @param writer The writer.
     */
    private void writeArray(JsonWriter writer)
    {
        writer.beginArray();
        final int size = values.size();
        for (int i = 0; i < size; i++)
        {
            values.get(i).write(writer);
        }
        writer.endArray();
    }
}
