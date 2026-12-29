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
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Objects;

import javax.net.ssl.SSLContext;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.WorkerPool;

/**
 * WebSocket over a socket of the system, polled by its updates.
 */
final class SocketWebSocket implements WebSocket
{
    /** Nanoseconds per second. */
    private static final double NANOS = 1_000_000_000.0;
    /** Longest wait for the goodbye of the server, in seconds. */
    static final double CLOSE_TIMEOUT = 5.0;
    /** Silence of the server after which it is asked whether it is there, then given up, in seconds. */
    static final double SILENCE = 30.0;
    /** Size of the input buffer, in bytes. */
    private static final int INPUT_SIZE = 65_536;
    /** Most reads of an update: the rest waits for the next one. */
    private static final int MAX_READS = 32;
    /** Nothing. */
    private static final byte[] EMPTY = {};

    /** The configuration. */
    private final WebSocketConfig config;
    /** The listener. */
    private final WebSocketListener listener;
    /** The time. */
    private final Clock clock;
    /** The opening. */
    private final Opening opening;
    /** The bytes to send. */
    private final FrameWriter writer;
    /** The messages received. */
    private final FrameReader reader;
    /** The bytes received, in write mode. */
    private final ByteBuffer input = ByteBuffer.allocate(INPUT_SIZE);
    /** The state. */
    private WebSocketState state = WebSocketState.CONNECTING;
    /** The bytes both ways, {@code null} until the server accepted. */
    private Link link;
    /** The start of the current wait: the opening, the goodbye, or the last sign of the server. */
    private long since;
    /** {@code true} once the server was asked whether it is there. */
    private boolean asked;
    /** Last failure of the connection, kept for diagnosis, {@code null} if none. */
    private IOException failure;
    /** The code the game gave before the opening, {@code 0} if none. */
    private int leaving;
    /** The reason the game gave before the opening. */
    private String leavingReason = "";

    /**
     * Creates a connection and starts it.
     *
     * @param config The configuration.
     * @param listener The listener.
     * @param workers The workers.
     * @param context The certificates trusted, {@code null} for those of the system.
     * @param clock The time.
     */
    SocketWebSocket(WebSocketConfig config,
                    WebSocketListener listener,
                    WorkerPool workers,
                    SSLContext context,
                    Clock clock)
    {
        this.config = config;
        this.listener = listener;
        this.clock = clock;
        final SecureRandom random = new SecureRandom();
        writer = new FrameWriter(random);
        reader = new FrameReader(config.getMaxMessage(), false);
        since = clock.nanoTime();
        opening = new Opening(config, workers, context, random);
    }

    @Override
    public void update()
    {
        if (leaving != 0)
        {
            end(leaving, leavingReason);
        }
        try
        {
            if (state == WebSocketState.CONNECTING)
            {
                open();
            }
            if (isAlive())
            {
                exchange();
            }
            if (state != WebSocketState.CLOSED)
            {
                checkTime();
            }
        }
        catch (final WebSocketFault fault)
        {
            refuse(fault);
        }
        catch (final IOException exception)
        {
            failure = exception;
            end(LOST, String.valueOf(exception.getMessage()));
        }
    }

    @Override
    public boolean send(String text)
    {
        Checks.notNull(text, "Text");
        final byte[] data = text.getBytes(StandardCharsets.UTF_8);
        return send(Opcode.TEXT, data, 0, data.length);
    }

    @Override
    public boolean send(byte[] data, int offset, int length)
    {
        Checks.notNull(data, "Data");
        Objects.checkFromIndexSize(offset, length, data.length);
        return send(Opcode.BINARY, data, offset, length);
    }

    @Override
    public WebSocketState getState()
    {
        return state;
    }

    @Override
    public String getProtocol()
    {
        return opening.getProtocol();
    }

    @Override
    public int getBuffered()
    {
        return writer.getSize();
    }

    @Override
    public void close(int code, String reason)
    {
        final byte[] goodbye = Goodbye.encode(code, reason);
        if (state == WebSocketState.CONNECTING)
        {
            leaving = code;
            leavingReason = reason;
        }
        else if (state == WebSocketState.OPEN)
        {
            writer.write(Opcode.CLOSE, goodbye, 0, goodbye.length);
            state = WebSocketState.CLOSING;
            since = clock.nanoTime();
        }
    }

    @Override
    public void close()
    {
        state = WebSocketState.CLOSED;
        leaving = 0;
        opening.close();
        if (link != null)
        {
            link.close();
            link = null;
        }
    }

    /**
     * Returns the failure of the last goodbye.
     *
     * @return The failure, {@code null} if none.
     */
    IOException getFailure()
    {
        return failure;
    }

    /**
     * Adds a message to send.
     *
     * @param opcode The kind.
     * @param data The array.
     * @param offset The index of the first byte.
     * @param length The number of bytes.
     * @return {@code false} if refused.
     */
    private boolean send(int opcode, byte[] data, int offset, int length)
    {
        final boolean sent = state == WebSocketState.OPEN && length <= MAX_BUFFERED - writer.getSize();
        if (sent)
        {
            writer.write(opcode, data, offset, length);
        }
        return sent;
    }

    /**
     * Tells whether messages arrive.
     *
     * @return {@code true} while open or closing.
     */
    private boolean isAlive()
    {
        return state == WebSocketState.OPEN || state == WebSocketState.CLOSING;
    }

    /**
     * Goes on with the opening.
     *
     * @throws IOException If refused.
     */
    private void open() throws IOException
    {
        link = opening.advance(writer, input);
        if (link != null)
        {
            state = WebSocketState.OPEN;
            since = clock.nanoTime();
            listener.onOpen();
        }
    }

    /**
     * Reads what arrived, tells the listener, and sends what waits.
     *
     * @throws IOException If the connection is lost or the server breaks the protocol.
     */
    private void exchange() throws IOException
    {
        int read = 1;
        for (int i = 0; i < MAX_READS && read > 0 && isAlive(); i++)
        {
            // The first bytes may have come with the answer.
            readMessages();
            if (isAlive())
            {
                writer.flush(link);
                read = link.read(input);
            }
            if (read > 0)
            {
                since = state == WebSocketState.OPEN ? clock.nanoTime() : since;
                asked = false;
            }
        }
        readMessages();
        if (isAlive())
        {
            writer.flush(link);
            if (read < 0)
            {
                end(LOST, "Closed by the server without goodbye");
            }
        }
    }

    /**
     * Tells the listener the messages received whole.
     *
     * @throws WebSocketFault If the server breaks the protocol.
     */
    private void readMessages() throws WebSocketFault
    {
        Buffers.flip(input);
        try
        {
            while (isAlive() && reader.next(input))
            {
                receive(reader.getContent());
            }
        }
        finally
        {
            input.compact();
        }
    }

    /**
     * Handles what was received.
     *
     * @param content The content.
     * @throws WebSocketFault If invalid.
     */
    private void receive(byte[] content) throws WebSocketFault
    {
        switch (reader.getKind())
        {
            case Opcode.TEXT -> listener.onText(Goodbye.decode(content, 0));
            case Opcode.BINARY -> listener.onBinary(content);
            case Opcode.PING -> writer.write(Opcode.PONG, content, 0, content.length);
            case Opcode.CLOSE -> leave(content);
            default ->
            {
                // An answer: its arrival is what matters.
            }
        }
    }

    /**
     * Ends with the goodbye of the server, answered when it is the first to leave.
     *
     * @param content The content of the goodbye.
     * @throws WebSocketFault If invalid.
     */
    private void leave(byte[] content) throws WebSocketFault
    {
        final int code = Goodbye.getCode(content);
        final String reason = Goodbye.getReason(content);
        if (state == WebSocketState.OPEN)
        {
            goodbye(Arrays.copyOf(content, Math.min(Goodbye.CODE, content.length)));
        }
        end(code, reason);
    }

    /**
     * Ends because of a fault of the server, which is told so when it understands.
     *
     * @param fault The fault.
     */
    private void refuse(WebSocketFault fault)
    {
        if (fault.getCode() != LOST && link != null)
        {
            goodbye(Goodbye.encode(fault.getCode()));
        }
        end(fault.getCode(), fault.getMessage());
    }

    /**
     * Sends a last goodbye, if the connection still takes it.
     *
     * @param content The content.
     */
    private void goodbye(byte[] content)
    {
        writer.write(Opcode.CLOSE, content, 0, content.length);
        try
        {
            writer.flush(link);
        }
        catch (final IOException exception)
        {
            // The end is told all the same.
            failure = exception;
        }
    }

    /**
     * Ends and tells the listener.
     *
     * @param code The code.
     * @param reason The reason.
     */
    private void end(int code, String reason)
    {
        close();
        listener.onClosed(code, reason);
    }

    /**
     * Gives up a server that stays silent.
     */
    private void checkTime()
    {
        final double seconds = (clock.nanoTime() - since) / NANOS;
        if (state == WebSocketState.CONNECTING && seconds > config.getTimeout())
        {
            end(LOST, "No answer in " + config.getTimeout() + " s");
        }
        else if (state == WebSocketState.CLOSING && seconds > CLOSE_TIMEOUT)
        {
            end(LOST, "Goodbye without answer");
        }
        else if (state == WebSocketState.OPEN && seconds > SILENCE)
        {
            if (asked)
            {
                end(LOST, "Server silent");
            }
            else
            {
                asked = true;
                since = clock.nanoTime();
                writer.write(Opcode.PING, EMPTY, 0, 0);
            }
        }
    }
}
