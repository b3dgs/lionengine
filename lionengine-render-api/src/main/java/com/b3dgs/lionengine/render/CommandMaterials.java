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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

/**
 * Materials of the entries of a {@link CommandBuffer}, copied by slot when they are given: the shader, the second
 * texture and the values. An entry given what the previous one was given shares its slot, so that a backend draws both
 * together; an entry without material costs one {@code int} (ADR-0581, REQ-SPRITE-020).
 */
final class CommandMaterials
{
    /** Initial number of materials held. */
    private static final int INITIAL = 4;
    /** Initial number of values held. */
    private static final int INITIAL_VALUES = 16;

    /** Slot of each entry plus one, {@code 0} for an entry without material. */
    private int[] slots = new int[0];
    /** Shaders by slot. */
    private CustomShader[] shaders = new CustomShader[INITIAL];
    /** Second textures by slot. */
    private int[] details = new int[INITIAL];
    /** Index of the first value by slot. */
    private int[] firsts = new int[INITIAL];
    /** Number of values by slot. */
    private int[] counts = new int[INITIAL];
    /** Number of slots taken since the last clear. */
    private int count;
    /** Values of the slots, one after the other. */
    private float[] values = new float[INITIAL_VALUES];
    /** Number of values taken since the last clear. */
    private int valueCount;

    /**
     * Creates the storage.
     */
    CommandMaterials()
    {
        super();
    }

    /**
     * Allocates the slots of the entries for a capacity, keeping the entries.
     *
     * @param capacity The new capacity.
     */
    void allocate(int capacity)
    {
        slots = Arrays.copyOf(slots, capacity);
    }

    /**
     * Lets go of every material.
     */
    void clear()
    {
        Arrays.fill(shaders, 0, count, null);
        count = 0;
        valueCount = 0;
    }

    /**
     * Makes a new entry one without material.
     *
     * @param entry The entry.
     */
    void reset(int entry)
    {
        slots[entry] = 0;
    }

    /**
     * Gives a material to an entry.
     *
     * @param entry The entry.
     * @param material The material, checked by the buffer.
     */
    void set(int entry, Material material)
    {
        if (count == 0 || !isLast(material))
        {
            add(material);
        }
        slots[entry] = count;
    }

    /**
     * Tells whether a material is what the last slot holds.
     *
     * @param material The material.
     * @return {@code true} if the shader, the second texture and the values are the same.
     */
    private boolean isLast(Material material)
    {
        final int slot = count - 1;
        boolean same = shaders[slot] == material.getShader() && details[slot] == material.getDetail();
        for (int i = 0; same && i < counts[slot]; i++)
        {
            same = Float.compare(values[firsts[slot] + i], material.getValues().getValue(i)) == 0;
        }
        return same;
    }

    /**
     * Copies a material in a new slot.
     *
     * @param material The material.
     */
    private void add(Material material)
    {
        if (count == shaders.length)
        {
            // Arrays.copyOf fails in WebAssembly for an array of an interface the game implements nowhere.
            final CustomShader[] grown = new CustomShader[count * 2];
            System.arraycopy(shaders, 0, grown, 0, count);
            shaders = grown;
            details = Arrays.copyOf(details, count * 2);
            firsts = Arrays.copyOf(firsts, count * 2);
            counts = Arrays.copyOf(counts, count * 2);
        }
        final FilterValues given = material.getValues();
        final int added = given.getParameters().size();
        if (valueCount + added > values.length)
        {
            values = Arrays.copyOf(values, Math.max(values.length * 2, valueCount + added));
        }
        shaders[count] = material.getShader();
        details[count] = material.getDetail();
        firsts[count] = valueCount;
        counts[count] = added;
        for (int i = 0; i < added; i++)
        {
            values[valueCount + i] = given.getValue(i);
        }
        valueCount += added;
        count++;
    }

    /**
     * Reads the material of an entry into a holder.
     *
     * @param entry The entry.
     * @param target The holder.
     */
    void read(int entry, RenderCommand target)
    {
        final int slot = slots[entry] - 1;
        target.shape.material = slot + 1;
        if (slot < 0)
        {
            target.shape.shader = null;
        }
        else
        {
            target.shape.shader = shaders[slot];
            target.shape.detail = details[slot];
            target.shape.values = values;
            target.shape.firstValue = firsts[slot];
            target.shape.valueCount = counts[slot];
        }
    }
}
