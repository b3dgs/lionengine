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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Writes and reads a game message with the wire encoding: the codec of a {@link MoveOrder} (REQ-NET-015, REQ-NET-003,
 * ADR-0100).
 *
 * <p>
 * {@link #write(NetWriter, MoveOrder)} puts the unit count and ids as varints (one byte each up to {@code 127}), the
 * target as exact {@code double} bits, the formation as a string with its maximum and the queued flag as a boolean.
 * {@link #read(NetReader)} reads them back in the same order and checks what the network could send wrong: a count or
 * an id out of range, a target that is not finite. It never throws for that: it calls {@link NetReader#fail()}, and
 * the caller drops the message when {@link NetReader#hasFailed()} is {@code true}, as the session will do for a packet.
 * A count is checked before the ids are read, so a hostile count never makes the reader allocate. Headless;
 * {@link #main()} logs an order sent and read back, then a refused one.
 * </p>
 *
 * @since 11.0.0
 */
public final class MoveOrderExample
{
    /** Largest number of units in an order. */
    public static final int MAX_UNITS = 64;
    /** Largest length of a formation name, in UTF-16 code units. */
    public static final int MAX_FORMATION = 16;
    /** Bytes of a datagram, the default of ADR-0039. */
    public static final int DATAGRAM_BYTES = 1200;

    /**
     * Private constructor.
     */
    private MoveOrderExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes an order.
     *
     * @param writer The writer (never {@code null}).
     * @param order The order (never {@code null}), at most {@value #MAX_UNITS} units and a formation of at most
     *            {@value #MAX_FORMATION} code units.
     * @throws IllegalArgumentException If the order does not fit in the writer or its formation is too long.
     */
    public static void write(NetWriter writer, MoveOrder order)
    {
        final List<Integer> units = order.units();
        writer.writeVarInt(units.size());
        for (int i = 0; i < units.size(); i++)
        {
            writer.writeVarInt(units.get(i).intValue());
        }
        writer.writeDouble(order.targetX());
        writer.writeDouble(order.targetY());
        writer.writeString(order.formation(), MAX_FORMATION);
        writer.writeBoolean(order.queued());
    }

    /**
     * Reads an order; the caller drops it when the reader has failed.
     *
     * @param reader The reader (never {@code null}).
     * @return The order, meaningless if {@code reader.hasFailed()} is {@code true}.
     */
    public static MoveOrder read(NetReader reader)
    {
        final int count = reader.readVarInt();
        if (count < 0 || count > MAX_UNITS)
        {
            reader.fail();
        }
        final List<Integer> units = new ArrayList<>();
        for (int i = 0; i < count && !reader.hasFailed(); i++)
        {
            final int unit = reader.readVarInt();
            if (unit < 1)
            {
                reader.fail();
            }
            units.add(Integer.valueOf(unit));
        }
        final double targetX = reader.readDouble();
        final double targetY = reader.readDouble();
        if (!Double.isFinite(targetX) || !Double.isFinite(targetY))
        {
            reader.fail();
        }
        final String formation = reader.readString(MAX_FORMATION);
        return new MoveOrder(units, targetX, targetY, formation, reader.readBoolean());
    }

    /**
     * Runs the example: sends an order through the encoding, then a message with too many units. A Java 25 launch
     * entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final NetWriter writer = new NetWriter(DATAGRAM_BYTES);
        final NetReader reader = new NetReader(DATAGRAM_BYTES);
        final MoveOrder order = new MoveOrder(List.of(Integer.valueOf(3), Integer.valueOf(5), Integer.valueOf(8)),
                                              12.5,
                                              -4.25,
                                              "wedge",
                                              true);
        write(writer, order);
        log.log(LogLevel.INFO, "Order bytes:", writer.getSize());

        reader.load(writer);
        final MoveOrder received = read(reader);
        final boolean same = received.equals(order) && !reader.hasFailed();
        log.log(LogLevel.INFO, same ? "Order read back unchanged" : "Order changed");

        writer.clear();
        writer.writeVarInt(MAX_UNITS + 1);
        reader.load(writer);
        read(reader);
        log.log(LogLevel.INFO, reader.hasFailed() ? "Order with too many units dropped" : "Order accepted");
    }
}
