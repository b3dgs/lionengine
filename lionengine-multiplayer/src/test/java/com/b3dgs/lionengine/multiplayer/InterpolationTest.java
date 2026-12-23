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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Interpolation of the proxies of a client world between the buffered snapshots around the presentation tick
 * (REQ-MP-008, ADR-0038 section 5, ADR-0123).
 *
 * <p>
 * The server moves its balls by test code: at tick {@code T} the first ball is at {@code x = T / 2} with the velocity
 * {@code T}, so that the presented position is linear in the presentation tick and the velocity, whose codec does not
 * interpolate, is the value of the older snapshot.
 * </p>
 */
final class InterpolationTest
{
    /** Steps to settle after a change. */
    private static final int SETTLE = 30;
    /** Steps of a measure. */
    private static final int STEPS = 120;
    /** Default delay in ticks: 2 snapshot intervals of 3 ticks. */
    private static final double DEFAULT_DELAY_TICKS = 6.0;
    /** Tolerance of an interpolated position, in meters. */
    private static final double EPSILON = 1E-9;
    /** Steps checked holding after the delay grows from 0 to 0.5 s: fewer than its 30 ticks. */
    private static final int HELD = 27;
    /** Offset of the position of the second ball. */
    private static final double SECOND = 100.0;

    /** The rig. */
    private ReplicationRig rig;
    /** The server side. */
    private ReplicationRig.ServerSide server;
    /** The client side. */
    private ReplicationRig.ClientSide ann;
    /** The first ball on the server. */
    private long first;
    /** The second ball on the server, {@link World#NO_OBJECT} if none. */
    private long second = World.NO_OBJECT;

    /**
     * Returns the position of the first ball at a tick.
     *
     * @param tick The tick, fractional.
     * @return The position.
     */
    private static double positionOf(double tick)
    {
        return tick / 2.0;
    }

    /**
     * Returns the tick of the snapshot at or before a tick, snapshots every 3 ticks.
     *
     * @param tick The tick.
     * @return The snapshot tick.
     */
    private static int snapshotBefore(double tick)
    {
        final int interval = ServerConfig.DEFAULT_SNAPSHOT_INTERVAL;
        return (int) Math.floor(tick / interval) * interval;
    }

    /**
     * Creates the rig, joins a client and creates the first ball.
     *
     * @param interval The snapshot interval.
     * @param conditions The network conditions, {@code null} for none.
     */
    private void start(int interval, NetworkConditions conditions)
    {
        rig = new ReplicationRig(interval, conditions);
        server = rig.getServer();
        ann = rig.join("Ann");
        first = server.ball(0, 0.0, 0.0);
        server.world.flush();
        run(SETTLE);
    }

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
     * Moves the balls of the server to their values of the tick about to run, then runs one step.
     */
    private void step()
    {
        final int tick = server.replica.getTick();
        server.transforms.get(first).setPosition(positionOf(tick), 0.0);
        server.moves.get(first).setVelocity(tick, 0.0);
        if (second != World.NO_OBJECT)
        {
            server.transforms.get(second).setPosition(SECOND + tick, 0.0);
        }
        rig.step();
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
     * Returns the proxy of the first ball.
     *
     * @return The object.
     */
    private long proxy()
    {
        return ann.replica.findObject(1);
    }

    /**
     * The delay defaults to 2 snapshot intervals of the session, 0 before the acceptance; the presentation tick is
     * {@link ClientWorld#NO_SNAPSHOT} before the first snapshot.
     */
    @Test
    void testDefaultDelay()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);

        assertEquals(0.1, ann.replica.getInterpolationDelay(), EPSILON);
        final ReplicationRig.ClientSide dan = new ReplicationRig.ClientSide("Dan",
                                                                            rig.getAddress(),
                                                                            rig.getNetwork()
                                                                               .open(UdpTransport.EPHEMERAL_PORT),
                                                                            rig.getTime());
        assertEquals(0.0, dan.replica.getInterpolationDelay());
        assertEquals(ClientWorld.NO_SNAPSHOT, dan.replica.getPresentationTick());
        dan.replica.update(ReplicationRig.STEP);
        assertEquals(ClientWorld.NO_SNAPSHOT, dan.replica.getPresentationTick());
        dan.session.close();
    }

    /**
     * A delay outside {@code [0, 1]} s or not a number is refused; the bounds are accepted.
     *
     * @param seconds The refused delay.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -1E-9, 1.000_000_001, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testDelayRefused(double seconds)
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final ClientWorld replica = ann.replica;

        assertThrows(IllegalArgumentException.class, () -> replica.setInterpolationDelay(seconds));
        replica.setInterpolationDelay(0.0);
        assertEquals(0.0, replica.getInterpolationDelay());
        replica.setInterpolationDelay(ClientWorld.MAX_INTERPOLATION_DELAY);
        assertEquals(ClientWorld.MAX_INTERPOLATION_DELAY, replica.getInterpolationDelay());
    }

    /**
     * With the default delay, the proxies are shown 6 ticks behind the newest snapshot, the presentation tick advancing
     * one tick per update: the position is linear between two snapshots, equal to a snapshot value exactly at its tick
     * (ratios 0 and 1), and the velocity, whose codec does not interpolate, is the value of the older snapshot.
     */
    @Test
    void testLinear()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final long proxy = proxy();
        double previous = ann.replica.getPresentationTick();
        int exact = 0;
        int between = 0;
        for (int i = 0; i < STEPS; i++)
        {
            step();
            final double tick = ann.replica.getPresentationTick();
            final double x = ann.transforms.get(proxy).getX();

            assertEquals(previous + 1.0, tick);
            assertTrue(tick <= ann.replica.getSnapshotTick() - DEFAULT_DELAY_TICKS + 2.0, () -> "Tick " + tick);
            assertEquals(snapshotBefore(tick), ann.moves.get(proxy).getVelocityX());
            if (Double.compare(tick, snapshotBefore(tick)) == 0)
            {
                assertEquals(positionOf(tick), x);
                exact++;
            }
            else
            {
                assertEquals(positionOf(tick), x, EPSILON);
                assertNotEquals(positionOf(snapshotBefore(tick)), x);
                between++;
            }
            previous = tick;
        }
        assertEquals(STEPS / 3, exact);
        assertEquals(STEPS - STEPS / 3, between);
    }

    /**
     * Without a newer snapshot the presentation tick reaches the newest one and the proxies hold its values.
     */
    @Test
    void testHold()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final long proxy = proxy();
        final int newest = ann.replica.getSnapshotTick();
        for (int i = 0; i < SETTLE; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            ann.replica.update(ReplicationRig.STEP);
        }

        assertEquals(newest, ann.replica.getSnapshotTick());
        assertEquals(newest, ann.replica.getPresentationTick());
        assertEquals(positionOf(newest), ann.transforms.get(proxy).getX());
        assertEquals(newest, ann.moves.get(proxy).getVelocityX());
    }

    /**
     * An object appears with the first snapshot that holds it, at the value of that snapshot until the presentation
     * tick reaches it, then interpolated; it disappears with the first snapshot that lacks it, before the presentation
     * tick reaches it.
     */
    @Test
    void testAppearDisappear()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        second = server.ball(0, 0.0, 0.0);
        server.world.flush();
        while (ann.replica.findObject(2) == World.NO_OBJECT)
        {
            step();
        }
        final int appeared = ann.replica.getSnapshotTick();
        final long proxy = ann.replica.findObject(2);
        int held = 0;
        for (int i = 0; i < SETTLE; i++)
        {
            final double tick = ann.replica.getPresentationTick();
            final double x = ann.transforms.get(proxy).getX();
            if (tick <= appeared)
            {
                assertEquals(SECOND + appeared, x, () -> "Tick " + tick);
                held++;
            }
            else
            {
                assertEquals(SECOND + tick, x, EPSILON);
            }
            step();
        }
        assertEquals(DEFAULT_DELAY_TICKS + 1.0, held);

        server.world.remove(second);
        second = World.NO_OBJECT;
        while (ann.replica.findObject(2) != World.NO_OBJECT)
        {
            step();
        }
        assertTrue(ann.replica.getPresentationTick() < ann.replica.getSnapshotTick());
        assertFalse(ann.world.isAlive(proxy));
        assertEquals(positionOf(ann.replica.getPresentationTick()), ann.transforms.get(proxy()).getX(), EPSILON);
    }

    /**
     * A trait added to a replicated object appears on its proxy at once with the value of the first snapshot that holds
     * it, kept until the presentation tick reaches that snapshot.
     */
    @Test
    void testTraitAppears()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        final long proxy = proxy();
        server.gravities.add(first).setAcceleration(-server.replica.getTick());
        server.world.flush();
        while (!ann.gravities.has(proxy))
        {
            step();
            server.gravities.get(first).setAcceleration(-server.replica.getTick());
        }
        final int appeared = ann.replica.getSnapshotTick();

        assertTrue(ann.replica.getPresentationTick() < appeared);
        assertEquals(-appeared, ann.gravities.get(proxy).getAcceleration());
        run(SETTLE);
        assertTrue(ann.replica.getPresentationTick() > appeared);
        assertEquals(server.gravities.get(first).getAcceleration(), ann.gravities.get(proxy).getAcceleration());
    }

    /**
     * A smaller delay moves the presentation tick forward at once; a larger one holds it until the delay is reached;
     * it never moves backward.
     */
    @Test
    void testDelayChange()
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, null);
        ann.replica.setInterpolationDelay(0.0);
        step();

        assertEquals(ann.replica.getSnapshotTick(), ann.replica.getPresentationTick());
        assertEquals(positionOf(ann.replica.getSnapshotTick()), ann.transforms.get(proxy()).getX());

        ann.replica.setInterpolationDelay(0.5);
        final double held = ann.replica.getPresentationTick();
        for (int i = 0; i < HELD; i++)
        {
            step();
            assertEquals(held, ann.replica.getPresentationTick());
        }
        run(SETTLE);
        final double tick = ann.replica.getPresentationTick();
        assertTrue(tick > held, () -> "Tick " + tick);
        assertEquals(positionOf(tick), ann.transforms.get(proxy()).getX(), EPSILON);
    }

    /**
     * A delay longer than the buffer of 32 snapshots shows the oldest of them: a snapshot every tick, a delay of 60
     * ticks, the presentation tick 31 ticks behind the newest.
     */
    @Test
    void testBuffer()
    {
        start(1, null);
        ann.replica.setInterpolationDelay(ClientWorld.MAX_INTERPOLATION_DELAY);
        run(SETTLE * 2);
        for (int i = 0; i < STEPS; i++)
        {
            step();
            final int newest = ann.replica.getSnapshotTick();

            assertEquals(newest - ClientWorld.INTERPOLATION_BUFFER + 1.0, ann.replica.getPresentationTick());
            assertEquals(positionOf(newest - ClientWorld.INTERPOLATION_BUFFER + 1.0),
                         ann.transforms.get(proxy()).getX());
        }
    }

    /**
     * Under the conditions of the convergence suite, the presentation tick never moves backward nor passes the newest
     * snapshot applied, and the position, linear on the server, is the position of the presentation tick whichever
     * snapshots were lost.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        1L, 2L, 3L
    })
    void testConditions(long seed)
    {
        start(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, new NetworkConditions(0.1, 0.03, 0.2, 0.05, 0.1, seed));
        double previous = ann.replica.getPresentationTick();
        for (int i = 0; i < STEPS * 5; i++)
        {
            step();
            final double tick = ann.replica.getPresentationTick();
            final Transformable transform = ann.transforms.get(proxy());

            assertTrue(tick >= previous);
            assertTrue(tick <= ann.replica.getSnapshotTick());
            assertEquals(positionOf(tick), transform.getX(), EPSILON);
            previous = tick;
        }
        assertTrue(previous > STEPS * 4);
    }

    /**
     * The interpolation of a codec gives its endpoints at the ratios 0 and 1.
     */
    @Test
    void testCodecEndpoints()
    {
        final Transformable from = new Transformable();
        from.setPosition(1.5, -2.0);
        final Transformable to = new Transformable();
        to.setPosition(7.25, 3.0);
        final Transformable out = new Transformable();
        final TraitCodec<Transformable> codec = TestTraits.TRANSFORM.codec();

        assertTrue(codec.interpolate(from, to, 0.0, out));
        assertEquals(1.5, out.getX());
        assertEquals(-2.0, out.getY());
        assertTrue(codec.interpolate(from, to, 1.0, out));
        assertEquals(7.25, out.getX());
        assertEquals(3.0, out.getY());
        assertFalse(TestTraits.MOVE.codec().interpolate(null, null, 0.5, null));
    }
}
