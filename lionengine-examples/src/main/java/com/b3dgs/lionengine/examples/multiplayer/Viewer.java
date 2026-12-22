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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The client side of {@link RelevanceExample}: the proxies of the balls its view holds, and the minimaps of the whole
 * field (REQ-MP-006, REQ-MP-012, ADR-0115).
 */
final class Viewer
{
    /** Number of counters. */
    private static final int COUNTER_COUNT = 3;

    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The proxies. */
    private final Query proxies;
    /** The proxies created by the factory, then the minimaps received, then the balls of the last minimap. */
    private final int[] counters = new int[COUNTER_COUNT];

    /**
     * Creates the viewer.
     *
     * @param server The address of the server.
     * @param transport The transport of the viewer.
     * @param time The time.
     */
    Viewer(NetAddress server, Transport transport, NetworkTime time)
    {
        final int[] counts = counters;
        final ReplicationSchema schema = BallTraits.schema((objectId, ownerId) -> counts[0]++);
        final ClientConfig config = new ClientConfig(server,
                                                     "Viewer",
                                                     RelevanceExample.GAME,
                                                     RelevanceExample.VERSION);
        client = new NetworkClient(schema.configure(config, Minimap.TYPE), transport, time);
        client.addMessageListener(Minimap.TYPE, (senderId, minimap) ->
        {
            counts[1]++;
            counts[2] = minimap.total();
        });
        final World world = new World();
        replica = new ClientWorld(world, client, schema);
        positions = replica.register(BallTraits.POSITION);
        replica.register(BallTraits.VELOCITY);
        proxies = world.createQuery(replica.getReplicated());
    }

    /**
     * Connects to the server.
     */
    void connect()
    {
        client.connect();
    }

    /**
     * Runs one step.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Tells whether every proxy holds exactly the position of its ball, and the viewer holds every ball.
     *
     * @param field The server side.
     * @return {@code true} if so.
     */
    boolean matches(Field field)
    {
        boolean matches = proxies.getCount() == field.getBalls();
        for (int i = 0; matches && i < proxies.getCount(); i++)
        {
            final long proxy = proxies.getId(i);
            final Transformable position = positions.get(proxy);
            matches = field.isAt(replica.getReplicated().get(proxy).getNetworkId(), position.getX(), position.getY());
        }
        return matches;
    }

    /**
     * Returns the player id.
     *
     * @return The id given by the server.
     */
    int getPlayerId()
    {
        return client.getPlayerId();
    }

    /**
     * Returns the proxies.
     *
     * @return The count.
     */
    int getProxies()
    {
        return proxies.getCount();
    }

    /**
     * Returns the proxies the factory created.
     *
     * @return The count.
     */
    int getCreated()
    {
        return counters[0];
    }

    /**
     * Returns the minimaps received.
     *
     * @return The count.
     */
    int getMinimaps()
    {
        return counters[1];
    }

    /**
     * Returns the balls of the last minimap.
     *
     * @return The count.
     */
    int getMinimapBalls()
    {
        return counters[2];
    }

    /**
     * Returns the deltas dropped for lack of baseline.
     *
     * @return The count.
     */
    int getDropped()
    {
        return replica.getStats().getDroppedSnapshots();
    }

    /**
     * Closes the client world and the session.
     */
    void close()
    {
        replica.close();
        client.close();
    }
}
