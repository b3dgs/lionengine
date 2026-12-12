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

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * The groups of the values of a placed object of a level document (ADR-0382): a value set at a path of its
 * {@code values}, the objects it lacks on the way added; a value reset, its member removed with each enclosing object
 * of the values that holds nothing else, so the object gets the value of its definition again.
 */
final class ValueEdits
{
    /** Member of the values of a placed object. */
    private static final String VALUES = "values";
    /** Error start: a path that is not a member of the values. */
    private static final String ERROR_PATH = "Invalid path of a value: ";
    /** Error start: a value the path does not reach. */
    private static final String ERROR_ABSENT = "Value not written: ";

    /**
     * Returns the group that sets a value.
     *
     * @param root The root of the document.
     * @param object The pointer of the placed object, escaped.
     * @param path The pointer of the value in the values of the object.
     * @param value The value.
     * @param label The label of the group.
     * @return The group: the test then the {@code replace} of a value written; otherwise the test of the object that
     *         lacks the first missing member, then the {@code add} of that member and of each one below it.
     * @throws IllegalArgumentException If the path is not a valid pointer below the values, or a value on the way is
     *             neither an object nor a list, or an element on the way is missing.
     */
    static OperationGroup set(JsonObject root, String object, String path, JsonValue value, String label)
    {
        final List<String> tokens = tokens(path);
        final GroupBuilder builder = new GroupBuilder(root);
        String pointer = object;
        JsonValue node = builder.find(object);
        final int count = tokens.size();
        for (int i = 0; i < count; i++)
        {
            final String next = GroupBuilder.below(pointer, tokens.get(i));
            final boolean last = i == count - 1;
            JsonValue child = null;
            if (node != null)
            {
                child = GroupBuilder.child(node, tokens.get(i));
            }
            if (child == null)
            {
                add(builder, node, pointer, next, last ? value : LevelJson.EMPTY);
            }
            else if (last)
            {
                builder.replace(next, value);
            }
            else if (!isContainer(child))
            {
                throw new IllegalArgumentException(ERROR_PATH + path);
            }
            pointer = next;
            node = child;
        }
        return builder.build(label);
    }

    /**
     * Returns the group that resets a value.
     *
     * @param root The root of the document.
     * @param object The pointer of the placed object, escaped.
     * @param path The pointer of the value in the values of the object, a member of an object.
     * @param label The label of the group.
     * @return The group: the test then the {@code remove} of the member, or of the outermost enclosing object of the
     *         values, {@code values} itself included, that holds nothing else.
     * @throws IllegalArgumentException If the path is not a valid pointer below the values, the value is not written,
     *             or it is an element of a list.
     */
    static OperationGroup reset(JsonObject root, String object, String path, String label)
    {
        final List<String> tokens = tokens(path);
        final GroupBuilder builder = new GroupBuilder(root);
        final int count = tokens.size();
        final JsonValue[] nodes = new JsonValue[count + 1];
        final String[] pointers = new String[count + 1];
        nodes[0] = builder.find(object);
        pointers[0] = object;
        for (int i = 1; i <= count && nodes[i - 1] != null; i++)
        {
            nodes[i] = GroupBuilder.child(nodes[i - 1], tokens.get(i - 1));
            pointers[i] = GroupBuilder.below(pointers[i - 1], tokens.get(i - 1));
        }
        if (nodes[count] == null)
        {
            throw new IllegalArgumentException(ERROR_ABSENT + path);
        }
        if (nodes[count - 1].getKind() != JsonValue.Kind.OBJECT)
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        int removed = count;
        while (removed > 1 && isSingle(nodes[removed - 1]))
        {
            removed--;
        }
        builder.remove(pointers[removed]);
        return builder.build(label);
    }

    /**
     * Returns the tokens from the object to a value: {@code values}, then the tokens of the path.
     *
     * @param path The pointer of the value in the values.
     * @return The tokens.
     * @throws IllegalArgumentException If the path is {@code null}, the root or not a valid pointer.
     */
    private static List<String> tokens(String path)
    {
        if (path == null)
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        final JsonPointer pointer = JsonPointer.parse(path);
        if (pointer.isRoot())
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        final List<String> tokens = new ArrayList<>(pointer.getTokens().size() + 1);
        tokens.add(VALUES);
        tokens.addAll(pointer.getTokens());
        return tokens;
    }

    /**
     * Adds the member a path lacks, after the test of the object that receives it when that object is written.
     *
     * @param builder The builder.
     * @param parent The value that receives the member, {@code null} if added by the group.
     * @param pointer The pointer of the parent.
     * @param next The pointer of the member.
     * @param value The value of the member.
     * @throws IllegalArgumentException If the parent is written and is not an object.
     */
    private static void add(GroupBuilder builder, JsonValue parent, String pointer, String next, JsonValue value)
    {
        if (parent != null)
        {
            if (parent.getKind() != JsonValue.Kind.OBJECT)
            {
                throw new IllegalArgumentException(ERROR_ABSENT + next);
            }
            builder.test(pointer);
        }
        builder.add(next, value);
    }

    /**
     * Tells whether a value holds others.
     *
     * @param value The value.
     * @return {@code true} for an object or an array.
     */
    private static boolean isContainer(JsonValue value)
    {
        return value.getKind() == JsonValue.Kind.OBJECT || value.getKind() == JsonValue.Kind.ARRAY;
    }

    /**
     * Tells whether a value is an object of one member.
     *
     * @param value The value.
     * @return {@code true} for an object of one member.
     */
    private static boolean isSingle(JsonValue value)
    {
        return value.getKind() == JsonValue.Kind.OBJECT && value.asObject().size() == 1;
    }

    /**
     * Private constructor.
     */
    private ValueEdits()
    {
        throw new UnsupportedOperationException();
    }
}
