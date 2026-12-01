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
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The client side of {@link NetworkInputExample}: the player's devices, given to the client world as its input
 * source, its car as a proxy, and the home orders it sends (REQ-MP-009, ADR-0117).
 *
 * <p>
 * The device state stands for the player's keyboard and gamepad: an adapter would press and release its codes and set
 * its axes; here the run does. The game advances it once per step before the client world's update, as the loop of a
 * local game does.
 * </p>
 */
final class Cockpit
{
    /** The network id of the car: the first object of the server world. */
    private static final int CAR_ID = 1;

    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The player's devices. */
    private final InputState devices = new InputState(Driver.bindings());

    /**
     * Creates the cockpit.
     *
     * @param server The server address.
     * @param transport The transport of the client.
     * @param time The time.
     */
    Cockpit(NetAddress server, Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = Driver.schema((objectId, ownerId) ->
        {
            // The client adds no trait of its own to a car.
        });
        final ClientConfig config = new ClientConfig(server,
                                                     "Driver",
                                                     NetworkInputExample.GAME,
                                                     NetworkInputExample.VERSION);
        client = new NetworkClient(schema.configure(config, HomeOrder.TYPE), transport, time);
        replica = new ClientWorld(new World(), client, schema);
        positions = replica.register(BallTraits.POSITION);
        replica.setInputSource(devices);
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
     * @return The device state of the step.
     */
    InputState play(boolean tap, double stick)
    {
        if (tap)
        {
            devices.press(Key.SPACE);
            devices.release(Key.SPACE);
        }
        devices.setAxis(GamepadAxis.LEFT_X, stick);
        devices.advance();
        return devices;
    }

    /**
     * Runs one step of the client world: the snapshot, the input frame, the world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Orders the car back to a position.
     *
     * @param x The position, in meters.
     */
    void order(double x)
    {
        client.send(HomeOrder.TYPE, new HomeOrder(x));
    }

    /**
     * Returns the input frame sent at the last update.
     *
     * @return The frame, of {@link InputFrame#NO_TICK} before the client tick starts.
     */
    InputFrame getFrame()
    {
        return replica.getFrame();
    }

    /**
     * Returns the position of the car as the last snapshot gave it.
     *
     * @return The horizontal position, in meters, {@link Double#NaN} before the car arrives.
     */
    double getX()
    {
        final long proxy = replica.findObject(CAR_ID);
        double x = Double.NaN;
        if (proxy != World.NO_OBJECT)
        {
            x = positions.get(proxy).getX();
        }
        return x;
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
