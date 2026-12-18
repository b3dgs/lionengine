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

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The groups of the entries, the checkpoints and the exits of an object layer (REQ-EDIT-015, ADR-0436): an element
 * added at the end of its list, the list added with its first element; an element replaced; an element removed, the
 * list removed with its last element, as the writer of {@code level} leaves out an empty list. Each group carries the
 * {@code test} of the old value it replaces or removes, or of the name of the layer it adds to.
 */
final class PlaceEdits
{
    /** Member of the entries of an object layer. */
    static final String ENTRIES = "entries";
    /** Member of the checkpoints of an object layer. */
    static final String CHECKPOINTS = "checkpoints";
    /** Member of the exits of an object layer. */
    static final String EXITS = "exits";
    /** Error of an entry name another entry has. */
    static final String ERROR_ENTRY = "Entry name given twice: ";
    /** Error of a checkpoint order another checkpoint has. */
    static final String ERROR_ORDER = "Checkpoint order given twice: ";

    /** Member of the name of a layer. */
    private static final String NAME = "name";

    /**
     * Returns the pointer of a layer.
     *
     * @param layer The index of the layer.
     * @return The pointer.
     */
    private static String layerPointer(int layer)
    {
        return GroupBuilder.below(GroupBuilder.below("", LevelJson.LAYERS), Integer.toString(layer));
    }

    /**
     * Returns the group adding an element at the end of a list of a layer.
     *
     * @param root The root of the document.
     * @param layer The index of the object layer.
     * @param member The member of the list.
     * @param written The list holding the one element, as written.
     * @param label The label of the group.
     * @return The group: the test of the name of the layer then the {@code add} of the element; for a layer without
     *         the list, the test of the layer then the {@code add} of the list holding the element.
     */
    static OperationGroup add(JsonObject root, int layer, String member, JsonArray written, String label)
    {
        final GroupBuilder builder = new GroupBuilder(root);
        final String pointer = layerPointer(layer);
        final String list = GroupBuilder.below(pointer, member);
        if (builder.find(list) == null)
        {
            builder.test(pointer);
            builder.add(list, written);
        }
        else
        {
            builder.test(GroupBuilder.below(pointer, NAME));
            builder.add(GroupBuilder.below(list, JsonPointer.END), written.get(0));
        }
        return builder.build(label);
    }

    /**
     * Returns the group replacing an element of a list of a layer.
     *
     * @param root The root of the document.
     * @param layer The index of the object layer.
     * @param member The member of the list.
     * @param index The index of the element, checked.
     * @param element The new element, as written; {@code null} when it is the old one.
     * @param label The label of the group.
     * @return The group: the test then the {@code replace} of the element, or its test alone when it is the same.
     */
    static OperationGroup set(JsonObject root, int layer, String member, int index, JsonValue element, String label)
    {
        final GroupBuilder builder = new GroupBuilder(root);
        final String pointer = GroupBuilder.below(GroupBuilder.below(layerPointer(layer), member),
                                                  Integer.toString(index));
        if (element == null)
        {
            builder.test(pointer);
        }
        else
        {
            builder.replace(pointer, element);
        }
        return builder.build(label);
    }

    /**
     * Returns the group removing an element of a list of a layer.
     *
     * @param root The root of the document.
     * @param layer The index of the object layer.
     * @param member The member of the list.
     * @param index The index of the element, checked.
     * @param count The number of elements of the list.
     * @param label The label of the group.
     * @return The group: the test then the {@code remove} of the element, or of the list for its last element.
     */
    static OperationGroup remove(JsonObject root, int layer, String member, int index, int count, String label)
    {
        final GroupBuilder builder = new GroupBuilder(root);
        final String list = GroupBuilder.below(layerPointer(layer), member);
        if (count == 1)
        {
            builder.remove(list);
        }
        else
        {
            builder.remove(GroupBuilder.below(list, Integer.toString(index)));
        }
        return builder.build(label);
    }

    /**
     * Checks that no other entry of a level has a name.
     *
     * @param level The level.
     * @param name The name.
     * @param layer The index of the layer of the entry replaced, {@code -1} for none.
     * @param index The index of the entry replaced in its layer, {@code -1} for none.
     * @throws IllegalArgumentException If another entry has the name.
     */
    static void checkEntry(Level level, String name, int layer, int index)
    {
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                checkEntry(objects.entries(), name, i == layer ? index : -1);
            }
        }
    }

    /**
     * Checks that no other entry of an object layer has a name.
     *
     * @param entries The entries of the layer.
     * @param name The name.
     * @param skipped The index of the entry replaced, {@code -1} for none.
     * @throws IllegalArgumentException If another entry has the name.
     */
    private static void checkEntry(List<LevelEntry> entries, String name, int skipped)
    {
        for (int j = 0; j < entries.size(); j++)
        {
            if (j != skipped && entries.get(j).name().equals(name))
            {
                throw new IllegalArgumentException(ERROR_ENTRY + name);
            }
        }
    }

    /**
     * Checks that no other checkpoint of a level has an order.
     *
     * @param level The level.
     * @param order The order.
     * @param layer The index of the layer of the checkpoint replaced, {@code -1} for none.
     * @param index The index of the checkpoint replaced in its layer, {@code -1} for none.
     * @throws IllegalArgumentException If another checkpoint has the order.
     */
    static void checkOrder(Level level, int order, int layer, int index)
    {
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                checkOrder(objects.checkpoints(), order, i == layer ? index : -1);
            }
        }
    }

    /**
     * Checks that no other checkpoint of an object layer has an order.
     *
     * @param checkpoints The checkpoints of the layer.
     * @param order The order.
     * @param skipped The index of the checkpoint replaced, {@code -1} for none.
     * @throws IllegalArgumentException If another checkpoint has the order.
     */
    private static void checkOrder(List<LevelCheckpoint> checkpoints, int order, int skipped)
    {
        for (int j = 0; j < checkpoints.size(); j++)
        {
            if (j != skipped && checkpoints.get(j).order() == order)
            {
                throw new IllegalArgumentException(ERROR_ORDER + order);
            }
        }
    }

    /**
     * Private constructor.
     */
    private PlaceEdits()
    {
        throw new UnsupportedOperationException();
    }
}
