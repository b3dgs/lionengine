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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileBlock;

/**
 * The blocks of a blocks file: a list of named blocks over one tileset, the palette of the blocks of a level designer
 * (REQ-MAP-025, owner decision 2 A, ADR-0434, ADR-0462).
 *
 * <p>
 * The names of the blocks are unique; the blocks keep the order they were added in, the order of the file
 * ({@link TileBlocksLoader}, {@link TileBlocksWriter}). Not thread-safe; an editor object.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileBlocks
{
    /** The key of the tileset file. */
    private final ResourceKey tileset;
    /** The blocks, in the order they were added. */
    private final List<TileBlock> blocks = new ArrayList<>();

    /**
     * Creates blocks without block.
     *
     * @param tileset The key of the tileset file of the blocks (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}.
     * @since 11.0.0
     */
    public TileBlocks(ResourceKey tileset)
    {
        super();

        if (tileset == null)
        {
            throw new IllegalArgumentException("Tileset is null");
        }
        this.tileset = tileset;
    }

    /**
     * Returns the key of the tileset file of the blocks.
     *
     * @return The key.
     * @since 11.0.0
     */
    public ResourceKey getTileset()
    {
        return tileset;
    }

    /**
     * Adds a block after the others.
     *
     * @param block The block, of a name no other block has (never {@code null}).
     * @throws IllegalArgumentException If the block is {@code null} or its name is taken; nothing is added.
     * @since 11.0.0
     */
    public void add(TileBlock block)
    {
        if (block == null)
        {
            throw new IllegalArgumentException("Block is null");
        }
        if (find(block.getName()) != null)
        {
            throw new IllegalArgumentException("Block name given twice: " + block.getName());
        }
        blocks.add(block);
    }

    /**
     * Returns the number of blocks.
     *
     * @return The number of blocks.
     * @since 11.0.0
     */
    public int size()
    {
        return blocks.size();
    }

    /**
     * Returns a block by its index.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The block.
     * @throws IndexOutOfBoundsException If the index is outside the blocks.
     * @since 11.0.0
     */
    public TileBlock get(int index)
    {
        return blocks.get(index);
    }

    /**
     * Finds a block by its name.
     *
     * @param name The name.
     * @return The block, {@code null} if no block has the name.
     * @since 11.0.0
     */
    public TileBlock find(String name)
    {
        TileBlock found = null;
        for (int i = 0; i < blocks.size() && found == null; i++)
        {
            if (blocks.get(i).getName().equals(name))
            {
                found = blocks.get(i);
            }
        }
        return found;
    }
}
