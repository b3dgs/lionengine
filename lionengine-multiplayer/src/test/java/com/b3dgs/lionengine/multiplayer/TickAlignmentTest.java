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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * The tick alignment of a client world: the pacing decisions, the jump, the frames of the updates that run two ticks
 * or none, the input lead kept from the snapshots, and on a link without loss whose latency changes, the client back
 * at its target with no late frame while the interpolation counts each update once (REQ-MP-010, ADR-0038 section 7,
 * ADR-0125).
 */
final class TickAlignmentTest
{
    /** The layout of the frames. */
    private static final InputLayout LAYOUT = new InputLayout(TestInputs.ACTIONS);
    /** The low latency, in seconds, each way. */
    private static final double LATENCY = 0.05;
    /** The high latency, in seconds, each way. */
    private static final double HIGH_LATENCY = 0.2;
    /** Steps given to the alignment after a change. */
    private static final int SETTLE = 400;
    /** Steps of a window checked for late frames. */
    private static final int WINDOW = 600;
    /** Steps of a stall. */
    private static final int STALL = 90;
    /** Most steps before the client tick starts. */
    private static final int START = 600;
    /** The step rate of the rig, in Hz. */
    private static final int RATE = 60;
    /** The interpolation delay of the client, in ticks: the default. */
    private static final double DELAY = (double) ClientWorld.DEFAULT_INTERPOLATION_INTERVALS
                                        * ServerConfig.DEFAULT_SNAPSHOT_INTERVAL;
    /** The snapshots the interpolation uses. */
    private static final int SNAPSHOTS = ClientWorld.INTERPOLATION_BUFFER;

    /** The rig, {@code null} for the unit tests. */
    private ReplicationRig rig;
    /** The client. */
    private ReplicationRig.ClientSide client;
    /** The script of the client. */
    private final TestInputs.Script script = new TestInputs.Script(11, 40, 20, 13);
    /** The updates without tick checked against the presentation tick. */
    private int skippedChecked;
    /** The updates of two ticks checked against the presentation tick. */
    private int doublesChecked;
    /** The ticks of the snapshots applied, the newest {@link #SNAPSHOTS}, oldest first. */
    private final Deque<Integer> applied = new ArrayDeque<>();
    /** The client updates since the newest snapshot applied. */
    private int updates;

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
     * Builds a complete snapshot of a tick carrying a lead.
     *
     * @param tick The tick.
     * @param lead The lead.
     * @return The snapshot.
     */
    private static SnapshotMessage snapshot(int tick, int lead)
    {
        final SnapshotMessage message = new SnapshotMessage(8);
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(tick);
        message.appendVarInt(0);
        message.setLead(lead);
        return message;
    }

    /**
     * A lead below 1 runs two ticks, at most once in 10 updates.
     */
    @Test
    void testLeadBelowOne()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final TickPacer pacer = new TickPacer(stats);

        assertEquals(2, pacer.next(0));
        for (int i = 1; i < TickPacer.SPACING; i++)
        {
            assertEquals(1, pacer.next(-5));
        }
        assertEquals(2, pacer.next(-5));
        assertEquals(1, pacer.next(-5));
        assertEquals(2, stats.getDoubleUpdates());
        assertEquals(0, stats.getSkippedUpdates());
        assertEquals(0, stats.getJumps());
    }

    /**
     * A lead above the target plus 3 runs no tick, at most once in 10 updates; a lead in {@code [1, target + 3]} runs
     * one tick.
     */
    @Test
    void testLeadAboveTarget()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final TickPacer pacer = new TickPacer(stats);

        assertEquals(1, pacer.next(1));
        assertEquals(1, pacer.next(TickPacer.DEFAULT_TARGET + TickPacer.HIGH_MARGIN));
        assertEquals(0, pacer.next(TickPacer.DEFAULT_TARGET + TickPacer.HIGH_MARGIN + 1));
        for (int i = 1; i < TickPacer.SPACING; i++)
        {
            assertEquals(1, pacer.next(SnapshotMessage.MAX_LEAD));
        }
        assertEquals(0, pacer.next(SnapshotMessage.MAX_LEAD));
        assertEquals(0, stats.getDoubleUpdates());
        assertEquals(2, stats.getSkippedUpdates());
    }

    /**
     * Without a lead arrived since the previous update, an update runs one tick, and the spacing is already satisfied
     * when a lead comes.
     */
    @Test
    void testNoLead()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final TickPacer pacer = new TickPacer(stats);
        for (int i = 0; i < 2 * TickPacer.SPACING; i++)
        {
            assertEquals(1, pacer.next(SnapshotMessage.NO_LEAD));
        }
        assertEquals(0, stats.getDoubleUpdates() + stats.getSkippedUpdates());
        assertEquals(2, pacer.next(0));
    }

    /**
     * The target is in {@code [0, 10]}: it moves the high bound of the pacing and the destination of the client tick.
     */
    @Test
    void testTarget()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final TickPacer pacer = new TickPacer(stats);
        assertEquals(ClientWorld.DEFAULT_TARGET_INPUT_LEAD, pacer.getTarget());
        assertThrows(IllegalArgumentException.class, () -> pacer.setTarget(-1));
        assertThrows(IllegalArgumentException.class, () -> pacer.setTarget(ClientWorld.MAX_TARGET_INPUT_LEAD + 1));
        assertEquals(ClientWorld.DEFAULT_TARGET_INPUT_LEAD, pacer.getTarget());

        pacer.setTarget(0);
        assertEquals(107, pacer.destination(100, 6));
        assertEquals(1, pacer.next(TickPacer.HIGH_MARGIN));
        assertEquals(0, pacer.next(TickPacer.HIGH_MARGIN + 1));

        final TickPacer far = new TickPacer(new ClientWorldStats());
        far.setTarget(ClientWorld.MAX_TARGET_INPUT_LEAD);
        assertEquals(117, far.destination(100, 6));
        assertEquals(1, far.next(ClientWorld.MAX_TARGET_INPUT_LEAD + TickPacer.HIGH_MARGIN));
        assertEquals(0, far.next(ClientWorld.MAX_TARGET_INPUT_LEAD + TickPacer.HIGH_MARGIN + 1));
    }

    /**
     * The client tick jumps when more than 60 ticks away from its destination, either way; the leads of one round trip
     * plus two snapshot intervals after a jump are ignored.
     */
    @Test
    void testJump()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final TickPacer pacer = new TickPacer(stats);
        assertEquals(6, TickPacer.toTicks(0.1, RATE));
        assertEquals(7, TickPacer.toTicks(0.1001, RATE));
        assertEquals(0, TickPacer.toTicks(0.0, RATE));
        final int destination = pacer.destination(100, 6);
        assertEquals(109, destination);

        assertFalse(pacer.jump(destination + TickPacer.JUMP_DISTANCE, destination, 6, 3));
        assertFalse(pacer.jump(destination - TickPacer.JUMP_DISTANCE, destination, 6, 3));
        assertEquals(0, stats.getJumps());
        assertTrue(pacer.jump(destination + TickPacer.JUMP_DISTANCE + 1, destination, 6, 3));
        assertEquals(1, stats.getJumps());
        for (int i = 0; i < 6 + 2 * 3; i++)
        {
            assertEquals(1, pacer.next(-20));
        }
        assertEquals(2, pacer.next(-20));
        assertTrue(pacer.jump(destination - TickPacer.JUMP_DISTANCE - 1, destination, 6, 3));
        assertTrue(pacer.jump(Integer.MAX_VALUE, 0, 0, 1));
        assertEquals(3, stats.getJumps());
        assertEquals(1, stats.getDoubleUpdates());
    }

    /**
     * An update without tick captures the source: its edges go into the next frame, and its message sends no frame not
     * sampled yet.
     */
    @Test
    void testSkippedUpdate()
    {
        final ClientInput input = new ClientInput(LAYOUT);
        final InputState source = new InputState(TestInputs.bindings());
        input.setSource(source);
        input.restart(10);
        source.press(Key.SPACE);
        source.release(Key.SPACE);
        source.press(Key.F);
        source.advance();
        input.skip();
        assertEquals(0, input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE).getCount());
        source.advance();
        input.sample();

        final InputFrame frame = input.getFrame();
        assertEquals(10, frame.getTick());
        assertTrue(frame.wasPressed(TestInputs.JUMP));
        assertTrue(frame.wasReleased(TestInputs.JUMP));
        assertFalse(frame.isDown(TestInputs.JUMP));
        assertTrue(frame.wasPressed(TestInputs.FIRE));
        assertTrue(frame.isDown(TestInputs.FIRE));
        assertTrue(input.getState().wasPressed(TestInputs.FIRE));
        final InputMessage message = input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE);
        assertEquals(1, message.getCount());
        assertEquals(10, message.getNewest());

        input.advance();
        input.skip();
        final InputMessage again = input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE);
        assertEquals(1, again.getCount());
        assertEquals(10, again.getNewest());
        source.advance();
        input.sample();
        assertEquals(11, input.getFrame().getTick());
        assertFalse(input.getFrame().wasPressed(TestInputs.FIRE));
        assertTrue(input.getFrame().isDown(TestInputs.FIRE));

        input.advance();
        source.press(Key.SPACE);
        source.advance();
        input.skip();
        input.setSource(null);
        input.sample();
        assertFalse(input.getFrame().wasPressed(TestInputs.JUMP));
        assertTrue(input.getFrame().wasReleased(TestInputs.FIRE));
    }

    /**
     * The extra tick of an update of two ticks repeats the held states of the previous frame without edges, then the
     * tick sampled from the source follows; both are sent.
     */
    @Test
    void testExtraTick()
    {
        final ClientInput input = new ClientInput(LAYOUT);
        final InputState source = new InputState(TestInputs.bindings());
        input.setSource(source);
        input.restart(10);
        source.press(Key.SPACE);
        source.setAxis(GamepadAxis.LEFT_X, 0.5);
        source.advance();
        input.sample();
        input.advance();

        input.sampleExtra();
        final InputFrame frame = input.getFrame();
        assertEquals(11, frame.getTick());
        assertTrue(frame.isDown(TestInputs.JUMP));
        assertFalse(frame.wasPressed(TestInputs.JUMP));
        assertEquals(InputFrame.quantize(0.5), frame.getQuantized(TestInputs.STEER));
        assertTrue(input.getState().isDown(TestInputs.JUMP));
        assertFalse(input.getState().wasPressed(TestInputs.JUMP));
        input.advance();
        source.release(Key.SPACE);
        source.advance();
        input.sample();
        assertEquals(12, input.getFrame().getTick());
        assertTrue(input.getFrame().wasReleased(TestInputs.JUMP));

        final InputMessage message = input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE);
        assertEquals(3, message.getCount());
        assertEquals(12, message.getNewest());
        assertEquals(2, input.getMessage(PlayerBaseline.NONE, 10).getCount());
    }

    /**
     * A jump forgets the frames kept, forward or backward: only the frames from the new tick are sent.
     */
    @Test
    void testRestart()
    {
        final ClientInput input = new ClientInput(LAYOUT);
        assertFalse(input.isStarted());
        assertEquals(InputFrame.NO_TICK, input.getTick());
        input.sample();
        assertEquals(0, input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE).getCount());
        input.restart(10);
        assertTrue(input.isStarted());
        for (int i = 0; i < 5; i++)
        {
            input.sample();
            input.advance();
        }
        assertEquals(5, input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE).getCount());

        input.restart(100);
        assertEquals(100, input.getTick());
        assertEquals(0, input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE).getCount());
        input.sample();
        final InputMessage forward = input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE);
        assertEquals(1, forward.getCount());
        assertEquals(100, forward.getNewest());

        input.advance();
        input.restart(5);
        input.sample();
        final InputMessage backward = input.getMessage(PlayerBaseline.NONE, PlayerBaseline.NONE);
        assertEquals(1, backward.getCount());
        assertEquals(5, backward.getNewest());
    }

    /**
     * The client keeps the lead of the newest snapshot received that carries one, and gives it to the pacing once.
     */
    @Test
    void testInboxLead()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final SnapshotInbox inbox = new SnapshotInbox(ServerWorld.FIRST_EPOCH, stats);
        assertEquals(SnapshotMessage.NO_LEAD, stats.getInputLead());
        assertEquals(SnapshotMessage.NO_LEAD, inbox.takeLead());

        inbox.onMessage(1, snapshot(6, 3));
        assertEquals(3, inbox.takeLead());
        assertEquals(SnapshotMessage.NO_LEAD, inbox.takeLead());
        assertEquals(3, stats.getInputLead());

        inbox.onMessage(1, snapshot(3, -2));
        inbox.onMessage(1, snapshot(9, SnapshotMessage.NO_LEAD));
        inbox.onMessage(1, snapshot(6, 7));
        assertEquals(SnapshotMessage.NO_LEAD, inbox.takeLead());
        assertEquals(3, stats.getInputLead());

        inbox.onMessage(1, snapshot(12, 0));
        inbox.onMessage(1, snapshot(15, 4));
        inbox.onMessage(1, snapshot(15, 1));
        inbox.onMessage(1, snapshot(14, -9));
        assertEquals(4, inbox.takeLead());
        assertEquals(4, stats.getInputLead());
        final SnapshotMessage invalid = new SnapshotMessage(1);
        invalid.setLead(-1);
        inbox.onMessage(1, invalid);
        assertEquals(SnapshotMessage.NO_LEAD, inbox.takeLead());
        assertTrue(inbox.isInvalid());
    }

    /**
     * The largest tick of a snapshot leaves room for the destination at the longest round trip; the tick after it is
     * refused, its lead with it.
     */
    @Test
    void testSnapshotTickLimit()
    {
        final TickPacer pacer = new TickPacer(new ClientWorldStats());
        pacer.setTarget(TickPacer.MAX_TARGET);
        final int longest = TickPacer.toTicks(ServerConfig.HIGHEST_TIMEOUT, ServerConfig.HIGHEST_STEP_RATE);
        assertTrue(pacer.destination(TickPacer.MAX_SNAPSHOT_TICK, longest) > TickPacer.MAX_SNAPSHOT_TICK);

        final SnapshotInbox inbox = new SnapshotInbox(ServerWorld.FIRST_EPOCH, new ClientWorldStats());
        inbox.onMessage(1, snapshot(TickPacer.MAX_SNAPSHOT_TICK, 3));
        assertFalse(inbox.isInvalid());
        assertTrue(inbox.hasPending());
        assertEquals(3, inbox.takeLead());

        inbox.dropped();
        inbox.onMessage(1, snapshot(TickPacer.MAX_SNAPSHOT_TICK + 1, 4));
        assertTrue(inbox.isInvalid());
        assertFalse(inbox.hasPending());
        assertEquals(SnapshotMessage.NO_LEAD, inbox.takeLead());
    }

    /**
     * The target of a client world is set in {@code [0, 10]}; before any snapshot it reports no lead and no adjustment.
     */
    @Test
    void testClientApi()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY);
        client = rig.join("Ann");
        final ClientWorld replica = client.replica;
        assertEquals(ClientWorld.DEFAULT_TARGET_INPUT_LEAD, replica.getTargetInputLead());
        assertEquals(ClientWorldStats.NO_LEAD, replica.getStats().getInputLead());
        assertThrows(IllegalArgumentException.class, () -> replica.setTargetInputLead(-1));
        assertThrows(IllegalArgumentException.class,
                     () -> replica.setTargetInputLead(ClientWorld.MAX_TARGET_INPUT_LEAD + 1));
        replica.setTargetInputLead(ClientWorld.MAX_TARGET_INPUT_LEAD);
        assertEquals(ClientWorld.MAX_TARGET_INPUT_LEAD, replica.getTargetInputLead());

        startTick();
        final double roundTrip = client.session.getStats().getRoundTrip();
        run(SETTLE);
        assertEquals(0, replica.getStats().getDoubleUpdates() + replica.getStats().getSkippedUpdates() + replica.getStats().getJumps());
        final int lead = replica.getStats().getInputLead();
        assertTrue(lead >= 1 && lead <= ClientWorld.MAX_TARGET_INPUT_LEAD + TickPacer.HIGH_MARGIN,
                   () -> "Lead: " + lead + ", round trip: " + roundTrip);
    }

    /**
     * On a link without loss whose latency goes from 0.05 s to 0.2 s and back each way, the client runs two ticks
     * while its frames come late, none while they come too early, then sends every frame on time; the presentation
     * tick moves by at most one tick per update, two-tick and no-tick updates included.
     */
    @Test
    void testLatencyChanges()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY);
        client = rig.join("Ann");
        client.replica.setInputSource(script.getState());
        startTick();
        run(SETTLE);
        checkOnTime();

        final int doubles = client.replica.getStats().getDoubleUpdates();
        rig.setDelay(HIGH_LATENCY);
        run(SETTLE);
        final int caughtUp = client.replica.getStats().getDoubleUpdates() - doubles;
        assertTrue(caughtUp >= 5, () -> "Two-tick updates: " + caughtUp);
        checkOnTime();

        final int skipped = client.replica.getStats().getSkippedUpdates();
        rig.setDelay(LATENCY);
        run(SETTLE);
        final int heldBack = client.replica.getStats().getSkippedUpdates() - skipped;
        assertTrue(heldBack >= 4, () -> "Updates without tick: " + heldBack);
        checkOnTime();

        assertEquals(0, client.replica.getStats().getJumps());
        assertTrue(doublesChecked > 0);
        assertTrue(skippedChecked > 0);
        assertEquals(0, rig.getServer().replica.getDroppedFrames());
    }

    /**
     * A client stalled for 90 steps falls behind and jumps forward to its destination at the first snapshot it
     * applies, then sends its frames on time.
     */
    @Test
    void testClientStall()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY);
        client = rig.join("Ann");
        client.replica.setInputSource(script.getState());
        startTick();
        run(SETTLE);
        final int before = client.replica.getFrame().getTick();
        for (int i = 0; i < STALL; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            rig.getServer().replica.update(ReplicationRig.STEP);
        }
        stepUntilJump();

        assertEquals(1, client.replica.getStats().getJumps());
        checkDestination();
        assertTrue(client.replica.getFrame().getTick() - before > TickPacer.JUMP_DISTANCE);
        run(SETTLE);
        checkOnTime();
        assertEquals(1, client.replica.getStats().getJumps());
    }

    /**
     * A server stalled for 90 steps leaves the client far ahead: it jumps back to its destination at the first
     * snapshot it applies, then sends its frames on time.
     */
    @Test
    void testServerStall()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY);
        client = rig.join("Ann");
        client.replica.setInputSource(script.getState());
        startTick();
        run(SETTLE);
        for (int i = 0; i < STALL; i++)
        {
            step(false);
        }
        final int before = client.replica.getFrame().getTick();
        stepUntilJump();

        assertEquals(1, client.replica.getStats().getJumps());
        checkDestination();
        assertTrue(before - client.replica.getFrame().getTick() > TickPacer.JUMP_DISTANCE);
        run(SETTLE);
        checkOnTime();
        assertEquals(1, client.replica.getStats().getJumps());
    }

    /**
     * Runs until the client tick jumps, the snapshots delayed during a stall arriving first.
     */
    private void stepUntilJump()
    {
        for (int i = 0; i < SNAPSHOTS && client.replica.getStats().getJumps() == 0; i++)
        {
            step();
        }
    }

    /**
     * Runs until the client tick starts.
     */
    private void startTick()
    {
        for (int i = 0; i < START && client.replica.getFrame().getTick() == InputFrame.NO_TICK; i++)
        {
            step();
        }
        assertNotEquals(InputFrame.NO_TICK, client.replica.getFrame().getTick());
    }

    /**
     * Checks that the frame sampled at the last update is at the destination of the snapshot it applied.
     */
    private void checkDestination()
    {
        final int roundTrip = TickPacer.toTicks(client.session.getStats().getRoundTrip(), RATE);
        final int destination = client.replica.getSnapshotTick() + 1 + roundTrip + client.replica.getTargetInputLead();
        assertEquals(destination, client.replica.getFrame().getTick());
    }

    /**
     * Runs a window and checks that no frame of the client came late, with its last lead in {@code [1, target + 3]}.
     */
    private void checkOnTime()
    {
        final PlayerInput player = rig.getServer().replica.findInput(client.session.getPlayerId());
        final int late = player.getLate();
        final int missing = player.getMissing();
        run(WINDOW);
        assertEquals(late, player.getLate());
        assertEquals(missing, player.getMissing());
        final int lead = client.replica.getStats().getInputLead();
        assertTrue(lead >= 1 && lead <= client.replica.getTargetInputLead() + TickPacer.HIGH_MARGIN,
                   () -> "Lead: " + lead);
    }

    /**
     * Runs steps.
     *
     * @param steps The steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            step();
        }
    }

    /**
     * Runs one step: the script, the rig; once the snapshots the interpolation uses are known, checks that the
     * presentation tick follows the client updates, one per update whatever the world ticks it ran (ADR-0123): the
     * newest snapshot applied, plus the updates before this one since it was applied, less the delay, never
     * decreasing, within the snapshots used.
     */
    private void step()
    {
        step(true);
    }

    /**
     * Runs one step, with or without the server, and checks the presentation tick (see {@link #step()}).
     *
     * @param server {@code true} to update the server too, {@code false} for a stalled server.
     */
    private void step(boolean server)
    {
        final ClientWorld replica = client.replica;
        final double presented = replica.getPresentationTick();
        final int snapshot = replica.getSnapshotTick();
        final int doubles = replica.getStats().getDoubleUpdates();
        final int skipped = replica.getStats().getSkippedUpdates();
        script.step();
        if (server)
        {
            rig.step();
        }
        else
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            replica.update(ReplicationRig.STEP);
        }
        if (replica.getSnapshotTick() != snapshot)
        {
            applied.addLast(Integer.valueOf(replica.getSnapshotTick()));
            if (applied.size() > SNAPSHOTS)
            {
                applied.removeFirst();
            }
            updates = 0;
        }
        if (applied.size() == SNAPSHOTS)
        {
            final int newest = applied.getLast().intValue();
            final double target = newest + (double) updates - DELAY;
            final double expected = Math.clamp(Math.max(presented, target), applied.getFirst().intValue(), newest);
            assertEquals(expected, replica.getPresentationTick());
            doublesChecked += replica.getStats().getDoubleUpdates() - doubles;
            skippedChecked += replica.getStats().getSkippedUpdates() - skipped;
        }
        updates++;
    }
}
