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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Finds servers and reads their information before joining one: on the local network by broadcast, or at known
 * addresses (REQ-NET-013, ADR-0039 section 11, ADR-0110).
 *
 * <p>
 * A search lasts {@value #DEFAULT_DURATION} s by default ({@link #start()}), or a duration in
 * [{@value #LOWEST_DURATION}, {@value #HIGHEST_DURATION}] s ({@link #start(double)}); its targets are added while it
 * runs: {@link #broadcast(int)} asks every server of the local network listening on a port, through the IPv4
 * broadcast address {@code 255.255.255.255}, and {@link #query(NetAddress)} asks one server at a known address ("ping
 * a server", or a subnet broadcast address such as {@code 192.168.1.255}), at most {@value #MAX_TARGETS} targets.
 * Each target receives an information request at once, padded to 512 bytes so that no answer is larger, then again
 * every 0.5 s until the end of the search. The
 * answers carrying the random nonce of the search are kept per address in {@link #getServers()}, a later answer of an
 * address replacing its earlier one at the same place, at most {@value #MAX_SERVERS} servers; each holds the
 * {@link ServerInfo} of its server and the round trip of its request. A new search clears them; they stay readable
 * after the end until then.
 * </p>
 *
 * <p>
 * Transport: {@link UdpTransport#openBroadcast()} over a real network, the only UDP transport allowed to send to a
 * broadcast address; a transport of a {@link LoopbackNetwork} finds the server of that network. The discovery owns its
 * transport and closes it with {@link #close()}. Broadcast is IPv4 only and goes out through the interface the system
 * chooses for {@code 255.255.255.255}; a device with several networks queries the broadcast address of each subnet
 * itself. On Android, the server's device receives broadcasts only while it holds the Wi-Fi multicast lock of its
 * platform; the discovering device needs nothing beyond {@code android.permission.INTERNET}.
 * </p>
 *
 * <p>
 * Driving: the game calls {@link #update()} once per step on the runtime thread while it wants the results; it polls
 * the transport, keeps the answers (at most 2,048 packets per update, the others waiting for the next one), ends the
 * search once its duration elapsed, otherwise sends the requests due. Nothing blocks and no thread is started. Received
 * packets that are not an answer to the running search are dropped and counted ({@link #getDrops(DropCause)}). Each
 * answer kept creates its {@link ServerInfo}; an idle discovery allocates nothing. Time comes from the
 * {@link NetworkTime} given at construction. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class Discovery implements AutoCloseable
{
    /** Default duration of a search, in seconds (ADR-0039 section 11). */
    public static final double DEFAULT_DURATION = 1.0;
    /** Shortest duration of a search, in seconds. */
    public static final double LOWEST_DURATION = 0.1;
    /** Longest duration of a search, in seconds. */
    public static final double HIGHEST_DURATION = 10.0;
    /** Servers kept at most by a search. */
    public static final int MAX_SERVERS = 256;
    /** Targets of a search at most, broadcast addresses included. */
    public static final int MAX_TARGETS = 64;

    /**
     * Requests of a search at most: one per target added, and one per resending to every target, at most 20 in the
     * longest search.
     */
    static final int REQUESTS = MAX_TARGETS + (int) (HIGHEST_DURATION / Protocol.RESEND_INTERVAL);

    /** Interval between two requests to a target, in nanoseconds: the one of a join attempt. */
    private static final long RESEND = Protocol.nanos(Protocol.RESEND_INTERVAL);
    /** Error message of a missing argument. */
    private static final String ERROR_NULL = "Missing argument";

    /** Targets of the search. */
    private final List<NetAddress> targets = new ArrayList<>();
    /** Servers found, in the order of their first answer. */
    private final List<ServerInfo> found = new ArrayList<>();
    /** Read-only view of {@link #found}. */
    private final List<ServerInfo> servers = Collections.unmodifiableList(found);
    /** Sending time of the requests of the search, by sequence, in nanoseconds. */
    private final long[] sent = new long[REQUESTS];
    /** Dropped packets, by cause ordinal. */
    private final int[] drops = new int[DropCause.values().length];
    /** Buffers of the packets. */
    private final PacketBuffers buffers = new PacketBuffers();
    /** Holder of a received answer. */
    private final InfoPacket packet = new InfoPacket();
    /** Transport. */
    private final Transport transport;
    /** Time source. */
    private final NetworkTime time;
    /** Source of the nonces. */
    private final TokenSource tokens;
    /** Nonce of the search. */
    private long nonce;
    /** Start of the search, in nanoseconds. */
    private long start;
    /** Duration of the search, in nanoseconds. */
    private long duration;
    /** Time of the last requests sent to every target, in nanoseconds. */
    private long lastRound;
    /** Requests sent in the search, the sequence of the next one: a target added or a resending to every target. */
    private int sentCount;
    /** {@code true} while a search runs. */
    private boolean searching;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a discovery, idle, with nonces from {@link java.security.SecureRandom}.
     *
     * @param transport The transport (never {@code null}), owned by the discovery from now on: usually
     *            {@link UdpTransport#openBroadcast()}.
     * @param time The time source (never {@code null}), for example {@code System::nanoTime}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public Discovery(Transport transport, NetworkTime time)
    {
        this(transport, time, TokenSource.secure());
    }

    /**
     * Creates a discovery with a source of nonces, for the tests of this package.
     *
     * @param transport The transport (never {@code null}), owned by the discovery from now on.
     * @param time The time source (never {@code null}).
     * @param tokens The source of the nonces (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    Discovery(Transport transport, NetworkTime time, TokenSource tokens)
    {
        if (transport == null || time == null || tokens == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        this.transport = transport;
        this.time = time;
        this.tokens = tokens;
    }

    /**
     * Starts a search of {@value #DEFAULT_DURATION} s, without target yet: clears the servers found and draws a new
     * nonce, so that the answers to an earlier search are dropped; a running search ends.
     *
     * @throws IllegalStateException If closed.
     */
    public void start()
    {
        start(DEFAULT_DURATION);
    }

    /**
     * Starts a search, without target yet: clears the servers found and draws a new nonce, so that the answers to an
     * earlier search are dropped; a running search ends.
     *
     * @param seconds The duration, in [{@value #LOWEST_DURATION}, {@value #HIGHEST_DURATION}] s.
     * @throws IllegalArgumentException If the duration is out of range.
     * @throws IllegalStateException If closed.
     */
    public void start(double seconds)
    {
        checkOpen();
        if (Double.isNaN(seconds) || seconds < LOWEST_DURATION || seconds > HIGHEST_DURATION)
        {
            throw new IllegalArgumentException("Duration out of [0.1, 10] s: " + seconds);
        }
        found.clear();
        targets.clear();
        sentCount = 0;
        nonce = drawNonce();
        start = time.nanoTime();
        lastRound = start;
        duration = Protocol.nanos(seconds);
        searching = true;
    }

    /**
     * Adds the servers of the local network listening on a port to the running search: sends a request to the IPv4
     * broadcast address {@code 255.255.255.255} at this port at once, then every 0.5 s until the end of the search.
     * Nothing if this target was already added.
     *
     * @param port The port of the servers, in [{@value UdpTransport#LOWEST_PORT}, {@value UdpTransport#HIGHEST_PORT}],
     *            usually {@link UdpTransport#DEFAULT_PORT}.
     * @throws IllegalArgumentException If the port is out of range.
     * @throws IllegalStateException If closed, no search runs, or the search has {@value #MAX_TARGETS} targets.
     */
    public void broadcast(int port)
    {
        if (port < UdpTransport.LOWEST_PORT || port > UdpTransport.HIGHEST_PORT)
        {
            throw new IllegalArgumentException("Port out of [1024, 65535]: " + port);
        }
        query(NetAddress.BROADCAST.withPort(port));
    }

    /**
     * Adds a server at a known address to the running search: sends a request to it at once, then every 0.5 s until
     * the end of the search. Nothing if this target was already added.
     *
     * @param server The address of the server (never {@code null}), its port not {@code 0}; a subnet broadcast
     *            address asks every server of that subnet, with a transport allowed to broadcast.
     * @throws IllegalArgumentException If {@code server} is {@code null} or its port is {@code 0}.
     * @throws IllegalStateException If closed, no search runs, or the search has {@value #MAX_TARGETS} targets.
     */
    public void query(NetAddress server)
    {
        checkOpen();
        if (server == null || server.getPort() == UdpTransport.EPHEMERAL_PORT)
        {
            throw new IllegalArgumentException("Missing server address, or port 0: " + server);
        }
        if (!searching)
        {
            throw new IllegalStateException("No search running");
        }
        if (!isTarget(server))
        {
            if (targets.size() == MAX_TARGETS)
            {
                throw new IllegalStateException("Search with 64 targets already");
            }
            targets.add(server);
            send(server, stamp(time.nanoTime()));
        }
    }

    /**
     * Polls the transport and keeps the answers to the running search, then ends the search once its duration
     * elapsed, otherwise sends the requests due. Once per step, on the runtime thread.
     *
     * @throws IllegalStateException If closed.
     * @throws NetworkException If the socket fails while receiving.
     */
    public void update()
    {
        checkOpen();
        final long now = time.nanoTime();
        NetAddress sender = transport.poll(buffers.getReader());
        for (int polled = 1; sender != null; polled++)
        {
            receive(sender, now);
            sender = null;
            if (polled < Protocol.UPDATE_PACKETS)
            {
                sender = transport.poll(buffers.getReader());
            }
        }
        if (searching)
        {
            if (Protocol.elapsed(now, start, duration))
            {
                searching = false;
            }
            else if (Protocol.elapsed(now, lastRound, RESEND))
            {
                lastRound = now;
                resend(now);
            }
        }
    }

    /**
     * Tells whether a search runs.
     *
     * @return {@code true} from {@link #start(double)} until an update after its duration.
     */
    public boolean isSearching()
    {
        return searching;
    }

    /**
     * Returns the servers found by the running or last search.
     *
     * @return The servers, a read-only view in the order of their first answer, updated in place by
     *         {@link #update()} and cleared by {@link #start(double)}.
     */
    public List<ServerInfo> getServers()
    {
        return servers;
    }

    /**
     * Returns the received packets that were dropped.
     *
     * @param cause The cause (never {@code null}).
     * @return The count since the creation: an answer to an earlier search, to another discovery or to a request
     *         never sent ({@link DropCause#TOKEN}), a packet that is not an answer or arrives when no search runs
     *         ({@link DropCause#UNEXPECTED}), an answer beyond {@value #MAX_SERVERS} servers ({@link DropCause#LIMIT}),
     *         and the checks of every packet.
     * @throws IllegalArgumentException If {@code cause} is {@code null}.
     */
    public int getDrops(DropCause cause)
    {
        if (cause == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        return drops[cause.ordinal()];
    }

    /**
     * Ends the search and closes the transport. Idempotent.
     *
     * @throws NetworkException If the transport cannot be closed; the discovery is closed all the same.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            searching = false;
            transport.close();
        }
    }

    /**
     * Processes a received datagram.
     *
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void receive(NetAddress sender, long now)
    {
        DropCause cause = buffers.open();
        if (cause == null)
        {
            cause = process(sender, now);
        }
        if (cause != null)
        {
            drops[cause.ordinal()]++;
        }
    }

    /**
     * Processes an opened packet: an answer to the running search.
     *
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if kept, otherwise the cause of its drop.
     */
    private DropCause process(NetAddress sender, long now)
    {
        final PacketHeader header = buffers.getHeader();
        DropCause cause;
        if (!searching || header.getType() != PacketType.INFO_RESPONSE)
        {
            cause = DropCause.UNEXPECTED;
        }
        else if (header.getToken() != 0L)
        {
            cause = DropCause.TOKEN;
        }
        else
        {
            cause = packet.readResponse(buffers.getReader());
            if (cause == null)
            {
                cause = keep(sender, header.getAck(), now);
            }
        }
        return cause;
    }

    /**
     * Keeps an answer read in {@link #packet}, if it answers a request of the search.
     *
     * @param sender Its sender.
     * @param ack The sequence of the request it answers.
     * @param now The current time, in nanoseconds.
     * @return {@code null} if kept, otherwise the cause of its drop.
     */
    private DropCause keep(NetAddress sender, int ack, long now)
    {
        DropCause cause = null;
        if (packet.getNonce() != nonce || ack >= sentCount)
        {
            cause = DropCause.TOKEN;
        }
        else
        {
            final ServerInfo info = new ServerInfo(sender, packet, Protocol.seconds(now - sent[ack]));
            final int index = indexOf(sender);
            if (index >= 0)
            {
                found.set(index, info);
            }
            else if (found.size() < MAX_SERVERS)
            {
                found.add(info);
            }
            else
            {
                cause = DropCause.LIMIT;
            }
        }
        return cause;
    }

    /**
     * Checks whether an address is a target of the search.
     *
     * @param address The address.
     * @return {@code true} if already added.
     */
    private boolean isTarget(NetAddress address)
    {
        boolean target = false;
        for (int i = 0; !target && i < targets.size(); i++)
        {
            target = targets.get(i).equals(address);
        }
        return target;
    }

    /**
     * Finds a server by address.
     *
     * @param address The address.
     * @return Its index, or {@code -1} if not found yet.
     */
    private int indexOf(NetAddress address)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < found.size(); i++)
        {
            if (found.get(i).getAddress().equals(address))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Sends a request to every target.
     *
     * @param now The current time, in nanoseconds.
     */
    private void resend(long now)
    {
        if (!targets.isEmpty())
        {
            final int sequence = stamp(now);
            for (int i = 0; i < targets.size(); i++)
            {
                send(targets.get(i), sequence);
            }
        }
    }

    /**
     * Records the sending time of a new request.
     *
     * @param now The current time, in nanoseconds.
     * @return The sequence of the request.
     */
    private int stamp(long now)
    {
        final int sequence = sentCount;
        sent[sequence] = now;
        sentCount++;
        return sequence;
    }

    /**
     * Sends a request.
     *
     * @param target The target.
     * @param sequence The sequence of the request.
     */
    private void send(NetAddress target, int sequence)
    {
        final NetWriter writer = buffers.begin(PacketType.INFO_REQUEST, 0L, sequence, AckWindow.INITIAL_ACK, 0);
        InfoPacket.writeRequest(writer, nonce);
        buffers.seal();
        transport.send(writer, target);
    }

    /**
     * Draws a nonce, not {@code 0}.
     *
     * @return The nonce.
     */
    private long drawNonce()
    {
        long value = tokens.nextLong();
        while (value == 0L)
        {
            value = tokens.nextLong();
        }
        return value;
    }

    /**
     * Checks that the discovery is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Discovery closed");
        }
    }
}
