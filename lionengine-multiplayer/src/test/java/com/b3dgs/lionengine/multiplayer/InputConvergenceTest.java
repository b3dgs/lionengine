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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * The input frames under the conditions of the convergence suite: two clients play scripted inputs for
 * {@value #TICKS} ticks over a network that loses, duplicates, reorders and delays datagrams; every press and release
 * a client sends reaches the input of its player on the server once, at its tick or at most {@value #MAX_DELAY} ticks
 * later, nothing is seen that was not sent, nearly every frame is applied exactly as sent, no frame is dropped, and once
 * the scripts rest both inputs are at rest (REQ-MP-009, ADR-0038 section 6, ADR-0116).
 */
final class InputConvergenceTest
{
    /** Ticks of the scenario. */
    private static final int TICKS = 3000;
    /** Ticks of rest at the end. */
    private static final int REST = 200;
    /** Largest delay of an edge, in ticks: the frames a message repeats. */
    private static final int MAX_DELAY = InputMessage.MAX_FRAMES;
    /** Most steps before the client ticks start. */
    private static final int START = 600;

    /** Rig. */
    private ReplicationRig rig;

    /**
     * The record of one client: the frames it sent and the frames the server applied to its player, by tick.
     */
    private static final class Record
    {
        /** The client. */
        private final ReplicationRig.ClientSide client;
        /** Its script. */
        private final TestInputs.Script script;
        /** The frames sent, by tick. */
        private final Map<Integer, InputFrame> sent = new HashMap<>();
        /** The frames applied by the server, by tick. */
        private final Map<Integer, InputFrame> applied = new HashMap<>();

        /**
         * Creates the record of a client.
         *
         * @param client The client.
         * @param script Its script.
         */
        Record(ReplicationRig.ClientSide client, TestInputs.Script script)
        {
            this.client = client;
            this.script = script;
            client.replica.setInputSource(script.getState());
        }
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * Copies a frame.
     *
     * @param frame The frame.
     * @return The copy.
     */
    private static InputFrame copy(InputFrame frame)
    {
        final InputFrame copy = new InputFrame(TestInputs.ACTIONS);
        copy.copy(frame);
        return copy;
    }

    /**
     * Runs the scenario under the conditions of a seed.
     *
     * @param seed The seed.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        3L, 11L, 42L, 1_234L, 99_991L
    })
    void testConvergence(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.03, 0.2, 0.05, 0.1, seed);
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, conditions);
        final List<Record> records = new ArrayList<>();
        records.add(new Record(rig.join("Ann"), new TestInputs.Script(11, 40, 20, 13)));
        records.add(new Record(rig.join("Bob"), new TestInputs.Script(7, 23, 5, 17)));
        final ServerWorld server = rig.getServer().replica;
        for (int i = 0; i < START && !started(records); i++)
        {
            step(records);
        }
        assertTrue(started(records));
        for (int i = 0; i < TICKS + REST; i++)
        {
            if (i == TICKS)
            {
                records.forEach(player -> player.script.rest());
            }
            step(records);
        }

        for (final Record player : records)
        {
            final int playerId = player.client.session.getPlayerId();
            final InputState input = server.inputOf(playerId);
            for (final Action action : List.of(TestInputs.JUMP, TestInputs.FIRE, TestInputs.RIGHT))
            {
                checkEdges(player, action, true);
                checkEdges(player, action, false);
                assertFalse(input.isDown(action));
            }
            assertEquals(0.0, input.getValue(TestInputs.STEER));
            assertEquals(0.0, input.getValue(TestInputs.THROTTLE));
            final PlayerInput stats = server.findInput(playerId);
            int compared = 0;
            int inexact = 0;
            for (final Map.Entry<Integer, InputFrame> entry : player.sent.entrySet())
            {
                final InputFrame applied = player.applied.get(entry.getKey());
                if (applied != null)
                {
                    compared++;
                    if (!applied.equals(entry.getValue()))
                    {
                        inexact++;
                    }
                }
            }
            final int explained = stats.getMissing() + stats.getLate();
            final int found = inexact;
            assertTrue(found <= explained, () -> "Inexact frames: " + found + ", missing and late: " + explained);
            final int ticks = compared;
            assertTrue(ticks > TICKS, () -> "Compared: " + ticks);
            for (final Action action : List.of(TestInputs.JUMP, TestInputs.FIRE, TestInputs.RIGHT))
            {
                assertEquals(count(player.sent, action, true), count(player.applied, action, true));
                assertEquals(count(player.sent, action, false), count(player.applied, action, false));
            }
        }
        assertEquals(0, server.getDroppedFrames());
    }

    /**
     * Tells whether the client ticks started.
     *
     * @param records The records.
     * @return {@code true} if every client stamps its frames.
     */
    private static boolean started(List<Record> records)
    {
        boolean started = true;
        for (final Record player : records)
        {
            started = started && player.client.replica.getFrame().getTick() != InputFrame.NO_TICK;
        }
        return started;
    }

    /**
     * Runs one step: the scripts, the rig, then the records.
     *
     * @param records The records.
     */
    private void step(List<Record> records)
    {
        for (final Record player : records)
        {
            player.script.step();
        }
        rig.step();
        final ServerWorld server = rig.getServer().replica;
        for (final Record player : records)
        {
            final int playerId = player.client.session.getPlayerId();
            final InputFrame frame = player.client.replica.getFrame();
            if (frame.getTick() != InputFrame.NO_TICK)
            {
                player.sent.put(Integer.valueOf(frame.getTick()), copy(frame));
            }
            final InputFrame applied = server.frameOf(playerId);
            player.applied.put(Integer.valueOf(applied.getTick()), copy(applied));
        }
    }

    /**
     * Checks that every edge of an action a client sent is seen by the server at its tick or at most
     * {@value #MAX_DELAY} ticks later, and that every edge the server saw was sent at most {@value #MAX_DELAY} ticks
     * before.
     *
     * @param player The player.
     * @param action The digital action.
     * @param pressed {@code true} for the pressed edges, {@code false} for the released ones.
     */
    private static void checkEdges(Record player, Action action, boolean pressed)
    {
        int count = 0;
        for (final Map.Entry<Integer, InputFrame> entry : player.sent.entrySet())
        {
            if (hasEdge(entry.getValue(), action, pressed))
            {
                count++;
                final int tick = entry.getKey().intValue();
                assertTrue(findEdge(player.applied, action, pressed, tick, tick + MAX_DELAY),
                           () -> action + " " + pressed + " lost at " + tick);
            }
        }
        assertTrue(count > 0);
        for (final Map.Entry<Integer, InputFrame> entry : player.applied.entrySet())
        {
            if (hasEdge(entry.getValue(), action, pressed))
            {
                final int tick = entry.getKey().intValue();
                assertTrue(findEdge(player.sent, action, pressed, tick - MAX_DELAY, tick),
                           () -> action + " " + pressed + " not sent before " + tick);
            }
        }
    }

    /**
     * Counts the edges of an action in frames.
     *
     * @param frames The frames, by tick.
     * @param action The action.
     * @param pressed {@code true} for pressed, {@code false} for released.
     * @return The count.
     */
    private static int count(Map<Integer, InputFrame> frames, Action action, boolean pressed)
    {
        int count = 0;
        for (final InputFrame frame : frames.values())
        {
            if (hasEdge(frame, action, pressed))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a frame has an edge.
     *
     * @param frame The frame.
     * @param action The action.
     * @param pressed {@code true} for pressed, {@code false} for released.
     * @return {@code true} if it has.
     */
    private static boolean hasEdge(InputFrame frame, Action action, boolean pressed)
    {
        return pressed ? frame.wasPressed(action) : frame.wasReleased(action);
    }

    /**
     * Finds an edge in frames between two ticks.
     *
     * @param frames The frames, by tick.
     * @param action The action.
     * @param pressed {@code true} for pressed, {@code false} for released.
     * @param from The first tick.
     * @param to The last tick.
     * @return {@code true} if found.
     */
    private static boolean findEdge(Map<Integer, InputFrame> frames,
                                    Action action,
                                    boolean pressed,
                                    int from,
                                    int to)
    {
        boolean found = false;
        for (int tick = from; !found && tick <= to; tick++)
        {
            final InputFrame frame = frames.get(Integer.valueOf(tick));
            found = frame != null && hasEdge(frame, action, pressed);
        }
        return found;
    }
}
