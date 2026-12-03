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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.TraitCodec;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs the replication of {@code multiplayer} on Android API 26 (ADR-0038, ADR-0044, ADR-0113): the schema hash of a
 * reference schema (UTF-8 bytes of the ids and names through {@code String.getBytes}) equal to the JVM value; a server
 * world and a client world over a loopback network on a controlled time, the client mirroring a moving ball created and
 * removed by the server, its proxy excluded from the client's {@code MovementSystem}; and the client structural rule,
 * a proxy removed by game code failing at the flush with {@code IllegalStateException}. No JDK API beyond those of
 * {@code network}, {@code ecs} and {@code traits}; the expected values are those of the JVM tests of
 * {@code lionengine-multiplayer}.
 */
@RunWith(AndroidJUnit4.class)
public final class MultiplayerTest
{
    /** Hash of the reference schema, computed on the JVM. */
    private static final int REFERENCE_HASH = 0x5D16_C42A;
    /** Game id of the tests. */
    private static final String GAME = "test:arena";
    /** Object type of the tests. */
    private static final String BALL = "test:ball";
    /** One step at 60 Hz, in nanoseconds. */
    private static final long STEP = 16_666_667L;
    /** One step at 60 Hz, in seconds. */
    private static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps that deliver a snapshot over the loopback network. */
    private static final int SETTLE = 10;
    /** The position of a ball. */
    private static final ReplicatedTrait<Transformable> POSITION = new ReplicatedTrait<>("test:position",
                                                                                         Transformable.TYPE,
                                                                                         new PositionCodec());
    /** The velocity of a ball. */
    private static final ReplicatedTrait<Movable> VELOCITY = new ReplicatedTrait<>("test:velocity",
                                                                                   Movable.TYPE,
                                                                                   new VelocityCodec());

    /**
     * Returns the reference schema: two traits, a type, a predicted type and two actions.
     *
     * @return The schema.
     */
    private static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(POSITION)
                                             .addTrait(VELOCITY)
                                             .addObjectType(BALL, (objectId, ownerId) ->
                                             {
                                                 // No trait of its own.
                                             })
                                             .addPredictedObjectType("test:hero", (objectId, ownerId) ->
                                             {
                                                 // No trait of its own.
                                             })
                                             .setActions(List.of(new Action(0, "jump", ActionKind.DIGITAL),
                                                                 new Action(1, "move", ActionKind.ANALOG)))
                                             .build();
    }

    /**
     * The schema hash is the one of the JVM.
     */
    @Test
    public void testHash()
    {
        assertEquals(REFERENCE_HASH, schema().hash());
    }

    /**
     * A client world mirrors the moving ball of a server world, created then removed, and the client's movement
     * system leaves the proxy to the snapshots; a proxy removed by game code fails at the flush.
     */
    @Test
    public void testReplication()
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = network.open(UdpTransport.DEFAULT_PORT);
        final ReplicationSchema serverSchema = schema();
        final NetworkServer server = new NetworkServer(serverSchema.configure(new ServerConfig("Test", GAME, 1)),
                                                       serverTransport,
                                                       time);
        final World serverWorld = new World();
        final ServerWorld replica = new ServerWorld(serverWorld, server, serverSchema);
        final TraitStorage<Transformable> positions = replica.register(POSITION);
        final TraitStorage<Movable> velocities = replica.register(VELOCITY);
        serverWorld.addSystem(new MovementSystem(serverWorld, positions, velocities), MovementSystem.SLOT);

        final ReplicationSchema clientSchema = schema();
        final ClientConfig config = new ClientConfig(serverTransport.getLocalAddress(), "Ann", GAME, 1);
        final NetworkClient client = new NetworkClient(clientSchema.configure(config),
                                                       network.open(UdpTransport.EPHEMERAL_PORT),
                                                       time);
        final World clientWorld = new World();
        final ClientWorld proxies = new ClientWorld(clientWorld, client, clientSchema);
        final TraitStorage<Transformable> proxyPositions = proxies.register(POSITION);
        final TraitStorage<Movable> proxyVelocities = proxies.register(VELOCITY);
        clientWorld.addSystem(new MovementSystem(clientWorld,
                                                 proxyPositions,
                                                 proxyVelocities,
                                                 new TraitStorage<?>[]
                                                 {
                                                     proxies.getProxies()
                                                 }),
                              MovementSystem.SLOT);
        client.connect();

        final long ball = replica.create(BALL, 0);
        positions.add(ball).setPosition(1.0, 2.0);
        velocities.add(ball).setVelocity(60.0, 0.0);
        run(now, replica, proxies);
        assertEquals(ConnectionState.CONNECTED, client.getState());
        final long proxy = proxies.findObject(1);
        assertTrue(clientWorld.isAlive(proxy));
        assertTrue(proxies.getProxies().has(proxy));
        assertEquals(0, proxies.getSnapshotTick() % ServerConfig.DEFAULT_SNAPSHOT_INTERVAL);
        // The proxy is shown interpolated behind the newest snapshot, on the line the ball follows (ADR-0123).
        assertTrue(proxies.getPresentationTick() < proxies.getSnapshotTick());
        assertEquals(1.0 + proxies.getPresentationTick(), proxyPositions.get(proxy).getX(), 1e-9);

        serverWorld.remove(ball);
        run(now, replica, proxies);
        assertFalse(clientWorld.isAlive(proxy));
        assertEquals(World.NO_OBJECT, proxies.findObject(1));

        replica.create(BALL, 0);
        run(now, replica, proxies);
        clientWorld.remove(proxies.findObject(2));
        assertThrows(IllegalStateException.class, clientWorld::flush);
        client.close();
        server.close();
    }

    /**
     * Runs the steps that deliver a snapshot.
     *
     * @param now The time, advanced.
     * @param server The server world.
     * @param client The client world.
     */
    private static void run(long[] now, ServerWorld server, ClientWorld client)
    {
        for (int i = 0; i < SETTLE; i++)
        {
            now[0] += STEP;
            server.update(STEP_SECONDS);
            client.update(STEP_SECONDS);
        }
    }

    /**
     * Codec of the position: two exact {@code double} values, interpolated linearly.
     */
    private static final class PositionCodec implements TraitCodec<Transformable>
    {
        @Override
        public void write(Transformable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getX());
            writer.writeDouble(trait.getY());
        }

        @Override
        public void read(NetReader reader, Transformable trait)
        {
            trait.setPosition(reader.readDouble(), reader.readDouble());
        }

        @Override
        public boolean interpolate(Transformable from, Transformable to, double ratio, Transformable out)
        {
            out.setPosition(from.getX() + (to.getX() - from.getX()) * ratio,
                            from.getY() + (to.getY() - from.getY()) * ratio);
            return true;
        }
    }

    /**
     * Codec of the velocity: two exact {@code double} values.
     */
    private static final class VelocityCodec implements TraitCodec<Movable>
    {
        @Override
        public void write(Movable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getVelocityX());
            writer.writeDouble(trait.getVelocityY());
        }

        @Override
        public void read(NetReader reader, Movable trait)
        {
            trait.setVelocity(reader.readDouble(), reader.readDouble());
        }
    }
}
