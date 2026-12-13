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
package com.b3dgs.lionengine.examples.network;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Sends datagrams through transports and measures the round trip over a simulated bad link (REQ-NET-002,
 * REQ-NET-017, ADR-0101).
 *
 * <p>
 * A host and a client share a {@link LoopbackNetwork}, each transport wrapped in a {@link ConditionedTransport}, so
 * that both directions get the latency, jitter and loss of the {@link NetworkConditions}. At each step of
 * {@value #STEPS_PER_SECOND} per second, the client sends a ping holding its number and its sending time, the host
 * polls every datagram and sends each one back to the address it came from, and the client polls the answers and
 * adds up their round trips. The time is a {@link NetworkTime} the run advances itself, so that a run gives the same
 * result for the same conditions, seed included. Over a real network, the same loop runs on
 * {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)} for the host and
 * {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)} for the client, with {@code System::nanoTime}, the client
 * sending to the host's IP literal ({@link NetAddress#parse(String, int)}). Headless; {@link #main(String[])} logs a
 * run on a perfect link and one on a laggy link.
 * </p>
 *
 * @since 11.0.0
 */
public final class PingExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Laggy link: 50 ms each way, 10 ms of jitter, 10 % of datagrams lost, fixed seed. */
    public static final NetworkConditions LAGGY = new NetworkConditions(0.05, 0.01, 0.1, 0.0, 0.0, 42L);
    /** Perfect link: no delay, no loss. */
    public static final NetworkConditions PERFECT = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of a step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Steps of the runs of {@link #main(String[])}: ten seconds. */
    private static final int MAIN_STEPS = 600;
    /** Bytes of a ping: its number and its sending time. */
    private static final int PING_BYTES = Integer.BYTES + Long.BYTES;

    /**
     * Private constructor.
     */
    private PingExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs pings between a host and a client over a loopback network with conditions on both ends.
     *
     * @param steps The steps of the run, a ping sent at each.
     * @param conditions The conditions of both directions (never {@code null}).
     * @return The pings sent, answered, and their mean round trip.
     */
    public static PingResult run(int steps, NetworkConditions conditions)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final NetWriter writer = new NetWriter(PING_BYTES);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        int answered = 0;
        long roundTrips = 0L;
        try (Transport host = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), conditions, time);
             Transport client = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), conditions, time))
        {
            for (int step = 0; step < steps; step++)
            {
                writer.clear();
                writer.writeInt(step);
                writer.writeLong(now[0]);
                client.send(writer, host.getLocalAddress());
                echo(host, reader, writer);
                while (client.poll(reader) != null)
                {
                    reader.readInt();
                    roundTrips += now[0] - reader.readLong();
                    answered++;
                }
                now[0] += STEP_NANOS;
            }
        }
        final double mean;
        if (answered > 0)
        {
            mean = (double) roundTrips / NANOS_PER_SECOND / answered;
        }
        else
        {
            mean = 0.0;
        }
        return new PingResult(steps, answered, mean);
    }

    /**
     * Sends every datagram a host received back to its sender.
     *
     * @param host The host transport.
     * @param reader The reader receiving the datagrams.
     * @param writer The writer of the answers.
     */
    private static void echo(Transport host, NetReader reader, NetWriter writer)
    {
        NetAddress sender = host.poll(reader);
        while (sender != null)
        {
            writer.clear();
            writer.writeInt(reader.readInt());
            writer.writeLong(reader.readLong());
            host.send(writer, sender);
            sender = host.poll(reader);
        }
    }

    /**
     * Runs the example: ten seconds of pings on a perfect link, then on a laggy link.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final PingResult perfect = run(MAIN_STEPS, PERFECT);
        log.log(LogLevel.INFO, "Perfect link, pings sent and answered:", perfect.sent(), perfect.answered());
        log.log(LogLevel.INFO, "Perfect link, mean round trip (s):", perfect.meanRoundTrip());

        final PingResult laggy = run(MAIN_STEPS, LAGGY);
        log.log(LogLevel.INFO, "Laggy link, pings sent and answered:", laggy.sent(), laggy.answered());
        log.log(LogLevel.INFO, "Laggy link, mean round trip (s):", laggy.meanRoundTrip());
    }
}
