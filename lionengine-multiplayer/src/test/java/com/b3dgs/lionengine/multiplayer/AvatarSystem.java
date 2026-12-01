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
package com.b3dgs.lionengine.multiplayer;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A game system of the prediction tests, run the same on the server and on a client: each crate owned by a player
 * moves with the input of its owner (the stick and the toggle steer it, a jump tap lifts it by one meter), and the
 * position of each tick is recorded; on the client the proxies are excluded and an effect is counted at each jump only
 * outside a replay, as a game plays a sound (REQ-MP-011, ADR-0128).
 */
final class AvatarSystem implements GameSystem
{
    /** Speed of the steering, in meters per tick. */
    static final double SPEED = 0.1;
    /** The push of the server, in meters. */
    static final double PUSH = 1.0;

    /**
     * The side the system runs on.
     */
    interface Host
    {
        /**
         * Returns the input of a player.
         *
         * @param playerId The player.
         * @return Its input.
         */
        InputState inputOf(int playerId);

        /**
         * Returns the tick being run.
         *
         * @return The tick.
         */
        int getTick();

        /**
         * Tells whether a replay is running.
         *
         * @return {@code true} during a replay.
         */
        boolean isReplaying();
    }

    /** The side. */
    private final Side side;
    /** The host. */
    private final Host host;
    /** The proxies excluded, {@code null} on the server. */
    private final TraitStorage<NetProxy> excluded;
    /** The horizontal position of the crates at each tick, the last one recorded. */
    private final Map<Integer, Double> positions = new HashMap<>();
    /** The ticks run during a replay, in order. */
    private final StringBuilder replayed = new StringBuilder();
    /** The jumps outside a replay. */
    private int effects;
    /** The world updates during a replay. */
    private int replays;
    /** The tick at which the crates are pushed, {@code -1} for none. */
    private int pushTick = -1;
    /** {@code true} to record the positions and the replayed ticks, which allocates. */
    private boolean recording = true;

    /**
     * Creates the system of the server.
     *
     * @param side The server side.
     * @param host The server world.
     */
    AvatarSystem(Side side, Host host)
    {
        this(side, host, null);
    }

    /**
     * Creates the system of a side.
     *
     * @param side The side.
     * @param host The world of the side.
     * @param excluded The proxies excluded, {@code null} on the server.
     */
    AvatarSystem(Side side, Host host, TraitStorage<NetProxy> excluded)
    {
        this.side = side;
        this.host = host;
        this.excluded = excluded;
    }

    /**
     * Creates the system of the server of a rig and adds it to its world.
     *
     * @param server The server.
     * @return The system.
     */
    static AvatarSystem server(ReplicationRig.ServerSide server)
    {
        final AvatarSystem system = new AvatarSystem(server, new Host()
        {
            @Override
            public InputState inputOf(int playerId)
            {
                return server.replica.inputOf(playerId);
            }

            @Override
            public int getTick()
            {
                return server.replica.getTick();
            }

            @Override
            public boolean isReplaying()
            {
                return false;
            }
        });
        server.world.addSystem(system, 0);
        return system;
    }

    /**
     * Creates the system of a client of a rig and adds it to its world.
     *
     * @param client The client.
     * @return The system.
     */
    static AvatarSystem client(ReplicationRig.ClientSide client)
    {
        final AvatarSystem system = new AvatarSystem(client, new Host()
        {
            @Override
            public InputState inputOf(int playerId)
            {
                return client.replica.getInput();
            }

            @Override
            public int getTick()
            {
                return client.replica.getFrame().getTick();
            }

            @Override
            public boolean isReplaying()
            {
                return client.replica.isReplaying();
            }
        }, client.replica.getProxies());
        client.world.addSystem(system, 0);
        return system;
    }

    /**
     * Pushes the crates at a tick, on the server: a rule the client does not know, so that its prediction is wrong.
     *
     * @param tick The tick.
     */
    void pushAt(int tick)
    {
        pushTick = tick;
    }

    /**
     * Stops recording the positions and the replayed ticks, so that the system allocates nothing.
     */
    void stopRecording()
    {
        recording = false;
    }

    /**
     * Returns the horizontal position of the crates recorded at a tick.
     *
     * @param tick The tick.
     * @return The position, {@code null} if none recorded.
     */
    Double positionAt(int tick)
    {
        return positions.get(Integer.valueOf(tick));
    }

    /**
     * Returns the jumps seen outside a replay.
     *
     * @return The count.
     */
    int getEffects()
    {
        return effects;
    }

    /**
     * Returns the world updates run during a replay.
     *
     * @return The count.
     */
    int getReplays()
    {
        return replays;
    }

    /**
     * Returns the ticks run during a replay, and forgets them.
     *
     * @return The ticks, separated by spaces.
     */
    String takeReplayed()
    {
        final String ticks = replayed.toString().trim();
        replayed.setLength(0);
        return ticks;
    }

    @Override
    public void update(double stepSeconds)
    {
        final boolean replaying = host.isReplaying();
        if (replaying)
        {
            replays++;
            if (recording)
            {
                replayed.append(host.getTick()).append(' ');
            }
        }
        for (int i = 0; i < side.query.getCount(); i++)
        {
            final long objectId = side.query.getId(i);
            final Replicated mark = side.replicated.get(objectId);
            if (TestTraits.CRATE.equals(mark.getTypeId())
                && mark.getOwnerId() != 0
                && (excluded == null || !excluded.has(objectId)))
            {
                move(objectId, host.inputOf(mark.getOwnerId()), replaying);
            }
        }
    }

    /**
     * Moves a crate with the input of its owner.
     *
     * @param objectId The crate.
     * @param input The input of its owner.
     * @param replaying {@code true} during a replay.
     */
    private void move(long objectId, InputState input, boolean replaying)
    {
        final Transformable transform = side.transforms.get(objectId);
        double x = transform.getX() + input.getValue(TestInputs.STEER) * SPEED;
        double y = transform.getY();
        if (input.isDown(TestInputs.RIGHT))
        {
            x += SPEED;
        }
        if (input.wasPressed(TestInputs.JUMP))
        {
            y += 1.0;
            if (!replaying)
            {
                effects++;
            }
        }
        final int tick = host.getTick();
        if (tick == pushTick)
        {
            x += PUSH;
        }
        transform.setPosition(x, y);
        if (recording)
        {
            positions.put(Integer.valueOf(tick), Double.valueOf(x));
        }
    }
}
