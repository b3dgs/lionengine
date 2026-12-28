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

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.net.ServerSocketFactory;

/**
 * WebSocket server of a test: a thread that takes one connection on the loopback and plays a script on it.
 */
final class ServerStub implements AutoCloseable
{
    /** Longest wait of a test, in seconds. */
    private static final int WAIT = 20;

    /**
     * What the server does with a connection.
     */
    @FunctionalInterface
    interface Script
    {
        /**
         * Plays the script.
         *
         * @param server The server, its connection taken.
         * @throws IOException If lost.
         */
        void play(ServerStub server) throws IOException;
    }

    /** The server socket. */
    private final ServerSocket socket;
    /** The end of the script. */
    private final CompletableFuture<Void> end = new CompletableFuture<>();
    /** What comes from the client. */
    private DataInputStream input;
    /** What goes to the client. */
    private DataOutputStream output;
    /** The request of the client. */
    private volatile String request;

    /**
     * Starts a server.
     *
     * @param factory The maker of the socket, plain or encrypted.
     * @param script The script.
     * @throws IOException If impossible.
     */
    ServerStub(ServerSocketFactory factory, Script script) throws IOException
    {
        socket = factory.createServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        final Thread thread = new Thread(() -> run(script), "server-stub");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Takes the connection and plays the script.
     *
     * @param script The script.
     */
    private void run(Script script)
    {
        try (Socket client = socket.accept())
        {
            input = new DataInputStream(client.getInputStream());
            output = new DataOutputStream(client.getOutputStream());
            script.play(this);
            end.complete(null);
        }
        catch (final IOException | RuntimeException | AssertionError exception)
        {
            end.completeExceptionally(exception);
        }
    }

    /**
     * Returns the port.
     *
     * @return The port.
     */
    int getPort()
    {
        return socket.getLocalPort();
    }

    /**
     * Returns the request of the client.
     *
     * @return The request.
     */
    String getRequest()
    {
        return request;
    }

    /**
     * Reads the request.
     *
     * @throws IOException If lost.
     */
    void readRequest() throws IOException
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        while (!bytes.toString(StandardCharsets.ISO_8859_1).endsWith("\r\n\r\n"))
        {
            bytes.write(input.readUnsignedByte());
        }
        request = bytes.toString(StandardCharsets.ISO_8859_1);
    }

    /**
     * Returns a header of the request.
     *
     * @param name The name.
     * @return The value.
     */
    String getHeader(String name)
    {
        final int start = request.indexOf(name + ": ") + name.length() + 2;
        return request.substring(start, request.indexOf("\r\n", start));
    }

    /**
     * Accepts the client.
     *
     * @param more More headers, each ended by a line break.
     * @throws IOException If lost.
     */
    void accept(String more) throws IOException
    {
        readRequest();
        write("HTTP/1.1 101 Switching Protocols\r\nupgrade: WebSocket\r\nConnection: keep-alive, Upgrade\r\n"
              + "Sec-WebSocket-Accept: "
              + Handshake.accept(getHeader("Sec-WebSocket-Key"))
              + "\r\n"
              + more
              + "\r\n");
    }

    /**
     * Writes a text as it is.
     *
     * @param text The text.
     * @throws IOException If lost.
     */
    void write(String text) throws IOException
    {
        output.write(text.getBytes(StandardCharsets.UTF_8));
        output.flush();
    }

    /**
     * Writes bytes as they are.
     *
     * @param values The bytes.
     * @throws IOException If lost.
     */
    void write(int... values) throws IOException
    {
        final byte[] bytes = new byte[values.length];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = (byte) values[i];
        }
        output.write(bytes);
        output.flush();
    }

    /**
     * Writes a frame.
     *
     * @param first The first byte: the flags and the kind.
     * @param content The content.
     * @throws IOException If lost.
     */
    void frame(int first, byte[] content) throws IOException
    {
        output.writeByte(first);
        if (content.length < 126)
        {
            output.writeByte(content.length);
        }
        else if (content.length < 65_536)
        {
            output.writeByte(126);
            output.writeShort(content.length);
        }
        else
        {
            output.writeByte(127);
            output.writeLong(content.length);
        }
        output.write(content);
        output.flush();
    }

    /**
     * Reads a frame of the client, which must be masked and whole.
     *
     * @param kind The kind expected.
     * @return The content.
     * @throws IOException If lost, or of another kind.
     */
    byte[] read(int kind) throws IOException
    {
        final int first = input.readUnsignedByte();
        final int second = input.readUnsignedByte();
        if (first != (0x80 | kind) || (second & 0x80) == 0)
        {
            throw new IOException("Unexpected frame: " + first + " " + second);
        }
        long length = second & 0x7F;
        if (length == 126)
        {
            length = input.readUnsignedShort();
        }
        else if (length == 127)
        {
            length = input.readLong();
        }
        final byte[] mask = new byte[4];
        input.readFully(mask);
        final byte[] content = new byte[(int) length];
        input.readFully(content);
        for (int i = 0; i < content.length; i++)
        {
            content[i] ^= mask[i % 4];
        }
        return content;
    }

    /**
     * Waits for the client to end the stream.
     *
     * @throws IOException If it sent something else.
     */
    void readEnd() throws IOException
    {
        if (input.read() >= 0)
        {
            throw new IOException("Not the end");
        }
    }

    /**
     * Waits for the end of the script.
     *
     * @throws Exception If the script failed.
     */
    void join() throws Exception
    {
        end.get(WAIT, TimeUnit.SECONDS);
    }

    @Override
    public void close() throws IOException
    {
        socket.close();
    }
}
