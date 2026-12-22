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
 * Rate limit of what a player asks of a server: a token bucket, kept as the theoretical time of the next request (the
 * generic cell rate algorithm, equivalent to the bucket), so that it is refilled without being updated (REQ-NET-010,
 * REQ-NET-014, ADR-0109, ADR-0466).
 *
 * <p>
 * Allocates nothing. Runtime thread; not thread-safe.
 * </p>
 */
final class RateLimit
{
    /**
     * Creates the limit of the chat of a player: a burst of {@value Protocol#CHAT_BURST} messages, one given back per
     * {@value Protocol#CHAT_INTERVAL} s.
     *
     * @return The limit.
     */
    static RateLimit ofChat()
    {
        return new RateLimit(Protocol.CHAT_BURST, Protocol.CHAT_INTERVAL);
    }

    /**
     * Creates the limit of the name and property requests of a player.
     *
     * @param burst The requests taken in a row, at least {@code 1}.
     * @param rate The requests given back per second, at least {@code 1}.
     * @return The limit.
     */
    static RateLimit ofRequests(int burst, int rate)
    {
        return new RateLimit(burst, 1.0 / rate);
    }

    /** Time a request costs, in nanoseconds. */
    private final long cost;
    /** Time of a burst of requests, in nanoseconds. */
    private final long capacity;
    /** Theoretical time of the next request, in nanoseconds. */
    private long next;

    /**
     * Creates a limit, its bucket full once {@link #reset(long)}.
     *
     * @param burst The requests taken in a row by a full bucket, at least {@code 1}.
     * @param interval The time to refill one request, in seconds, positive.
     */
    RateLimit(int burst, double interval)
    {
        cost = Protocol.nanos(interval);
        capacity = cost * burst;
    }

    /**
     * Fills the bucket.
     *
     * @param now The current time, in nanoseconds.
     */
    void reset(long now)
    {
        next = now;
    }

    /**
     * Takes a request from the bucket.
     *
     * @param now The time of the request, in nanoseconds.
     * @return {@code true} if taken, {@code false} if it exceeds the rate: the bucket is unchanged.
     */
    boolean take(long now)
    {
        long start = next;
        if (start - now < 0L)
        {
            start = now;
        }
        final boolean taken = start + cost - now <= capacity;
        if (taken)
        {
            next = start + cost;
        }
        return taken;
    }
}
