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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Datagrams of an encrypted link over another transport: their layout, the checks and the counts both ends share.
 *
 * <p>
 * The fifth byte tells what a datagram is, where a packet of a session has its type. The messages of the handshake
 * start with {@link #MAGIC}, their kind and the number of the session; the first adds a cookie, the key and zeros up to
 * {@link #HELLO_SIZE}, the second a cookie, the third the keys and the proof. An encrypted datagram has the low half of
 * the number of the session, its kind, its own number, then the encrypted bytes.
 * </p>
 */
final class Wire
{
    /** Information request of a session, the only datagram in the clear a server reads. */
    static final byte INFORMATION = 0;
    /** First message of the handshake, from the client. */
    static final byte HELLO = 64;
    /** Cookie the client sends its first message again with. */
    static final byte RETRY = 65;
    /** Second message of the handshake, from the server. */
    static final byte ANSWER = 66;
    /** Encrypted datagram. */
    static final byte DATA = 67;

    /** Bytes of the first message, more than those of any answer: a forged address gets less than what was sent. */
    static final int HELLO_SIZE = 256;
    /** Bytes of a cookie message. */
    static final int RETRY_SIZE = Integer.BYTES + 1 + 2 * Long.BYTES;
    /** Bytes of the answer. */
    static final int ANSWER_SIZE = Integer.BYTES + 1 + Long.BYTES + Handshake.ANSWER_BYTES;
    /** Bytes an encrypted datagram adds. */
    static final int OVERHEAD = Integer.BYTES + 1 + Long.BYTES + Primitives.TAG_BYTES;

    /** First bytes of the messages of the handshake: the letters {@code LNS1}. */
    private static final int MAGIC = 0x4C4E5331;
    /** Bytes before the content of any datagram: the first ones and the kind. */
    private static final int HEAD_BYTES = Integer.BYTES + 1;
    /** Datagrams dropped before a poll lets the update go on. */
    private static final int MAX_SKIPPED = 2048;

    /** The transport that carries the datagrams. */
    private final Transport transport;
    /** Datagram received. */
    private final NetReader reader;
    /** Datagram to send. */
    private final NetWriter writer;
    /** Datagram before its encryption, or after its decryption. */
    private final byte[] text;
    /** Encrypted datagram. */
    private final byte[] encrypted;
    /** Largest datagram of the session. */
    private final int maxPayload;
    /** First bytes of the datagram received. */
    private int id;
    /** Datagrams dropped since the last poll that found none. */
    private int skipped;
    /** Datagrams dropped. */
    private int drops;
    /** Datagrams not sent for want of an encrypted link. */
    private int failures;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the link.
     *
     * @param transport The transport that carries the datagrams.
     * @throws IllegalArgumentException If the transport is missing or its datagrams are too small.
     */
    Wire(Transport transport)
    {
        this.transport = Checks.notNull(transport, "Transport");
        final int size = transport.getMaxPayload();
        maxPayload = size - OVERHEAD;
        if (maxPayload < UdpTransport.LOWEST_MAX_PAYLOAD)
        {
            throw new IllegalArgumentException("Maximum payload too small to be encrypted: " + size);
        }
        reader = new NetReader(size);
        writer = new NetWriter(size);
        text = new byte[size];
        encrypted = new byte[size];
    }

    /**
     * Checks a send.
     *
     * @param datagram The datagram.
     * @param target The destination.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If closed.
     */
    void checkSend(NetWriter datagram, NetAddress target)
    {
        Checks.notNull(datagram, "Datagram");
        Checks.notNull(target, "Destination");
        if (target.getPort() == 0 || datagram.getSize() > maxPayload)
        {
            throw new IllegalArgumentException("Destination without port, or datagram over the maximum payload: "
                                               + datagram.getSize());
        }
        checkOpen();
    }

    /**
     * Checks a poll.
     *
     * @param into The reader.
     * @throws IllegalArgumentException If the reader is missing or small.
     * @throws IllegalStateException If closed.
     */
    void checkPoll(NetReader into)
    {
        Checks.notNull(into, "Reader");
        if (into.getCapacity() < maxPayload)
        {
            throw new IllegalArgumentException("Reader smaller than the maximum payload: " + into.getCapacity());
        }
        checkOpen();
    }

    /**
     * Encrypts and sends a datagram.
     *
     * @param session The keys.
     * @param datagram The datagram.
     * @param target The destination.
     */
    void send(SecureSession session, NetWriter datagram, NetAddress target)
    {
        datagram.copyTo(text, 0);
        writer.clear();
        writer.writeInt(session.getId());
        writer.writeByte(DATA);
        session.encrypt(text, datagram.getSize(), encrypted, writer);
        transport.send(writer, target);
    }

    /**
     * Sends a message of the handshake.
     *
     * @param kind The kind.
     * @param nonce The number of the session.
     * @param content What follows.
     * @param target The destination.
     */
    void send(byte kind, long nonce, byte[] content, NetAddress target)
    {
        begin(kind, nonce);
        writer.writeBytes(content, 0, content.length);
        transport.send(writer, target);
    }

    /**
     * Sends the first message of the handshake.
     *
     * @param nonce The number of the session.
     * @param cookie The cookie of the server, or {@code 0}.
     * @param key The key of the client.
     * @param target The destination.
     */
    void sendHello(long nonce, long cookie, byte[] key, NetAddress target)
    {
        begin(HELLO, nonce);
        writer.writeLong(cookie);
        writer.writeBytes(key, 0, key.length);
        while (writer.getSize() < HELLO_SIZE)
        {
            writer.writeByte((byte) 0);
        }
        transport.send(writer, target);
    }

    /**
     * Sends a cookie.
     *
     * @param nonce The number of the session.
     * @param cookie The cookie.
     * @param target The destination.
     */
    void sendRetry(long nonce, long cookie, NetAddress target)
    {
        begin(RETRY, nonce);
        writer.writeLong(cookie);
        transport.send(writer, target);
    }

    /**
     * Sends a datagram in the clear.
     *
     * @param datagram The datagram.
     * @param target The destination.
     */
    void sendClear(NetWriter datagram, NetAddress target)
    {
        transport.sendInformation(datagram, target);
    }

    /**
     * Receives the next datagram, whose first bytes are then read.
     *
     * @return Its sender, or {@code null} if none waits or many were dropped in a row.
     */
    NetAddress receive()
    {
        NetAddress sender = null;
        if (skipped < MAX_SKIPPED)
        {
            sender = transport.poll(reader);
        }
        if (sender == null)
        {
            skipped = 0;
        }
        else
        {
            id = reader.readInt();
        }
        return sender;
    }

    /**
     * Reads the kind of the datagram received.
     *
     * @return The kind, {@code -1} if the datagram is cut.
     */
    byte readKind()
    {
        final byte kind = reader.readByte();
        return reader.hasFailed() ? -1 : kind;
    }

    /**
     * Checks that the datagram received is a message of the handshake.
     *
     * @param size The bytes it must have.
     * @return {@code true} if so.
     */
    boolean isMessage(int size)
    {
        return id == MAGIC && reader.getSize() == size;
    }

    /**
     * Decrypts the datagram received.
     *
     * @param session The keys, or {@code null} if none is known.
     * @param into Gets the datagram, unchanged if refused.
     * @return {@code true} if the datagram is authentic and new.
     */
    boolean decrypt(SecureSession session, NetReader into)
    {
        int size = -1;
        if (session != null && session.getId() == id)
        {
            size = session.decrypt(reader, encrypted, text);
        }
        if (size >= 0)
        {
            into.load(text, 0, size);
        }
        return size >= 0;
    }

    /**
     * Gives an information request as it came.
     *
     * @param into Gets the datagram, unchanged if too short to be one.
     * @return {@code true} if long enough.
     */
    boolean copy(NetReader into)
    {
        final int size = reader.getSize();
        final boolean valid = size >= UdpTransport.LOWEST_MAX_PAYLOAD && size <= into.getCapacity();
        if (valid)
        {
            text[HEAD_BYTES - 1] = INFORMATION;
            for (int i = 0; i < Integer.BYTES; i++)
            {
                text[i] = (byte) (id >>> (Integer.SIZE - (i + 1) * Byte.SIZE));
            }
            reader.readBytes(text, HEAD_BYTES, size - HEAD_BYTES);
            into.load(text, 0, size);
        }
        return valid;
    }

    /**
     * Reads bytes of the datagram received.
     *
     * @param length Their count, there in a message of the checked size.
     * @return The bytes.
     */
    byte[] readBytes(int length)
    {
        final byte[] bytes = new byte[length];
        reader.readBytes(bytes, 0, length);
        return bytes;
    }

    /**
     * Returns the reader of the datagram received.
     *
     * @return The reader.
     */
    NetReader getReader()
    {
        return reader;
    }

    /**
     * Counts a datagram dropped.
     */
    void drop()
    {
        skipped++;
        drops++;
    }

    /**
     * Counts a datagram not sent.
     */
    void fail()
    {
        failures++;
    }

    /**
     * Returns the datagrams dropped.
     *
     * @return Their count.
     */
    int getDrops()
    {
        return drops;
    }

    /**
     * Returns the datagrams not sent, here or by the transport.
     *
     * @return Their count.
     */
    int getFailures()
    {
        return failures + transport.getSendFailures();
    }

    /**
     * Returns the largest datagram of the session.
     *
     * @return The maximum payload, in bytes.
     */
    int getMaxPayload()
    {
        return maxPayload;
    }

    /**
     * Returns the transport that carries the datagrams.
     *
     * @return The transport.
     */
    Transport getTransport()
    {
        return transport;
    }

    /**
     * Closes the transport, once.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            transport.close();
        }
    }

    /**
     * Starts a message of the handshake.
     *
     * @param kind The kind.
     * @param nonce The number of the session.
     */
    private void begin(byte kind, long nonce)
    {
        writer.clear();
        writer.writeInt(MAGIC);
        writer.writeByte(kind);
        writer.writeLong(nonce);
    }

    /**
     * Checks that the transport is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Transport closed");
        }
    }
}
