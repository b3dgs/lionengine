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
package com.b3dgs.lionengine.network.websocket;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/**
 * Bytes to send to the other side: the request or its answer, then each message as one frame (RFC 6455, section 5),
 * masked by a client, as it is by a server.
 */
final class FrameWriter
{
    /** Flag of the last frame of a message. */
    static final int LAST = 0x80;
    /** Flag of a masked frame. */
    static final int MASKED = 0x80;
    /** Largest length on 7 bits. */
    static final int SMALL = 125;
    /** Length that tells the real one follows on 2 bytes. */
    static final int MEDIUM = 126;
    /** Length that tells the real one follows on 8 bytes. */
    static final int LARGE = 127;
    /** Largest length on 2 bytes. */
    private static final int MAX_MEDIUM = 0xFFFF;
    /** Largest header of a frame. */
    private static final int HEADER = 14;
    /** Bytes of a mask. */
    private static final int MASK = 4;
    /** Bits of a byte. */
    private static final int BITS = 8;
    /** Mask of a byte. */
    private static final int BYTE = 0xFF;
    /** Size of the buffer at the creation. */
    private static final int CAPACITY = 8192;

    /** The source of the masks, {@code null} for a server. */
    private final SecureRandom random;
    /** The bytes, in write mode. */
    private ByteBuffer output = ByteBuffer.allocate(CAPACITY);

    /**
     * Creates an empty writer.
     *
     * @param random The source of the masks, {@code null} for a server, which masks nothing.
     */
    FrameWriter(SecureRandom random)
    {
        this.random = random;
    }

    /**
     * Returns the bytes that wait.
     *
     * @return The size.
     */
    int getSize()
    {
        return output.position();
    }

    /**
     * Adds bytes as they are.
     *
     * @param data The bytes.
     */
    void writeRaw(byte[] data)
    {
        reserve(data.length);
        output.put(data);
    }

    /**
     * Adds a frame.
     *
     * @param opcode The kind.
     * @param data The array that holds its content.
     * @param offset The index of the first byte.
     * @param length The number of bytes.
     */
    void write(int opcode, byte[] data, int offset, int length)
    {
        final int flag = random == null ? 0 : MASKED;
        reserve(HEADER + length);
        output.put((byte) (LAST | opcode));
        if (length <= SMALL)
        {
            output.put((byte) (flag | length));
        }
        else if (length <= MAX_MEDIUM)
        {
            output.put((byte) (flag | MEDIUM));
            output.putShort((short) length);
        }
        else
        {
            output.put((byte) (flag | LARGE));
            output.putLong(length);
        }
        if (random == null)
        {
            output.put(data, offset, length);
        }
        else
        {
            writeMasked(data, offset, length);
        }
    }

    /**
     * Adds a mask, then a content under it.
     *
     * @param data The array that holds the content.
     * @param offset The index of the first byte.
     * @param length The number of bytes.
     */
    private void writeMasked(byte[] data, int offset, int length)
    {
        final int mask = random.nextInt();
        output.putInt(mask);
        for (int i = 0; i < length; i++)
        {
            output.put((byte) (data[offset + i] & BYTE ^ mask >>> (MASK - 1 - i % MASK) * BITS & BYTE));
        }
    }

    /**
     * Sends what the connection takes.
     *
     * @param link The connection.
     * @throws IOException If lost.
     */
    void flush(Link link) throws IOException
    {
        Buffers.flip(output);
        try
        {
            link.write(output);
        }
        finally
        {
            output.compact();
        }
    }

    /**
     * Makes room: the buffer doubles when it is full.
     *
     * @param count The number of bytes.
     */
    private void reserve(int count)
    {
        if (output.remaining() < count)
        {
            final ByteBuffer larger = ByteBuffer.allocate(Math.max(output.capacity() * 2, output.position() + count));
            Buffers.flip(output);
            larger.put(output);
            output = larger;
        }
    }
}
