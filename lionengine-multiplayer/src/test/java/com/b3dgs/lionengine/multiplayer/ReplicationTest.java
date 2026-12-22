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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the replication of a server world to two client worlds over a loopback network with complete snapshots:
 * convergence on the values of each snapshot tick, creations, removals, trait additions and removals, factories,
 * network ids and owners, the exclusion of the proxies from the client systems, and a new pair of worlds on the same
 * sessions (REQ-MP-004, REQ-MP-005, REQ-MP-008, REQ-STD-011, ADR-0038, ADR-0113).
 */
final class ReplicationTest
{
    /** Steps of the convergence scenario. */
    private static final int SCENARIO_STEPS = 300;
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
    /** Encoded server states, by tick. */
    private final Map<Integer, Map<Integer, String>> serverStates = new HashMap<>();

    /**
     * Joins two clients.
     */
    @BeforeEach
    void before()
    {
        rig = new ReplicationRig();
        server = rig.getServer();
        ann = rig.join("Ann");
        bob = rig.join("Bob");
        // Without delay the proxies present the newest snapshot applied: its values exactly (ADR-0123).
        ann.replica.setInterpolationDelay(0.0);
        bob.replica.setInterpolationDelay(0.0);
        // The snapshot of the last step may still arrive.
        serverStates.put(Integer.valueOf(server.replica.getTick() - 1), server.state());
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
     * Runs one step, recording the server state of the tick and checking each client that applied a snapshot.
     *
     * @return The number of clients that applied a snapshot during the step.
     */
    private int checkedStep()
    {
        final int annTick = ann.replica.getSnapshotTick();
        final int bobTick = bob.replica.getSnapshotTick();
        final int tick = server.replica.getTick();
        rig.getTime().advance(ReplicationRig.STEP_NANOS);
        server.replica.update(ReplicationRig.STEP);
        serverStates.put(Integer.valueOf(tick), server.state());
        ann.replica.update(ReplicationRig.STEP);
        bob.replica.update(ReplicationRig.STEP);
        return check(ann, annTick) + check(bob, bobTick);
    }

    /**
     * Checks a client against the server state of its snapshot tick, if it applied a new one.
     *
     * @param client The client.
     * @param before Its snapshot tick before the step.
     * @return {@code 1} if it applied a snapshot, {@code 0} otherwise.
     */
    private int check(ReplicationRig.ClientSide client, int before)
    {
        final int tick = client.replica.getSnapshotTick();
        int applied = 0;
        if (tick != before)
        {
            assertTrue(tick > before);
            assertEquals(0, tick % ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
            assertEquals(serverStates.get(Integer.valueOf(tick)), client.state(), () -> "Tick " + tick);
            applied = 1;
        }
        return applied;
    }

    /**
     * Over a scenario of creations, moves, trait additions and removals and removals, each client holds after every
     * applied snapshot exactly the replicated objects and values of the server at the tick of that snapshot.
     */
    @Test
    void testConvergence()
    {
        final long first = server.ball(0, 1.0, 2.0);
        final long second = server.ball(1, -1.0, -3.0);
        server.world.flush();
        long third = World.NO_OBJECT;
        int applied = 0;
        for (int step = 0; step < SCENARIO_STEPS; step++)
        {
            final double t = step;
            if (step < 100)
            {
                server.transforms.get(first).setPosition(t, t * 0.5);
            }
            if (step == 10)
            {
                third = server.world.create();
                server.transforms.add(third).setPosition(5.0, 5.0);
                server.collides.add(third).setSize(2.0, 3.0);
                server.replica.replicate(third, TestTraits.CRATE, 2);
            }
            else if (step == 40)
            {
                server.gravities.add(second).setAcceleration(-9.81);
            }
            else if (step == 70)
            {
                server.moves.remove(second);
            }
            else if (step == 100)
            {
                server.world.remove(first);
            }
            else if (step == 130)
            {
                server.replica.getReplicated().remove(third);
            }
            else if (step == 160)
            {
                server.replica.replicate(third, TestTraits.BALL, 0);
            }
            applied += checkedStep();
        }

        assertTrue(applied > SCENARIO_STEPS / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
        assertEquals(server.state().size(), ann.state().size());
        assertEquals(2, ann.state().size());
        assertEquals(ann.state(), bob.state());
    }

    /**
     * The factories run once per new object: on the server for {@link ServerWorld#create(String, int)} only, on each
     * client for each object a snapshot brings; their client-only traits stay; network ids, types and owners follow the
     * server, and {@link ClientWorld#findObject(int)} finds the proxies.
     */
    @Test
    void testFactoriesAndIds()
    {
        final long ball = server.ball(3, 0.0, 0.0);
        final long crate = server.world.create();
        server.replica.replicate(crate, TestTraits.CRATE, 0);
        rig.run(SETTLE);

        assertEquals(1, server.balls.getCreated());
        assertEquals(0, server.crates.getCreated());
        assertEquals(1, server.replica.getReplicated().get(ball).getNetworkId());
        assertEquals(2, server.replica.getReplicated().get(crate).getNetworkId());
        for (final ReplicationRig.ClientSide client : new ReplicationRig.ClientSide[]
        {
            ann, bob
        })
        {
            assertEquals(1, client.balls.getCreated());
            assertEquals(1, client.crates.getCreated());
            final long proxy = client.replica.findObject(1);
            assertEquals(client.balls.getLast(), proxy);
            assertEquals(client.crates.getLast(), client.replica.findObject(2));
            assertEquals(World.NO_OBJECT, client.replica.findObject(3));
            final Replicated mark = client.replica.getReplicated().get(proxy);
            assertEquals(1, mark.getNetworkId());
            assertEquals(TestTraits.BALL, mark.getTypeId());
            assertEquals(3, mark.getOwnerId());
            assertEquals(3, client.tags.get(proxy).owner);
            assertTrue(client.replica.getProxies().has(proxy));
            assertEquals("NetProxy", client.replica.getProxies().get(proxy).toString());
            assertTrue(client.transforms.has(proxy));
            assertFalse(client.gravities.has(proxy));
        }
        rig.run(SETTLE);
        assertEquals(1, ann.balls.getCreated());
    }

    /**
     * A replicated trait added by a client factory is kept, and receives the value of the snapshot.
     */
    @Test
    void testFactoryTraitKept()
    {
        final List<TraitStorage<Transformable>> storage = new ArrayList<>();
        final List<Transformable> added = new ArrayList<>();
        final ReplicationSchema schema = TestTraits.traits()
                                                   .addObjectType(TestTraits.BALL,
                                                                  (objectId, ownerId) -> added.add(storage.get(0)
                                                                                                          .add(objectId)))
                                                   .addPredictedObjectType(TestTraits.CRATE, new TagFactory())
                                                   .setActions(TestInputs.ACTIONS)
                                                   .build();
        final ClientConfig config = new ClientConfig(rig.getAddress(),
                                                     "Carl",
                                                     ReplicationRig.GAME,
                                                     ReplicationRig.VERSION);
        final NetworkClient session = new NetworkClient(schema.configure(config),
                                                        rig.getNetwork().open(UdpTransport.EPHEMERAL_PORT),
                                                        rig.getTime());
        final ClientWorld carl = new ClientWorld(new World(), session, schema);
        storage.add(carl.register(TestTraits.TRANSFORM));
        session.connect();
        server.ball(0, 7.0, 0.0);
        for (int i = 0; i < SETTLE * 2; i++)
        {
            rig.step();
            carl.update(ReplicationRig.STEP);
        }

        final long proxy = carl.findObject(1);
        assertEquals(1, added.size());
        assertSame(added.get(0), storage.get(0).get(proxy));
        assertEquals(7.0, storage.get(0).get(proxy).getX());
        session.close();
    }

    /**
     * Every standard trait goes through a snapshot with its values exact, infinite and negative zero included.
     */
    @Test
    void testEveryTraitKind()
    {
        final long ball = server.ball(0, -0.0, Double.MIN_VALUE);
        server.world.flush();
        server.transforms.get(ball).setSize(1.5, Double.MAX_VALUE);
        server.moves.get(ball).setMaxSpeed(Double.POSITIVE_INFINITY);
        server.gravities.add(ball).setTerminalVelocity(12.25);
        final Jumpable jump = server.jumps.add(ball);
        jump.setImpulse(6.5);
        jump.setCutFactor(0.25);
        jump.setGrounded(true);
        jump.setVariableHeight(false);
        final Collidable collide = server.collides.add(ball);
        collide.setSize(0.75, 1.25);
        collide.setOffset(-0.5, 0.125);
        collide.setLayer(0x8000_0001);
        collide.setMask(-2);
        collide.setTrigger(true);
        server.lifetimes.add(ball).setDuration(3.0);
        rig.run(SETTLE);

        final long proxy = ann.replica.findObject(1);
        final Transformable transform = ann.transforms.get(proxy);
        assertEquals(Double.doubleToRawLongBits(-0.0), Double.doubleToRawLongBits(transform.getX()));
        assertEquals(Double.MAX_VALUE, transform.getHeight());
        assertEquals(Double.MIN_VALUE, ann.moves.get(proxy).getVelocityX());
        assertEquals(Double.POSITIVE_INFINITY, ann.moves.get(proxy).getMaxSpeed());
        assertEquals(12.25, ann.gravities.get(proxy).getTerminalVelocity());
        assertEquals(6.5, ann.jumps.get(proxy).getImpulse());
        assertEquals(0.25, ann.jumps.get(proxy).getCutFactor());
        assertTrue(ann.jumps.get(proxy).isGrounded());
        assertFalse(ann.jumps.get(proxy).isVariableHeight());
        assertEquals(0x8000_0001, ann.collides.get(proxy).getLayer());
        assertEquals(-2, ann.collides.get(proxy).getMask());
        assertTrue(ann.collides.get(proxy).isTrigger());
        assertEquals(0.125, ann.collides.get(proxy).getOffsetY());
        assertEquals(3.0, ann.lifetimes.get(proxy).getDuration());
        assertEquals(server.state(), ann.state());
    }

    /**
     * The proxies are not simulated by the client systems that exclude {@link NetProxy}: their position changes only
     * with the snapshots, while a client-only object moves (REQ-STD-011).
     */
    @Test
    void testProxiesExcluded()
    {
        final TraitStorage<?>[] excluded =
        {
            ann.replica.getProxies()
        };
        ann.world.addSystem(new GravitySystem(ann.world, ann.moves, ann.gravities, excluded), GravitySystem.SLOT);
        ann.world.addSystem(new MovementSystem(ann.world, ann.transforms, ann.moves, excluded), MovementSystem.SLOT);
        server.world.addSystem(new MovementSystem(server.world, server.transforms, server.moves), MovementSystem.SLOT);
        final long local = ann.world.create();
        ann.transforms.add(local);
        ann.moves.add(local).setVelocity(60.0, 0.0);
        ann.world.flush();
        server.ball(0, 0.0, 60.0);
        rig.run(SETTLE);

        final long proxy = ann.replica.findObject(1);
        for (int i = 0; i < SETTLE; i++)
        {
            final int tick = ann.replica.getSnapshotTick();
            final double before = ann.transforms.get(proxy).getX();
            rig.step();
            if (ann.replica.getSnapshotTick() == tick)
            {
                assertEquals(before, ann.transforms.get(proxy).getX());
            }
            else
            {
                assertNotEquals(before, ann.transforms.get(proxy).getX());
            }
        }
        assertEquals(SETTLE * 2.0, ann.transforms.get(local).getX(), 1E-9);
    }

    /**
     * Closed server and client worlds stop replicating; new worlds with schemas rebuilt for their factories work on the
     * same sessions, the server tick going on.
     */
    @Test
    void testNewWorlds()
    {
        server.ball(0, 1.0, 0.0);
        rig.run(SETTLE);
        final int tick = server.replica.getTick();
        server.replica.close();
        ann.replica.close();
        server.replica.close();

        final Side nextServer = new Side();
        final ServerWorld serverWorld = new ServerWorld(nextServer.world, server.session, nextServer.schema);
        nextServer.bind(serverWorld::register, serverWorld.getReplicated());
        final Side nextAnn = new Side();
        final ClientWorld annWorld = new ClientWorld(nextAnn.world, ann.session, nextAnn.schema);
        nextAnn.bind(annWorld::register, annWorld.getReplicated());
        final long ball = serverWorld.create(TestTraits.CRATE, 1);
        nextServer.transforms.add(ball).setPosition(4.0, 2.0);
        for (int i = 0; i < SETTLE; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            serverWorld.update(ReplicationRig.STEP);
            annWorld.update(ReplicationRig.STEP);
        }

        assertEquals(tick + SETTLE, serverWorld.getTick());
        assertEquals(tick + SETTLE, server.session.getTick());
        assertEquals(1, nextAnn.state().size());
        assertEquals(nextServer.state(), nextAnn.state());
        assertEquals(1, nextAnn.crates.getCreated());
        assertEquals(1, ann.state().size());
    }
}
