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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.MovementSystem;

/**
 * Test that the steady state of the replication allocates nothing: a server world and two client worlds over a
 * loopback network, the server moving its balls every step, capturing its state, writing the delta of each client and
 * sending it, the clients receiving it, rebuilding its complete form, applying and acknowledging it, with and without
 * objects created and removed each step, with objects leaving and entering the relevance of a client, under the
 * network conditions of the convergence suite, with the input frames of scripted players, and with a predicted avatar
 * corrected and replayed (REQ-MP-004, REQ-MP-006,
 * REQ-MP-008, REQ-MP-009, REQ-MP-011, REQ-MP-012, REQ-MP-015, ADR-0113, ADR-0115, ADR-0118, ADR-0128).
 *
 * <p>
 * Measured with the shared steady-state measure of the core test JAR ({@link AllocationMeasure}) over rounds of
 * {@value #STEPS} steps.
 * </p>
 */
final class ReplicationAllocationTest
{
    /** Steps per measure. */
    private static final int STEPS = 3000;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Balls replicated, the snapshot fitting one datagram. */
    private static final int BALLS = 8;
    /** Steps that deliver a snapshot over the loopback network. */
    private static final int SETTLE = 6;
    /** The conditions of the convergence suite. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.1, 0.03, 0.2, 0.05, 0.1, 17L);

    /** Rig. */
    private ReplicationRig rig;
    /** Server side. */
    private ReplicationRig.ServerSide server;
    /** First client. */
    private ReplicationRig.ClientSide ann;
    /** Second client. */
    private ReplicationRig.ClientSide bob;
    /** Whether the presentation tick of the first client was behind its newest snapshot at a step of the round. */
    private boolean lagged;
    /** The ball removed and created again each step, when churning. */
    private long churned;
    /** {@code true} to remove and create a ball each step. */
    private boolean churn;
    /** The phase of the relevance, advanced each step. */
    private int phase;
    /** The scripts of the inputs of the clients, {@code null} without input. */
    private TestInputs.Script[] scripts;
    /** The walkers driven by the inputs of the players on the server. */
    private final Walker[] walkers =
    {
        new Walker(), new Walker()
    };

    /**
     * Joins two clients over a loopback network, creates the balls and the movement systems of each side.
     */
    @BeforeEach
    void before()
    {
        start(null);
    }

    /**
     * Joins two clients, creates the balls and the movement systems of each side.
     *
     * @param conditions The network conditions, {@code null} for none.
     */
    private void start(NetworkConditions conditions)
    {
        if (rig != null)
        {
            rig.close();
        }
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, conditions);
        server = rig.getServer();
        ann = rig.join("Ann");
        bob = rig.join("Bob");
        server.world.addSystem(new MovementSystem(server.world, server.transforms, server.moves), MovementSystem.SLOT);
        addMovement(ann);
        addMovement(bob);
        for (int i = 0; i < BALLS; i++)
        {
            churned = server.ball(i % 3, i, 1.0 + i);
        }
        rig.run(SETTLE);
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
     * Adds to a client a movement system that excludes the proxies.
     *
     * @param client The client.
     */
    private static void addMovement(ReplicationRig.ClientSide client)
    {
        final TraitStorage<?>[] excluded =
        {
            client.replica.getProxies()
        };
        client.world.addSystem(new MovementSystem(client.world, client.transforms, client.moves, excluded),
                               MovementSystem.SLOT);
    }

    /**
     * Runs one round of steps.
     */
    private void round()
    {
        lagged = false;
        for (int i = 0; i < STEPS; i++)
        {
            if (churn)
            {
                server.world.remove(churned);
                churned = server.ball(1, 0.0, 1.0);
            }
            phase++;
            if (scripts != null)
            {
                scripts[0].step();
                scripts[1].step();
            }
            rig.step();
            lagged |= ann.replica.getPresentationTick() < ann.replica.getSnapshotTick();
            if (scripts != null)
            {
                walkers[0].update(server.replica.inputOf(ann.session.getPlayerId()));
                walkers[1].update(server.replica.inputOf(bob.session.getPlayerId()));
            }
        }
    }

    /**
     * Tells whether a ball is relevant to a player: a third of the balls, changing every snapshot, are not relevant.
     *
     * @param playerId The player.
     * @param objectId The ball.
     * @return {@code true} if relevant.
     */
    private boolean isRelevant(int playerId, long objectId)
    {
        return (objectId + phase / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL + playerId) % 3 != 0;
    }

    /**
     * Measures the steady state, the clients receiving mostly deltas.
     */
    private void measure()
    {
        final int before = ann.replica.getSnapshotTick();
        final int deltas = ann.kinds.getDelta();
        final long allocated = AllocationMeasure.steadyState(this::round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(ann.replica.getSnapshotTick() > before + STEPS);
        assertTrue(ann.kinds.getDelta() - deltas > STEPS / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
        assertEquals(0, server.replica.getOversizedSnapshots());
        assertEquals(0, ann.replica.getDroppedSnapshots());
        assertTrue(lagged);
    }

    /**
     * Measures the steady state over a loopback network, where both clients apply the same snapshots.
     */
    private void measureSame()
    {
        measure();
        assertEquals(BALLS, ann.state().size());
        assertEquals(ann.state(), bob.state());
    }

    /**
     * Moving replicated objects: capturing, sending, receiving and applying complete snapshots allocates nothing.
     */
    @Test
    void testMoving()
    {
        measureSame();
    }

    /**
     * One replicated object removed and one created at each step: the creations and removals of the proxies, their
     * factories included, allocate nothing either.
     */
    @Test
    void testChurn()
    {
        churn = true;
        measureSame();
    }

    /**
     * A third of the balls leave the relevance of each client and others enter it every snapshot: the removals and
     * creations of the proxies through the deltas allocate nothing.
     */
    @Test
    void testRelevance()
    {
        server.replica.setRelevanceFilter(this::isRelevant);
        rig.run(SETTLE);
        measure();
        assertTrue(ann.state().size() < BALLS);
    }

    /**
     * The proxies shown 1 s behind, a ball removed and one created each step: the interpolation over the whole buffer
     * and the values of the objects appearing, taken from later snapshots, allocate nothing.
     */
    @Test
    void testLongDelay()
    {
        ann.replica.setInterpolationDelay(ClientWorld.MAX_INTERPOLATION_DELAY);
        bob.replica.setInterpolationDelay(ClientWorld.MAX_INTERPOLATION_DELAY);
        churn = true;
        rig.run(ClientWorld.INTERPOLATION_BUFFER * ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
        measureSame();
    }

    /**
     * Under loss, duplication, reordering and latency, with balls created and removed: the snapshots lost, the
     * baselines kept longer and the fragments allocate nothing.
     */
    @Test
    void testConditions()
    {
        start(CONDITIONS);
        churn = true;
        rig.run(SETTLE * 10);
        measure();
    }

    /**
     * Returns the updates of both clients that ran two ticks or none.
     *
     * @return The count.
     */
    private int adjustments()
    {
        return ann.replica.getDoubleUpdates()
               + ann.replica.getSkippedUpdates()
               + bob.replica.getDoubleUpdates()
               + bob.replica.getSkippedUpdates();
    }

    /**
     * Both clients play scripted inputs under the conditions of the convergence suite and the server reads the input
     * of each player every step: sampling, quantizing, sending and acknowledging the frames, buffering them, applying
     * them with the missing and late rules, driving the inputs, measuring and reporting the input lead and pacing the
     * client ticks (updates of two ticks or none) allocate nothing.
     */
    @Test
    void testInputFrames()
    {
        start(CONDITIONS);
        scripts = new TestInputs.Script[]
        {
            new TestInputs.Script(11, 40, 20, 13), new TestInputs.Script(7, 23, 5, 17)
        };
        ann.replica.setInputSource(scripts[0].getState());
        bob.replica.setInputSource(scripts[1].getState());
        for (int i = 0; i < SETTLE * 10; i++)
        {
            scripts[0].step();
            scripts[1].step();
            rig.step();
        }
        final int jumps = walkers[0].getJumps();
        final int adjustments = adjustments();
        measure();
        assertTrue(walkers[0].getJumps() > jumps + STEPS / 11);
        assertTrue(adjustments() > adjustments);
        assertTrue(walkers[1].getFiring() > 0);
        assertEquals(0, server.replica.getDroppedFrames());
    }

    /**
     * The first client predicts its avatar, moved by its scripted input on both sides, under the conditions of the
     * convergence suite: recording the frames and the predicted state, comparing them with each snapshot, writing the
     * server state and replaying the ticks after a wrong prediction allocate nothing.
     */
    @Test
    void testPrediction()
    {
        start(CONDITIONS);
        final long avatar = server.replica.create(TestTraits.CRATE, ann.session.getPlayerId());
        server.transforms.add(avatar).setPosition(0.0, 0.0);
        final AvatarSystem serverAvatars = AvatarSystem.server(server);
        final AvatarSystem annAvatars = AvatarSystem.client(ann);
        serverAvatars.stopRecording();
        annAvatars.stopRecording();
        scripts = new TestInputs.Script[]
        {
            new TestInputs.Script(11, 40, 20, 13), new TestInputs.Script(7, 23, 5, 17)
        };
        ann.replica.setInputSource(scripts[0].getState());
        bob.replica.setInputSource(scripts[1].getState());
        for (int i = 0; i < SETTLE * 10; i++)
        {
            scripts[0].step();
            scripts[1].step();
            rig.step();
        }
        final int corrections = ann.replica.getCorrections();
        final int replays = annAvatars.getReplays();
        measure();
        assertTrue(ann.replica.getCorrections() > corrections);
        assertTrue(annAvatars.getReplays() > replays);
        assertFalse(ann.replica.getProxies().has(ann.replica.findObject(server.replicated.get(avatar).getNetworkId())));
    }
}
