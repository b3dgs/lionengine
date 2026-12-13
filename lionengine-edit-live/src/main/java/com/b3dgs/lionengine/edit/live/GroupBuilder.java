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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * The operations of one gesture on a level document, each change preceded by the {@code test} of the old value it
 * replaces, read from the root the gesture was made on (ADR-0382, ADR-0332 decision 5): a journal replayed on a
 * changed level then applies the group only where the level still holds those values.
 *
 * <p>
 * A {@code replace}, a {@code remove} and a {@code move} are preceded by the test of the value at their pointer (at
 * {@code from} for a move), so the edit document records the group as it is built (ADR-0344 decision 5). An
 * {@code add} is preceded by the test the caller chooses: the object that receives a member it lacks, or a member
 * naming the place of an element. Each pointer is changed once in a group, so every test reads the value the root
 * holds. Not thread-safe: one builder per gesture.
 * </p>
 */
final class GroupBuilder
{
    /** An index of an element: {@code 0} or digits without leading zero, nine at most. */
    private static final Pattern INDEX = Pattern.compile("0|[1-9]\\d{0,8}");
    /** Error start: a value the root does not hold. */
    private static final String ERROR_ABSENT = "No value at ";

    /**
     * Returns the pointer of a member or an element below a pointer.
     *
     * @param pointer The pointer of the parent, escaped.
     * @param token The member name or the index, not escaped.
     * @return The pointer of the child.
     */
    static String below(String pointer, String token)
    {
        return pointer + '/' + MemberPath.escape(token);
    }

    /**
     * Returns the value of a member or an element. Allocates nothing for a member.
     *
     * @param node The parent value (never {@code null}).
     * @param token The member name, or the index of an element.
     * @return The value, {@code null} if absent or if the parent is neither an object nor an array.
     */
    static JsonValue child(JsonValue node, String token)
    {
        JsonValue child = null;
        if (node.getKind() == JsonValue.Kind.OBJECT)
        {
            child = node.asObject().get(token);
        }
        else if (node.getKind() == JsonValue.Kind.ARRAY)
        {
            final int index = index(token);
            if (index >= 0 && index < node.asArray().size())
            {
                child = node.asArray().get(index);
            }
        }
        return child;
    }

    /**
     * Returns the index of an element named by a token.
     *
     * @param token The token.
     * @return The index, {@code -1} if the token is not an index without leading zero.
     */
    private static int index(String token)
    {
        int index = -1;
        if (INDEX.matcher(token).matches())
        {
            index = Integer.parseInt(token);
        }
        return index;
    }

    /** The root the gesture was made on. */
    private final JsonObject root;
    /** The operations, in order. */
    private final List<Operation> operations = new ArrayList<>();

    /**
     * Creates a builder.
     *
     * @param root The root of the level document the gesture was made on.
     */
    GroupBuilder(JsonObject root)
    {
        this.root = root;
    }

    /**
     * Returns the value of the root at a pointer.
     *
     * @param pointer The pointer, escaped.
     * @return The value, {@code null} if absent.
     */
    JsonValue find(String pointer)
    {
        final List<String> tokens = JsonPointer.parse(pointer).getTokens();
        JsonValue node = root;
        final int count = tokens.size();
        for (int i = 0; i < count && node != null; i++)
        {
            node = child(node, tokens.get(i));
        }
        return node;
    }

    /**
     * Adds the test of the value the root holds at a pointer.
     *
     * @param pointer The pointer, escaped.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void test(String pointer)
    {
        final JsonValue value = find(pointer);
        if (value == null)
        {
            throw new IllegalArgumentException(ERROR_ABSENT + pointer);
        }
        operations.add(Operation.test(pointer, value));
    }

    /**
     * Adds the test of the old value, then its {@code replace}.
     *
     * @param pointer The pointer of the value, escaped.
     * @param value The new value.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void replace(String pointer, JsonValue value)
    {
        test(pointer);
        operations.add(Operation.replace(pointer, value));
    }

    /**
     * Adds the test of the old value, then its {@code replace} by a real.
     *
     * @param pointer The pointer of the value, escaped.
     * @param value The new value.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void replace(String pointer, double value)
    {
        test(pointer);
        operations.add(Operation.replace(pointer, value));
    }

    /**
     * Adds the test of the old value, then its {@code replace} by an integer.
     *
     * @param pointer The pointer of the value, escaped.
     * @param value The new value.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void replace(String pointer, long value)
    {
        test(pointer);
        operations.add(Operation.replace(pointer, value));
    }

    /**
     * Adds the test of the old value, then its {@code replace} by a text.
     *
     * @param pointer The pointer of the value, escaped.
     * @param value The new value.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void replace(String pointer, String value)
    {
        test(pointer);
        operations.add(Operation.replace(pointer, value));
    }

    /**
     * Adds the test of the old value, then its {@code remove}.
     *
     * @param pointer The pointer of the value, escaped.
     * @throws IllegalArgumentException If the root holds no value there.
     */
    void remove(String pointer)
    {
        test(pointer);
        operations.add(Operation.remove(pointer));
    }

    /**
     * Adds the test of the value moved, then its {@code move}.
     *
     * @param from The pointer of the value moved, escaped.
     * @param path The pointer it is moved to, escaped.
     * @throws IllegalArgumentException If the root holds no value at {@code from}.
     */
    void move(String from, String path)
    {
        test(from);
        operations.add(Operation.move(from, path));
    }

    /**
     * Adds an {@code add}, after the test the caller added.
     *
     * @param pointer The pointer of the new member or element, escaped.
     * @param value The value.
     */
    void add(String pointer, JsonValue value)
    {
        operations.add(Operation.add(pointer, value));
    }

    /**
     * Returns the group of the operations added.
     *
     * @param label The label of the gesture.
     * @return The group.
     */
    OperationGroup build(String label)
    {
        return new OperationGroup(operations, label);
    }
}
