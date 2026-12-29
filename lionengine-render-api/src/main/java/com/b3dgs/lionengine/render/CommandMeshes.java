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
 * Meshes of the entries of a {@link CommandBuffer}, held by slot as the line tables of {@link CommandLines}: an entry
 * without mesh costs one {@code int} (ADR-0582, REQ-SPRITE-021).
 */
final class CommandMeshes
{
    /** Initial number of meshes held. */
    private static final int INITIAL = 4;

    /** Slot of each entry plus one, {@code 0} for an entry without mesh. */
    private int[] slots = new int[0];
    /** Meshes by slot. */
    private Mesh[] meshes = new Mesh[INITIAL];
    /** Wrap modes by slot. */
    private WrapMode[] wraps = new WrapMode[INITIAL];
    /** Number of slots taken since the last clear. */
    private int count;

    /**
     * Creates the storage.
     */
    CommandMeshes()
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
     * Lets go of every mesh.
     */
    void clear()
    {
        Arrays.fill(meshes, 0, count, null);
        count = 0;
    }

    /**
     * Makes a new entry one without mesh.
     *
     * @param entry The entry.
     */
    void reset(int entry)
    {
        slots[entry] = 0;
    }

    /**
     * Gives a mesh to an entry.
     *
     * @param entry The entry.
     * @param mesh The mesh, checked by the buffer.
     * @param wrap The wrap mode, checked by the buffer.
     */
    void set(int entry, Mesh mesh, WrapMode wrap)
    {
        if (slots[entry] == 0)
        {
            if (count == meshes.length)
            {
                meshes = Arrays.copyOf(meshes, count * 2);
                wraps = Arrays.copyOf(wraps, count * 2);
            }
            count++;
            slots[entry] = count;
        }
        final int slot = slots[entry] - 1;
        meshes[slot] = mesh;
        wraps[slot] = wrap;
    }

    /**
     * Reads the mesh of an entry into a holder.
     *
     * @param entry The entry.
     * @param target The holder.
     */
    void read(int entry, RenderCommand target)
    {
        final int slot = slots[entry] - 1;
        if (slot < 0)
        {
            target.shape.mesh = null;
        }
        else
        {
            target.shape.mesh = meshes[slot];
            target.shape.wrap = wraps[slot];
        }
    }
}
