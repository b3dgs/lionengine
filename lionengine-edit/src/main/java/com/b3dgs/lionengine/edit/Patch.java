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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Applies the operations of a group, in order, to the private tree of a document, with the rules of RFC 6902 and the
 * subset of the edit documents (ADR-0332 decision 2).
 *
 * <p>
 * Subset: no operation but {@code test} uses the root pointer {@code ""}, as {@code path} or {@code from}, no
 * operation changes, removes or moves the {@code format} member of the root, and the {@code copy} operations of a
 * group add at most the size of the largest document the reader accepts (ADR-0468). An error is a
 * {@link DefinitionException} whose source is the key of the document, whose path is the JSON path of the pointer
 * that failed, without line and column, and whose message names the operation by its index in the group and the rule,
 * such as {@code Operation 2 (replace): no member maxSped}.
 * </p>
 *
 * <p>
 * As it applies, it records the group with its inserted tests and computes its inverse ({@link Recording}, ADR-0344):
 * {@code add} of a new member or element gives {@code remove} (at the index where the element was inserted),
 * {@code add} over a member gives {@code replace} with the old value, {@code remove} gives {@code add} of the old
 * value at the same place, {@code replace} gives {@code replace} with the old value, {@code move} gives {@code move}
 * back to the place it was taken from ({@code replace} of the old value then {@code add} at {@code from} when it
 * overwrote a member), {@code copy} gives what its {@code add} gives, {@code test} gives nothing. A member of an object
 * removed is added again at the end of its object, so the members that followed it are removed and added again after
 * it, which gives the order back.
 * </p>
 */
final class Patch
{
    /** Pointer of the format member of the root, which a document keeps. */
    private static final JsonPointer FORMAT = JsonPointer.parse("/" + Configuration.FORMAT);
    /** Start of an error message. */
    private static final String ERROR_OPERATION = "Operation ";
    /** Rule: a member that does not exist. */
    static final String ERROR_MEMBER = "no member ";
    /** Rule: an element that does not exist. */
    static final String ERROR_ELEMENT = "no element ";
    /** Rule: a token that is not an array index. */
    static final String ERROR_INDEX = "not an array index: ";
    /** Rule: a parent that is neither an object nor an array. */
    static final String ERROR_PARENT = "the parent is not an object or an array";
    /** Rule: a move into the moved value. */
    static final String ERROR_MOVE = "a value cannot move into itself";
    /** Rule: a test that fails. */
    static final String ERROR_TEST = "the value differs";
    /** Rule: the root pointer used by another operation than test. */
    static final String ERROR_ROOT = "only test may use the root pointer";
    /** Rule: copies larger than the largest document. */
    static final String ERROR_COPIES = "the copies are larger than a document of "
                                       + JsonReader.DEFAULT_MAX_DOCUMENT_SIZE
                                       + " bytes";
    /** Rule: a change of the format member. */
    static final String ERROR_FORMAT = "the format member cannot change";

    /** Recording of the group and its inverse. */
    private final Recording recording = new Recording();
    /** Root of the tree being changed. */
    private final Node root;
    /** Source of the errors: the resource key of the document. */
    private final String source;
    /** Least size of the text of the values copied by the group, in characters. */
    private long copied;

    /**
     * Creates the application of a group.
     *
     * @param root The root of the tree to change, a copy owned by the application.
     * @param source The source of the errors: the resource key of the document.
     */
    Patch(Node root, String source)
    {
        this.root = root;
        this.source = source;
    }

    /**
     * Applies an operation.
     *
     * @param operation The operation.
     * @param index The index of the operation in its group, named in errors.
     * @throws DefinitionException If the operation breaks a rule; the tree may then be partly changed.
     */
    void apply(Operation operation, int index)
    {
        checkSubset(operation, index);
        final JsonPointer path = operation.getPath();
        switch (operation.getKind())
        {
            case ADD -> recording.undo(add(path, Node.of(operation.getValue()), operation, index));
            case REMOVE -> remove(operation, index);
            case REPLACE -> replace(operation, index);
            case MOVE -> move(operation, index);
            case COPY -> copy(operation, index);
            default -> test(operation, index);
        }
        recording.done(operation);
    }

    /**
     * Returns the group as recorded: the operations applied, with the tests inserted.
     *
     * @param label The label of the group applied, {@code null} if none.
     * @return The recorded group.
     */
    OperationGroup getRecorded(String label)
    {
        return recording.getRecorded(label);
    }

    /**
     * Returns the inverse of the operations applied.
     *
     * @param label The label of the group applied, {@code null} if none.
     * @return The inverse group, {@code null} if the operations change nothing.
     */
    OperationGroup getInverse(String label)
    {
        return recording.getInverse(label);
    }

    /**
     * Checks the subset of the edit documents.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the operation uses the root pointer without being a test, or changes the format.
     */
    private void checkSubset(Operation operation, int index)
    {
        final Operation.Kind kind = operation.getKind();
        final JsonPointer path = operation.getPath();
        if (kind != Operation.Kind.TEST && path.isRoot())
        {
            throw error(operation, index, path, ERROR_ROOT);
        }
        final JsonPointer from = operation.getFrom();
        if (from != null && from.isRoot())
        {
            throw error(operation, index, from, ERROR_ROOT);
        }
        if (kind != Operation.Kind.TEST && FORMAT.equals(path))
        {
            throw error(operation, index, path, ERROR_FORMAT);
        }
        if (kind == Operation.Kind.MOVE && FORMAT.equals(from))
        {
            throw error(operation, index, from, ERROR_FORMAT);
        }
    }

    /**
     * Adds a value: sets a member (replacing a member that exists, in its place) or inserts an element.
     *
     * @param path The pointer of the target.
     * @param value The value, owned by the tree from now on.
     * @param operation The operation, named in errors.
     * @param index The index of the operation.
     * @return The inverse of the add: {@code remove} of the new member or element, or {@code replace} with the value
     *         of the member replaced.
     * @throws DefinitionException If the parent does not exist, or the index is not valid.
     */
    private Operation add(JsonPointer path, Node value, Operation operation, int index)
    {
        final Node parent = parent(path, operation, index);
        final String token = last(path);
        final Operation undo;
        if (parent.isArray())
        {
            final int at = position(parent, path, operation, index);
            parent.insert(at, value);
            undo = Operation.of(Operation.Kind.REMOVE, path.withLast(Integer.toString(at)), null, null);
        }
        else
        {
            final int existing = parent.find(token);
            if (existing < 0)
            {
                undo = Operation.of(Operation.Kind.REMOVE, path, null, null);
            }
            else
            {
                undo = Operation.of(Operation.Kind.REPLACE, path, null, recording.copy(parent.get(existing)));
            }
            parent.put(token, value);
        }
        return undo;
    }

    /**
     * Returns the index where an element is inserted.
     *
     * @param array The array.
     * @param path The pointer of the target.
     * @param operation The operation, named in errors.
     * @param index The index of the operation.
     * @return The index, in {@code [0, size()]}: the size for {@link JsonPointer#END}.
     * @throws DefinitionException If the token is not an index, or past the end.
     */
    private int position(Node array, JsonPointer path, Operation operation, int index)
    {
        final String token = last(path);
        int at = array.size();
        if (!JsonPointer.END.equals(token))
        {
            at = JsonPointer.toIndex(token);
            if (at < 0)
            {
                throw error(operation, index, path, ERROR_INDEX + token);
            }
            if (at > array.size())
            {
                throw error(operation, index, path, ERROR_ELEMENT + token);
            }
        }
        return at;
    }

    /**
     * Copies the value at {@code from} to the path. The size of the copies is checked before each is made: a few
     * copies of a value into itself would otherwise fill the memory before the writer refuses the document.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the value does not exist, the copies of the group are larger than the largest
     *             document, or the add fails.
     */
    private void copy(Operation operation, int index)
    {
        final Node value = target(operation.getFrom(), operation, index);
        copied += value.getTextSize();
        if (copied > JsonReader.DEFAULT_MAX_DOCUMENT_SIZE)
        {
            throw error(operation, index, operation.getFrom(), ERROR_COPIES);
        }
        recording.undo(add(operation.getPath(), value.copy(), operation, index));
    }

    /**
     * Returns the inverse of the removal of a value: {@code add} of the value at the same place; for a member of an
     * object, followed by {@code remove} and {@code add} of each member after it, which puts them back after it.
     *
     * @param parent The container, before the removal.
     * @param at The index of the value in the container.
     * @param path The pointer of the value.
     * @param value The value, copied.
     * @return The inverse operations, in order.
     */
    private List<Operation> undoRemoval(Node parent, int at, JsonPointer path, JsonValue value)
    {
        final List<Operation> undo = new ArrayList<>();
        undo.add(Operation.of(Operation.Kind.ADD, path, null, value));
        if (!parent.isArray())
        {
            final int size = parent.size();
            for (int i = at + 1; i < size; i++)
            {
                final JsonPointer follower = path.withLast(parent.getKey(i));
                undo.add(Operation.of(Operation.Kind.REMOVE, follower, null, null));
                undo.add(Operation.of(Operation.Kind.ADD, follower, null, recording.copy(parent.get(i))));
            }
        }
        return undo;
    }

    /**
     * Removes the value at the path.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the value does not exist.
     */
    private void remove(Operation operation, int index)
    {
        final JsonPointer path = operation.getPath();
        final Node parent = parent(path, operation, index);
        final int at = existing(parent, path, operation, index);
        final JsonValue old = recording.copy(parent.get(at));
        recording.test(path, old);
        final List<Operation> undo = undoRemoval(parent, at, path, old);
        final int size = undo.size();
        for (int i = 0; i < size; i++)
        {
            recording.undo(undo.get(i));
        }
        parent.remove(at);
    }

    /**
     * Replaces the value at the path.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the value does not exist.
     */
    private void replace(Operation operation, int index)
    {
        final JsonPointer path = operation.getPath();
        final Node parent = parent(path, operation, index);
        final int at = existing(parent, path, operation, index);
        final JsonValue old = recording.copy(parent.get(at));
        recording.test(path, old);
        recording.undo(Operation.of(Operation.Kind.REPLACE, path, null, old));
        parent.set(at, Node.of(operation.getValue()));
    }

    /**
     * Moves the value at {@code from} to the path: removes it, then adds it; a move to the same path changes nothing.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the value does not exist, {@code from} is a proper prefix of the path, or the
     *             add fails.
     */
    private void move(Operation operation, int index)
    {
        final JsonPointer from = operation.getFrom();
        final JsonPointer path = operation.getPath();
        final Node parent = parent(from, operation, index);
        final int at = existing(parent, from, operation, index);
        final JsonValue old = recording.copy(parent.get(at));
        recording.test(from, old);
        if (from.isProperPrefixOf(path))
        {
            throw error(operation, index, from, ERROR_MOVE);
        }
        if (!from.equals(path))
        {
            final List<Operation> removal = undoRemoval(parent, at, from, old);
            final Node value = parent.get(at);
            parent.remove(at);
            final Operation added = add(path, value, operation, index);
            if (added.getKind() == Operation.Kind.REMOVE)
            {
                recording.undo(Operation.of(Operation.Kind.MOVE, from, added.getPath(), null));
            }
            else
            {
                recording.undo(added);
                recording.undo(removal.get(0));
            }
            final int size = removal.size();
            for (int i = 1; i < size; i++)
            {
                recording.undo(removal.get(i));
            }
        }
    }

    /**
     * Tests the value at the path.
     *
     * @param operation The operation.
     * @param index The index of the operation.
     * @throws DefinitionException If the value does not exist or differs.
     */
    private void test(Operation operation, int index)
    {
        final JsonPointer path = operation.getPath();
        if (!target(path, operation, index).sameAs(Node.of(operation.getValue())))
        {
            throw error(operation, index, path, ERROR_TEST);
        }
    }

    /**
     * Returns the value a pointer names.
     *
     * @param pointer The pointer.
     * @param operation The operation, named in errors.
     * @param index The index of the operation.
     * @return The value.
     * @throws DefinitionException If the value does not exist.
     */
    private Node target(JsonPointer pointer, Operation operation, int index)
    {
        Node value = root;
        if (!pointer.isRoot())
        {
            final Node parent = parent(pointer, operation, index);
            value = parent.get(existing(parent, pointer, operation, index));
        }
        return value;
    }

    /**
     * Returns the container of the value a pointer names: every token but the last must name an existing value.
     *
     * @param pointer The pointer, not the root.
     * @param operation The operation, named in errors.
     * @param index The index of the operation.
     * @return The object or array that holds, or would hold, the value.
     * @throws DefinitionException If a value on the way does not exist, or the parent is not a container.
     */
    private Node parent(JsonPointer pointer, Operation operation, int index)
    {
        final List<String> tokens = pointer.getTokens();
        final int last = tokens.size() - 1;
        Node current = root;
        for (int i = 0; i < last; i++)
        {
            final String token = tokens.get(i);
            final int found = current.find(token);
            if (found < 0)
            {
                throw error(operation, index, pointer, missing(current, token));
            }
            current = current.get(found);
        }
        if (!current.isContainer())
        {
            throw error(operation, index, pointer, ERROR_PARENT);
        }
        return current;
    }

    /**
     * Returns the index of the existing child named by the last token of a pointer.
     *
     * @param parent The container.
     * @param pointer The pointer.
     * @param operation The operation, named in errors.
     * @param index The index of the operation.
     * @return The index of the child in its container.
     * @throws DefinitionException If the child does not exist.
     */
    private int existing(Node parent, JsonPointer pointer, Operation operation, int index)
    {
        final String token = last(pointer);
        final int found = parent.find(token);
        if (found < 0)
        {
            throw error(operation, index, pointer, missing(parent, token));
        }
        return found;
    }

    /**
     * Returns the rule of a missing child.
     *
     * @param container The value that has no such child.
     * @param token The token of the child.
     * @return The rule: no element of an array, no member otherwise.
     */
    private static String missing(Node container, String token)
    {
        final String rule;
        if (container.isArray())
        {
            rule = JsonPointer.toIndex(token) < 0 && !JsonPointer.END.equals(token) ? ERROR_INDEX : ERROR_ELEMENT;
        }
        else
        {
            rule = ERROR_MEMBER;
        }
        return rule + token;
    }

    /**
     * Returns the last token of a pointer that is not the root.
     *
     * @param pointer The pointer.
     * @return The last token.
     */
    private static String last(JsonPointer pointer)
    {
        final List<String> tokens = pointer.getTokens();
        return tokens.get(tokens.size() - 1);
    }

    /**
     * Creates the error of an operation.
     *
     * @param operation The operation.
     * @param index The index of the operation in its group.
     * @param pointer The pointer that failed.
     * @param rule The rule broken.
     * @return The error, to throw.
     */
    private DefinitionException error(Operation operation, int index, JsonPointer pointer, String rule)
    {
        final String message = ERROR_OPERATION + index + " (" + operation.getKind().getName() + "): " + rule;
        return new DefinitionException(message,
                                       source,
                                       DefinitionException.UNKNOWN,
                                       DefinitionException.UNKNOWN,
                                       pathOf(pointer));
    }

    /**
     * Returns the JSON path of a pointer in the tree: a token is an index where the value it applies to is an array,
     * a member name where it is an object; past the last existing value, as {@link JsonPointer#getPath()} writes it.
     *
     * @param pointer The pointer.
     * @return The JSON path.
     */
    private String pathOf(JsonPointer pointer)
    {
        final StringBuilder path = JsonPointer.startPath();
        final List<String> tokens = pointer.getTokens();
        final int count = tokens.size();
        Node current = root;
        for (int i = 0; i < count; i++)
        {
            final String token = tokens.get(i);
            final boolean index;
            if (current == null)
            {
                index = JsonPointer.toIndex(token) >= 0;
            }
            else
            {
                index = current.isArray();
                final int found = current.find(token);
                current = found < 0 ? null : current.get(found);
            }
            JsonPointer.appendToken(path, token, index);
        }
        return path.toString();
    }
}
