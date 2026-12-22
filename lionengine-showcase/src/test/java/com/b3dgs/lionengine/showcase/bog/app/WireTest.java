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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.MapChoice;
import com.b3dgs.lionengine.showcase.bog.OrderMessage;
import com.b3dgs.lionengine.showcase.bog.OrderType;
import com.b3dgs.lionengine.showcase.bog.Setup;
import com.b3dgs.lionengine.showcase.bog.Start;
import com.b3dgs.lionengine.showcase.bog.TileChange;
import com.b3dgs.lionengine.showcase.bog.Woods;

/**
 * The messages of network play (ADR-0288): each read back as written, the invalid ones failing the reader; the
 * addresses typed.
 */
final class WireTest
{
    /** The capacity of the buffers. */
    private static final int CAPACITY = 2048;

    /**
     * Writes a message and reads it back.
     *
     * @param <T> The message.
     * @param type The type.
     * @param message The message.
     * @return The message read, the reader not failed and emptied.
     */
    private static <T> T roundTrip(MessageType<T> type, T message)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        type.codec().write(writer, message);
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        final T read = type.codec().read(reader);
        assertFalse(reader.hasFailed());
        assertEquals(0, reader.getRemaining());
        return read;
    }

    /**
     * Reads bytes as a message.
     *
     * @param type The type.
     * @param writer The bytes.
     * @return {@code true} if the reader failed.
     */
    private static boolean fails(MessageType<?> type, NetWriter writer)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        type.codec().read(reader);
        return reader.hasFailed();
    }

    /**
     * An order on the wire: its type, units, point, target and kind read back; a type out of range, too many units or
     * a point not finite refused.
     */
    @Test
    void testCommand()
    {
        final OrderMessage build = roundTrip(OrderMessage.TYPE,
                                             new OrderMessage(OrderType.BUILD, new int[]
                                             {
                                                 3, 300, 70_000
                                             }, 12.5, 7.0, OrderMessage.NONE, Kind.WAR_CAMP));
        assertEquals(OrderType.BUILD, build.getType());
        assertEquals(3, build.getCount());
        assertEquals(70_000, build.getUnit(2));
        assertEquals(12.5, build.getX());
        assertEquals(7.0, build.getY());
        assertEquals(OrderMessage.NONE, build.getTarget());
        assertEquals(Kind.WAR_CAMP, build.getKind());
        final OrderMessage train = roundTrip(OrderMessage.TYPE,
                                             new OrderMessage(OrderType.TRAIN, new int[0], 0.0, 0.0, 9, null));
        assertEquals(9, train.getTarget());
        assertNull(train.getKind());

        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) OrderType.values().length);
        assertTrue(fails(OrderMessage.TYPE, writer));
        writer.clear();
        writer.writeByte((byte) 0);
        writer.writeVarInt(OrderMessage.MAX_UNITS + 1);
        assertTrue(fails(OrderMessage.TYPE, writer));
        writer.clear();
        writer.writeByte((byte) 0);
        writer.writeVarInt(0);
        writer.writeDouble(Double.NaN);
        writer.writeDouble(0.0);
        writer.writeVarInt(0);
        writer.writeByte((byte) 0);
        assertTrue(fails(OrderMessage.TYPE, writer));
    }

    /**
     * A change of a cell, a setup, a start: read back; a layer or a cell out of range refused.
     */
    @Test
    void testTileSetupStart()
    {
        final TileChange felled = new TileChange(Level.FOREST_LAYER, 63, 0, -1);
        assertEquals(felled, roundTrip(TileChange.TYPE, felled));
        final TileChange stump = new TileChange(Level.GROUND_LAYER, 5, 9, Woods.STUMP);
        assertEquals(stump, roundTrip(TileChange.TYPE, stump));
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) Level.WATER_LAYER);
        writer.writeByte((byte) 0);
        writer.writeByte((byte) 0);
        writer.writeSignedVarInt(0);
        assertTrue(fails(TileChange.TYPE, writer));
        writer.clear();
        writer.writeByte((byte) Level.GROUND_LAYER);
        writer.writeByte((byte) Level.SIZE);
        writer.writeByte((byte) 0);
        writer.writeSignedVarInt(0);
        assertTrue(fails(TileChange.TYPE, writer));

        final Setup setup = new Setup(MapChoice.RANDOM, -42L, Fog.EXPLORED);
        assertEquals(setup, roundTrip(Setup.TYPE, setup));
        final Start start = new Start(setup, Faction.SKELETONS, Faction.SKELETONS, 1234, 1);
        assertEquals(start, roundTrip(Start.TYPE, start));
        assertEquals(Faction.SKELETONS, start.getFaction(2));
    }

    /**
     * The events of a step: read back with their places as {@code float} values, at most {@value Events#MAX_SENT};
     * a count above it refused.
     */
    @Test
    void testEvents()
    {
        final Events events = new Events();
        for (int i = 0; i < Events.MAX_SENT + 3; i++)
        {
            events.add(Events.STROKE, i % 2 + 1, i + 0.5, 2.25);
        }
        final Events read = roundTrip(Events.TYPE, events);
        assertEquals(Events.MAX_SENT, read.getCount());
        assertEquals(Events.STROKE, read.getKind(5));
        assertEquals(2, read.getSide(5));
        assertEquals(5.5, read.getX(5));
        assertEquals(2.25, read.getY(5));
        final Events all = new Events();
        all.addAll(read);
        all.addAll(read);
        assertEquals(Events.MAX_SENT * 2, all.getCount());
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeVarInt(Events.MAX_SENT + 1);
        assertTrue(fails(Events.TYPE, writer));
    }

    /**
     * An address typed: a host alone on the default port, a host and a port, an IPv6 literal in brackets with a port;
     * a host name refused.
     */
    @Test
    void testAddress()
    {
        assertEquals(UdpTransport.DEFAULT_PORT, Lobby.parse("192.168.1.5").getPort());
        assertEquals("192.168.1.5", Lobby.parse("192.168.1.5").getHost());
        assertEquals(20_000, Lobby.parse("10.0.0.2:20000").getPort());
        assertEquals(20_001, Lobby.parse("[::1]:20001").getPort());
        assertEquals(UdpTransport.DEFAULT_PORT, Lobby.parse("::1").getPort());
        assertArrayEquals(new int[]
        {
            UdpTransport.DEFAULT_PORT
        }, new int[]
        {
            Lobby.parse("[::1]").getPort()
        });
        assertThrows(IllegalArgumentException.class, () -> Lobby.parse("BAD"));
    }
}
