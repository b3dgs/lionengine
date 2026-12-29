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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.RandomSource;

/**
 * Transport wrapper simulating a bad network on what another transport receives: latency, jitter, loss, duplication
 * and reordering (REQ-NET-002, REQ-NET-017, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Sending passes through at once; the conditions apply to the received datagrams, so that a datagram sent by a peer
 * that closes at once still arrives. Wrap each end to condition both directions: the round trip is then twice the
 * latency. Typical uses are the headless tests of the sessions over a {@link LoopbackNetwork}, and the debugging of a
 * real game over a {@link UdpTransport}.
 * </p>
 *
 * <p>
 * Each {@link #poll(NetReader)} reads the time once, then takes the datagrams the wrapped transport received, at most
 * 2,048, in its order, and draws for each, from a {@link RandomSource} seeded with {@link NetworkConditions#seed()}, in
 * this order:
 * </p>
 * <ol>
 * <li>loss: the datagram is dropped when a value drawn in {@code [0, 1)} is below {@code loss}, and nothing else is
 * drawn for it;</li>
 * <li>delay: {@code latency + jitter * (2u - 1)} for a value {@code u} drawn in {@code [0, 1)}, so uniform in
 * {@code [latency - jitter, latency + jitter]}, at least {@code 0}, counted from the poll that took it;</li>
 * <li>reordering: when a value drawn is below {@code reordering}, the datagram is held and released just after the
 * next datagram that is not held, or, if none comes, one {@code latency + jitter} after its own delay;</li>
 * <li>duplication: when a value drawn is below {@code duplication}, a copy follows the datagram, with a delay of its
 * own drawn last.</li>
 * </ol>
 *
 * <p>
 * Jitter alone never reorders: a datagram that is not held is released no earlier than the one taken before it. A
 * datagram is returned by the first poll at or after its release time, one per call, in release order. The same
 * conditions applied to the same datagrams with the same sequence of times give the same result, on every platform.
 * </p>
 *
 * <p>
 * The wrapper owns the wrapped transport: {@link #close()} closes it, and the datagrams still delayed are discarded.
 * The address, maximum payload and counters are those of the wrapped transport. Allocation: the delayed datagrams are
 * pooled, so that in steady state polling allocates nothing. Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ConditionedTransport implements Transport
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;

    /**
     * Returns the later of two times, compared by difference so that they may wrap.
     *
     * @param a The first time, in nanoseconds.
     * @param b The second time, in nanoseconds.
     * @return The later time.
     */
    private static long later(long a, long b)
    {
        final long later;
        if (a - b >= 0L)
        {
            later = a;
        }
        else
        {
            later = b;
        }
        return later;
    }

    /** Datagrams waiting for their release, in release order. */
    private final Deque<Datagram> waiting = new ArrayDeque<>();
    /** Datagrams held for reordering, in arrival order. */
    private final List<Datagram> held = new ArrayList<>();
    /** Wrapped transport, owned. */
    private final Transport transport;
    /** Conditions applied. */
    private final NetworkConditions conditions;
    /** Time source. */
    private final Clock time;
    /** Random source of the conditions. */
    private final RandomSource random;
    /** Reader receiving the datagrams of the wrapped transport. */
    private final NetReader scratch;
    /** Pool of the delayed datagrams. */
    private final DatagramPool pool;
    /** Extra delay of a held datagram when no other one comes, in nanoseconds. */
    private final long holdNanos;
    /** Release time of the last datagram queued, in nanoseconds. */
    private long lastRelease;
    /** Closed flag. */
    private boolean closed;

    /**
     * Wraps a transport.
     *
     * @param transport The transport to wrap (never {@code null}), open; owned by the wrapper from now on.
     * @param conditions The conditions (never {@code null}).
     * @param time The time source (never {@code null}), read once at creation and once per poll.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ConditionedTransport(Transport transport, NetworkConditions conditions, Clock time)
    {
        Checks.notNull(transport, "Transport");
        Checks.notNull(conditions, "Conditions");
        Checks.notNull(time, "Time");
        this.transport = transport;
        this.conditions = conditions;
        this.time = time;
        random = new RandomSource(conditions.seed());
        scratch = new NetReader(transport.getMaxPayload());
        pool = new DatagramPool(transport.getMaxPayload());
        holdNanos = Math.round((conditions.latency() + conditions.jitter()) * NANOS_PER_SECOND);
        lastRelease = time.nanoTime();
    }

    /**
     * Takes the datagrams the wrapped transport received, at most those of an update, and applies the conditions to
     * each.
     *
     * @param now The current time, in nanoseconds.
     */
    private void take(long now)
    {
        NetAddress sender = transport.poll(scratch);
        for (int taken = 1; sender != null; taken++)
        {
            condition(sender, now);
            sender = null;
            if (taken < Protocol.UPDATE_PACKETS)
            {
                sender = transport.poll(scratch);
            }
        }
    }

    /**
     * Applies the conditions to the datagram in the scratch reader.
     *
     * @param sender Its sender.
     * @param now The current time, in nanoseconds.
     */
    private void condition(NetAddress sender, long now)
    {
        if (random.nextDouble() >= conditions.loss())
        {
            final Datagram datagram = pool.obtain(scratch.getBuffer(), scratch.getSize(), sender);
            datagram.setRelease(now + delay());
            final boolean reorder = random.nextDouble() < conditions.reordering();
            final boolean duplicate = random.nextDouble() < conditions.duplication();
            if (reorder)
            {
                datagram.setDeadline(datagram.getRelease() + holdNanos);
                held.add(datagram);
            }
            else
            {
                queue(datagram);
            }
            if (duplicate)
            {
                final Datagram copy = pool.copy(datagram);
                copy.setRelease(now + delay());
                queue(copy);
            }
        }
    }

    /**
     * Draws a delay.
     *
     * @return The delay, in nanoseconds, at least {@code 0}.
     */
    private long delay()
    {
        final double delay = conditions.latency() + conditions.jitter() * (2.0 * random.nextDouble() - 1.0);
        return Math.round(Math.max(0.0, delay) * NANOS_PER_SECOND);
    }

    /**
     * Queues a datagram that is not held, no earlier than the last one, then the held datagrams just after it.
     *
     * @param datagram The datagram, its release time drawn.
     */
    private void queue(Datagram datagram)
    {
        lastRelease = later(datagram.getRelease(), lastRelease);
        datagram.setRelease(lastRelease);
        waiting.addLast(datagram);
        final int count = held.size();
        for (int i = 0; i < count; i++)
        {
            final Datagram next = held.get(i);
            next.setRelease(lastRelease);
            waiting.addLast(next);
        }
        held.clear();
    }

    /**
     * Queues the held datagrams whose deadline passed with no datagram after them.
     *
     * @param now The current time, in nanoseconds.
     */
    private void expire(long now)
    {
        int i = 0;
        while (i < held.size())
        {
            final Datagram next = held.get(i);
            if (now - next.getDeadline() >= 0L)
            {
                held.remove(i);
                lastRelease = later(next.getDeadline(), lastRelease);
                next.setRelease(lastRelease);
                waiting.addLast(next);
            }
            else
            {
                i++;
            }
        }
    }

    /**
     * Gives every waiting and held datagram back to the pool.
     */
    private void discard()
    {
        Datagram next = waiting.pollFirst();
        while (next != null)
        {
            pool.recycle(next);
            next = waiting.pollFirst();
        }
        final int count = held.size();
        for (int i = 0; i < count; i++)
        {
            pool.recycle(held.get(i));
        }
        held.clear();
    }

    /**
     * Sends through the wrapped transport, at once.
     *
     * @param datagram The writer holding the datagram (never {@code null}); unchanged.
     * @param target The destination (never {@code null}), its port not {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}, the target port is {@code 0}, or the datagram is
     *             larger than {@link #getMaxPayload()}.
     * @throws IllegalStateException If the transport is closed.
     */
    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        TransportChecks.checkSend(datagram, target, transport.getMaxPayload(), closed);
        transport.send(datagram, target);
    }

    @Override
    public void sendInformation(NetWriter datagram, NetAddress target)
    {
        TransportChecks.checkSend(datagram, target, transport.getMaxPayload(), closed);
        transport.sendInformation(datagram, target);
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        TransportChecks.checkPoll(into, transport.getMaxPayload(), closed);
        final long now = time.nanoTime();
        take(now);
        expire(now);
        NetAddress sender = null;
        final Datagram next = waiting.peekFirst();
        if (next != null && now - next.getRelease() >= 0L)
        {
            waiting.pollFirst();
            sender = next.load(into);
            pool.recycle(next);
        }
        return sender;
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return transport.getLocalAddress();
    }

    @Override
    public int getMaxPayload()
    {
        return transport.getMaxPayload();
    }

    @Override
    public int getOversizedDrops()
    {
        return transport.getOversizedDrops();
    }

    @Override
    public int getSendFailures()
    {
        return transport.getSendFailures();
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            discard();
            transport.close();
        }
    }
}
