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
package com.b3dgs.lionengine.examples.network;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Runs {@link MoveOrderExample} (REQ-DOC-001, REQ-NET-015, REQ-NET-003).
 */
final class MoveOrderExampleTest
{
    /**
     * Returns the order read from what a writer holds.
     *
     * @param writer The writer.
     * @param reader The reader to load.
     * @return The order read.
     */
    private static MoveOrder readBack(NetWriter writer, NetReader reader)
    {
        reader.load(writer);
        return MoveOrderExample.read(reader);
    }

    /**
     * An order reads back unchanged, with its byte count: three small ids on one byte each.
     */
    @Test
    void testRoundTrip()
    {
        final NetWriter writer = new NetWriter(MoveOrderExample.DATAGRAM_BYTES);
        final NetReader reader = new NetReader(MoveOrderExample.DATAGRAM_BYTES);
        final MoveOrder order = new MoveOrder(List.of(Integer.valueOf(3), Integer.valueOf(5), Integer.valueOf(300)),
                                              12.5,
                                              -4.25,
                                              "wedge",
                                              true);

        MoveOrderExample.write(writer, order);

        assertEquals(1 + 1 + 1 + 2 + 8 + 8 + 1 + 5 + 1, writer.getSize());
        assertEquals(order, readBack(writer, reader));
        assertFalse(reader.hasFailed());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * The largest order fits in a datagram and reads back.
     */
    @Test
    void testLargest()
    {
        final List<Integer> units = new ArrayList<>();
        for (int i = 0; i < MoveOrderExample.MAX_UNITS; i++)
        {
            units.add(Integer.valueOf(Integer.MAX_VALUE - i));
        }
        final MoveOrder order = new MoveOrder(units, Double.MAX_VALUE, -Double.MIN_VALUE, "x".repeat(16), false);
        final NetWriter writer = new NetWriter(MoveOrderExample.DATAGRAM_BYTES);
        final NetReader reader = new NetReader(MoveOrderExample.DATAGRAM_BYTES);

        MoveOrderExample.write(writer, order);

        assertEquals(order, readBack(writer, reader));
        assertFalse(reader.hasFailed());
    }

    /**
     * Too many units, an id out of range, a target that is not finite, a formation too long or a message cut short is
     * dropped: the reader has failed, nothing is thrown.
     */
    @Test
    void testRefused()
    {
        final NetWriter writer = new NetWriter(MoveOrderExample.DATAGRAM_BYTES);
        final NetReader reader = new NetReader(MoveOrderExample.DATAGRAM_BYTES);

        writer.writeVarInt(MoveOrderExample.MAX_UNITS + 1);
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        writer.writeVarInt(-1);
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        MoveOrderExample.write(writer, new MoveOrder(List.of(Integer.valueOf(0)), 0.0, 0.0, "line", false));
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        MoveOrderExample.write(writer, new MoveOrder(List.of(), Double.NaN, 0.0, "line", false));
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        MoveOrderExample.write(writer, new MoveOrder(List.of(), 0.0, Double.POSITIVE_INFINITY, "line", false));
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        writer.writeVarInt(0);
        writer.writeDouble(0.0);
        writer.writeDouble(0.0);
        writer.writeString("x".repeat(17), 17);
        writer.writeBoolean(false);
        readBack(writer, reader);
        assertTrue(reader.hasFailed());

        writer.clear();
        writer.writeVarInt(2);
        writer.writeVarInt(5);
        readBack(writer, reader);
        assertTrue(reader.hasFailed());
    }

    /**
     * A formation over its maximum is refused when written, and an order needs its units and formation.
     */
    @Test
    void testWriteRefused()
    {
        final NetWriter writer = new NetWriter(MoveOrderExample.DATAGRAM_BYTES);
        final MoveOrder order = new MoveOrder(List.of(), 0.0, 0.0, "x".repeat(17), false);
        final List<Integer> none = List.of();

        assertThrows(IllegalArgumentException.class, () -> MoveOrderExample.write(writer, order));
        assertThrows(IllegalArgumentException.class, () -> new MoveOrder(null, 0.0, 0.0, "line", false));
        assertThrows(IllegalArgumentException.class, () -> new MoveOrder(none, 0.0, 0.0, null, false));
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> MoveOrderExample.main(new String[0]));
    }
}
