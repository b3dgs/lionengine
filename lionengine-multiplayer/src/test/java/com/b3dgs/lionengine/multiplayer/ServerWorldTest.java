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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the server world: its construction checks, the registration of the replicated traits, the creation and marking
 * of replicated objects with their network ids and factories, the tick and the snapshot interval, and the snapshots
 * too large for a datagram or for a message (REQ-MP-004, REQ-MP-005, ADR-0038, ADR-0113).
 */
final class ServerWorldTest
{
    /** Snapshots a run of this many steps sends at the default interval. */
    private static final int RUN = 30;
    /** Number of replicated objects of the oversized scenario. */
    private static final int OBJECTS = 8;
    /** Bytes the codec of the blob writes. */
    private static final int BLOB_BYTES = 40_000;
    /** Id of the object type of the blobs. */
    private static final String BLOB_TYPE = "test:thing";
    /** The trait type of the blobs. */
    private static final TraitType<Blob> BLOB_TYPE_TRAIT = new TraitType<>()
    {
        @Override
        public Blob create()
        {
            return new Blob();
        }

        @Override
        public void reset(Blob trait)
        {
            // Nothing to reset.
        }
    };
    /** The replicated blob trait: a codec writing 40,000 bytes. */
    private static final ReplicatedTrait<Blob> BLOB = new ReplicatedTrait<>("test:blob",
                                                                            BLOB_TYPE_TRAIT,
                                                                            new BlobCodec());

    /** The sessions to close. */
    private final List<NetworkServer> sessions = new ArrayList<>();

    /**
     * Closes the sessions of the test.
     */
    @AfterEach
    void after()
    {
        for (final NetworkServer session : sessions)
        {
            session.close();
        }
    }

    /**
     * A trait of the blobs, with no state.
     */
    private static final class Blob
    {
        /**
         * Creates a blob.
         */
        Blob()
        {
            super();
        }
    }

    /**
     * A codec writing 40,000 bytes for each trait.
     */
    private static final class BlobCodec implements TraitCodec<Blob>
    {
        @Override
        public void write(Blob trait, NetWriter writer)
        {
            for (int i = 0; i < BLOB_BYTES; i++)
            {
                writer.writeByte((byte) 0);
            }
        }

        @Override
        public void read(NetReader reader, Blob trait)
        {
            for (int i = 0; i < BLOB_BYTES; i++)
            {
                reader.readByte();
            }
        }
    }

    /**
     * A codec that does nothing.
     *
     * @param <T> The trait class.
     */
    private static final class NoCodec<T> implements TraitCodec<T>
    {
        @Override
        public void write(T trait, NetWriter writer)
        {
            // Nothing to write.
        }

        @Override
        public void read(NetReader reader, T trait)
        {
            // Nothing to read.
        }
    }

    /**
     * A counter of the snapshots a client received.
     */
    private static final class Counter implements MessageListener<SnapshotMessage>
    {
        /** The number of snapshots. */
        int count;

        /**
         * Creates a counter.
         */
        Counter()
        {
            super();
        }

        @Override
        public void onMessage(int senderId, SnapshotMessage message)
        {
            count++;
        }
    }

    /**
     * A server world with a schema of one trait whose codec writes 40,000 bytes, and clients that count the snapshots
     * they receive.
     */
    private static final class BlobWorld
    {
        /** The schema. */
        final ReplicationSchema schema = new ReplicationSchemaBuilder().addTrait(BLOB)
                                                                       .addObjectType(BLOB_TYPE,
                                                                                      (objectId, ownerId) ->
                                                                                      {
                                                                                          // Nothing to add.
                                                                                      })
                                                                       .build();
        /** The world. */
        final World world = new World();
        /** The time. */
        final ControllableNetworkTime time = new ControllableNetworkTime();
        /** The network. */
        final LoopbackNetwork network = new LoopbackNetwork();
        /** The clients. */
        final List<NetworkClient> clients = new ArrayList<>();
        /** The snapshots received by the clients. */
        final Counter counter = new Counter();
        /** The server session. */
        final NetworkServer session;
        /** The server world. */
        final ServerWorld replica;
        /** The storage of the blobs. */
        final TraitStorage<Blob> blobs;
        /** The address of the server. */
        final NetAddress address;

        /**
         * Creates a server world.
         */
        BlobWorld()
        {
            final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
            address = transport.getLocalAddress();
            session = new NetworkServer(schema.configure(new ServerConfig("Test", ReplicationRig.GAME, 1)),
                                        transport,
                                        time);
            replica = new ServerWorld(world, session, schema);
            blobs = replica.register(BLOB);
        }

        /**
         * Creates a replicated object with a blob.
         */
        void addBlob()
        {
            blobs.add(replica.create(BLOB_TYPE, 0));
        }

        /**
         * Joins clients and steps until they are connected.
         *
         * @param count The number of clients.
         */
        void join(int count)
        {
            for (int i = 0; i < count; i++)
            {
                final ClientConfig config = new ClientConfig(address, "P" + i, ReplicationRig.GAME, 1);
                final NetworkClient client = new NetworkClient(schema.configure(config),
                                                               network.open(UdpTransport.EPHEMERAL_PORT),
                                                               time);
                client.addMessageListener(schema.getSnapshotType(), counter);
                client.connect();
                clients.add(client);
            }
            for (int i = 0; i < RUN; i++)
            {
                step();
            }
        }

        /**
         * Runs one step: the time, the server world, then each client session.
         */
        void step()
        {
            time.advance(ReplicationRig.STEP_NANOS);
            replica.update(ReplicationRig.STEP);
            for (final NetworkClient client : clients)
            {
                client.update();
            }
        }

        /**
         * Closes the sessions.
         */
        void close()
        {
            for (final NetworkClient client : clients)
            {
                client.close();
            }
            session.close();
        }
    }

    /**
     * A server world over its own network, without the traits registered by the game.
     */
    private final class Fresh
    {
        /** The side. */
        final Side side = new Side();
        /** The session. */
        final NetworkServer session;
        /** The server world. */
        final ServerWorld replica;

        /**
         * Creates a server world.
         *
         * @param tick The tick of the session before the creation.
         */
        Fresh(int tick)
        {
            session = newSession(side.schema.configure(new ServerConfig("Test", ReplicationRig.GAME, 1)));
            session.setTick(tick);
            replica = new ServerWorld(side.world, session, side.schema);
        }
    }

    /**
     * Creates a server session on its own network, closed after the test.
     *
     * @param config The configuration.
     * @return The session.
     */
    private NetworkServer newSession(ServerConfig config)
    {
        final NetworkServer session = new NetworkServer(config,
                                                        new LoopbackNetwork().open(UdpTransport.DEFAULT_PORT),
                                                        new ControllableNetworkTime());
        sessions.add(session);
        return session;
    }

    /**
     * Creates a server world at the tick {@code 0}, without any trait registered by the game.
     *
     * @return The server world.
     */
    private Fresh fresh()
    {
        return new Fresh(0);
    }

    /**
     * A null world, session or schema is refused.
     *
     * @param which The index of the null argument: {@code 0} for the world, {@code 1} for the session, {@code 2} for
     *            the schema.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2
    })
    void testConstructorNull(int which)
    {
        final Fresh other = fresh();
        final World world;
        final NetworkServer session;
        final ReplicationSchema schema;
        if (which == 0)
        {
            world = null;
        }
        else
        {
            world = new World();
        }
        if (which == 1)
        {
            session = null;
        }
        else
        {
            session = other.session;
        }
        if (which == 2)
        {
            schema = null;
        }
        else
        {
            schema = other.side.schema;
        }

        assertThrows(IllegalArgumentException.class, () -> new ServerWorld(world, session, schema));
    }

    /**
     * A session whose configuration lacks the schema hash is refused.
     */
    @Test
    void testConstructorWithoutHash()
    {
        final ReplicationSchema schema = new Side().schema;
        final NetworkServer session = newSession(new ServerConfig("Test", ReplicationRig.GAME, 1));
        final World world = new World();

        assertThrows(IllegalArgumentException.class, () -> new ServerWorld(world, session, schema));
    }

    /**
     * A session with the schema hash but without the snapshot message type is refused.
     */
    @Test
    void testConstructorWithoutSnapshotType()
    {
        final ReplicationSchema schema = new Side().schema;
        final ServerConfig config = new ServerConfig("Test", ReplicationRig.GAME, 1);
        final NetworkServer session = newSession(config.withExtraContentHash(schema.hash()));
        final World world = new World();

        assertThrows(IllegalArgumentException.class, () -> new ServerWorld(world, session, schema));
    }

    /**
     * A session with the schema hash and the snapshot type but without the input type is refused.
     */
    @Test
    void testConstructorWithoutInputType()
    {
        final ReplicationSchema schema = new Side().schema;
        final ServerConfig config = new ServerConfig("Test", ReplicationRig.GAME, 1);
        final NetworkServer session = newSession(config.withExtraContentHash(schema.hash())
                                                       .withMessageTypes(schema.getSnapshotType()));
        final World world = new World();

        assertThrows(IllegalArgumentException.class, () -> new ServerWorld(world, session, schema));
    }

    /**
     * A world that already holds the replication trait is refused.
     */
    @Test
    void testConstructorSecondOnWorld()
    {
        final Fresh first = fresh();
        final NetworkServer session = first.session;
        final World world = first.side.world;
        final ReplicationSchema schema = first.side.schema;

        assertThrows(IllegalArgumentException.class, () -> new ServerWorld(world, session, schema));
    }

    /**
     * A trait outside the schema is refused.
     */
    @Test
    void testRegisterNotInSchema()
    {
        final Fresh fresh = fresh();
        final ReplicatedTrait<Tag> other = new ReplicatedTrait<>("test:other", Tag.TYPE, new NoCodec<>());

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.register(other));
    }

    /**
     * A null trait is refused.
     */
    @Test
    void testRegisterNull()
    {
        final Fresh fresh = fresh();

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.register(null));
    }

    /**
     * A trait registered twice is refused.
     */
    @Test
    void testRegisterTwice()
    {
        final Fresh fresh = fresh();
        fresh.replica.register(TestTraits.TRANSFORM);

        assertThrows(IllegalStateException.class, () -> fresh.replica.register(TestTraits.TRANSFORM));
    }

    /**
     * A trait registered after the first update is refused: the first update registered them all.
     */
    @Test
    void testRegisterAfterUpdate()
    {
        final Fresh fresh = fresh();
        fresh.replica.update(ReplicationRig.STEP);

        assertThrows(IllegalStateException.class, () -> fresh.replica.register(TestTraits.TRANSFORM));
    }

    /**
     * A trait type the game registered on the world first is refused.
     */
    @Test
    void testRegisterTypeTakenByGame()
    {
        final Fresh fresh = fresh();
        fresh.side.world.register(Transformable.TYPE);

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.register(TestTraits.TRANSFORM));
    }

    /**
     * An object type outside the schema is refused, for a creation and for a mark.
     */
    @Test
    void testUnknownType()
    {
        final Fresh fresh = fresh();
        final long object = fresh.side.world.create();

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.create("test:unknown", 0));
        assertThrows(IllegalArgumentException.class, () -> fresh.replica.replicate(object, "test:unknown", 0));
    }

    /**
     * A negative owner is refused, for a creation and for a mark.
     */
    @Test
    void testNegativeOwner()
    {
        final Fresh fresh = fresh();
        final long object = fresh.side.world.create();

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.create(TestTraits.BALL, -1));
        assertThrows(IllegalArgumentException.class, () -> fresh.replica.replicate(object, TestTraits.BALL, -1));
    }

    /**
     * A creation or a mark after the close is refused.
     */
    @Test
    void testChangesAfterClose()
    {
        final Fresh fresh = fresh();
        final long object = fresh.side.world.create();
        fresh.replica.close();

        assertThrows(IllegalStateException.class, () -> fresh.replica.create(TestTraits.BALL, 0));
        assertThrows(IllegalStateException.class, () -> fresh.replica.replicate(object, TestTraits.BALL, 0));
    }

    /**
     * An alive object already replicated is refused.
     */
    @Test
    void testReplicateTwice()
    {
        final Fresh fresh = fresh();
        final long object = fresh.replica.create(TestTraits.BALL, 0);
        fresh.side.world.flush();

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.replicate(object, TestTraits.BALL, 0));
    }

    /**
     * A stale object ID is refused.
     */
    @Test
    void testReplicateStale()
    {
        final Fresh fresh = fresh();
        final long object = fresh.side.world.create();
        fresh.side.world.flush();
        fresh.side.world.remove(object);
        fresh.side.world.flush();

        assertThrows(IllegalArgumentException.class, () -> fresh.replica.replicate(object, TestTraits.BALL, 0));
    }

    /**
     * The network ids follow the order of the calls, creations and marks together, with the types and owners given.
     */
    @Test
    void testNetworkIds()
    {
        final Fresh fresh = fresh();
        final long first = fresh.replica.create(TestTraits.BALL, 0);
        final long second = fresh.side.world.create();
        fresh.replica.replicate(second, TestTraits.CRATE, 1);
        final long third = fresh.replica.create(TestTraits.CRATE, 2);
        fresh.side.world.flush();

        final TraitStorage<Replicated> replicated = fresh.replica.getReplicated();
        assertEquals(1, replicated.get(first).getNetworkId());
        assertEquals(2, replicated.get(second).getNetworkId());
        assertEquals(3, replicated.get(third).getNetworkId());
        assertEquals(TestTraits.BALL, replicated.get(first).getTypeId());
        assertEquals(TestTraits.CRATE, replicated.get(second).getTypeId());
        assertEquals(1, replicated.get(second).getOwnerId());
        assertEquals(2, replicated.get(third).getOwnerId());
    }

    /**
     * A creation calls the factory once with the owner; a mark does not call it.
     */
    @Test
    void testFactoryCalls()
    {
        final Fresh fresh = fresh();
        final long created = fresh.replica.create(TestTraits.BALL, 4);
        final long marked = fresh.side.world.create();
        fresh.replica.replicate(marked, TestTraits.CRATE, 5);
        fresh.side.world.flush();

        assertEquals(1, fresh.side.balls.getCreated());
        assertEquals(created, fresh.side.balls.getLast());
        assertEquals(4, fresh.side.tags.get(created).owner);
        assertEquals(0, fresh.side.crates.getCreated());
        assertTrue(fresh.side.world.isAlive(marked));
    }

    /**
     * An update after the close is refused, and the close is idempotent.
     */
    @Test
    void testUpdateAfterClose()
    {
        final Fresh fresh = fresh();

        fresh.replica.close();

        assertDoesNotThrow(fresh.replica::close);
        assertThrows(IllegalStateException.class, () -> fresh.replica.update(ReplicationRig.STEP));
    }

    /**
     * The tick starts at the tick of the session, advances by one per update, and the session follows.
     */
    @Test
    void testTick()
    {
        final Fresh fresh = new Fresh(10);

        assertEquals(10, fresh.replica.getTick());
        fresh.replica.update(ReplicationRig.STEP);
        assertEquals(11, fresh.replica.getTick());
        assertEquals(11, fresh.session.getTick());
        fresh.replica.update(ReplicationRig.STEP);
        fresh.replica.update(ReplicationRig.STEP);
        assertEquals(13, fresh.replica.getTick());
        assertEquals(13, fresh.session.getTick());
    }

    /**
     * A client applies a snapshot only on the ticks that are multiples of the snapshot interval of the server.
     *
     * @param interval The snapshot interval, in ticks.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, 3
    })
    void testSnapshotInterval(int interval)
    {
        try (ReplicationRig rig = new ReplicationRig(interval))
        {
            final ReplicationRig.ClientSide client = rig.join("Ann");
            final List<Integer> ticks = new ArrayList<>();
            int last = client.replica.getSnapshotTick();
            for (int i = 0; i < RUN; i++)
            {
                rig.step();
                if (client.replica.getSnapshotTick() != last)
                {
                    last = client.replica.getSnapshotTick();
                    ticks.add(Integer.valueOf(last));
                }
            }

            assertTrue(ticks.size() >= RUN / interval - 2, ticks::toString);
            for (int i = 0; i < ticks.size(); i++)
            {
                assertEquals(0, ticks.get(i).intValue() % interval);
                if (i > 0)
                {
                    assertEquals(interval, ticks.get(i).intValue() - ticks.get(i - 1).intValue());
                }
            }
        }
    }

    /**
     * With a limit of one fragment, a snapshot larger than the datagram of a client is not sent to it and counted once
     * per snapshot, while a client with the default datagram size applies it.
     */
    @Test
    void testOversizedForSmallDatagram()
    {
        try (ReplicationRig rig = new ReplicationRig())
        {
            rig.getServer().replica.setMaxSnapshotFragments(1);
            for (int i = 0; i < OBJECTS; i++)
            {
                rig.getServer().ball(0, i, 1.0);
            }
            rig.getServer().world.flush();
            final ReplicationRig.ClientSide small = rig.join("Small", UdpTransport.LOWEST_MAX_PAYLOAD);
            final ReplicationRig.ClientSide big = rig.join("Big");
            final int before = rig.getServer().replica.getOversizedSnapshots();

            rig.run(RUN);

            assertEquals(ClientWorld.NO_SNAPSHOT, small.replica.getSnapshotTick());
            assertNotEquals(ClientWorld.NO_SNAPSHOT, big.replica.getSnapshotTick());
            assertEquals(RUN / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL,
                         rig.getServer().replica.getOversizedSnapshots() - before);
            assertEquals(OBJECTS, big.state().size());
        }
    }

    /**
     * A snapshot larger than 65,536 bytes is sent to nobody, and counted once per connected player and snapshot.
     */
    @Test
    void testOversizedForMessage()
    {
        final BlobWorld blobWorld = new BlobWorld();
        try
        {
            blobWorld.addBlob();
            blobWorld.addBlob();
            blobWorld.world.flush();
            blobWorld.join(2);
            assertEquals(2, blobWorld.session.getPlayers().size());
            assertEquals(ConnectionState.CONNECTED, blobWorld.clients.get(0).getState());
            final int before = blobWorld.replica.getOversizedSnapshots();

            for (int i = 0; i < RUN; i++)
            {
                blobWorld.step();
            }

            assertEquals(2 * RUN / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL,
                         blobWorld.replica.getOversizedSnapshots() - before);
            assertEquals(0, blobWorld.counter.count);
        }
        finally
        {
            blobWorld.close();
        }
    }

    /**
     * The step is the one of the step rate told to the clients, within 1 %: another one is refused before anything
     * runs.
     *
     * @param rate The step rate of the configuration, in Hz.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, 50, 1000
    })
    void testStepRate(int rate)
    {
        final Side side = new Side();
        final ServerConfig config = new ServerConfig("Test", ReplicationRig.GAME, ReplicationRig.VERSION);
        final LoopbackNetwork network = new LoopbackNetwork();
        try (NetworkServer session = new NetworkServer(side.schema.configure(config.withStepRate(rate)),
                                                       network.open(UdpTransport.DEFAULT_PORT),
                                                       new ControllableNetworkTime()))
        {
            final ServerWorld replica = new ServerWorld(side.world, session, side.schema);
            final double step = 1.0 / rate;
            for (final double wrong : new double[]
            {
                ReplicationRig.STEP, step * 1.02, step * 0.98, 0.0, -step, Double.NaN, Double.POSITIVE_INFINITY
            })
            {
                assertThrows(IllegalArgumentException.class, () -> replica.update(wrong));
            }
            assertEquals(0, replica.getTick());

            replica.update(step);
            replica.update(step * 1.005);
            replica.update(Math.rint(step * 1.0e9) / 1.0e9);

            assertEquals(3, replica.getTick());
        }
    }
}
