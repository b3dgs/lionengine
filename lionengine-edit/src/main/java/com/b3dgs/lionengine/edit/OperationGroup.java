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

/**
 * The operations of one editing gesture, applied and undone as one (ADR-0332 decision 2, REQ-EDIT-007).
 *
 * <p>
 * At least one operation, in order, and an optional label for a history list, which no game reads. The operations
 * apply in order to a copy of the document; an error of any of them refuses the whole group, which then changes
 * nothing.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class OperationGroup
{
    /** Operations, in order; unmodifiable. */
    private final List<Operation> operations;
    /** Label, {@code null} if none. */
    private final String label;

    /**
     * Creates a group without label.
     *
     * @param operations The operations, in order, at least one (never {@code null}, no {@code null} element); copied.
     * @throws IllegalArgumentException If the list is {@code null}, empty or holds {@code null}.
     */
    public OperationGroup(List<Operation> operations)
    {
        this(operations, null);
    }

    /**
     * Creates a group.
     *
     * @param operations The operations, in order, at least one (never {@code null}, no {@code null} element); copied.
     * @param label The label for a history list, {@code null} if none.
     * @throws IllegalArgumentException If the list is {@code null}, empty or holds {@code null}.
     */
    public OperationGroup(List<Operation> operations, String label)
    {
        if (operations == null || operations.isEmpty())
        {
            throw new IllegalArgumentException("A group needs at least one operation");
        }
        final int size = operations.size();
        for (int i = 0; i < size; i++)
        {
            if (operations.get(i) == null)
            {
                throw new IllegalArgumentException("Operation " + i + " must not be null");
            }
        }
        this.operations = List.copyOf(operations);
        this.label = label;
    }

    /**
     * Returns the number of operations.
     *
     * @return The number of operations, at least one.
     */
    public int size()
    {
        return operations.size();
    }

    /**
     * Returns an operation.
     *
     * @param index The index of the operation, in {@code [0, size())}.
     * @return The operation (never {@code null}).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size())}.
     */
    public Operation get(int index)
    {
        return operations.get(index);
    }

    /**
     * Returns the operations.
     *
     * @return The operations, in order; unmodifiable (never {@code null}).
     */
    public List<Operation> getOperations()
    {
        return operations;
    }

    /**
     * Returns the label.
     *
     * @return The label for a history list, {@code null} if none.
     */
    public String getLabel()
    {
        return label;
    }
}
