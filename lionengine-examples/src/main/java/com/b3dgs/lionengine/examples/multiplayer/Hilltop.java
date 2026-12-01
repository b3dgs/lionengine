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
import com.b3dgs.lionengine.multiplayer.Host;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The host of {@link PlatformerExample}: a {@link Host} holding the server and the host player's own client, the level
 * attached with one world on each side, the same {@link Jumper} game code in both, and a jumper for each player that
 * joins (REQ-MP-014, ADR-0038 section 14, ADR-0130).
 */
final class Hilltop implements AutoCloseable
{
    /** The host. */
    private final Host host;
    /** The game code of the server. */
    private final Jumper server;
    /** The game code of the host player's client. */
    private final Jumper own;
    /** The host player's devices. */
    private final InputState devices = new InputState(Jumpers.bindings());

    /**
     * Creates the host and attaches the level.
     *
     * @param transport The transport of the server, which the other players reach.
     * @param time The time.
     * @param platform The platform, whose multicast lock the host holds while it serves.
     */
    Hilltop(Transport transport, NetworkTime time, Platform platform)
    {
        final ReplicationSchema schema = Jumpers.schema();
        final ServerConfig serverConfig = new ServerConfig("Hilltop",
                                                           PlatformerExample.GAME,
                                                           PlatformerExample.VERSION);
        final ClientConfig hostConfig = new ClientConfig(Host.LOOPBACK_ADDRESS,
                                                         "Host",
                                                         PlatformerExample.GAME,
                                                         PlatformerExample.VERSION);
        host = new Host(schema.configure(serverConfig), schema.configure(hostConfig), transport, time, platform);
        final World serverWorld = new World();
        final World hostWorld = new World();
        host.attach(serverWorld, schema, hostWorld, Jumpers.schema());
        server = Jumper.onServer(host.getServerWorld(), serverWorld);
        own = Jumper.onClient(host.getClientWorld(), hostWorld, devices);
    }

    /**
     * Creates the jumper of a player on the server.
     *
     * @param playerId The player.
     * @param x The horizontal position, in meters.
     * @return The jumper on the server.
     */
    long spawn(int playerId, double x)
    {
        final long jumper = host.getServerWorld().create(Jumpers.TYPE, playerId);
        server.spawn(jumper, x);
        return jumper;
    }

    /**
     * Plays the host player's devices, then runs one step: the server world, then the host's client world.
     *
     * @param stick The left stick.
     * @param jump {@code true} to hold the jump button.
     * @param stepSeconds The step duration, in seconds.
     */
    void step(double stick, boolean jump, double stepSeconds)
    {
        Jumpers.play(devices, stick, jump);
        host.update(stepSeconds);
    }

    /**
     * Returns the host player's id.
     *
     * @return The id of the first player.
     */
    int getPlayerId()
    {
        return host.getPlayerId();
    }

    /**
     * Returns the world epoch of the level, which a guest needs to create its client world.
     *
     * @return The epoch.
     */
    int getEpoch()
    {
        return host.getServerWorld().getEpoch();
    }

    /**
     * Returns the position of a jumper on the server.
     *
     * @param jumper The jumper on the server.
     * @return Its position.
     */
    Transformable onServer(long jumper)
    {
        return server.positionOf(jumper);
    }

    /**
     * Returns the position of a jumper on the host player's client.
     *
     * @param networkId The network id of the jumper.
     * @return Its position.
     */
    Transformable onHost(int networkId)
    {
        return own.positionOf(host.getClientWorld().findObject(networkId));
    }

    /**
     * Returns the corrections of the prediction of the host player's client.
     *
     * @return The count.
     */
    int getCorrections()
    {
        return host.getClientWorld().getCorrections();
    }

    @Override
    public void close()
    {
        host.close();
    }
}
