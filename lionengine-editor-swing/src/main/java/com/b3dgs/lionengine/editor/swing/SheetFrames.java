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
package com.b3dgs.lionengine.editor.swing;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * The groups of a click on a cell of the sheet tab (object-editors.md "The sprite sheet editor", decision 11,
 * ADR-0374): a click appends the cell to the {@code frames} of an animation, a click with the modifier of the system
 * removes its last occurrence, each as one group. When the animation has {@code frameDurations}, which must keep one
 * duration per frame, the same group appends its {@code frameDuration} to them, or removes the duration of the frame
 * removed. Thread: the Swing event thread.
 */
final class SheetFrames
{
    /** The member of the animations of a sheet file. */
    private static final String ANIMATIONS = "animations";
    /** The member of the frames of an animation. */
    private static final String FRAMES = "frames";
    /** The member of the duration of every frame of an animation. */
    private static final String FRAME_DURATION = "frameDuration";
    /** The member of the duration of each frame of an animation. */
    private static final String FRAME_DURATIONS = "frameDurations";
    /** The separator of the tokens of a pointer. */
    private static final String SLASH = "/";

    /**
     * Returns the group appending a cell to the frames of an animation.
     *
     * @param document The document of a sheet file.
     * @param animation The name of the animation.
     * @param cell The index of the cell.
     * @return The group, {@code null} if the document has no such animation.
     */
    static OperationGroup append(EditDocument document, String animation, int cell)
    {
        final JsonObject definition = getAnimation(document, animation);
        OperationGroup group = null;
        if (definition != null)
        {
            final String pointer = getPointer(animation);
            final List<Operation> operations = new ArrayList<>();
            operations.add(Operation.add(pointer + FRAMES + SLASH + JsonPointer.END, cell));
            final JsonValue duration = definition.get(FRAME_DURATION);
            if (definition.has(FRAME_DURATIONS) && duration != null)
            {
                operations.add(Operation.add(pointer + FRAME_DURATIONS + SLASH + JsonPointer.END, duration));
            }
            group = new OperationGroup(operations, "Add frame " + cell + " to " + animation);
        }
        return group;
    }

    /**
     * Returns the group removing the last occurrence of a cell from the frames of an animation.
     *
     * @param document The document of a sheet file.
     * @param animation The name of the animation.
     * @param cell The index of the cell.
     * @return The group, {@code null} if the document has no such animation or the cell is not one of its frames.
     */
    static OperationGroup remove(EditDocument document, String animation, int cell)
    {
        final JsonObject definition = getAnimation(document, animation);
        final int index = definition == null ? -1 : lastIndexOf(definition.get(FRAMES), cell);
        OperationGroup group = null;
        if (index >= 0)
        {
            final String pointer = getPointer(animation);
            final List<Operation> operations = new ArrayList<>();
            operations.add(Operation.remove(pointer + FRAMES + SLASH + index));
            if (index < count(definition.get(FRAME_DURATIONS)))
            {
                operations.add(Operation.remove(pointer + FRAME_DURATIONS + SLASH + index));
            }
            group = new OperationGroup(operations, "Remove frame " + cell + " from " + animation);
        }
        return group;
    }

    /**
     * Returns the pointer of an animation, with a trailing separator.
     *
     * @param animation The name of the animation.
     * @return The pointer, its name escaped.
     */
    private static String getPointer(String animation)
    {
        return SLASH + ANIMATIONS + SLASH + FieldPath.escape(animation) + SLASH;
    }

    /**
     * Returns an animation of a document.
     *
     * @param document The document of a sheet file.
     * @param animation The name of the animation.
     * @return The animation, {@code null} if the document has none of this name.
     */
    private static JsonObject getAnimation(EditDocument document, String animation)
    {
        final JsonValue animations = document.getRoot().get(ANIMATIONS);
        JsonObject found = null;
        if (animations != null && animations.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonValue value = animations.asObject().get(animation);
            if (value != null && value.getKind() == JsonValue.Kind.OBJECT)
            {
                found = value.asObject();
            }
        }
        return found;
    }

    /**
     * Returns the size of an array.
     *
     * @param value The value, {@code null} for none.
     * @return Its size, {@code 0} if it is not an array.
     */
    private static int count(JsonValue value)
    {
        return value != null && value.getKind() == JsonValue.Kind.ARRAY ? value.asArray().size() : 0;
    }

    /**
     * Returns the index of the last occurrence of a cell in frames.
     *
     * @param frames The frames, {@code null} for none.
     * @param cell The cell.
     * @return The index, {@code -1} if the cell is not one of them.
     */
    private static int lastIndexOf(JsonValue frames, int cell)
    {
        int found = -1;
        for (int i = count(frames) - 1; i >= 0 && found < 0; i--)
        {
            final JsonArray array = frames.asArray();
            if (array.get(i).getKind() == JsonValue.Kind.LONG && array.get(i).asLong() == cell)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private SheetFrames()
    {
        throw new UnsupportedOperationException();
    }
}
