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

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test bodies that are polygons and compounds between a server and a client whose factory gives them no shape: the
 * client has the shapes of the server, predicts a body without correction, and allocates nothing in steady state
 * (REQ-DYN-006, REQ-MP-011, REQ-MP-013, ADR-0624).
 */
final class RigidBodyReplicationTest
{
    /** The type of the bodies shown. */
    private static final String SHOWN = "test:shown";
    /** The type of the bodies predicted. */
    private static final String PREDICTED = "test:predicted";
    /** Steps to join, then to send a new body. */
    private static final int SETTLE = 60;
    /** Bodies {@link #createShown()} creates. */
    private static final int SHOWN_COUNT = 8;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The time of the sessions. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** The network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The world of the server. */
    private final World serverWorld = new World();
    /** The world of the client. */
    private final World clientWorld = new World();
    /** The session of the server. */
    private NetworkServer server;
    /** The session of the client. */
    private NetworkClient client;
    /** The replication of the server. */
    private ServerWorld source;
    /** The replication of the client. */
    private ClientWorld replica;
    /** The positions of the server. */
    private TraitStorage<Transformable> positions;
    /** The bodies of the server. */
    private TraitStorage<RigidBody> bodies;
    /** The replicated objects of the server. */
    private Query sent;
    /** The positions of the client. */
    private TraitStorage<Transformable> shownPositions;
    /** The bodies of the client. */
    private TraitStorage<RigidBody> shownBodies;

    /**
     * Joins a client to a server, both with the dynamics, the one of the client without the proxies.
     */
    @BeforeEach
    void before()
    {
        final ReplicationSchema schema = schema();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        server = new NetworkServer(schema.configure(new ServerConfig("Yard", ReplicationRig.GAME, 1)), transport, time);
        source = new ServerWorld(serverWorld, server, schema);
        positions = source.register(StandardCodecs.TRANSFORMABLE);
        bodies = source.register(DynamicsCodecs.RIGID_BODY);
        sent = serverWorld.createQuery(source.getReplicated());
        serverWorld.addSystem(new DynamicsSystem(serverWorld));

        final ReplicationSchema same = schema();
        final ClientConfig config = new ClientConfig(transport.getLocalAddress(), "Ann", ReplicationRig.GAME, 1);
        client = new NetworkClient(same.configure(config), network.open(UdpTransport.EPHEMERAL_PORT), time);
        replica = new ClientWorld(clientWorld, client, same);
        shownPositions = replica.register(StandardCodecs.TRANSFORMABLE);
        shownBodies = replica.register(DynamicsCodecs.RIGID_BODY);
        clientWorld.addSystem(new DynamicsSystem(clientWorld, new TraitStorage<?>[]
        {
            replica.getProxies()
        }));
        client.connect();
        run(SETTLE);
    }

    /**
     * Closes the worlds and the sessions.
     */
    @AfterEach
    void after()
    {
        replica.close();
        client.close();
        source.close();
        server.close();
    }

    /**
     * Creates the schema, whose factories add nothing.
     *
     * @return The schema.
     */
    private static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(DynamicsCodecs.RIGID_BODY)
                                             .addObjectType(SHOWN, RigidBodyReplicationTest::addNothing)
                                             .addPredictedObjectType(PREDICTED, RigidBodyReplicationTest::addNothing)
                                             .build();
    }

    /**
     * Adds nothing to a new object.
     *
     * @param objectId The object.
     * @param ownerId Its owner.
     */
    private static void addNothing(long objectId, int ownerId)
    {
        // The traits come from the server.
    }

    /**
     * Runs steps of both sides.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            time.advance(ReplicationRig.STEP_NANOS);
            source.update(ReplicationRig.STEP);
            replica.update(ReplicationRig.STEP);
        }
    }

    /**
     * Creates a body that turns, and falls only if it is predicted.
     *
     * @param type The object type.
     * @param ownerId The owner.
     * @param x The horizontal position.
     * @return The body, without shape.
     */
    private RigidBody create(String type, int ownerId, double x)
    {
        final long objectId = source.create(type, ownerId);
        positions.add(objectId).setPosition(x, 0.0);
        final RigidBody body = bodies.add(objectId);
        body.setAngularVelocity(40.0 + x);
        body.setGravityScale(PREDICTED.equals(type) ? 1.0 : 0.0);
        return body;
    }

    /**
     * Creates a hammer: a handle, a head and a round end.
     *
     * @param length The half length of the handle.
     * @return The compound.
     */
    private static CompoundShape hammer(double length)
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(0.0, 0.0, length, 0.1, 0.0));
        shape.add(new OrientedBox(length, 0.0, 0.2, 0.5, 10.0));
        shape.add(new Circle(-length, 0.0, 0.15));
        return shape;
    }

    /**
     * Creates a wedge.
     *
     * @param length Its length.
     * @return The polygon.
     */
    private static ConvexPolygon wedge(double length)
    {
        return new ConvexPolygon(new double[]
        {
            0.0, 0.0, length, 0.0, 0.0, 0.7
        });
    }

    /**
     * Creates the bodies shown: two polygons, two compounds, two circles and two boxes, all different.
     */
    private void createShown()
    {
        create(SHOWN, 0, 0.0).setShape(wedge(1.1));
        create(SHOWN, 0, 10.0).setShape(hammer(1.3));
        create(SHOWN, 0, 20.0).setShape(wedge(1.7));
        create(SHOWN, 0, 30.0).setShape(hammer(0.9));
        create(SHOWN, 0, 40.0).setShape(new Circle(0.0, 0.0, 0.7));
        create(SHOWN, 0, 50.0).setShape(new OrientedBox(0.0, 0.0, 0.5, 0.8, 0.0));
        create(SHOWN, 0, 60.0).setShape(new Circle(0.0, 0.0, 1.1));
        create(SHOWN, 0, 70.0).setShape(new OrientedBox(0.0, 0.0, 1.2, 0.3, 0.0));
    }

    /**
     * Encodes a body.
     *
     * @param body The body.
     * @return Its bytes.
     */
    private static String encode(RigidBody body)
    {
        final NetWriter writer = new NetWriter(1024);
        DynamicsCodecs.RIGID_BODY.codec().write(body, writer);
        final byte[] bytes = new byte[writer.getSize()];
        writer.copyTo(bytes, 0);
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    /**
     * Checks that the client holds the bodies of the server, bit for bit.
     *
     * @param count The expected number of bodies.
     */
    private void assertSameBodies(int count)
    {
        for (int networkId = 1; networkId <= count; networkId++)
        {
            final long object = replica.findObject(networkId);
            RigidBody expected = null;
            for (int i = 0; i < sent.getCount(); i++)
            {
                final long candidate = sent.getId(i);
                if (source.getReplicated().get(candidate).getNetworkId() == networkId)
                {
                    expected = bodies.get(candidate);
                }
            }
            assertEquals(encode(expected), encode(shownBodies.get(object)));
            assertEquals(expected.getMass(), shownBodies.get(object).getMass());
            assertEquals(expected.getInertia(), shownBodies.get(object).getInertia());
        }
    }

    /**
     * The proxies have the shapes of the server, and follow one that changes.
     */
    @Test
    void testShapes()
    {
        createShown();
        run(SETTLE);
        for (int i = 0; i < sent.getCount(); i++)
        {
            bodies.get(sent.getId(i)).setAngularVelocity(0.0);
        }
        run(SETTLE);
        assertSameBodies(SHOWN_COUNT);

        final RigidBody changed = bodies.get(sent.getId(0));
        changed.setShape(hammer(2.0));
        run(SETTLE);
        assertSameBodies(SHOWN_COUNT);
        changed.setShape(wedge(2.0));
        run(SETTLE);
        assertSameBodies(SHOWN_COUNT);
    }

    /**
     * A thrown compound the client predicts from what it received stays the one of the server, without a correction.
     */
    @Test
    void testPrediction()
    {
        final RigidBody body = create(PREDICTED, client.getPlayerId(), 0.0);
        body.setShape(hammer(1.3));
        body.setVelocity(1.0, 3.0);
        run(SETTLE);
        final long object = replica.findObject(1);
        final int corrections = replica.getStats().getCorrections();
        final double before = shownPositions.get(object).getX();
        run(SETTLE * 5);
        assertEquals(corrections, replica.getStats().getCorrections());
        assertTrue(shownPositions.get(object).getX() > before + 1.0);
        assertTrue(shownBodies.get(object).isCompound());
    }

    /**
     * Turning bodies of every shape, all different, are sent, checked, applied and interpolated without allocation.
     */
    @Test
    void testAllocatesNothing()
    {
        createShown();
        run(SETTLE);
        final long allocated = AllocationMeasure.steadyState(() -> run(1000), ALLOCATION_TOLERANCE);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(0, replica.getStats().getDroppedSnapshots());
    }
}
