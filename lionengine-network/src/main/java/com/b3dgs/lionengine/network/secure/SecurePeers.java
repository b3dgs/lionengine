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
package com.b3dgs.lionengine.network.secure;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.b3dgs.lionengine.network.NetAddress;

/**
 * Clients of a server by their address, bounded. One that used its session keeps its place longer than the longest
 * timeout of a server: when its address is free again, the server has ended its session too. One that did not use it
 * gives its place soon.
 */
final class SecurePeers
{
    /** Clients kept at most. */
    static final int MAX = 256;

    /** Silence after which a client is forgotten, in nanoseconds, over the highest timeout of a server. */
    private static final long FORGET = 70_000_000_000L;
    /** Time after which a client that did not use its session gives its place to another, in nanoseconds. */
    private static final long YIELD = 2_000_000_000L;
    /** Time between two searches of the clients to forget, in nanoseconds. */
    private static final long SEARCH = 1_000_000_000L;

    /** Clients. */
    private final Map<NetAddress, SecurePeer> peers = new HashMap<>();
    /** Time of the last search, in nanoseconds. */
    private long lastSearch;

    /**
     * Creates an empty list.
     *
     * @param now The current time, in nanoseconds.
     */
    SecurePeers(long now)
    {
        lastSearch = now;
    }

    /**
     * Finds a client.
     *
     * @param address Its address.
     * @return The client, or {@code null}.
     */
    SecurePeer find(NetAddress address)
    {
        return peers.get(address);
    }

    /**
     * Checks whether a client may be added, forgetting the oldest one that did not use its session when there is no
     * place left.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code true} if there is a place.
     */
    boolean makeRoom(long now)
    {
        if (peers.size() >= MAX)
        {
            NetAddress oldest = null;
            long longest = YIELD;
            for (final Map.Entry<NetAddress, SecurePeer> entry : peers.entrySet())
            {
                final long silence = entry.getValue().getSilence(now);
                if (!entry.getValue().isConfirmed() && silence >= longest)
                {
                    longest = silence;
                    oldest = entry.getKey();
                }
            }
            peers.remove(oldest);
        }
        return peers.size() < MAX;
    }

    /**
     * Adds a client.
     *
     * @param address Its address.
     * @param now The current time, in nanoseconds.
     * @return The client.
     */
    SecurePeer add(NetAddress address, long now)
    {
        final SecurePeer peer = new SecurePeer();
        peer.touch(now);
        peers.put(address, peer);
        return peer;
    }

    /**
     * Forgets the clients silent for a minute, with their keys.
     *
     * @param now The current time, in nanoseconds.
     */
    void expire(long now)
    {
        if (now - lastSearch >= SEARCH)
        {
            lastSearch = now;
            final Iterator<SecurePeer> iterator = peers.values().iterator();
            while (iterator.hasNext())
            {
                if (iterator.next().getSilence(now) >= FORGET)
                {
                    iterator.remove();
                }
            }
        }
    }

    /**
     * Forgets every client.
     */
    void clear()
    {
        peers.clear();
    }

    /**
     * Returns the count of clients.
     *
     * @return The count.
     */
    int size()
    {
        return peers.size();
    }
}
