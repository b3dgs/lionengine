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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.traits.MovementSystem;

/**
 * Test that the steady state of the replication allocates nothing: a server world and two client worlds over a
 * loopback network, the server moving its balls every step, capturing and sending complete snapshots, the clients
 * receiving and applying them, with and without objects created and removed each step (REQ-MP-004, REQ-MP-008,
 * ADR-0113).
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

    /** Rig. */
    private ReplicationRig rig;
    /** Server side. */
    private ReplicationRig.ServerSide server;
    /** First client. */
    private ReplicationRig.ClientSide ann;
    /** Second client. */
    private ReplicationRig.ClientSide bob;
    /** The ball removed and created again each step, when churning. */
    private long churned;
    /** {@code true} to remove and create a ball each step. */
    private boolean churn;

    /**
     * Joins two clients, creates the balls and the movement systems of each side.
     */
    @BeforeEach
    void before()
    {
        rig = new ReplicationRig();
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
        for (int i = 0; i < STEPS; i++)
        {
            if (churn)
            {
                server.world.remove(churned);
                churned = server.ball(1, 0.0, 1.0);
            }
            rig.step();
        }
    }

    /**
     * Measures the steady state.
     */
    private void measure()
    {
        final int before = ann.replica.getSnapshotTick();
        final long allocated = AllocationMeasure.steadyState(this::round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(ann.replica.getSnapshotTick() > before + STEPS);
        assertEquals(BALLS, ann.state().size());
        assertEquals(ann.state(), bob.state());
        assertEquals(0, server.replica.getOversizedSnapshots());
    }

    /**
     * Moving replicated objects: capturing, sending, receiving and applying complete snapshots allocates nothing.
     */
    @Test
    void testMoving()
    {
        measure();
    }

    /**
     * One replicated object removed and one created at each step: the creations and removals of the proxies, their
     * factories included, allocate nothing either.
     */
    @Test
    void testChurn()
    {
        churn = true;
        measure();
    }
}
