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
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The client side of {@link ReplicationExample}: a session, its world of proxies and the {@link ClientWorld} that
 * applies the snapshots. Its {@link MovementSystem} excludes the proxies, which only the snapshots move.
 */
final class Guest
{
    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The replicated balls. */
    private final Query proxies;
    /** The proxies created by the factory, in its only element. */
    private final int[] created;

    /**
     * Creates the guest: the session with the schema of the client, the world and its systems.
     *
     * @param server The address of the server.
     * @param transport The transport of the session.
     * @param time The time of the session.
     */
    Guest(NetAddress server, Transport transport, NetworkTime time)
    {
        final int[] counter = new int[1];
        final ReplicationSchema schema = BallTraits.schema((objectId, ownerId) -> counter[0]++);
        created = counter;
        final ClientConfig config = new ClientConfig(server,
                                                     "Guest",
                                                     ReplicationExample.GAME,
                                                     ReplicationExample.VERSION);
        client = new NetworkClient(schema.configure(config), transport, time);
        final World world = new World();
        replica = new ClientWorld(world, client, schema);
        positions = replica.register(BallTraits.POSITION);
        final TraitStorage<Movable> velocities = replica.register(BallTraits.VELOCITY);
        final TraitStorage<?>[] excluded =
        {
            replica.getProxies()
        };
        world.addSystem(new MovementSystem(world, positions, velocities, excluded), MovementSystem.SLOT);
        proxies = world.createQuery(replica.getReplicated());
    }

    /**
     * Starts joining the server.
     */
    void connect()
    {
        client.connect();
    }

    /**
     * Runs one step of the client world.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Tells whether every proxy holds exactly the position of its ball on the server.
     *
     * @param arena The server side.
     * @return {@code true} if every proxy matches.
     */
    boolean matches(Arena arena)
    {
        boolean matches = proxies.getCount() == arena.getBalls();
        for (int i = 0; matches && i < proxies.getCount(); i++)
        {
            final long proxy = proxies.getId(i);
            final Transformable position = positions.get(proxy);
            final int networkId = replica.getReplicated().get(proxy).getNetworkId();
            matches = arena.isAt(networkId, position.getX(), position.getY());
        }
        return matches;
    }

    /**
     * Returns the player id given by the server.
     *
     * @return The player id, {@code 0} before the acceptance.
     */
    int getPlayerId()
    {
        return client.getPlayerId();
    }

    /**
     * Returns the number of proxies.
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
        return created[0];
    }

    /**
     * Returns the server tick of the last snapshot applied.
     *
     * @return The tick.
     */
    int getSnapshotTick()
    {
        return replica.getSnapshotTick();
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
