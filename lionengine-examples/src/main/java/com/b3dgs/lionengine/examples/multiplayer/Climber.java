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

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The guest of {@link PlatformerExample}: an ordinary client, its client world created with the epoch of the host's
 * level, the same {@link Jumper} game code as the host (REQ-MP-011, REQ-MP-015, ADR-0130).
 */
final class Climber implements AutoCloseable
{
    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The game code. */
    private final Jumper game;
    /** The player's devices. */
    private final InputState devices = new InputState(Jumpers.bindings());

    /**
     * Creates the guest and connects it.
     *
     * @param server The address of the host's server.
     * @param epoch The world epoch of the level, which the host sends in its join message.
     * @param transport The transport.
     * @param time The time.
     */
    Climber(NetAddress server, int epoch, Transport transport, NetworkTime time)
    {
        final ClientConfig config = new ClientConfig(server,
                                                     "Guest",
                                                     PlatformerExample.GAME,
                                                     PlatformerExample.VERSION);
        client = new NetworkClient(Jumpers.schema().configure(config), transport, time);
        final World world = new World();
        replica = new ClientWorld(world, client, Jumpers.schema(), epoch);
        game = Jumper.onClient(replica, world, devices);
        client.connect();
    }

    /**
     * Plays the player's devices, then runs one step of the client world.
     *
     * @param stick The left stick.
     * @param jump {@code true} to hold the jump button.
     * @param stepSeconds The step duration, in seconds.
     */
    void step(double stick, boolean jump, double stepSeconds)
    {
        Jumpers.play(devices, stick, jump);
        replica.update(stepSeconds);
    }

    /**
     * Returns the player's id.
     *
     * @return The id given by the server.
     */
    int getPlayerId()
    {
        return client.getPlayerId();
    }

    /**
     * Returns the position of a jumper on this client.
     *
     * @param networkId The network id of the jumper.
     * @return Its position.
     */
    Transformable positionOf(int networkId)
    {
        return game.positionOf(replica.findObject(networkId));
    }

    /**
     * Returns the corrections of the prediction.
     *
     * @return The count.
     */
    int getCorrections()
    {
        return replica.getStats().getCorrections();
    }

    @Override
    public void close()
    {
        replica.close();
        client.close();
    }
}
