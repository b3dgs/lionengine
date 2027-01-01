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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The undo and redo stacks of a document (ADR-0332 decision 4, ADR-0344).
 *
 * <p>
 * A step is a recorded group with its inverse. A group applied that changes something pushes its step on the undo
 * stack and empties the redo stack; a group that changes nothing (only tests) leaves both stacks unchanged. Undo moves
 * the last step to the redo stack, redo moves it back with the inverse computed again. Merging: a group applied as the
 * continuation of the last step, right after it (no undo or redo in between), joins it when both replace exactly the
 * same pointers and do nothing else than replace and test; the step then holds the tests of the first group with the
 * values of the last (ADR-0468), so that a slider dragged through many values stays one small group to redo, and the
 * inverse of the first. The undo stack holds at most the limit; the oldest step is dropped.
 * </p>
 */
final class History
{
    /** Undo stack, the last step at the end. */
    private final List<Step> undo = new ArrayList<>();
    /** Redo stack, the next step at the end. */
    private final List<Step> redo = new ArrayList<>();
    /** Largest number of steps of the undo stack. */
    private int limit;
    /** {@code true} when the last step was pushed by a group applied, with no undo or redo since. */
    private boolean mergeable;

    /**
     * Creates empty stacks.
     *
     * @param limit The largest number of steps of the undo stack, at least {@code 1}.
     */
    History(int limit)
    {
        this.limit = limit;
    }

    /**
     * Tells whether two recorded groups replace exactly the same pointers, and do nothing else than replace and test.
     *
     * @param first The first group.
     * @param second The second group.
     * @return {@code true} if the groups can be one step.
     */
    private static boolean replaceSame(OperationGroup first, OperationGroup second)
    {
        return onlyReplaceAndTest(first) && onlyReplaceAndTest(second) && replaced(first).equals(replaced(second));
    }

    /**
     * Tells whether a group holds only replace and test operations.
     *
     * @param group The group.
     * @return {@code true} if every operation is a {@code replace} or a {@code test}.
     */
    private static boolean onlyReplaceAndTest(OperationGroup group)
    {
        boolean only = true;
        final int size = group.size();
        for (int i = 0; only && i < size; i++)
        {
            final Operation.Kind kind = group.get(i).getKind();
            only = kind == Operation.Kind.REPLACE || kind == Operation.Kind.TEST;
        }
        return only;
    }

    /**
     * Returns the pointers a group replaces.
     *
     * @param group The group.
     * @return The pointers of its {@code replace} operations.
     */
    private static Set<JsonPointer> replaced(OperationGroup group)
    {
        final Set<JsonPointer> replaced = new HashSet<>();
        final int size = group.size();
        for (int i = 0; i < size; i++)
        {
            final Operation operation = group.get(i);
            if (operation.getKind() == Operation.Kind.REPLACE)
            {
                replaced.add(operation.getPath());
            }
        }
        return replaced;
    }

    /**
     * Joins two recorded groups that replace the same pointers into the one that has the effect of both: the first one
     * with the values of the second. A group that replaces a value inside another one it replaces, or tests a value it
     * replaced, has no such short form: the operations of both are kept, one after the other.
     *
     * @param first The first group.
     * @param second The second group, applied right after it.
     * @return The group, with the label of the first.
     */
    private static OperationGroup join(OperationGroup first, OperationGroup second)
    {
        final List<Operation> joined = new ArrayList<>();
        if (isIndependent(first) && isIndependent(second))
        {
            for (int i = 0; i < first.size(); i++)
            {
                final Operation operation = first.get(i);
                joined.add(operation.getKind() == Operation.Kind.REPLACE ? findReplace(second, operation.getPath())
                                                                         : operation);
            }
        }
        else
        {
            joined.addAll(first.getOperations());
            joined.addAll(second.getOperations());
        }
        return new OperationGroup(joined, first.getLabel());
    }

    /**
     * Tells whether no operation of a group reads or replaces what an earlier one replaced.
     *
     * @param group The group, of {@code replace} and {@code test} operations.
     * @return {@code true} if each operation acts on the values the document had before the group.
     */
    private static boolean isIndependent(OperationGroup group)
    {
        final Set<JsonPointer> replaced = new HashSet<>();
        boolean independent = true;
        for (int i = 0; independent && i < group.size(); i++)
        {
            final JsonPointer path = group.get(i).getPath();
            for (final JsonPointer other : replaced)
            {
                independent &= !path.equals(other) && !path.isProperPrefixOf(other) && !other.isProperPrefixOf(path);
            }
            if (group.get(i).getKind() == Operation.Kind.REPLACE)
            {
                replaced.add(path);
            }
        }
        return independent;
    }

    /**
     * Finds the replacement of a pointer.
     *
     * @param group The group, which replaces the pointer.
     * @param path The pointer.
     * @return The {@code replace} operation of the pointer.
     */
    private static Operation findReplace(OperationGroup group, JsonPointer path)
    {
        Operation found = null;
        for (int i = 0; found == null && i < group.size(); i++)
        {
            final Operation operation = group.get(i);
            if (operation.getKind() == Operation.Kind.REPLACE && operation.getPath().equals(path))
            {
                found = operation;
            }
        }
        return found;
    }

    /**
     * Records a group applied.
     *
     * @param recorded The recorded group.
     * @param inverse The inverse of the group, {@code null} if it changed nothing.
     * @param merge {@code true} to join the last step when the group continues it.
     */
    void applied(OperationGroup recorded, OperationGroup inverse, boolean merge)
    {
        if (inverse != null)
        {
            redo.clear();
            final int last = undo.size() - 1;
            if (merge && mergeable && last >= 0 && replaceSame(undo.get(last).recorded(), recorded))
            {
                final Step step = undo.get(last);
                undo.set(last, new Step(join(step.recorded(), recorded), step.inverse()));
            }
            else
            {
                push(new Step(recorded, inverse));
            }
            mergeable = true;
        }
    }

    /**
     * Returns the number of groups to undo.
     *
     * @return The size of the undo stack.
     */
    int getUndoCount()
    {
        return undo.size();
    }

    /**
     * Tells whether a step can be undone.
     *
     * @return {@code true} if the undo stack is not empty.
     */
    boolean canUndo()
    {
        return !undo.isEmpty();
    }

    /**
     * Returns the group that undoes the last step.
     *
     * @return The inverse of the last step; the undo stack must not be empty.
     */
    OperationGroup getUndo()
    {
        return undo.get(undo.size() - 1).inverse();
    }

    /**
     * Moves the last step to the redo stack, once its inverse applied.
     */
    void undone()
    {
        redo.add(undo.remove(undo.size() - 1));
        mergeable = false;
    }

    /**
     * Tells whether a step can be redone.
     *
     * @return {@code true} if the redo stack is not empty.
     */
    boolean canRedo()
    {
        return !redo.isEmpty();
    }

    /**
     * Returns the group that redoes the next step.
     *
     * @return The recorded group of the next step; the redo stack must not be empty.
     */
    OperationGroup getRedo()
    {
        return redo.get(redo.size() - 1).recorded();
    }

    /**
     * Moves the next step back to the undo stack, once its recorded group applied again.
     *
     * @param inverse The inverse computed again (never {@code null}: a step changes something).
     */
    void redone(OperationGroup inverse)
    {
        final Step step = redo.remove(redo.size() - 1);
        push(new Step(step.recorded(), inverse));
        mergeable = false;
    }

    /**
     * Sets the limit of the undo stack, dropping its oldest steps beyond it.
     *
     * @param limit The largest number of steps of the undo stack, at least {@code 1}.
     */
    void setLimit(int limit)
    {
        this.limit = limit;
        trim();
    }

    /**
     * Pushes a step on the undo stack, dropping its oldest step beyond the limit.
     *
     * @param step The step.
     */
    private void push(Step step)
    {
        undo.add(step);
        trim();
    }

    /**
     * Drops the oldest steps of the undo stack beyond the limit.
     */
    private void trim()
    {
        while (undo.size() > limit)
        {
            undo.remove(0);
        }
    }

    /**
     * A recorded group with its inverse.
     *
     * @param recorded The recorded group, which redo applies again.
     * @param inverse The inverse, which undo applies.
     */
    private record Step(OperationGroup recorded, OperationGroup inverse)
    {
        // Values only.
    }
}
