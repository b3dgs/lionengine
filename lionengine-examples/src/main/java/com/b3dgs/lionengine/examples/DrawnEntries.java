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
package com.b3dgs.lionengine.examples;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Entries of a frame read by the examples that show what they have drawn (ADR-0485): a game never reads its command
 * buffer, and a backend keeps one {@link RenderCommand} instead of making one per read (see
 * {@code examples.render.RenderCommandExample}).
 *
 * @since 11.0.0
 */
public final class DrawnEntries
{
    /**
     * Reads an entry by its index in the order it was added.
     *
     * @param commands The frame (never {@code null}).
     * @param entry The entry, in {@code [0, commands.size())}.
     * @return The values of the entry, in a new holder.
     * @throws IndexOutOfBoundsException If there is no such entry.
     */
    public static RenderCommand added(CommandBuffer commands, int entry)
    {
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        return command;
    }

    /**
     * Reads the entry drawn at a rank: by ascending layer, then in the order added.
     *
     * @param commands The frame (never {@code null}).
     * @param rank The rank, in {@code [0, commands.size())}.
     * @return The values of the entry, in a new holder.
     * @throws IndexOutOfBoundsException If there is no such rank.
     */
    public static RenderCommand drawn(CommandBuffer commands, int rank)
    {
        final RenderCommand command = new RenderCommand();
        commands.read(rank, command);
        return command;
    }

    /**
     * Private constructor.
     */
    private DrawnEntries()
    {
        throw new UnsupportedOperationException();
    }
}
