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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test the client world: its construction checks, its close, the refusal of the invalid snapshots before the world
 * changes, and the refusal of a codec that reads back a trait wrongly (REQ-MP-008, ADR-0030, ADR-0038, ADR-0113).
 */
final class ClientWorldTest
{
    /** Steps that deliver a snapshot over the loopback network. */
    private static final int PUMP = 10;
    /** Id of the trait of the codec scenarios. */
    private static final String WIDGET_ID = "test:widget";
    /** Id of the object type of the codec scenarios. */
    private static final String THING = "test:thing";
    /** The trait type of the widgets. */
    private static final TraitType<Widget> WIDGET_TYPE = new TraitType<>()
    {
        @Override
        public Widget create()
        {
            return new Widget();
        }

        @Override
        public void reset(Widget trait)
        {
            // Nothing to reset.
        }
    };

    /** The rig. */
    private ReplicationRig rig;
    /** The sessions to close. */
    private final List<NetworkClient> sessions = new ArrayList<>();

    /**
     * Creates the rig.
     */
    @BeforeEach
    void before()
    {
        rig = new ReplicationRig();
    }

    /**
     * Closes the rig and the sessions.
     */
    @AfterEach
    void after()
    {
        for (final NetworkClient session : sessions)
        {
            session.close();
        }
        rig.close();
    }

    /**
     * A trait of the codec scenarios, with no state.
     */
    private static final class Widget
    {
        /**
         * Creates a widget.
         */
        Widget()
        {
            super();
        }
    }

    /**
     * The codec of the server: two bytes.
     */
    private static final class ServerCodec implements TraitCodec<Widget>
    {
        @Override
        public void write(Widget trait, NetWriter writer)
        {
            writer.writeByte((byte) 1);
            writer.writeByte((byte) 2);
        }

        @Override
        public void read(NetReader reader, Widget trait)
        {
            reader.readByte();
            reader.readByte();
        }
    }

    /**
     * A codec of the client reading back the two bytes wrongly.
     */
    private static final class ClientCodec implements TraitCodec<Widget>
    {
        /** The number of bytes to read. */
        private final int bytes;
        /** {@code true} to fail the reader. */
        private final boolean fail;

        /**
         * Creates a codec.
         *
         * @param bytes The number of bytes to read.
         * @param fail {@code true} to fail the reader after reading.
         */
        ClientCodec(int bytes, boolean fail)
        {
            this.bytes = bytes;
            this.fail = fail;
        }

        @Override
        public void write(Widget trait, NetWriter writer)
        {
            // The client never writes.
        }

        @Override
        public void read(NetReader reader, Widget trait)
        {
            for (int i = 0; i < bytes; i++)
            {
                reader.readByte();
            }
            if (fail)
            {
                reader.fail();
            }
        }
    }

    /**
     * A server world and a client world whose codecs for the same trait id differ (codecs are not hashed), with one
     * replicated object holding the trait.
     */
    private static final class CodecWorld
    {
        /** The time. */
        final ControllableNetworkTime time = new ControllableNetworkTime();
        /** The network. */
        final LoopbackNetwork network = new LoopbackNetwork();
        /** The server session. */
        final NetworkServer server;
        /** The server world. */
        final ServerWorld serverWorld;
        /** The client session. */
        final NetworkClient client;
        /** The client world. */
        final ClientWorld clientWorld;
        /** The messages logged by the client world. */
        final List<String> messages = new ArrayList<>();

        /**
         * Creates the worlds.
         *
         * @param clientCodec The codec of the client.
         */
        CodecWorld(TraitCodec<Widget> clientCodec)
        {
            final ReplicatedTrait<Widget> serverTrait = widget(new ServerCodec());
            final ReplicationSchema serverSchema = schema(serverTrait);
            final ReplicationSchema clientSchema = schema(widget(clientCodec));
            final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
            final NetAddress address = transport.getLocalAddress();
            server = new NetworkServer(serverSchema.configure(new ServerConfig("Test", ReplicationRig.GAME, 1)),
                                       transport,
                                       time);
            final World serverEcs = new World();
            serverWorld = new ServerWorld(serverEcs, server, serverSchema);
            final TraitStorage<Widget> widgets = serverWorld.register(serverTrait);
            widgets.add(serverWorld.create(THING, 0));
            serverEcs.flush();
            final ClientConfig config = new ClientConfig(address, "Ann", ReplicationRig.GAME, 1);
            client = new NetworkClient(clientSchema.configure(config),
                                       network.open(UdpTransport.EPHEMERAL_PORT),
                                       time);
            clientWorld = new ClientWorld(new World(),
                                          client,
                                          clientSchema,
                                          ServerWorld.FIRST_EPOCH,
                                          new Log((level, message, error) -> messages.add(message.toString())));
        }

        /**
         * Connects the client, without updating its world, so that the first snapshot waits in its inbox.
         */
        void connect()
        {
            client.connect();
            for (int i = 0; i < PUMP && client.getState() != ConnectionState.CONNECTED; i++)
            {
                time.advance(ReplicationRig.STEP_NANOS);
                serverWorld.update(ReplicationRig.STEP);
                client.update();
            }
        }

        /**
         * Runs steps of the server world and of the client world.
         */
        void pump()
        {
            for (int i = 0; i < PUMP; i++)
            {
                time.advance(ReplicationRig.STEP_NANOS);
                serverWorld.update(ReplicationRig.STEP);
                clientWorld.update(ReplicationRig.STEP);
            }
        }

        /**
         * Closes the sessions.
         */
        void close()
        {
            client.close();
            server.close();
        }
    }

    /**
     * Creates the replicated trait of the widgets with a codec.
     *
     * @param codec The codec.
     * @return The trait.
     */
    private static ReplicatedTrait<Widget> widget(TraitCodec<Widget> codec)
    {
        return new ReplicatedTrait<>(WIDGET_ID, WIDGET_TYPE, codec);
    }

    /**
     * Creates the schema of the codec scenarios.
     *
     * @param trait The trait of the widgets.
     * @return The schema.
     */
    private static ReplicationSchema schema(ReplicatedTrait<Widget> trait)
    {
        return new ReplicationSchemaBuilder().addTrait(trait).addObjectType(THING, (objectId, ownerId) ->
        {
            // Nothing to add: the snapshot brings the widget.
        }).build();
    }

    /**
     * Creates an unconnected client world.
     *
     * @param side The side holding the world and the schema.
     * @return The client world.
     */
    private ClientWorld clientWorld(Side side)
    {
        final NetworkClient session = newSession(side.schema.configure(clientConfig()));
        return new ClientWorld(side.world, session, side.schema);
    }

    /**
     * Creates the configuration of a client of the rig.
     *
     * @return The configuration.
     */
    private ClientConfig clientConfig()
    {
        return new ClientConfig(rig.getAddress(), "Eve", ReplicationRig.GAME, ReplicationRig.VERSION);
    }

    /**
     * Creates a client session on the network of the rig, closed after the test.
     *
     * @param config The configuration.
     * @return The session.
     */
    private NetworkClient newSession(ClientConfig config)
    {
        final NetworkClient session = new NetworkClient(config,
                                                        rig.getNetwork().open(UdpTransport.EPHEMERAL_PORT),
                                                        rig.getTime());
        sessions.add(session);
        return session;
    }

    /**
     * Sends a snapshot from the session of the server to a client, then steps the server session and the client world
     * until the client world receives it.
     *
     * @param client The client.
     * @param message The snapshot.
     */
    private void sendAndPump(ReplicationRig.ClientSide client, SnapshotMessage message)
    {
        final ReplicationRig.ServerSide server = rig.getServer();
        server.session.send(client.session.getPlayerId(), server.schema.getSnapshotType(), message);
        for (int i = 0; i < PUMP; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            server.session.update();
            client.replica.update(ReplicationRig.STEP);
        }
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
        final Side side = new Side();
        final NetworkClient session = newSession(side.schema.configure(clientConfig()));
        final World world;
        final NetworkClient client;
        final ReplicationSchema schema;
        if (which == 0)
        {
            world = null;
        }
        else
        {
            world = side.world;
        }
        if (which == 1)
        {
            client = null;
        }
        else
        {
            client = session;
        }
        if (which == 2)
        {
            schema = null;
        }
        else
        {
            schema = side.schema;
        }

        assertThrows(IllegalArgumentException.class, () -> new ClientWorld(world, client, schema));
    }

    /**
     * A session whose configuration lacks the schema hash is refused.
     */
    @Test
    void testConstructorWithoutHash()
    {
        final Side side = new Side();
        final NetworkClient session = newSession(clientConfig());

        assertThrows(IllegalArgumentException.class, () -> new ClientWorld(side.world, session, side.schema));
    }

    /**
     * A session with the schema hash but without the snapshot type, or without the acknowledgement type, is refused.
     */
    @Test
    void testConstructorWithoutTypes()
    {
        final Side side = new Side();
        final ClientConfig hashed = clientConfig().withExtraContentHash(side.schema.hash());
        final NetworkClient none = newSession(hashed);
        final NetworkClient snapshotOnly = newSession(hashed.withMessageTypes(side.schema.getSnapshotType()));

        assertThrows(IllegalArgumentException.class, () -> new ClientWorld(side.world, none, side.schema));
        assertThrows(IllegalArgumentException.class, () -> new ClientWorld(side.world, snapshotOnly, side.schema));
    }

    /**
     * Before any snapshot, the snapshot tick is {@link ClientWorld#NO_SNAPSHOT} and no object is found.
     */
    @Test
    void testBeforeSnapshot()
    {
        final ClientWorld client = clientWorld(new Side());

        assertEquals(ClientWorld.NO_SNAPSHOT, client.getSnapshotTick());
        assertEquals(World.NO_OBJECT, client.findObject(1));
    }

    /**
     * A closed client world refuses updates, and the close is idempotent.
     */
    @Test
    void testUpdateAfterClose()
    {
        final ClientWorld client = clientWorld(new Side());

        client.close();

        assertDoesNotThrow(client::close);
        assertThrows(IllegalStateException.class, () -> client.update(ReplicationRig.STEP));
    }

    /**
     * Snapshots no longer reach a closed client world, though its session still receives them.
     */
    @Test
    void testSnapshotsAfterClose()
    {
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        rig.run(PUMP);
        final int tick = ann.replica.getSnapshotTick();
        final int[] received = new int[1];
        ann.session.addMessageListener(rig.getServer().schema.getSnapshotType(), (sender, message) -> received[0]++);
        ann.replica.close();
        rig.getServer().ball(0, 1.0, 0.0);

        for (int i = 0; i < PUMP * 2; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            rig.getServer().replica.update(ReplicationRig.STEP);
            ann.session.update();
        }

        assertTrue(received[0] > 0);
        assertEquals(tick, ann.replica.getSnapshotTick());
        assertEquals(World.NO_OBJECT, ann.replica.findObject(1));
    }

    /**
     * Checks that a client left the server that sent it an invalid snapshot, that its updates go on, and that it joins
     * again and replicates.
     *
     * @param client The client.
     * @param log The events of its session.
     */
    private void assertLeft(ReplicationRig.ClientSide client, List<String> log)
    {
        assertEquals(ConnectionState.DISCONNECTED, client.session.getState());
        assertEquals(List.of("PROTOCOL_ERROR"), log);

        rig.run(PUMP);

        assertEquals(0, rig.getServer().session.getPlayers().size());

        rig.getServer().ball(0, 1.0, 0.0);
        client.session.connect();
        rig.run(PUMP * 2);

        assertEquals(ConnectionState.CONNECTED, client.session.getState());
        assertEquals(1, client.query.getCount());
        assertEquals(List.of("PROTOCOL_ERROR"), log);
    }

    /**
     * Records why the connection of a client ends.
     *
     * @param client The client.
     * @return The reasons, updated in place.
     */
    private static List<String> disconnections(ReplicationRig.ClientSide client)
    {
        final List<String> log = new ArrayList<>();
        client.session.addConnectionListener(new ConnectionListener()
        {
            @Override
            public void onDisconnected(DisconnectReason reason, String text)
            {
                log.add(reason.name());
            }
        });
        return log;
    }

    /**
     * An invalid snapshot leaves the world unchanged and disconnects the client with
     * {@link DisconnectReason#PROTOCOL_ERROR}, its updates never throwing (ADR-0466).
     *
     * @param invalid The invalid snapshot.
     */
    @ParameterizedTest
    @EnumSource(SnapshotBytes.Invalid.class)
    void testInvalidSnapshot(SnapshotBytes.Invalid invalid)
    {
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final List<String> log = disconnections(ann);
        final int tick = ann.replica.getSnapshotTick();
        final SnapshotMessage message = SnapshotBytes.message(invalid.write());

        sendAndPump(ann, message);

        ann.world.flush();
        assertEquals(tick, ann.replica.getSnapshotTick());
        assertEquals(0, ann.query.getCount());
        assertEquals(World.NO_OBJECT, ann.replica.findObject(1));
        assertEquals(World.NO_OBJECT, ann.replica.findObject(2));
        assertLeft(ann, log);
    }

    /**
     * A well-formed snapshot whose tick leaves no room for the client tick ahead of it is invalid: the client leaves
     * the server, its update never throwing.
     */
    @Test
    void testSnapshotTickTooLarge()
    {
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        final List<String> log = disconnections(ann);
        ann.replica.setInputSource(new InputState(TestInputs.bindings()));
        rig.run(PUMP);
        assertTrue(ann.session.getStats().getRoundTrip() > 0.0);
        final int tick = ann.replica.getSnapshotTick();
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        writer.writeByte(SnapshotMessage.COMPLETE);
        writer.writeVarInt(Integer.MAX_VALUE);
        writer.writeVarInt(0);

        sendAndPump(ann, SnapshotBytes.message(writer));

        assertEquals(tick, ann.replica.getSnapshotTick());
        assertLeft(ann, log);
    }

    /**
     * A delta whose baseline is kept but whose structure is invalid (it removes an object the baseline lacks) leaves
     * the world unchanged and disconnects the client with {@link DisconnectReason#PROTOCOL_ERROR}.
     */
    @Test
    void testInvalidDelta()
    {
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        rig.run(PUMP);
        final List<String> log = disconnections(ann);
        final int base = ann.replica.getSnapshotTick();
        assertNotEquals(ClientWorld.NO_SNAPSHOT, base);
        final SnapshotMessage delta = DeltaTest.header(new SnapshotMessage(),
                                                       SnapshotBytes.TICK,
                                                       SnapshotBytes.TICK - base);
        delta.appendVarInt(1);
        delta.appendVarInt(5);
        delta.appendVarInt(0);

        sendAndPump(ann, delta);

        assertEquals(base, ann.replica.getSnapshotTick());
        assertEquals(0, ann.replica.getStats().getDroppedSnapshots());
        assertLeft(ann, log);
    }

    /**
     * A delta whose baseline is not among the snapshots applied is dropped and counted, without error.
     */
    @Test
    void testDeltaWithoutBaseline()
    {
        final ReplicationRig.ClientSide ann = rig.join("Ann");
        rig.run(PUMP);
        final int base = ann.replica.getSnapshotTick();
        final SnapshotMessage delta = DeltaTest.header(new SnapshotMessage(), SnapshotBytes.TICK, 1);
        DeltaTest.empty(delta);

        sendAndPump(ann, delta);

        assertEquals(base, ann.replica.getSnapshotTick());
        assertEquals(1, ann.replica.getStats().getDroppedSnapshots());
    }

    /**
     * A codec that reads back fewer bytes than it wrote, one that reads more, and one that refuses the value, each make
     * the client leave the server, its world unchanged, with a warning naming the trait; its updates go on (ADR-0520).
     *
     * @param mode {@code 0} to read one byte of two, {@code 1} to fail the reader after reading two, {@code 2} to read
     *            three.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2
    })
    void testCodecReadsWrongly(int mode)
    {
        final TraitCodec<Widget> codec;
        if (mode == 0)
        {
            codec = new ClientCodec(1, false);
        }
        else if (mode == 1)
        {
            codec = new ClientCodec(2, true);
        }
        else
        {
            codec = new ClientCodec(3, false);
        }
        final CodecWorld worlds = new CodecWorld(codec);
        try
        {
            final List<String> ends = new ArrayList<>();
            worlds.client.addConnectionListener(new ConnectionListener()
            {
                @Override
                public void onDisconnected(DisconnectReason reason, String text)
                {
                    ends.add(reason.name());
                }
            });
            worlds.connect();

            assertDoesNotThrow(worlds::pump);

            assertEquals(List.of("PROTOCOL_ERROR"), ends);
            assertEquals(ConnectionState.DISCONNECTED, worlds.client.getState());
            assertEquals(ClientWorld.NO_SNAPSHOT, worlds.clientWorld.getSnapshotTick());
            assertEquals(World.NO_OBJECT, worlds.clientWorld.findObject(1));
            assertEquals(1, worlds.messages.size());
            assertTrue(worlds.messages.get(0).contains(WIDGET_ID), worlds.messages.get(0));
        }
        finally
        {
            worlds.close();
        }
    }

    /**
     * A codec that refuses at its second reading the bytes it accepted at the first one, against its contract, fails
     * the update: the world has begun to change.
     */
    @Test
    void testCodecReadsOtherwise()
    {
        final CodecWorld worlds = new CodecWorld(new TraitCodec<>()
        {
            /** The readings. */
            private int count;

            @Override
            public void write(Widget trait, NetWriter writer)
            {
                // The client never writes.
            }

            @Override
            public void read(NetReader reader, Widget trait)
            {
                reader.readByte();
                reader.readByte();
                count++;
                if (count > 1)
                {
                    reader.fail();
                }
            }
        });
        try
        {
            worlds.connect();

            assertThrows(IllegalStateException.class, worlds::pump);
        }
        finally
        {
            worlds.close();
        }
    }

    /**
     * A codec that reads back exactly the bytes written is applied, which shows the failures above come from the
     * codecs.
     */
    @Test
    void testCodecReadsRightly()
    {
        final CodecWorld worlds = new CodecWorld(new ServerCodec());
        try
        {
            worlds.connect();
            worlds.pump();

            assertNotEquals(ClientWorld.NO_SNAPSHOT, worlds.clientWorld.getSnapshotTick());
            assertNotEquals(World.NO_OBJECT, worlds.clientWorld.findObject(1));
        }
        finally
        {
            worlds.close();
        }
    }
}
