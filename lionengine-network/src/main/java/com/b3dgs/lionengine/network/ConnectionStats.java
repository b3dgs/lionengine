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
 * Measurements of one connection, read at any time without allocation (REQ-NET-012, ADR-0039 section 10, ADR-0103,
 * ADR-0106).
 *
 * <p>
 * One instance per connection, updated in place by its session: {@link NetworkClient#getStats()} for a client (the
 * current or last connection, reset by {@link NetworkClient#connect()}), {@link NetworkServer#getStats(int)} for each
 * player of a server. Times are measured with the {@link NetworkTime} of the session.
 * </p>
 *
 * <ul>
 * <li>Round trip: from each sent packet newly acknowledged by the peer, the time between its sending and the update
 * that received the acknowledgement; the first measure is taken as it is, the next ones smoothed with a factor of
 * {@code 0.1} ({@code value += 0.1 * (measure - value)}). It includes the time the peer waited before sending its
 * acknowledgement (at most the keepalive interval of 0.1 s without other traffic).</li>
 * <li>Packet loss: among the last 64 packets sent with a sequence number ({@code DATA}, {@code DISCONNECT}), those not
 * newer than the newest acknowledged one are judged, and the ratio of them not acknowledged is the loss; packets
 * still in flight are not judged.</li>
 * <li>Byte rates: the bytes of the datagrams sent to and received from the peer (joining included) over the time since
 * the previous measure, measured by the first update at least 0.1 s (the keepalive interval) after it, so that each
 * measure of a live connection holds its traffic; smoothed like the round trip.</li>
 * <li>Resent messages: each copy of a reliable message sent again because no acknowledgement of it arrived within
 * 0.1 s; a fragment of a large message counts as one message.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public final class ConnectionStats
{
    /** Drop causes, by ordinal. */
    private static final DropCause[] CAUSES = DropCause.values();
    /** Shortest time between two measures of the byte rates, in nanoseconds: the keepalive interval. */
    private static final long RATE_INTERVAL = Protocol.nanos(Protocol.KEEPALIVE_INTERVAL);

    /**
     * Smooths a measured value.
     *
     * @param value The current value.
     * @param measure The new measure.
     * @param first {@code true} if it is the first measure.
     * @return The new value.
     */
    private static double smooth(double value, double measure, boolean first)
    {
        final double smoothed;
        if (first)
        {
            smoothed = measure;
        }
        else
        {
            smoothed = value + Protocol.SMOOTHING * (measure - value);
        }
        return smoothed;
    }

    /** Dropped packets, by cause ordinal. */
    private final int[] drops = new int[CAUSES.length];
    /** Smoothed round trip, in seconds. */
    private double roundTrip;
    /** {@code true} once the round trip was measured. */
    private boolean roundTripMeasured;
    /** Packet loss, in {@code [0, 1]}. */
    private double packetLoss;
    /** Smoothed sent bytes per second. */
    private double sentRate;
    /** Smoothed received bytes per second. */
    private double receivedRate;
    /** {@code true} once the rates were measured. */
    private boolean ratesMeasured;
    /** Bytes sent since the last measure of the rates. */
    private long sentBytes;
    /** Bytes received since the last measure of the rates. */
    private long receivedBytes;
    /** Time of the last measure of the rates, in nanoseconds. */
    private long lastMeasure;
    /** Connect requests sent (client) or received (server). */
    private int attempts;
    /** Copies of reliable messages sent again. */
    private int resent;

    /**
     * Creates empty measurements.
     */
    ConnectionStats()
    {
        super();
    }

    /**
     * Returns the smoothed round trip.
     *
     * @return The round trip, in seconds, {@code 0} before the first acknowledgement.
     */
    public double getRoundTrip()
    {
        return roundTrip;
    }

    /**
     * Returns the packet loss over the last 64 sent packets.
     *
     * @return The ratio of judged packets not acknowledged, in {@code [0, 1]}, {@code 0} before any judgement.
     */
    public double getPacketLoss()
    {
        return packetLoss;
    }

    /**
     * Returns the smoothed rate of sent bytes.
     *
     * @return The bytes per second sent to the peer, {@code 0} before the first measure.
     */
    public double getSentBytesPerSecond()
    {
        return sentRate;
    }

    /**
     * Returns the smoothed rate of received bytes.
     *
     * @return The bytes per second received from the peer, {@code 0} before the first measure.
     */
    public double getReceivedBytesPerSecond()
    {
        return receivedRate;
    }

    /**
     * Returns the packets of this connection dropped for a cause.
     *
     * @param cause The cause (never {@code null}).
     * @return The count since the start of the connection.
     * @throws IllegalArgumentException If {@code cause} is {@code null}.
     */
    public int getDrops(DropCause cause)
    {
        if (cause == null)
        {
            throw new IllegalArgumentException("Missing drop cause");
        }
        return drops[cause.ordinal()];
    }

    /**
     * Returns the connection attempts.
     *
     * @return The connect requests sent by the client (the first, the one that answers the challenge of the server and
     *         each one resent: {@code 2} for a join without loss), or received by the server for this player (the one
     *         accepted and each one repeated).
     */
    public int getConnectionAttempts()
    {
        return attempts;
    }

    /**
     * Returns the reliable messages sent again.
     *
     * @return The copies of reliable messages sent again because they were not acknowledged within 0.1 s, since the
     *         start of the connection; a fragment of a large message counts as one message.
     */
    public int getResentMessages()
    {
        return resent;
    }

    /**
     * Clears every measure, at the start of a connection.
     *
     * @param now The current time, in nanoseconds, the start of the first rate measure.
     */
    void reset(long now)
    {
        for (int i = 0; i < drops.length; i++)
        {
            drops[i] = 0;
        }
        roundTrip = 0.0;
        roundTripMeasured = false;
        packetLoss = 0.0;
        sentRate = 0.0;
        receivedRate = 0.0;
        ratesMeasured = false;
        sentBytes = 0L;
        receivedBytes = 0L;
        lastMeasure = now;
        attempts = 0;
        resent = 0;
    }

    /**
     * Counts a dropped packet.
     *
     * @param cause The cause.
     */
    void drop(DropCause cause)
    {
        drops[cause.ordinal()]++;
    }

    /**
     * Counts a connection attempt.
     */
    void attempt()
    {
        attempts++;
    }

    /**
     * Counts a reliable message sent again.
     */
    void resend()
    {
        resent++;
    }

    /**
     * Counts a sent datagram.
     *
     * @param bytes Its size.
     */
    void sent(int bytes)
    {
        sentBytes += bytes;
    }

    /**
     * Counts a received datagram.
     *
     * @param bytes Its size.
     */
    void received(int bytes)
    {
        receivedBytes += bytes;
    }

    /**
     * Adds a measure of the round trip.
     *
     * @param seconds The round trip of one packet, in seconds.
     */
    void measureRoundTrip(double seconds)
    {
        roundTrip = smooth(roundTrip, seconds, !roundTripMeasured);
        roundTripMeasured = true;
    }

    /**
     * Sets the packet loss.
     *
     * @param loss The loss, in {@code [0, 1]}.
     */
    void setPacketLoss(double loss)
    {
        packetLoss = loss;
    }

    /**
     * Measures the byte rates since the previous measure, called once per update; nothing until the keepalive interval
     * elapsed since the previous measure.
     *
     * @param now The current time, in nanoseconds.
     */
    void measureRates(long now)
    {
        final long elapsed = now - lastMeasure;
        if (elapsed >= RATE_INTERVAL)
        {
            final double seconds = Protocol.seconds(elapsed);
            sentRate = smooth(sentRate, sentBytes / seconds, !ratesMeasured);
            receivedRate = smooth(receivedRate, receivedBytes / seconds, !ratesMeasured);
            ratesMeasured = true;
            sentBytes = 0L;
            receivedBytes = 0L;
            lastMeasure = now;
        }
    }
}
