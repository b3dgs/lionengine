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
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The client side of {@link PredictionExample}: the player's devices, given to the client world as its input source,
 * and its sprinter, predicted by the same {@link Sprinter} code as the server, which plays the jump sound only outside
 * a replay (REQ-MP-011, ADR-0128).
 */
final class Lane
{
    /** The network id of the sprinter: the first object of the server world. */
    private static final int SPRINTER_ID = 1;
    /** The slot of the running system. */
    private static final int RUN_SLOT = 1000;

    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The player's devices. */
    private final InputState devices = new InputState(Sprinter.bindings());
    /** The jump sounds played. */
    private int sounds;

    /**
     * Creates the lane.
     *
     * @param server The server address.
     * @param transport The transport of the client.
     * @param time The time.
     */
    Lane(NetAddress server, Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = Sprinter.schema((objectId, ownerId) ->
        {
            // The client adds no trait of its own to a sprinter.
        });
        final ClientConfig config = new ClientConfig(server,
                                                     "Sprinter",
                                                     PredictionExample.GAME,
                                                     PredictionExample.VERSION);
        client = new NetworkClient(schema.configure(config), transport, time);
        final World world = new World();
        replica = new ClientWorld(world, client, schema);
        positions = replica.register(BallTraits.POSITION);
        replica.setInputSource(devices);
        world.addSystem(this::run, RUN_SLOT);
    }

    /**
     * Connects to the server.
     */
    void connect()
    {
        client.connect();
    }

    /**
     * Plays the devices for one step and advances them: the space bar tapped when asked, the stick at a value.
     *
     * @param tap {@code true} to tap the space bar in this step.
     * @param stick The horizontal value of the left stick, in {@code [-1, 1]}.
     */
    void play(boolean tap, double stick)
    {
        if (tap)
        {
            devices.press(Key.SPACE);
            devices.release(Key.SPACE);
        }
        devices.setAxis(GamepadAxis.LEFT_X, stick);
        devices.advance();
    }

    /**
     * Runs one step of the client world: the snapshot and the reconciliation of the prediction, the input frame, the
     * world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Returns the position of the sprinter as the client shows it: predicted once it is the player's.
     *
     * @return The horizontal position, in meters, {@code 0} before the sprinter arrives.
     */
    double getX()
    {
        final long sprinter = replica.findObject(SPRINTER_ID);
        double x = 0.0;
        if (sprinter != World.NO_OBJECT)
        {
            x = positions.get(sprinter).getX();
        }
        return x;
    }

    /**
     * Returns the jump sounds played.
     *
     * @return The count.
     */
    int getSounds()
    {
        return sounds;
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

    /**
     * Returns the snaps of the prediction.
     *
     * @return The count.
     */
    int getSnaps()
    {
        return replica.getStats().getSnaps();
    }

    /**
     * Closes the client world and the session.
     */
    void close()
    {
        replica.close();
        client.close();
    }

    /**
     * Moves the predicted sprinter from the client world's input, playing the jump sound outside a replay: the system
     * of the client world, which also runs during a replay.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void run(double stepSeconds)
    {
        final long sprinter = replica.findObject(SPRINTER_ID);
        if (sprinter != World.NO_OBJECT
            && !replica.getProxies().has(sprinter)
            && Sprinter.move(replica.getInput(), positions.get(sprinter), stepSeconds)
            && !replica.isReplaying())
        {
            sounds++;
        }
    }
}
