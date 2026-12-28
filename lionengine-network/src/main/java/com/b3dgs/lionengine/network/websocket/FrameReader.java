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

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Reads the frames of the server and gathers those of each message (RFC 6455, section 5).
 */
final class FrameReader
{
    /** Mask of the kind of a frame. */
    private static final int KIND_BITS = 0x0F;
    /** Mask of the flags of the extensions, never used. */
    private static final int RESERVED = 0x70;
    /** Mask of the length. */
    private static final int LENGTH = 0x7F;
    /** Bytes before the length that follows. */
    private static final int START = 2;
    /** Size of the array of a message at the creation. */
    private static final int CAPACITY = 4096;

    /** The largest message, in bytes. */
    private final int maxMessage;
    /** The header of the current frame. */
    private final ByteBuffer header = ByteBuffer.allocate(START + Long.BYTES);
    /** The content of the current frame when it is no part of a message. */
    private final byte[] control = new byte[FrameWriter.SMALL];
    /** The number of bytes of {@link #control}. */
    private int controlSize;
    /** The parts of the current message. */
    private byte[] message = new byte[CAPACITY];
    /** The number of bytes of {@link #message}. */
    private int messageSize;
    /** The kind of the current message, {@link Opcode#CONTINUATION} between two. */
    private int messageKind;
    /** The kind of the current frame. */
    private int opcode;
    /** {@code true} if the current frame ends its message. */
    private boolean last;
    /** {@code true} while the content of a frame is read. */
    private boolean inContent;
    /** The bytes left in the current frame. */
    private int left;
    /** The kind of the item read last. */
    private int kind;
    /** The content of the item read last. */
    private byte[] content;

    /**
     * Creates a reader.
     *
     * @param maxMessage The largest message, in bytes.
     */
    FrameReader(int maxMessage)
    {
        this.maxMessage = maxMessage;
    }

    /**
     * Reads until a message, a goodbye, a question or an answer is whole.
     *
     * @param input The bytes received, in read mode.
     * @return {@code true} if one is, given by {@link #getKind()} and {@link #getContent()}.
     * @throws WebSocketFault If the server breaks the protocol, or the message is too large.
     */
    boolean next(ByteBuffer input) throws WebSocketFault
    {
        boolean whole = false;
        while (!whole && (input.hasRemaining() || inContent && left == 0))
        {
            if (inContent)
            {
                copy(input);
                whole = left == 0 && end();
            }
            else
            {
                header.put(input.get());
                if (header.position() == getHeaderSize())
                {
                    start();
                }
            }
        }
        return whole;
    }

    /**
     * Returns the kind of the item read last.
     *
     * @return The opcode of the message or of the control frame.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the content of the item read last.
     *
     * @return The bytes, an array of their number, not kept.
     */
    byte[] getContent()
    {
        return content;
    }

    /**
     * Returns the size of the header, known once its two first bytes are read.
     *
     * @return The bytes.
     */
    private int getHeaderSize()
    {
        int size = START;
        if (header.position() >= START)
        {
            final int length = header.get(1) & LENGTH;
            if (length == FrameWriter.MEDIUM)
            {
                size += Short.BYTES;
            }
            else if (length == FrameWriter.LARGE)
            {
                size += Long.BYTES;
            }
        }
        return size;
    }

    /**
     * Starts the frame whose header is whole.
     *
     * @throws WebSocketFault If the header is invalid.
     */
    private void start() throws WebSocketFault
    {
        final int first = header.get(0);
        opcode = first & KIND_BITS;
        last = (first & FrameWriter.LAST) != 0;
        require((first & RESERVED) == 0, "extension");
        require((header.get(1) & FrameWriter.MASKED) == 0, "mask");
        long length = header.get(1) & LENGTH;
        if (length == FrameWriter.MEDIUM)
        {
            length = Short.toUnsignedInt(header.getShort(START));
        }
        else if (length == FrameWriter.LARGE)
        {
            length = header.getLong(START);
        }
        require(length >= 0, "length");
        if (Opcode.isControl(opcode))
        {
            require(opcode <= Opcode.PONG && last && length <= FrameWriter.SMALL, "control frame");
            controlSize = 0;
        }
        else
        {
            startPart(length);
        }
        left = (int) length;
        inContent = true;
        Buffers.clear(header);
    }

    /**
     * Starts a part of a message.
     *
     * @param length The number of its bytes.
     * @throws WebSocketFault If it does not follow the part before, or the message is too large.
     */
    private void startPart(long length) throws WebSocketFault
    {
        require(opcode <= Opcode.BINARY, "kind of frame");
        require(opcode == Opcode.CONTINUATION != (messageKind == Opcode.CONTINUATION), "part of a message");
        if (length > maxMessage - messageSize)
        {
            throw new WebSocketFault(WebSocket.TOO_LARGE, "Message larger than " + maxMessage + " bytes");
        }
        if (opcode != Opcode.CONTINUATION)
        {
            messageKind = opcode;
        }
    }

    /**
     * Copies the bytes received of the current frame.
     *
     * @param input The source.
     */
    private void copy(ByteBuffer input)
    {
        final int count = Math.min(left, input.remaining());
        if (Opcode.isControl(opcode))
        {
            input.get(control, controlSize, count);
            controlSize += count;
        }
        else
        {
            if (messageSize + count > message.length)
            {
                message = Arrays.copyOf(message, Math.max(message.length * 2, messageSize + count));
            }
            input.get(message, messageSize, count);
            messageSize += count;
        }
        left -= count;
    }

    /**
     * Ends the current frame.
     *
     * @return {@code true} if an item is whole.
     */
    private boolean end()
    {
        inContent = false;
        final boolean whole;
        if (Opcode.isControl(opcode))
        {
            kind = opcode;
            content = Arrays.copyOf(control, controlSize);
            whole = true;
        }
        else
        {
            whole = last;
            if (whole)
            {
                kind = messageKind;
                content = Arrays.copyOf(message, messageSize);
                messageKind = Opcode.CONTINUATION;
                messageSize = 0;
            }
        }
        return whole;
    }

    /**
     * Checks a rule of the protocol.
     *
     * @param valid {@code true} if followed.
     * @param name What is checked.
     * @throws WebSocketFault If not followed.
     */
    private static void require(boolean valid, String name) throws WebSocketFault
    {
        if (!valid)
        {
            throw new WebSocketFault(WebSocket.PROTOCOL_ERROR, "Invalid " + name);
        }
    }
}
