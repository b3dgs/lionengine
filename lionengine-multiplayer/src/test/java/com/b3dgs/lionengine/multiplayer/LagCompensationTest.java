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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the lag compensation: a trait read on the server as a player saw it equals what its client showed when it
 * sampled the input applied, whatever the network and the interpolation; the longest rewind; the cases where the
 * present value is used; and the absence of allocation (REQ-MP-018, REQ-MP-019, ADR-0563).
 */
final class LagCompensationTest
{
    /** Tolerance: the rounding of a view, at half a meter per tick. */
    private static final double EPSILON = 0.5 / ViewDelay.SCALE;
    /** Steps for the tick alignment to settle. */
    private static final int SETTLE = 120;
    /** Steps compared. */
    private static final int STEPS = 240;
    /** Allocation tolerance, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** What the client showed at each frame it sampled, by frame tick: the presentation tick and the position. */
    private final Map<Integer, double[]> shown = new HashMap<>();
    /** The value read. */
    private final Transformable seen = new Transformable();
    /** The rig. */
    private ReplicationRig rig;
    /** The server. */
    private ReplicationRig.ServerSide server;
    /** The client. */
    private ReplicationRig.ClientSide ann;
    /** The reader of the positions. */
    private PlayerViewReader<Transformable> positions;
    /** The target, moving. */
    private long target;
    /** The view tick of the last tick run. */
    private double view;
    /** {@code true} if the target was read at the last tick run. */
    private boolean read;

    /**
     * Joins a player and creates the target, moved then read by systems of the server at each tick.
     *
     * @param interval The snapshot interval.
     * @param conditions The network conditions, {@code null} for none.
     */
    private void start(int interval, NetworkConditions conditions)
    {
        rig = new ReplicationRig(interval, conditions);
        server = rig.getServer();
        positions = server.replica.createViewReader(TestTraits.TRANSFORM);
        ann = rig.join("Ann");
        target = server.ball(0, 0.0, 0.0);
        server.world.flush();
        server.world.addSystem(this::tick, 0);
    }

    /**
     * The system of the server: moves the target, then reads it as the player saw it.
     *
     * @param stepSeconds The step.
     */
    private void tick(double stepSeconds)
    {
        server.transforms.get(target).setPosition(server.replica.getTick() / 2.0, 0.0);
        view = server.replica.getViewTick(player());
        read = positions.read(player(), target, seen);
    }

    /**
     * Returns the player.
     *
     * @return The player id.
     */
    private int player()
    {
        return ann.session.getPlayerId();
    }

    /**
     * Runs one step, and records what the client showed when it sampled its frame.
     */
    private void step()
    {
        final double presented = ann.replica.getPresentationTick();
        final long proxy = ann.replica.findObject(1);
        double x = 0.0;
        if (proxy != World.NO_OBJECT)
        {
            x = ann.transforms.get(proxy).getX();
        }
        rig.step();
        shown.put(ann.replica.getFrame().getTick(), new double[]
        {
            presented, x
        });
    }

    /**
     * Runs steps.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            step();
        }
    }

    /**
     * Closes the sessions.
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
     * On a slow network, at each interpolation delay, the server reads the target exactly where the client showed it
     * when it sampled the frame applied, far behind the present position.
     *
     * @param delay The interpolation delay, in seconds.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 0.05, 0.1, 0.123
    })
    void testAsShown(double delay)
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, new NetworkConditions(0.08, 0.0, 0.0, 0.0, 0.0, 1L));
        ann.replica.setInterpolationDelay(delay);
        run(SETTLE);
        for (int i = 0; i < STEPS; i++)
        {
            step();
            final int tick = server.replica.frameOf(player()).getTick();
            final double[] screen = shown.get(tick);
            assertTrue(read);
            assertEquals(screen[0], view, 0.5 / ViewDelay.SCALE);
            assertEquals(screen[1], seen.getX(), EPSILON);
            assertTrue(tick - view > 60.0 * delay + 8.0, () -> "Tick " + tick + " saw " + view);
        }
    }

    /**
     * With losses, jitter and reordering, the frames taken on time are compensated at the tick shown; a frame missing
     * or late keeps the view within a few ticks of it.
     */
    @Test
    void testConditions()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, new NetworkConditions(0.06, 0.02, 0.1, 0.05, 0.1, 5L));
        run(SETTLE);
        final PlayerInput input = server.replica.findInput(player());
        int exact = 0;
        for (int i = 0; i < STEPS; i++)
        {
            final int faults = input.getMissing() + input.getLate();
            step();
            final double[] screen = shown.get(server.replica.frameOf(player()).getTick());
            if (faults == input.getMissing() + input.getLate() && screen != null)
            {
                assertEquals(screen[0], view, 0.5 / ViewDelay.SCALE);
                exact++;
            }
            assertTrue(read);
            assertEquals(view / 2.0, seen.getX(), EPSILON);
        }
        assertTrue(exact > STEPS / 2);
    }

    /**
     * The view is not older than the longest rewind, a rewind of {@code 0} turns the compensation off, and values out
     * of the range are refused.
     */
    @Test
    void testMaxRewind()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, new NetworkConditions(0.1, 0.0, 0.0, 0.0, 0.0, 1L));
        assertEquals(ServerWorld.DEFAULT_MAX_REWIND, server.replica.getMaxRewind());
        run(SETTLE);
        server.replica.setMaxRewind(0.1);
        step();
        assertEquals(server.replica.getTick() - 1 - 6.0, view, 1E-9);
        assertEquals(view / 2.0, seen.getX(), 1E-9);

        server.replica.setMaxRewind(0.0);
        step();
        assertEquals(ServerWorld.NO_VIEW, view);
        assertFalse(read);

        final ServerWorld replica = server.replica;
        assertThrows(IllegalArgumentException.class, () -> replica.setMaxRewind(-0.1));
        assertThrows(IllegalArgumentException.class, () -> replica.setMaxRewind(1.1));
        assertThrows(IllegalArgumentException.class, () -> replica.setMaxRewind(Double.NaN));
        assertEquals(0.0, replica.getMaxRewind());
    }

    /**
     * At one snapshot per tick, the 64 captures kept hold one second and four ticks: the longest rewind is reached.
     */
    @Test
    void testOldestCapture()
    {
        start(1, null);
        ann.replica.setInterpolationDelay(ClientWorld.MAX_INTERPOLATION_DELAY);
        server.replica.setMaxRewind(ServerWorld.MAX_REWIND);
        run(SETTLE);
        final int tick = server.replica.getTick();
        final SnapshotHistory history = new SnapshotHistory(1);
        for (int i = 0; i < SETTLE; i++)
        {
            history.start(tick + i);
        }
        assertEquals(tick + SETTLE - 1, history.getNewest());
        assertEquals(history.getNewest() - SnapshotHistory.SIZE + 1, history.getOldest());
        history.start(history.getNewest() + 5);
        assertEquals(history.getNewest(), history.getOldest());
        assertTrue(read);
        assertEquals(view / 2.0, seen.getX(), EPSILON);
    }

    /**
     * Without input frame there is no view; an unknown player and a trait out of the schema are refused; nothing
     * replicated at the object, or an object removed, uses the present value.
     */
    @Test
    void testPresent()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final ServerWorld replica = server.replica;
        assertEquals(ServerWorld.NO_VIEW, replica.getViewTick(player()));
        assertFalse(positions.read(player(), target, seen));
        assertThrows(IllegalArgumentException.class, () -> replica.getViewTick(9));
        assertThrows(IllegalArgumentException.class, () -> replica.createViewReader(null));
        final ReplicatedTrait<Transformable> other = new ReplicatedTrait<>("test:other",
                                                                           Transformable.TYPE,
                                                                           TestTraits.TRANSFORM.codec());
        assertThrows(IllegalArgumentException.class, () -> replica.createViewReader(other));
        run(SETTLE);
        assertTrue(replica.getViewTick(player()) > 0.0);

        final long local = server.world.create();
        server.transforms.add(local);
        final long removed = server.ball(0, 0.0, 0.0);
        server.world.flush();
        server.world.remove(removed);
        server.world.flush();
        seen.setPosition(7.0, 8.0);
        assertFalse(positions.read(player(), local, seen));
        assertFalse(positions.read(player(), removed, seen));
        assertEquals(7.0, seen.getX());
    }

    /**
     * An object its player predicts is seen in the present by that player, in the past by the others.
     */
    @Test
    void testPredicted()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final int bob = rig.join("Bob").session.getPlayerId();
        final long crate = server.replica.create(TestTraits.CRATE, player());
        server.transforms.add(crate).setPosition(3.0, 4.0);
        run(SETTLE);
        assertFalse(positions.read(player(), crate, seen));
        assertTrue(positions.read(bob, crate, seen));
        assertEquals(3.0, seen.getX());
        assertEquals(4.0, seen.getY());
    }

    /**
     * An object or a trait newer than the view has the value of its first snapshot, or is not read before any snapshot
     * holds it.
     */
    @Test
    void testAppeared()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        run(SETTLE);
        final PlayerViewReader<Gravity> gravities = server.replica.createViewReader(TestTraits.GRAVITY);
        final Gravity gravity = new Gravity();
        while (server.replica.getTick() % ServerConfig.DEFAULT_SNAPSHOT_INTERVAL != 1)
        {
            step();
        }
        server.gravities.add(target).setAcceleration(-3.0);
        server.world.flush();
        assertFalse(gravities.read(player(), target, gravity));
        run(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
        server.gravities.get(target).setAcceleration(-5.0);
        assertTrue(gravities.read(player(), target, gravity));
        assertEquals(-3.0, gravity.getAcceleration());
        run(SETTLE);
        assertTrue(gravities.read(player(), target, gravity));
        assertEquals(-5.0, gravity.getAcceleration());
    }

    /**
     * Encoding a view rounds to {@code 1/128} of a tick, keeps the delay within its bounds and marks no view.
     */
    @Test
    void testViewDelay()
    {
        assertEquals(ViewDelay.NONE, ViewDelay.encode(10, ServerWorld.NO_VIEW));
        assertEquals(0, ViewDelay.encode(10, 10.5));
        assertEquals(3 * ViewDelay.SCALE / 2, ViewDelay.encode(10, 8.5));
        assertEquals(1.5, ViewDelay.decode(ViewDelay.encode(10, 8.5)));
        assertEquals(ViewDelay.MAX, ViewDelay.encode(100_000, 1.0));
    }

    /**
     * Reading views allocates nothing in steady state.
     */
    @Test
    void testAllocation()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, new NetworkConditions(0.05, 0.0, 0.0, 0.0, 0.0, 1L));
        run(SETTLE);
        final long allocated = AllocationMeasure.steadyState(() -> rig.run(STEPS), ALLOCATION_TOLERANCE);
        assertTrue(read);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
