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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;

/**
 * Applies the operations of a group, in order, to the private tree of a document, with the rules of RFC 6902 and the
 * subset of the edit documents (ADR-0332 decision 2).
 *
 * <p>
 * Subset: no operation but {@code test} uses the root pointer {@code ""}, as {@code path} or {@code from}, and no
 * operation changes, removes or moves the {@code format} member of the root. An error is a
 * {@link DefinitionException} whose source is the key of the document, whose path is the JSON path of the pointer
 * that failed, without line and column, and whose message names the operation by its index in the group and the rule,
 * such as {@code Operation 2 (replace): no member maxSped}.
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
    /** Rule: a change of the format member. */
    static final String ERROR_FORMAT = "the format member cannot change";

    /** Root of the tree being changed. */
    private final Node root;
    /** Source of the errors: the resource key of the document. */
    private final String source;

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
            case ADD -> add(path, Node.of(operation.getValue()), operation, index);
            case REMOVE -> remove(operation, index);
            case REPLACE -> replace(operation, index);
            case MOVE -> move(operation, index);
            case COPY -> add(path, target(operation.getFrom(), operation, index).copy(), operation, index);
            default -> test(operation, index);
        }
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
        final JsonPointer from = operation.getFrom();
        if (kind != Operation.Kind.TEST && path.isRoot())
        {
            throw error(operation, index, path, ERROR_ROOT);
        }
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
     * @throws DefinitionException If the parent does not exist, or the index is not valid.
     */
    private void add(JsonPointer path, Node value, Operation operation, int index)
    {
        final Node parent = parent(path, operation, index);
        final String token = last(path);
        if (!parent.isArray())
        {
            parent.put(token, value);
        }
        else if (JsonPointer.END.equals(token))
        {
            parent.insert(parent.size(), value);
        }
        else
        {
            final int at = JsonPointer.toIndex(token);
            if (at < 0)
            {
                throw error(operation, index, path, ERROR_INDEX + token);
            }
            if (at > parent.size())
            {
                throw error(operation, index, path, ERROR_ELEMENT + token);
            }
            parent.insert(at, value);
        }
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
        parent.remove(existing(parent, path, operation, index));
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
        parent.set(existing(parent, path, operation, index), Node.of(operation.getValue()));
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
        if (from.isProperPrefixOf(path))
        {
            throw error(operation, index, from, ERROR_MOVE);
        }
        if (!from.equals(path))
        {
            final Node value = parent.get(at);
            parent.remove(at);
            add(path, value, operation, index);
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
