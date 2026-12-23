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
 * Fixed values and time conversions of the sessions and channels of protocol version
 * {@value PacketCodec#PROTOCOL_VERSION} (REQ-NET-004, REQ-NET-005, REQ-NET-006, REQ-NET-007, REQ-NET-012, REQ-NET-014,
 * ADR-0039, ADR-0103, ADR-0106, ADR-0108, ADR-0110, ADR-0466, ADR-0474).
 */
final class Protocol
{
    /** Interval between two connect requests of a join attempt, in seconds (ADR-0039 section 4). */
    static final double RESEND_INTERVAL = 0.5;
    /** Time without sending to a peer after which an empty {@code DATA} packet is sent, in seconds. */
    static final double KEEPALIVE_INTERVAL = 0.1;
    /**
     * Longest time an accepted client may take to answer its acceptance, in seconds, or the timeout of the server if
     * shorter: its player slot is then free again. A round trip and two repeated requests fit in it (ADR-0466).
     */
    static final double ANSWER_TIMEOUT = 2.0;
    /**
     * Period over which the cookies of the challenges change, in seconds: a cookie is accepted during its period and
     * the next one, so from this time to twice this time after its challenge. Longer than any round trip a game is
     * played with, short enough that a cookie noted down is soon worth nothing (ADR-0474).
     */
    static final double COOKIE_PERIOD = 5.0;
    /**
     * Datagrams an update polls from one transport at most, the others waiting for the next update: the reliable
     * packets that the largest number of players may each send in one update (ADR-0466).
     */
    static final int UPDATE_PACKETS = 2048;
    /** Refusals a server remembers at most, the oldest forgotten first (ADR-0466). */
    static final int REJECTIONS = 256;
    /** Copies of a {@code DISCONNECT} packet sent when a connection ends. */
    static final int DISCONNECT_COPIES = 3;
    /** Smallest connect request answered, in bytes: the lowest maximum payload, larger than every answer. */
    static final int MIN_REQUEST = UdpTransport.LOWEST_MAX_PAYLOAD;
    /** Longest text of a refusal or of a disconnection, in UTF-16 code units, so that an answer fits a request. */
    static final int MAX_TEXT = 128;
    /** Smoothing factor of the round trip and of the byte rates. */
    static final double SMOOTHING = 0.1;
    /** Sent packets over which the loss is measured; a power of two. */
    static final int LOSS_WINDOW = 64;
    /** Shortest time between two copies of a reliable message, in seconds (ADR-0039 section 3). */
    static final double RESEND_RELIABLE_INTERVAL = 0.1;
    /** Reliable messages that may be in flight, from the oldest not acknowledged; a power of two. */
    static final int RELIABLE_WINDOW = 256;
    /** Reliable messages queued at most, in flight included, before {@link DisconnectReason#OVERFLOW}; power of 2. */
    static final int RELIABLE_QUEUE = 1024;
    /** Largest game message written by a codec, in bytes (ADR-0039 section 8, ADR-0109). */
    static final int MAX_MESSAGE_SIZE = 65_536;
    /** Largest reliable message on the channel, in bytes: a game message with its type code (ADR-0109). */
    static final int MAX_RELIABLE_SIZE = MAX_MESSAGE_SIZE + MessageTypes.MAX_CODE_BYTES;
    /** Sequence numbers kept per reliable message: the last packets that carried it; a power of two. */
    static final int COPIES = 8;
    /** Packets carrying reliable messages sent at most to a peer in one update. */
    static final int RELIABLE_PACKETS = 32;
    /** Packets received from a peer without one sent back, after which an empty {@code DATA} packet answers. */
    static final int ACK_PACKETS = 32;
    /** Fragments of a message at most. */
    static final int MAX_FRAGMENTS = 255;
    /** Unreliable streams, by id from {@code 0}. */
    static final int STREAMS = 256;
    /** Unreliable streams of the game, by id from {@code 0}; the last stream is the session's. */
    static final int GAME_STREAMS = 255;
    /** Unreliable stream of the session, carrying the round trips of the players (ADR-0108). */
    static final int SESSION_STREAM = 255;
    /** First byte of a reliable message from which it is a game message; below, a session message kind. */
    static final int SESSION_KINDS = 32;
    /** Interval between two broadcasts of the round trips of the players, in seconds (ADR-0039 section 6). */
    static final double ROUND_TRIP_INTERVAL = 1.0;
    /** Chat messages a player may send in a burst: the capacity of its token bucket (ADR-0039 section 7). */
    static final int CHAT_BURST = 5;
    /** Time to refill one chat message of the token bucket of a player, in seconds (ADR-0039 section 7). */
    static final double CHAT_INTERVAL = 1.0;
    /** Partial unreliable messages kept at most per connection. */
    static final int PARTIALS = 4;
    /** Time a partial unreliable message is kept after its first fragment, in seconds. */
    static final double PARTIAL_LIFETIME = 1.0;
    /** Size of an information request with its padding, in bytes: the lowest maximum payload (ADR-0110). */
    static final int INFO_REQUEST_SIZE = MIN_REQUEST;
    /** Shortest time between two information answers to one address, in seconds (ADR-0110). */
    static final double INFO_INTERVAL = 0.1;
    /** Addresses whose last information answer a server keeps for its rate limit (ADR-0110). */
    static final int INFO_ADDRESSES = 256;
    /** Offset of the protocol version in a connect or information request, frozen for every protocol version. */
    static final int VERSION_OFFSET = PacketHeader.SIZE;
    /** Offset of the nonce in a connect or information request, frozen for every protocol version. */
    static final int NONCE_OFFSET = VERSION_OFFSET + NetWriter.INT_BYTES;
    /** Offset of the sequence in a packet header: after the checksum, the type and the token. */
    static final int SEQUENCE_OFFSET = PacketHeader.CHECKSUM_BYTES + 1 + NetWriter.LONG_BYTES;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Microseconds per second, the unit of a round trip on the wire. */
    private static final double MICROS_PER_SECOND = 1e6;

    /**
     * Converts seconds to nanoseconds.
     *
     * @param seconds The duration in seconds.
     * @return The duration in nanoseconds, rounded.
     */
    static long nanos(double seconds)
    {
        return Math.round(seconds * NANOS_PER_SECOND);
    }

    /**
     * Converts nanoseconds to seconds.
     *
     * @param nanos The duration in nanoseconds.
     * @return The duration in seconds.
     */
    static double seconds(long nanos)
    {
        return nanos / NANOS_PER_SECOND;
    }

    /**
     * Rounds a duration to whole microseconds, the unit of a round trip on the wire.
     *
     * @param seconds The duration, in seconds, not negative.
     * @return The microseconds, at most {@link Integer#MAX_VALUE}.
     */
    static int micros(double seconds)
    {
        return (int) Math.min(Math.round(seconds * MICROS_PER_SECOND), Integer.MAX_VALUE);
    }

    /**
     * Converts whole microseconds to seconds.
     *
     * @param micros The microseconds.
     * @return The seconds.
     */
    static double fromMicros(int micros)
    {
        return micros / MICROS_PER_SECOND;
    }

    /**
     * Checks that a duration elapsed between two times, comparing their difference so that a wrapping time source
     * gives the same result.
     *
     * @param now The current time, in nanoseconds.
     * @param since The time of the start, in nanoseconds.
     * @param duration The duration, in nanoseconds.
     * @return {@code true} if at least {@code duration} elapsed since {@code since}.
     */
    static boolean elapsed(long now, long since, long duration)
    {
        return now - since >= duration;
    }

    /**
     * Private constructor.
     */
    private Protocol()
    {
        throw new UnsupportedOperationException();
    }
}
