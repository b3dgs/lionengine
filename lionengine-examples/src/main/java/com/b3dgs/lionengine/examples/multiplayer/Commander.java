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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A player of {@link OrdersExample}: its client world mirrors every unit as a proxy, interpolated between the
 * snapshots, and it gives its orders as {@link MoveOrder} commands (REQ-MP-008, REQ-MP-009, ADR-0118).
 */
final class Commander
{
    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The orders sent. */
    private int sent;

    /**
     * Creates the commander.
     *
     * @param server The address of the server.
     * @param name The player name.
     * @param transport The transport.
     * @param time The time.
     */
    Commander(NetAddress server, String name, Transport transport, NetworkTime time)
    {
        final ClientConfig config = new ClientConfig(server, name, OrdersExample.GAME, OrdersExample.VERSION);
        client = new NetworkClient(Barracks.schema().configure(config, MoveOrder.TYPE), transport, time);
        replica = new ClientWorld(new World(), client, Barracks.schema());
        positions = replica.register(StandardCodecs.TRANSFORMABLE);
    }

    /**
     * Connects to the server.
     */
    void connect()
    {
        client.connect();
    }

    /**
     * Orders a group of units of this player to a place, where they line up in rows of ten.
     *
     * @param first The first unit of the group, an index among the units of the player.
     * @param count The number of units of the group.
     * @param x The horizontal position of the first unit, in meters.
     * @param y The vertical position of the first unit, in meters.
     */
    void order(int first, int count, double x, double y)
    {
        client.send(MoveOrder.TYPE, new MoveOrder(first, count, x, y));
        sent++;
    }

    /**
     * Runs one step of the client world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Returns the replicated objects this player sees.
     *
     * @return The count.
     */
    int getUnits()
    {
        return replica.getReplicated().getCount();
    }

    /**
     * Returns the position of a unit as this player shows it.
     *
     * @param networkId The network id of the unit.
     * @return The position, {@code null} if this player does not see the unit.
     */
    Transformable positionOf(int networkId)
    {
        final long unit = replica.findObject(networkId);
        Transformable position = null;
        if (unit != World.NO_OBJECT)
        {
            position = positions.get(unit);
        }
        return position;
    }

    /**
     * Tells whether the server accepted this player and did not time out.
     *
     * @return {@code true} while connected.
     */
    boolean isConnected()
    {
        return client.getState() == ConnectionState.CONNECTED;
    }

    /**
     * Returns the orders sent.
     *
     * @return The count.
     */
    int getSent()
    {
        return sent;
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
