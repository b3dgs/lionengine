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
package com.b3dgs.lionengine.editor.inspector;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.JsonValues;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The values of a placed object that a change made differ from those shown, as operations of the level document: each
 * written in the object at its place, or reset when it was removed, by {@link LevelEdits}.
 */
final class ValueChanges
{
    /**
     * Returns a placed object of a level document.
     *
     * @param root The root of the document.
     * @param layer The index of the object layer.
     * @param index The index of the object in its layer.
     * @return The object.
     * @throws IllegalStateException If the level does not have it.
     */
    static LevelObject find(JsonObject root, int layer, int index)
    {
        final List<LevelLayer> layers = new LevelEdits(root).getLevel().layers();
        LevelObject found = null;
        if (layer >= 0 && layer < layers.size() && layers.get(layer) instanceof final ObjectLayer objects)
        {
            found = index >= 0 && index < objects.objects().size() ? objects.objects().get(index) : null;
        }
        if (found == null)
        {
            throw new IllegalStateException("No object " + index + " in the layer " + layer);
        }
        return found;
    }

    /** The values written in the object, by registry id. */
    private final JsonObject written;
    /** The length of the start of the pointers that the {@code values} of the object do not have. */
    private final int start;
    /** The changes, in the order of the members. */
    private final List<Change> changes = new ArrayList<>();

    /**
     * Creates the changes of an object, none yet.
     *
     * @param written The values written in the object, by registry id.
     * @param kind The registry id of the kind of the object, which its {@code values} do not name; {@code null} for an
     *            object file, whose values are by trait.
     */
    ValueChanges(JsonObject written, String kind)
    {
        super();

        this.written = written;
        start = kind == null ? 0 : JsonPointer.parse("").child(kind).getText().length();
    }

    /**
     * Compares the values shown with the values changed.
     *
     * @param before The values shown, by registry id.
     * @param after The values changed.
     * @return These changes.
     */
    ValueChanges compare(JsonObject before, JsonObject after)
    {
        compare(JsonPointer.parse(""), before, after);
        return this;
    }

    /**
     * Returns the operations of the changes on the level.
     *
     * @param root The root of the level document.
     * @param layer The index of the object layer.
     * @param index The index of the object in its layer.
     * @return The operations, each after those before it; empty if nothing changed.
     */
    List<Operation> toOperations(JsonObject root, int layer, int index)
    {
        final List<Operation> operations = new ArrayList<>();
        JsonObject level = root;
        for (final Change change : changes)
        {
            final OperationGroup single = change.create(new LevelEdits(level), layer, index);
            operations.addAll(single.getOperations());
            if (changes.size() > 1)
            {
                level = ScratchDocument.apply(level, single);
            }
        }
        return operations;
    }

    /**
     * Finds the values that differ in an object.
     *
     * @param path The pointer of the object in the values.
     * @param before The object shown.
     * @param after The object changed.
     */
    private void compare(JsonPointer path, JsonObject before, JsonObject after)
    {
        for (int i = 0; i < before.size(); i++)
        {
            final JsonPointer member = path.child(before.getKey(i));
            if (!after.has(before.getKey(i)) && isWritten(member))
            {
                changes.add(new Change(member.getText().substring(start), null));
            }
        }
        for (int i = 0; i < after.size(); i++)
        {
            final JsonPointer member = path.child(after.getKey(i));
            final JsonValue old = before.get(after.getKey(i));
            final JsonValue value = after.getValue(i);
            if (isObject(old) && isObject(value))
            {
                compare(member, old.asObject(), value.asObject());
            }
            else if (old == null || !JsonValues.same(old, value))
            {
                changes.add(new Change(member.getText().substring(start), value));
            }
        }
    }

    /**
     * Tells whether a value is an object.
     *
     * @param value The value, {@code null} if none.
     * @return {@code true} for an object.
     */
    private static boolean isObject(JsonValue value)
    {
        return value != null && value.getKind() == JsonValue.Kind.OBJECT;
    }

    /**
     * Tells whether a value is written in the object.
     *
     * @param path The pointer of the value in the values, a member of objects.
     * @return {@code true} if it is.
     */
    private boolean isWritten(JsonPointer path)
    {
        return path.find(written) != null;
    }

    /**
     * A value to write in the object.
     *
     * @param path The pointer of the value in the {@code values} of the object.
     * @param value The value, {@code null} to reset it.
     */
    private record Change(String path, JsonValue value)
    {
        /**
         * Creates the group of the change.
         *
         * @param edits The groups of the level at its current state.
         * @param layer The index of the object layer.
         * @param index The index of the object.
         * @return The group.
         */
        OperationGroup create(LevelEdits edits, int layer, int index)
        {
            return value == null ? edits.resetValue(layer, index, path) : edits.setValue(layer, index, path, value);
        }
    }
}
