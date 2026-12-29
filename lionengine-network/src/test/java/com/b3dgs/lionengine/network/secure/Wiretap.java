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
package com.b3dgs.lionengine.network.secure;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.UnaryOperator;

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;

/**
 * Somebody on the way of the datagrams a transport sends and receives: listens, changes, holds and injects.
 */
final class Wiretap implements Transport
{
    /**
     * Copies what a writer holds.
     *
     * @param datagram The writer.
     * @return The bytes.
     */
    static byte[] bytes(NetWriter datagram)
    {
        final byte[] bytes = new byte[datagram.getSize()];
        datagram.copyTo(bytes, 0);
        return bytes;
    }

    /** Datagrams sent, in order. */
    final List<byte[]> sent = new ArrayList<>();
    /** Datagrams given by the next polls. */
    final Deque<byte[]> injected = new ArrayDeque<>();
    /** Sender of the injected datagrams. */
    NetAddress injector;
    /** Changes the datagrams on their way, or stops one with {@code null}. */
    UnaryOperator<byte[]> change = UnaryOperator.identity();

    /** The transport. */
    private final Transport transport;

    /**
     * Creates the tap.
     *
     * @param transport The transport.
     */
    Wiretap(Transport transport)
    {
        this.transport = transport;
    }

    /**
     * Tells whether a text was sent readable.
     *
     * @param text The text.
     * @return {@code true} if a datagram holds it.
     */
    boolean hasSeen(String text)
    {
        return sent.stream().anyMatch(bytes -> new String(bytes, StandardCharsets.ISO_8859_1).contains(text));
    }

    /**
     * Returns the datagrams sent of a kind.
     *
     * @param kind The fifth byte.
     * @return The datagrams.
     */
    List<byte[]> ofKind(byte kind)
    {
        return sent.stream().filter(bytes -> bytes[Integer.BYTES] == kind).toList();
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        final byte[] bytes = change.apply(bytes(datagram));
        if (bytes != null)
        {
            sent.add(bytes);
            final NetWriter writer = new NetWriter(getMaxPayload());
            writer.writeBytes(bytes, 0, bytes.length);
            transport.send(writer, target);
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        final byte[] first = injected.pollFirst();
        final NetAddress sender;
        if (first == null)
        {
            sender = transport.poll(into);
        }
        else
        {
            into.load(first, 0, first.length);
            sender = injector;
        }
        return sender;
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return transport.getLocalAddress();
    }

    @Override
    public int getMaxPayload()
    {
        return transport.getMaxPayload();
    }

    @Override
    public int getOversizedDrops()
    {
        return transport.getOversizedDrops();
    }

    @Override
    public int getSendFailures()
    {
        return transport.getSendFailures();
    }

    @Override
    public void close()
    {
        transport.close();
    }
}
