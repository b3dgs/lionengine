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
package com.b3dgs.lionengine.examples.multiplayer;

import java.util.Arrays;

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The minimap of {@link RelevanceExample}: the number of balls in each cell of the field, sent by the server to every
 * player once per second as a game message of {@link Delivery#UNRELIABLE_FRAGMENTED} (REQ-NET-011, ADR-0115).
 *
 * <p>
 * Its {@value #CELLS} bytes exceed one datagram, so that the message is cut into fragments; a lost fragment loses that
 * minimap only, the next one replacing it, as the newest wins. The codec reads into one reused instance.
 * </p>
 */
final class Minimap
{
    /** Columns of the minimap. */
    static final int COLUMNS = 64;
    /** Rows of the minimap. */
    static final int ROWS = 32;
    /** Cells of the minimap, one byte each. */
    static final int CELLS = COLUMNS * ROWS;
    /** The message type, the same on both sides. */
    static final MessageType<Minimap> TYPE = new MessageType<>("demo:minimap",
                                                               Delivery.UNRELIABLE_FRAGMENTED,
                                                               new MinimapCodec());

    /** Mask of the unsigned value of a byte. */
    private static final int BYTE_MASK = 0xFF;

    /** The count of balls of each cell, at most 255. */
    private final byte[] counts = new byte[CELLS];

    /**
     * Creates an empty minimap.
     */
    Minimap()
    {
        super();
    }

    /**
     * Empties every cell.
     */
    void clear()
    {
        Arrays.fill(counts, (byte) 0);
    }

    /**
     * Counts a ball in its cell.
     *
     * @param column The column, in {@code [0, COLUMNS)}.
     * @param row The row, in {@code [0, ROWS)}.
     */
    void add(int column, int row)
    {
        final int cell = row * COLUMNS + column;
        counts[cell] = (byte) Math.min((counts[cell] & BYTE_MASK) + 1, BYTE_MASK);
    }

    /**
     * Returns the balls counted in every cell.
     *
     * @return The total.
     */
    int total()
    {
        int total = 0;
        for (final byte count : counts)
        {
            total += count & BYTE_MASK;
        }
        return total;
    }

    /**
     * Codec of the minimap: its {@value Minimap#CELLS} bytes, read into one reused instance.
     */
    private static final class MinimapCodec implements MessageCodec<Minimap>
    {
        /** The minimap read last. */
        private final Minimap received = new Minimap();

        /**
         * Creates the codec.
         */
        MinimapCodec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Minimap message)
        {
            for (final byte count : message.counts)
            {
                writer.writeByte(count);
            }
        }

        @Override
        public Minimap read(NetReader reader)
        {
            if (reader.getRemaining() == CELLS)
            {
                for (int i = 0; i < CELLS; i++)
                {
                    received.counts[i] = reader.readByte();
                }
            }
            else
            {
                reader.fail();
            }
            return received;
        }
    }
}
