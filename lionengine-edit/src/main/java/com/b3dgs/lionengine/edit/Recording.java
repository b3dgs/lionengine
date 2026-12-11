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

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Records a group as it applies: the recorded group, with its inserted tests, and the inverse, operation by operation
 * (ADR-0332 decision 4, ADR-0344).
 *
 * <p>
 * Recorded group: each operation of the group, with a {@code test} of the current value inserted before each
 * {@code replace}, {@code remove} and {@code move} (of the value at its {@code from}), unless the tests that directly
 * precede the operation, since the last operation that is not a test, already test that pointer. A group recorded
 * again gives itself.
 * </p>
 *
 * <p>
 * Inverse: the operations that undo each operation, the operations taken in reverse order. The values are copied when
 * they are recorded, so that a later operation of the group cannot change them.
 * </p>
 */
final class Recording
{
    /** Source of the values read back. */
    private static final String SOURCE = "recorded value";

    /** Reader of the copied values. */
    private final JsonReader reader = new JsonReader();
    /** Writer of the copied values, reused. */
    private final JsonWriter writer = new JsonWriter();
    /** Recorded operations, in order. */
    private final List<Operation> recorded = new ArrayList<>();
    /** Inverse operations, in order. */
    private final List<Operation> inverse = new ArrayList<>();
    /** Inverse operations of the current operation, in order. */
    private final List<Operation> current = new ArrayList<>();
    /** Pointers tested since the last operation that is not a test. */
    private final List<JsonPointer> tested = new ArrayList<>();

    /**
     * Creates an empty recording.
     */
    Recording()
    {
        super();
    }

    /**
     * Copies a value of the tree.
     *
     * @param value The value.
     * @return The copy, immutable.
     */
    JsonValue copy(Node value)
    {
        writer.reset();
        value.write(writer);
        return reader.read(writer.toBytes(), SOURCE);
    }

    /**
     * Records the test of a value before the operation that changes it, unless the pointer is already tested.
     *
     * @param pointer The pointer of the value.
     * @param value The current value, copied.
     */
    void test(JsonPointer pointer, JsonValue value)
    {
        if (!isTested(pointer))
        {
            recorded.add(Operation.of(Operation.Kind.TEST, pointer, null, value));
            tested.add(pointer);
        }
    }

    /**
     * Tells whether a pointer is tested since the last operation that is not a test.
     *
     * @param pointer The pointer.
     * @return {@code true} if a test of the pointer directly precedes.
     */
    private boolean isTested(JsonPointer pointer)
    {
        boolean found = false;
        final int size = tested.size();
        for (int i = 0; !found && i < size; i++)
        {
            found = tested.get(i).equals(pointer);
        }
        return found;
    }

    /**
     * Adds an operation to the inverse of the current operation, after the ones added before.
     *
     * @param operation The inverse operation.
     */
    void undo(Operation operation)
    {
        current.add(operation);
    }

    /**
     * Ends an operation applied: records it and places its inverse before the inverses of the operations before it.
     *
     * @param operation The operation applied.
     */
    void done(Operation operation)
    {
        recorded.add(operation);
        if (operation.getKind() == Operation.Kind.TEST)
        {
            tested.add(operation.getPath());
        }
        else
        {
            tested.clear();
        }
        inverse.addAll(0, current);
        current.clear();
    }

    /**
     * Returns the recorded group.
     *
     * @param label The label of the group applied, {@code null} if none.
     * @return The recorded group.
     */
    OperationGroup getRecorded(String label)
    {
        return new OperationGroup(recorded, label);
    }

    /**
     * Returns the inverse of the group.
     *
     * @param label The label of the group applied, {@code null} if none.
     * @return The inverse group, {@code null} if the group changes nothing (only tests, or moves to their own path).
     */
    OperationGroup getInverse(String label)
    {
        OperationGroup group = null;
        if (!inverse.isEmpty())
        {
            group = new OperationGroup(inverse, label);
        }
        return group;
    }
}
