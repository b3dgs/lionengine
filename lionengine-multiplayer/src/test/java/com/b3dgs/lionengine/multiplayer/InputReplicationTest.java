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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * Test the input frames between a client world and a server world over a loopback network: the input of a player on
 * the server follows the frames of its client tick for tick, the same game code reads the input of a local game and of
 * a networked one, the lifetime of the input of a player, the start of the client tick, the acknowledgement of the
 * frames, the input source, and commands as reliable game messages applied in the tick they are received (REQ-MP-009,
 * ADR-0038 section 6, ADR-0118).
 */
final class InputReplicationTest
{
    /** Steps of a scenario. */
    private static final int STEPS = 600;
    /** Steps that let the client tick start. */
    private static final int SETTLE = 12;
    /** Ticks between two orders. */
    private static final int ORDER_PERIOD = 10;
    /** Orders sent. */
    private static final int ORDERS = 100;
    /** The round trip of the conditions, in ticks. */
    private static final int ROUND_TRIP_TICKS = 12;
    /** The conditions of the convergence suite. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.1, 0.03, 0.2, 0.05, 0.1, 29L);

    /** Rig. */
    private ReplicationRig rig;

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        if (rig != null)
        {
            rig.close();
        }
    }

    /**
     * Steps until a client world applied its first snapshot and its client tick started.
     *
     * @param client The client.
     * @param script The script of its source, stepped with the rig, or {@code null}.
     * @return The number of steps.
     */
    private int settle(ReplicationRig.ClientSide client, TestInputs.Script script)
    {
        int steps = 0;
        while (steps < STEPS && client.replica.getFrame().getTick() == InputFrame.NO_TICK)
        {
            step(script);
            steps++;
        }
        for (int i = 0; i < SETTLE; i++)
        {
            step(script);
        }
        return steps + SETTLE;
    }

    /**
     * Runs one step of a script, if any, then of the rig.
     *
     * @param script The script, or {@code null}.
     */
    private void step(TestInputs.Script script)
    {
        if (script != null)
        {
            script.step();
        }
        rig.step();
    }

    /**
     * The frame the server applies to a player at each tick is the frame its client sent for that tick, every frame on
     * time on a network without loss; the input of the player on the server and the input of the local player on the
     * client hold the same values at the same tick; one game system reading the device state of a local game sees the
     * same presses, releases and held ticks, and a position within the quantization.
     */
    @Test
    void testSameInputBothSides()
    {
        rig = new ReplicationRig();
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final TestInputs.Script script = new TestInputs.Script(11, 40, 20, 13);
        final TestInputs.Script local = new TestInputs.Script(11, 40, 20, 13);
        ann.replica.setInputSource(script.getState());
        final int settled = settle(ann, script);
        for (int i = 0; i < settled; i++)
        {
            local.step();
        }
        final int annId = ann.session.getPlayerId();
        final Map<Integer, InputFrame> sent = new HashMap<>();
        final Map<Integer, double[]> clientValues = new HashMap<>();
        final Walker localWalker = new Walker();
        final Walker clientWalker = new Walker();
        final List<Integer> serverTicks = new ArrayList<>();
        final Map<Integer, double[]> serverValues = new HashMap<>();
        for (int i = 0; i < STEPS; i++)
        {
            local.step();
            localWalker.update(local.getState());
            step(script);
            final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
            frame.copy(ann.replica.getFrame());
            sent.put(Integer.valueOf(frame.getTick()), frame);
            clientValues.put(Integer.valueOf(frame.getTick()), values(ann.replica.getInput()));
            clientWalker.update(ann.replica.getInput());
            final int tick = rig.getServer().replica.getTick() - 1;
            assertEquals(tick, rig.getServer().replica.frameOf(annId).getTick());
            final InputFrame applied = new InputFrame(TestInputs.ACTIONS);
            applied.copy(rig.getServer().replica.frameOf(annId));
            if (sent.containsKey(Integer.valueOf(tick)))
            {
                assertEquals(sent.get(Integer.valueOf(tick)), applied);
                assertTrue(clientValues.containsKey(Integer.valueOf(tick)));
                serverTicks.add(Integer.valueOf(tick));
            }
            serverValues.put(Integer.valueOf(tick), values(rig.getServer().replica.inputOf(annId)));
        }
        for (final Integer tick : serverTicks)
        {
            assertEquals(Arrays.toString(clientValues.get(tick)),
                         Arrays.toString(serverValues.get(tick)));
        }
        assertTrue(serverTicks.size() > STEPS - 20, () -> "Ticks compared: " + serverTicks.size());
        final PlayerInput input = rig.getServer().replica.findInput(annId);
        assertEquals(0, input.getMissing());
        assertEquals(0, input.getLate());
        assertEquals(0, rig.getServer().replica.getDroppedFrames());

        assertEquals(localWalker.getJumps(), clientWalker.getJumps());
        assertEquals(localWalker.getLandings(), clientWalker.getLandings());
        assertEquals(localWalker.getFiring(), clientWalker.getFiring());
        assertEquals(localWalker.getRight(), clientWalker.getRight());
        assertTrue(localWalker.getJumps() > STEPS / 11 - 2);
        assertEquals(localWalker.getX(), clientWalker.getX(), STEPS * 0.1 / InputFrame.SCALE);
    }

    /**
     * Returns the values an input shows in its step.
     *
     * @param input The input.
     * @return The flags of each digital action, then the analog values.
     */
    private static double[] values(InputState input)
    {
        return new double[]
        {
            flags(input, TestInputs.JUMP), flags(input, TestInputs.FIRE), flags(input, TestInputs.RIGHT),
            input.getValue(TestInputs.STEER), input.getValue(TestInputs.THROTTLE)
        };
    }

    /**
     * Returns the flags of a digital action as a number.
     *
     * @param input The input.
     * @param action The action.
     * @return Down plus 2 if pressed plus 4 if released.
     */
    private static double flags(InputState input, Action action)
    {
        int flags = 0;
        if (input.isDown(action))
        {
            flags |= 1;
        }
        if (input.wasPressed(action))
        {
            flags |= 2;
        }
        if (input.wasReleased(action))
        {
            flags |= 4;
        }
        return flags;
    }

    /**
     * The input of a player exists from its join, at rest until its first frame, as the same instance; at the tick the
     * player leaves, every action down is released and the input is still readable; it is forgotten at the next update.
     */
    @Test
    void testLifetime()
    {
        rig = new ReplicationRig();
        final ServerWorld server = rig.getServer().replica;
        assertThrows(IllegalArgumentException.class, () -> server.inputOf(1));
        assertThrows(IllegalArgumentException.class, () -> server.frameOf(1));

        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final ReplicationRig.ClientSide bob = rig.join("Bob");
        final int annId = ann.session.getPlayerId();
        final int bobId = bob.session.getPlayerId();
        final InputState annInput = server.inputOf(annId);
        assertFalse(annInput.isDown(TestInputs.FIRE));
        final TestInputs.Script script = new TestInputs.Script(1000, 1000, 999, 1000);
        ann.replica.setInputSource(script.getState());
        settle(ann, script);
        assertSame(annInput, server.inputOf(annId));
        assertTrue(annInput.isDown(TestInputs.FIRE));
        assertTrue(annInput.isDown(TestInputs.RIGHT));
        assertFalse(server.inputOf(bobId).isDown(TestInputs.FIRE));

        rig.getServer().session.kick(annId, "bye");
        step(script);
        assertSame(annInput, server.inputOf(annId));
        assertFalse(annInput.isDown(TestInputs.FIRE));
        assertTrue(annInput.wasReleased(TestInputs.FIRE));
        assertTrue(annInput.wasReleased(TestInputs.RIGHT));
        assertFalse(annInput.wasReleased(TestInputs.JUMP));
        assertEquals(0.0, annInput.getValue(TestInputs.THROTTLE));
        assertEquals(server.getTick() - 1, server.frameOf(annId).getTick());

        step(script);
        assertThrows(IllegalArgumentException.class, () -> server.inputOf(annId));
        assertThrows(IllegalArgumentException.class, () -> server.frameOf(annId));
        assertNotNull(server.inputOf(bobId));
    }

    /**
     * The client tick starts at the first update that applies a snapshot once a round trip is measured: the tick of
     * that snapshot plus one, plus the round trip in ticks rounded up, plus the lead of 2 ticks; frames before it are
     * not stamped; it then advances by one per update.
     */
    @Test
    void testClientTick()
    {
        rig = new ReplicationRig();
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        assertEquals(InputFrame.NO_TICK, ann.replica.getFrame().getTick());
        for (int i = 0; i < STEPS && ann.replica.getFrame().getTick() == InputFrame.NO_TICK; i++)
        {
            rig.step();
        }
        final double roundTrip = ann.session.getStats().getRoundTrip();
        final int expected = ann.replica.getSnapshotTick()
                             + 1
                             + (int) Math.ceil(roundTrip * ann.session.getStepRate())
                             + ClientWorld.DEFAULT_TARGET_INPUT_LEAD;

        assertEquals(expected, ann.replica.getFrame().getTick());
        rig.step();
        assertEquals(expected + 1, ann.replica.getFrame().getTick());
    }

    /**
     * Each snapshot acknowledges the newest frame the server took, so that the client repeats only the frames of about
     * a round trip and a snapshot interval, never more than 32; a client without input source sends frames at rest.
     */
    @Test
    void testFrameAcknowledgement()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, CONDITIONS);
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final int[] largest = new int[1];
        final int[] messages = new int[1];
        final int[] frames = new int[1];
        rig.getServer().session.addMessageListener(rig.getServer().schema.getInputType(), (senderId, message) ->
        {
            largest[0] = Math.max(largest[0], message.getCount());
            messages[0]++;
            frames[0] += message.getCount();
        });
        settle(ann, null);
        largest[0] = 0;
        messages[0] = 0;
        frames[0] = 0;
        rig.run(STEPS);

        final double mean = frames[0] / (double) messages[0];
        assertTrue(largest[0] <= InputMessage.MAX_FRAMES, () -> "Largest: " + largest[0]);
        assertTrue(mean > ROUND_TRIP_TICKS && mean < ROUND_TRIP_TICKS + ServerConfig.DEFAULT_SNAPSHOT_INTERVAL * 3,
                   () -> "Mean: " + mean);
        assertTrue(messages[0] > STEPS / 2);
        assertFalse(ann.replica.getInput().isDown(TestInputs.FIRE));
        assertFalse(rig.getServer().replica.inputOf(ann.session.getPlayerId()).isDown(TestInputs.FIRE));
    }

    /**
     * An input source whose bindings lack an action of the schema is refused, and a rebinding to such bindings fails
     * the next update; {@code null} removes the source, leaving every action up.
     */
    @Test
    void testInputSource()
    {
        rig = new ReplicationRig();
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final InputState lacking = new InputState(new BindingsBuilder().bind(TestInputs.JUMP, Key.SPACE).build());
        assertThrows(IllegalArgumentException.class, () -> ann.replica.setInputSource(lacking));

        final InputState source = new InputState(TestInputs.bindings());
        ann.replica.setInputSource(source);
        source.press(Key.F);
        source.advance();
        rig.step();
        assertTrue(ann.replica.getInput().isDown(TestInputs.FIRE));
        assertTrue(ann.replica.getInput().wasPressed(TestInputs.FIRE));
        source.advance();
        rig.step();
        assertTrue(ann.replica.getInput().isDown(TestInputs.FIRE));
        assertFalse(ann.replica.getInput().wasPressed(TestInputs.FIRE));

        source.setBindings(new BindingsBuilder().bind(TestInputs.JUMP, Key.SPACE)
                                                .bind(TestInputs.FIRE, Key.F)
                                                .bind(TestInputs.RIGHT, Key.RIGHT)
                                                .bindNegative(TestInputs.STEER, Key.LEFT)
                                                .bind(TestInputs.THROTTLE, Key.UP)
                                                .build());
        rig.step();
        assertTrue(ann.replica.getInput().isDown(TestInputs.FIRE));

        source.setBindings(new BindingsBuilder().bind(TestInputs.JUMP, Key.SPACE).build());
        assertThrows(IllegalStateException.class, () -> rig.step());

        ann.replica.setInputSource(null);
        rig.step();
        assertFalse(ann.replica.getInput().isDown(TestInputs.FIRE));
        assertTrue(ann.replica.getInput().wasReleased(TestInputs.FIRE));
    }

    /**
     * Commands are reliable game messages: under the conditions of the convergence suite every order reaches the
     * server once and in order, and its listener runs during the update of the tick that applies it.
     */
    @Test
    void testCommands()
    {
        final MessageType<Order> orders = new MessageType<>(Order.TYPE_ID, Delivery.RELIABLE, new Order.Codec());
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, CONDITIONS, orders);
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final ServerWorld server = rig.getServer().replica;
        final long unit = rig.getServer().ball(0, 0.0, 0.0);
        final List<Integer> received = new ArrayList<>();
        final List<Integer> ticks = new ArrayList<>();
        rig.getServer().session.addMessageListener(orders, (senderId, order) ->
        {
            received.add(Integer.valueOf(order.getNumber()));
            ticks.add(Integer.valueOf(server.getTick()));
            rig.getServer().transforms.get(unit).setPosition(order.getNumber(), 0.0);
        });
        int sent = 0;
        for (int i = 0; i < ORDERS * ORDER_PERIOD + STEPS; i++)
        {
            if (i % ORDER_PERIOD == 0 && sent < ORDERS)
            {
                ann.session.send(orders, new Order(sent));
                sent++;
            }
            final int tick = server.getTick();
            final int before = ticks.size();
            rig.step();
            for (int j = before; j < ticks.size(); j++)
            {
                assertEquals(tick, ticks.get(j).intValue());
            }
        }

        assertEquals(ORDERS, received.size());
        for (int i = 0; i < ORDERS; i++)
        {
            assertEquals(i, received.get(i).intValue());
        }
        assertEquals(ORDERS - 1.0, rig.getServer().transforms.get(unit).getX());
    }
}
