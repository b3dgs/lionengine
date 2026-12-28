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
package com.b3dgs.lionengine.multiplayer.lockstep;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.StateHash;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;

/**
 * A lockstep server and its machines over a simulated network, each machine running a small world.
 */
final class LockstepRig implements AutoCloseable
{
    /** Step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Step, in nanoseconds. */
    static final long STEP_NANOS = 16_666_667L;
    /** Digital action. */
    static final Action FIRE = new Action(0, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Action of the interface, not sent. */
    static final Action MENU = new Action(2, "menu", ActionKind.DIGITAL);
    /** Actions sent. */
    static final List<Action> ACTIONS = List.of(FIRE, MOVE);
    /** Port of the server. */
    private static final int PORT = 4000;

    /**
     * World of a machine: a walker per player, that the inputs, the commands and the random numbers move.
     */
    static final class World
    {
        /** Position of each walker. */
        final double[] positions;
        /** Shots of each walker. */
        final int[] shots;
        /** Releases of each walker. */
        final int[] releases;
        /** Commands applied. */
        final List<String> commands = new ArrayList<>();
        /** Hash after each step. */
        final List<Long> hashes = new ArrayList<>();
        /** Random numbers. */
        private final RandomSource random;
        /** Hash of the state. */
        private final StateHash hash = new StateHash();
        /** Whether the hashes are kept. */
        private boolean keep = true;

        /**
         * Creates a world.
         *
         * @param seed The seed.
         * @param players The number of players.
         */
        World(long seed, int players)
        {
            random = new RandomSource(seed);
            positions = new double[players];
            shots = new int[players];
            releases = new int[players];
        }

        /**
         * Moves a walker.
         *
         * @param slot The slot.
         * @param input The input.
         */
        void move(int slot, InputState input)
        {
            positions[slot] += input.getValue(MOVE) * STEP + random.nextDouble() * STEP;
            if (input.wasPressed(FIRE))
            {
                shots[slot]++;
            }
            if (input.wasReleased(FIRE))
            {
                releases[slot]++;
            }
        }

        /**
         * Ends a step.
         *
         * @return The hash.
         */
        long end()
        {
            hash.clear();
            for (int i = 0; i < positions.length; i++)
            {
                hash.add(positions[i]);
                hash.add(shots[i]);
            }
            hash.add(commands.size());
            final long value = hash.get();
            if (keep)
            {
                hashes.add(Long.valueOf(value));
            }
            return value;
        }
    }

    /**
     * Machine of a player.
     */
    static final class Machine
    {
        /** Session. */
        final NetworkClient session;
        /** Match. */
        final LockstepClient lockstep;
        /** Input of the player. */
        final InputState input = new InputState(new BindingsBuilder().bind(FIRE, Key.SPACE)
                                                                     .declare(MOVE)
                                                                     .bind(MENU, Key.ENTER)
                                                                     .build());
        /** World, {@code null} before the match. */
        World world;
        /** Recorder of the match. */
        ReplayRecorder recorder;
        /** Steps where the match waited. */
        int stalls;
        /** Match of the world. */
        private LockstepMatch match;
        /** Whether the machine is frozen. */
        private boolean frozen;
        /** Whether the match is recorded. */
        private boolean recorded;

        /**
         * Creates a machine.
         *
         * @param session The session.
         * @param config The configuration.
         */
        Machine(NetworkClient session, LockstepConfig config)
        {
            this.session = session;
            lockstep = new LockstepClient(session, config);
        }

        /**
         * Runs a step of the loop.
         */
        void step()
        {
            if (!frozen)
            {
                input.advance();
                session.update();
                if (lockstep.getMatch() != match)
                {
                    match = lockstep.getMatch();
                    world = new World(match.seed(), match.players().size());
                    recorder = new ReplayRecorder(new ReplayInfo("test", "1", match.setup(), match.seed(), STEP,
                                                                 match.players().size(), ACTIONS));
                }
                if (lockstep.advance(input))
                {
                    run();
                }
                else if (match != null)
                {
                    stalls++;
                }
            }
        }

        /**
         * Runs a step of the match.
         */
        private void run()
        {
            for (int i = 0; i < lockstep.getCommandCount(); i++)
            {
                world.commands.add(lockstep.getCommandSlot(i) + ":" + lockstep.getCommand(i)[0]);
            }
            for (int i = 0; i < world.positions.length; i++)
            {
                if (lockstep.isPresent(i))
                {
                    world.move(i, lockstep.getInput(i));
                }
                else if (lockstep.getInput(i).wasReleased(FIRE))
                {
                    world.releases[i]++;
                }
            }
            final long hash = world.end();
            lockstep.endStep(hash);
            if (recorded)
            {
                lockstep.capture(recorder);
                recorder.endStep(hash);
            }
        }

        /**
         * Stops or starts the loop of the machine.
         *
         * @param value {@code true} to stop.
         */
        void setFrozen(boolean value)
        {
            frozen = value;
        }

        /**
         * Records the matches.
         */
        void setRecorded()
        {
            recorded = true;
        }
    }

    /** Time of every session. */
    final ControllableNetworkTime time = new ControllableNetworkTime();
    /** Machines. */
    final List<Machine> machines = new ArrayList<>();
    /** Session of the server. */
    final NetworkServer session;
    /** Server. */
    final LockstepServer server;
    /** Network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** Configuration. */
    private final LockstepConfig config;
    /** Address of the server. */
    private final NetAddress address;

    /**
     * Creates a server.
     *
     * @param config The configuration.
     */
    LockstepRig(LockstepConfig config)
    {
        this.config = config;
        final Transport transport = network.open(PORT);
        address = transport.getLocalAddress();
        session = new NetworkServer(config.configure(new ServerConfig("Test", "test:game", 1).withTimeout(2.0)),
                                    transport, time);
        server = new LockstepServer(session, config);
    }

    /**
     * Adds a machine and waits for its player.
     *
     * @param conditions The network of the machine, both ways.
     * @return The machine.
     */
    Machine join(NetworkConditions conditions)
    {
        final Transport transport = new ConditionedTransport(network.open(0), conditions, time);
        final NetworkClient client = new NetworkClient(session.getConfig()
                                                              .toClient(address, "Player " + machines.size()),
                                                       transport, time);
        final Machine machine = new Machine(client, config);
        machines.add(machine);
        client.connect();
        final int expected = session.getPlayers().size() + 1;
        for (int i = 0; i < 600 && client.getPlayers().size() < expected; i++)
        {
            step();
        }
        return machine;
    }

    /**
     * Runs a step of every loop.
     */
    void step()
    {
        time.advance(STEP_NANOS);
        session.update();
        server.update();
        for (int i = 0; i < machines.size(); i++)
        {
            machines.get(i).step();
        }
    }

    /**
     * Runs steps of every loop.
     *
     * @param count The number of steps.
     */
    void run(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step();
        }
    }

    /**
     * Keeps no hash, for a measure.
     */
    void forgetHashes()
    {
        for (final Machine machine : machines)
        {
            machine.world.keep = false;
        }
    }

    @Override
    public void close()
    {
        for (final Machine machine : machines)
        {
            machine.lockstep.close();
            machine.session.close();
        }
        server.close();
        session.close();
    }
}
