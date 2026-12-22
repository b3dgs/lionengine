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
package com.b3dgs.lionengine.network;

/**
 * Content of the session packets after their header, written and read here: {@code CONNECT_CHALLENGE},
 * {@code CONNECT_ACCEPT}, {@code CONNECT_REJECT} and {@code DISCONNECT} (REQ-NET-005, REQ-NET-006, REQ-NET-014,
 * ADR-0039 sections 4 and 5, ADR-0103, ADR-0474).
 *
 * <ul>
 * <li>{@code CONNECT_CHALLENGE}: nonce ({@code long}), cookie ({@code long}).</li>
 * <li>{@code CONNECT_ACCEPT}: nonce ({@code long}), player id (varint), session token ({@code long}), server tick
 * ({@code int}), step rate (varint), snapshot interval (varint), server name (string).</li>
 * <li>{@code CONNECT_REJECT}: nonce ({@code long}), reason (byte, frozen at this position for every protocol
 * version), text (string of at most {@value Protocol#MAX_TEXT} characters).</li>
 * <li>{@code DISCONNECT}: reason (byte), text (string of at most {@value Protocol#MAX_TEXT} characters).</li>
 * </ul>
 *
 * <p>
 * A holder of the values read, reused for every packet; a value out of its range fails the reader, so that the packet
 * is dropped as {@link DropCause#MALFORMED}. Runtime thread; not thread-safe.
 * </p>
 */
final class SessionPacket
{
    /**
     * Writes the content of a {@code CONNECT_CHALLENGE}.
     *
     * @param writer The writer, after the header.
     * @param nonce The nonce of the challenged request.
     * @param cookie The cookie the request must carry.
     */
    static void writeChallenge(NetWriter writer, long nonce, long cookie)
    {
        writer.writeLong(nonce);
        writer.writeLong(cookie);
    }

    /**
     * Writes the content of a {@code CONNECT_ACCEPT}.
     *
     * @param writer The writer, after the header.
     * @param connection The accepted connection.
     * @param config The configuration of the server.
     * @param serverName The current name of the server.
     */
    static void writeAccept(NetWriter writer, Connection connection, ServerConfig config, String serverName)
    {
        writer.writeLong(connection.getNonce());
        writer.writeVarInt(connection.getPlayerId());
        writer.writeLong(connection.getToken());
        writer.writeInt(connection.getAcceptTick());
        writer.writeVarInt(config.getStepRate());
        writer.writeVarInt(config.getSnapshotInterval());
        writer.writeString(serverName, ServerConfig.MAX_NAME_LENGTH);
    }

    /**
     * Writes the content of a {@code CONNECT_REJECT}.
     *
     * @param writer The writer, after the header.
     * @param nonce The nonce of the refused request.
     * @param reason The reason.
     * @param text The text, at most {@value Protocol#MAX_TEXT} characters.
     * @throws IllegalArgumentException If the text is longer or holds an unpaired surrogate.
     */
    static void writeReject(NetWriter writer, long nonce, RejectReason reason, String text)
    {
        writer.writeLong(nonce);
        writer.writeByte((byte) reason.getCode());
        writer.writeString(text, Protocol.MAX_TEXT);
    }

    /**
     * Writes the content of a {@code DISCONNECT}.
     *
     * @param writer The writer, after the header.
     * @param reason The reason.
     * @param text The text, at most {@value Protocol#MAX_TEXT} characters.
     * @throws IllegalArgumentException If the text is longer or holds an unpaired surrogate.
     */
    static void writeDisconnect(NetWriter writer, DisconnectReason reason, String text)
    {
        writer.writeByte((byte) reason.getCode());
        writer.writeString(text, Protocol.MAX_TEXT);
    }

    /**
     * Writes and seals the refusal of the connect request loaded in the buffers, of another protocol version: a
     * {@code CONNECT_REJECT} with {@link RejectReason#PROTOCOL_MISMATCH} echoing its nonce, sealed with its version so
     * that its client reads it (ADR-0103 decision 4).
     *
     * @param buffers The buffers, the request in their reader.
     * @return The writer of the sealed refusal.
     */
    static NetWriter writeForeignReject(PacketBuffers buffers)
    {
        final byte[] request = buffers.getReader().getBuffer();
        final int version = PacketCodec.getInt(request, Protocol.VERSION_OFFSET);
        final long nonce = PacketCodec.getLong(request, Protocol.NONCE_OFFSET);
        final NetWriter writer = buffers.beginJoin(PacketType.CONNECT_REJECT);
        writeReject(writer, nonce, RejectReason.PROTOCOL_MISMATCH, "");
        buffers.seal(version);
        return writer;
    }

    /**
     * Checks that a value is in a range.
     *
     * @param value The value.
     * @param lowest The lowest value.
     * @param highest The highest value.
     * @return {@code true} if in [{@code lowest}, {@code highest}].
     */
    private static boolean isIn(int value, int lowest, int highest)
    {
        return value >= lowest && value <= highest;
    }

    /** Nonce. */
    private long nonce;
    /** Cookie of a challenge. */
    private long cookie;
    /** Player id. */
    private int playerId;
    /** Session token. */
    private long token;
    /** Server tick at the acceptance. */
    private int tick;
    /** Step rate, in Hz. */
    private int stepRate;
    /** Snapshot interval, in ticks. */
    private int snapshotInterval;
    /** Server name. */
    private String serverName = "";
    /** Reason of a refusal. */
    private RejectReason rejectReason;
    /** Reason of a disconnection. */
    private DisconnectReason disconnectReason;
    /** Text of a refusal or of a disconnection. */
    private String text = "";

    /**
     * Creates an empty holder.
     */
    SessionPacket()
    {
        super();
    }

    /**
     * Reads the content of a {@code CONNECT_CHALLENGE}.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readChallenge(NetReader reader)
    {
        nonce = reader.readLong();
        cookie = reader.readLong();
        return PacketCodec.close(reader);
    }

    /**
     * Reads the content of a {@code CONNECT_ACCEPT}; a player id below {@code 1}, a token {@code 0}, a rate or a
     * server name out of its range fails the reader.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readAccept(NetReader reader)
    {
        nonce = reader.readLong();
        playerId = reader.readVarInt();
        token = reader.readLong();
        tick = reader.readInt();
        stepRate = reader.readVarInt();
        snapshotInterval = reader.readVarInt();
        serverName = reader.readString(ServerConfig.MAX_NAME_LENGTH);
        if (!isValidAccept())
        {
            reader.fail();
        }
        return PacketCodec.close(reader);
    }

    /**
     * Reads the content of a {@code CONNECT_REJECT}; an unknown reason fails the reader.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readReject(NetReader reader)
    {
        nonce = reader.readLong();
        rejectReason = RejectReason.fromCode(reader.readByte() & NetWriter.BYTE_MASK);
        text = reader.readString(Protocol.MAX_TEXT);
        if (rejectReason == null)
        {
            reader.fail();
        }
        return PacketCodec.close(reader);
    }

    /**
     * Reads the content of a {@code DISCONNECT}; an unknown reason fails the reader.
     *
     * @param reader The reader, after the header.
     * @return {@code null} if well-formed, {@link DropCause#MALFORMED} otherwise.
     */
    DropCause readDisconnect(NetReader reader)
    {
        disconnectReason = DisconnectReason.fromCode(reader.readByte() & NetWriter.BYTE_MASK);
        text = reader.readString(Protocol.MAX_TEXT);
        if (disconnectReason == null)
        {
            reader.fail();
        }
        return PacketCodec.close(reader);
    }

    /**
     * Returns the nonce read.
     *
     * @return The nonce.
     */
    long getNonce()
    {
        return nonce;
    }

    /**
     * Returns the cookie read.
     *
     * @return The cookie of a challenge.
     */
    long getCookie()
    {
        return cookie;
    }

    /**
     * Returns the player id read.
     *
     * @return The player id.
     */
    int getPlayerId()
    {
        return playerId;
    }

    /**
     * Returns the session token read.
     *
     * @return The token.
     */
    long getToken()
    {
        return token;
    }

    /**
     * Returns the server tick read.
     *
     * @return The tick.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Returns the step rate read.
     *
     * @return The step rate, in Hz.
     */
    int getStepRate()
    {
        return stepRate;
    }

    /**
     * Returns the snapshot interval read.
     *
     * @return The snapshot interval, in ticks.
     */
    int getSnapshotInterval()
    {
        return snapshotInterval;
    }

    /**
     * Returns the server name read.
     *
     * @return The server name.
     */
    String getServerName()
    {
        return serverName;
    }

    /**
     * Returns the reason of a refusal read.
     *
     * @return The reason.
     */
    RejectReason getRejectReason()
    {
        return rejectReason;
    }

    /**
     * Returns the reason of a disconnection read.
     *
     * @return The reason.
     */
    DisconnectReason getDisconnectReason()
    {
        return disconnectReason;
    }

    /**
     * Returns the text read.
     *
     * @return The text of a refusal or of a disconnection.
     */
    String getText()
    {
        return text;
    }

    /**
     * Checks the values of an acceptance.
     *
     * @return {@code true} if every value is in its range.
     */
    private boolean isValidAccept()
    {
        final boolean rates = isIn(stepRate, ServerConfig.LOWEST_STEP_RATE, ServerConfig.HIGHEST_STEP_RATE)
                              && isIn(snapshotInterval,
                                      ServerConfig.LOWEST_SNAPSHOT_INTERVAL,
                                      ServerConfig.HIGHEST_SNAPSHOT_INTERVAL);
        return playerId > 0 && token != 0L && rates && serverName.equals(Names.validName(serverName));
    }
}
